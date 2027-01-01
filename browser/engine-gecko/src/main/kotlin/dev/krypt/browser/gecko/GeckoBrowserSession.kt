package dev.krypt.browser.gecko

import android.Manifest
import android.util.Log
import dev.krypt.browser.engine.BrowserDownloadHandler
import dev.krypt.browser.engine.BrowserDownloadRequest
import dev.krypt.browser.engine.BrowserNavigation
import dev.krypt.browser.engine.BrowserPermissionHandler
import dev.krypt.browser.engine.BrowserPermissionKind
import dev.krypt.browser.engine.BrowserPermissionRequest
import dev.krypt.browser.engine.BrowserSession
import dev.krypt.browser.engine.BrowserSessionObserver
import dev.krypt.browser.engine.BrowserSessionState
import dev.krypt.browser.engine.SecurityLevel
import dev.krypt.browser.engine.SecurityState
import dev.krypt.core.common.extractHost
import dev.krypt.core.common.isInternalUrl
import dev.krypt.core.common.sanitizeExternalUrl
import dev.krypt.privacy.BlockedEvent
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSession.ContentDelegate
import org.mozilla.geckoview.GeckoSession.HistoryDelegate
import org.mozilla.geckoview.GeckoSession.NavigationDelegate
import org.mozilla.geckoview.GeckoSession.PermissionDelegate
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.ContentPermission
import org.mozilla.geckoview.GeckoSession.PermissionDelegate.MediaSource
import org.mozilla.geckoview.GeckoSession.ProgressDelegate
import org.mozilla.geckoview.GeckoSession.ProgressDelegate.SecurityInformation
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse

class GeckoBrowserSession internal constructor(
    private val runtime: GeckoRuntime,
    override val isPrivate: Boolean,
    initialTrackingProtectionEnabled: Boolean,
    private val isTrackingProtectionGloballyEnabled: () -> Boolean,
    private val isHostExcepted: (String) -> Boolean,
    private val onClosed: (GeckoBrowserSession) -> Unit,
) : BrowserSession {

    override val sessionId: String = UUID.randomUUID().toString()

    private val geckoSession: GeckoSession = GeckoSession(
        GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(initialTrackingProtectionEnabled)
            .fullAccessibilityTree(true)
            .suspendMediaWhenInactive(true)
            .build(),
    )

    override val engineHandle: Any
        get() = geckoSession

    private val _state = MutableStateFlow(BrowserSessionState())
    override val state: StateFlow<BrowserSessionState> = _state.asStateFlow()

    @Volatile
    private var observer: BrowserSessionObserver? = null

    @Volatile
    private var permissionHandler: BrowserPermissionHandler? = null

    @Volatile
    private var downloadHandler: BrowserDownloadHandler? = null

    @Volatile
    private var privacyEventListener: ((BlockedEvent) -> Unit)? = null

    @Volatile
    private var latestSessionState: GeckoSession.SessionState? = null

    private val isClosed = AtomicBoolean(false)

    override val navigation: BrowserNavigation = object : BrowserNavigation {
        override fun loadUrl(url: String) {
            if (isClosed.get()) return
            ensureOpened()
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return
            val host = extractHost(trimmed)
            if (host != null) {
                val enabled = isTrackingProtectionGloballyEnabled() && !isHostExcepted(host)
                setTrackingProtectionEnabled(enabled)
            }
            Log.d("KryptGeckoSession", "loadUrl: $trimmed (private=$isPrivate)")
            geckoSession.setActive(true)
            geckoSession.loadUri(trimmed)
        }

        override fun goBack() {
            if (!isClosed.get()) geckoSession.goBack()
        }

        override fun goForward() {
            if (!isClosed.get()) geckoSession.goForward()
        }

        override fun reload(bypassCache: Boolean) {
            if (isClosed.get()) return
            if (bypassCache) {
                geckoSession.reload(GeckoSession.LOAD_FLAGS_BYPASS_CACHE)
            } else {
                geckoSession.reload()
            }
        }

        override fun stop() {
            if (!isClosed.get()) geckoSession.stop()
        }

        override fun gotoHistoryIndex(index: Int) {
            if (!isClosed.get()) geckoSession.gotoHistoryIndex(index)
        }
    }

    init {
        attachDelegates()
        ensureOpened()
    }

    override fun setObserver(observer: BrowserSessionObserver?) {
        this.observer = observer
    }

    override fun setPermissionHandler(handler: BrowserPermissionHandler?) {
        this.permissionHandler = handler
    }

    override fun setDownloadHandler(handler: BrowserDownloadHandler?) {
        this.downloadHandler = handler
    }

    override fun setPrivacyEventListener(listener: ((BlockedEvent) -> Unit)?) {
        this.privacyEventListener = listener
    }

    override fun setActive(active: Boolean) {
        if (!isClosed.get()) {
            geckoSession.setActive(active)
        }
    }

    override fun setDesktopMode(enabled: Boolean) {
        if (isClosed.get()) return
        val settings = geckoSession.settings
        settings.userAgentMode = if (enabled) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        settings.viewportMode = if (enabled) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }

        _state.update { it.copy(isDesktopMode = enabled) }
        val currentUrl = _state.value.url
        if (currentUrl.isNotBlank() && !isInternalUrl(currentUrl)) {
            geckoSession.reload()
        }
    }

    override fun captureSessionState(): String? {
        return latestSessionState?.toString()
    }

    override fun restoreSessionState(serialized: String): Boolean {
        if (isClosed.get() || serialized.isBlank()) return false
        val parsed = GeckoSession.SessionState.fromString(serialized) ?: return false
        ensureOpened()
        latestSessionState = parsed
        geckoSession.restoreState(parsed)
        return true
    }

    override fun close() {
        if (!isClosed.compareAndSet(false, true)) return
        observer = null
        permissionHandler = null
        downloadHandler = null
        privacyEventListener = null
        if (geckoSession.isOpen) {
            geckoSession.close()
        }
        onClosed(this)
    }

    internal fun setTrackingProtectionEnabled(enabled: Boolean) {
        if (!isClosed.get()) {
            geckoSession.settings.useTrackingProtection = enabled
        }
    }

    private fun ensureOpened() {
        if (!isClosed.get() && !geckoSession.isOpen) {
            geckoSession.open(runtime)
        }
    }

    private fun attachDelegates() {
        geckoSession.navigationDelegate = object : NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: NavigationDelegate.LoadRequest,
            ): GeckoResult<AllowOrDeny> {
                val uri = request.uri
                if (uri.equals("about:blank", ignoreCase = true)) {
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }

                if (sanitizeExternalUrl(uri) != null) {
                    return GeckoResult.fromValue(AllowOrDeny.ALLOW)
                }

                val lower = uri.trim().lowercase()
                val isBlockedInternalScheme = BLOCKED_SCHEMES.any { lower.startsWith(it) }
                if (!isBlockedInternalScheme && lower.contains(':')) {
                    observer?.onExternalUriRequest(uri)
                }
                return GeckoResult.fromValue(AllowOrDeny.DENY)
            }

            override fun onNewSession(
                session: GeckoSession,
                uri: String,
            ): GeckoResult<GeckoSession>? {
                if (uri.isNotBlank()) {
                    observer?.onNewTabRequest(uri, isPrivate)
                }
                return null
            }

            override fun onLocationChange(
                session: GeckoSession,
                url: String?,
                perms: MutableList<ContentPermission>,
                hasUserGesture: Boolean,
            ) {
                val resolvedUrl = url.orEmpty()
                _state.update { current ->
                    val security = if (isInternalUrl(resolvedUrl)) {
                        SecurityState(level = SecurityLevel.INTERNAL)
                    } else {
                        current.securityState
                    }
                    current.copy(url = resolvedUrl, securityState = security)
                }
                observer?.onLocationChange(resolvedUrl)
            }

            override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                _state.update { it.copy(canGoBack = canGoBack) }
                observer?.onCanGoBackChange(canGoBack)
            }

            override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                _state.update { it.copy(canGoForward = canGoForward) }
                observer?.onCanGoForwardChange(canGoForward)
            }

            override fun onLoadError(
                session: GeckoSession,
                uri: String?,
                error: WebRequestError,
            ): GeckoResult<String>? {
                val failedUrl = uri ?: _state.value.url
                val mappedError = GeckoPrivacyMapper.mapLoadError(failedUrl, error)
                val errorSecurity = SecurityState(
                    level = SecurityLevel.ERROR,
                    host = extractHost(failedUrl).orEmpty(),
                    isVerified = false,
                )
                _state.update {
                    it.copy(
                        isLoading = false,
                        progress = 0,
                        error = mappedError,
                        securityState = errorSecurity,
                    )
                }
                observer?.onLoadingStateChange(false)
                observer?.onSecurityChange(errorSecurity)
                observer?.onLoadError(mappedError)
                // Returning null allows KRYPT to render its own native dark error screen.
                return null
            }
        }

        geckoSession.progressDelegate = object : ProgressDelegate {
            override fun onPageStart(session: GeckoSession, url: String) {
                Log.d("KryptGeckoSession", "onPageStart: $url")
                _state.update {
                    it.copy(
                        url = url,
                        isLoading = true,
                        progress = 10,
                        error = null,
                    )
                }
                observer?.onLoadError(null)
                observer?.onLoadingStateChange(true)
                observer?.onProgressChange(10)
            }

            override fun onPageStop(session: GeckoSession, success: Boolean) {
                Log.d("KryptGeckoSession", "onPageStop: success=$success url=${_state.value.url}")
                val finalProgress = if (success) 100 else 0
                val current = _state.value
                val fallbackError = if (!success && current.error == null && current.url.isNotBlank() && !isInternalUrl(current.url)) {
                    dev.krypt.browser.engine.LoadError(
                        url = current.url,
                        kind = dev.krypt.browser.engine.LoadErrorKind.UNKNOWN,
                        title = "Page failed to load",
                        message = "The website stopped loading before returning content. Check your connection and try again.",
                        isEngineError = false,
                        canRetry = true,
                    )
                } else {
                    current.error
                }
                _state.update { it.copy(isLoading = false, progress = finalProgress, error = fallbackError) }
                observer?.onLoadingStateChange(false)
                observer?.onProgressChange(finalProgress)
                if (fallbackError != null && current.error == null) {
                    observer?.onLoadError(fallbackError)
                }
            }

            override fun onProgressChange(session: GeckoSession, progress: Int) {
                val clamped = progress.coerceIn(0, 100)
                _state.update { it.copy(progress = clamped) }
                observer?.onProgressChange(clamped)
            }

            override fun onSecurityChange(
                session: GeckoSession,
                securityInfo: SecurityInformation,
            ) {
                val currentUrl = _state.value.url
                val securityState = mapSecurityState(currentUrl, securityInfo)
                _state.update { it.copy(securityState = securityState) }
                observer?.onSecurityChange(securityState)
            }

            override fun onSessionStateChange(
                session: GeckoSession,
                sessionState: GeckoSession.SessionState,
            ) {
                latestSessionState = sessionState
            }
        }

        geckoSession.contentDelegate = object : ContentDelegate {
            override fun onTitleChange(session: GeckoSession, title: String?) {
                val resolvedTitle = title.orEmpty()
                _state.update { it.copy(title = resolvedTitle) }
                observer?.onTitleChange(resolvedTitle)
            }

            override fun onCloseRequest(session: GeckoSession) {
                observer?.onCloseRequest()
            }

            override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                _state.update { it.copy(isFullScreen = fullScreen) }
                observer?.onFullScreenChange(fullScreen)
            }

            override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                val handler = downloadHandler ?: return
                val contentDisposition = headerValue(response.headers, "Content-Disposition")
                val mimeType = headerValue(response.headers, "Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val contentLength = headerValue(response.headers, "Content-Length")
                    ?.trim()
                    ?.toLongOrNull()
                    ?: -1L
                val fileName = parseSuggestedFileName(contentDisposition, response.uri)

                handler.onDownloadStart(
                    BrowserDownloadRequest(
                        url = response.uri,
                        suggestedFileName = fileName,
                        mimeType = mimeType,
                        contentLengthBytes = contentLength,
                    ),
                )
            }
        }

        geckoSession.contentBlockingDelegate = object : ContentBlocking.Delegate {
            override fun onContentBlocked(
                session: GeckoSession,
                event: ContentBlocking.BlockEvent,
            ) {
                val listener = privacyEventListener ?: return
                val blockedUri = event.uri
                val blockedDomain = extractHost(blockedUri).orEmpty()
                val pageHost = extractHost(_state.value.url).orEmpty()
                val category = GeckoPrivacyMapper.mapBlockCategory(event)

                listener(
                    BlockedEvent(
                        timestampMs = System.currentTimeMillis(),
                        pageHost = pageHost,
                        blockedUri = blockedUri,
                        blockedDomain = blockedDomain,
                        category = category,
                        isPrivate = isPrivate,
                    ),
                )
            }
        }

        geckoSession.permissionDelegate = object : PermissionDelegate {
            override fun onAndroidPermissionsRequest(
                session: GeckoSession,
                permissions: Array<out String>?,
                callback: PermissionDelegate.Callback,
            ) {
                val handler = permissionHandler
                if (handler == null || permissions.isNullOrEmpty()) {
                    callback.reject()
                    return
                }

                val kinds = permissions.map(::mapAndroidPermission).toSet()
                val resolved = AtomicBoolean(false)
                val origin = extractHost(_state.value.url).orEmpty()
                handler.onPermissionRequest(
                    BrowserPermissionRequest(
                        origin = origin,
                        kinds = kinds,
                        onGrant = {
                            if (resolved.compareAndSet(false, true)) {
                                callback.grant()
                            }
                        },
                        onDeny = {
                            if (resolved.compareAndSet(false, true)) {
                                callback.reject()
                            }
                        },
                    ),
                )
            }

            override fun onContentPermissionRequest(
                session: GeckoSession,
                perm: ContentPermission,
            ): GeckoResult<Int> {
                val handler = permissionHandler
                    ?: return GeckoResult.fromValue(ContentPermission.VALUE_DENY)

                val result = GeckoResult<Int>()
                val resolved = AtomicBoolean(false)
                val origin = extractHost(perm.uri) ?: perm.uri
                val kind = mapContentPermission(perm.permission)

                handler.onPermissionRequest(
                    BrowserPermissionRequest(
                        origin = origin,
                        kinds = setOf(kind),
                        onGrant = {
                            if (resolved.compareAndSet(false, true)) {
                                result.complete(ContentPermission.VALUE_ALLOW)
                            }
                        },
                        onDeny = {
                            if (resolved.compareAndSet(false, true)) {
                                result.complete(ContentPermission.VALUE_DENY)
                            }
                        },
                    ),
                )
                return result
            }

            override fun onMediaPermissionRequest(
                session: GeckoSession,
                uri: String,
                video: Array<out MediaSource>?,
                audio: Array<out MediaSource>?,
                callback: PermissionDelegate.MediaCallback,
            ) {
                val handler = permissionHandler
                if (handler == null) {
                    callback.reject()
                    return
                }

                val kinds = buildSet {
                    if (!video.isNullOrEmpty()) add(BrowserPermissionKind.CAMERA)
                    if (!audio.isNullOrEmpty()) add(BrowserPermissionKind.MICROPHONE)
                }
                if (kinds.isEmpty()) {
                    callback.reject()
                    return
                }

                val resolved = AtomicBoolean(false)
                val origin = extractHost(uri) ?: uri
                handler.onPermissionRequest(
                    BrowserPermissionRequest(
                        origin = origin,
                        kinds = kinds,
                        onGrant = {
                            if (resolved.compareAndSet(false, true)) {
                                callback.grant(video?.firstOrNull(), audio?.firstOrNull())
                            }
                        },
                        onDeny = {
                            if (resolved.compareAndSet(false, true)) {
                                callback.reject()
                            }
                        },
                    ),
                )
            }
        }

        geckoSession.historyDelegate = object : HistoryDelegate {
            override fun onVisited(
                session: GeckoSession,
                url: String,
                lastVisitedURL: String?,
                flags: Int,
            ): GeckoResult<Boolean> {
                if (!isPrivate && !isInternalUrl(url) && sanitizeExternalUrl(url) != null) {
                    val visitHost = extractHost(url)?.removePrefix("www.")
                    val activeHost = extractHost(_state.value.url)?.removePrefix("www.")
                    // Only record top-level navigations matching the active page host
                    // so hidden third-party ad/verification iframes never leak into history.
                    if (visitHost != null && (activeHost == null || visitHost == activeHost)) {
                        observer?.onHistoryVisit(url, "")
                    }
                }
                return GeckoResult.fromValue(true)
            }
        }
    }

    private fun mapSecurityState(
        currentUrl: String,
        securityInfo: SecurityInformation,
    ): SecurityState {
        if (isInternalUrl(currentUrl)) {
            return SecurityState(level = SecurityLevel.INTERNAL)
        }

        val host = securityInfo.host.takeIf { it.isNotBlank() }
            ?: extractHost(currentUrl).orEmpty()
        val issuer = securityInfo.certificate?.issuerX500Principal?.name
        val hasMixedContent =
            securityInfo.mixedModeActive == SecurityInformation.CONTENT_LOADED ||
                securityInfo.mixedModePassive == SecurityInformation.CONTENT_LOADED

        val level = when {
            securityInfo.isSecure && (
                securityInfo.securityMode == SecurityInformation.SECURITY_MODE_VERIFIED ||
                    securityInfo.securityMode == SecurityInformation.SECURITY_MODE_IDENTIFIED
                ) -> SecurityLevel.SECURE_HTTPS
            currentUrl.startsWith("http://", ignoreCase = true) -> SecurityLevel.INSECURE_HTTP
            else -> SecurityLevel.UNKNOWN
        }

        return SecurityState(
            level = level,
            host = host,
            isVerified = securityInfo.securityMode == SecurityInformation.SECURITY_MODE_VERIFIED,
            certificateIssuer = issuer,
            hasMixedContent = hasMixedContent,
        )
    }

    private fun mapAndroidPermission(permission: String): BrowserPermissionKind = when (permission) {
        Manifest.permission.CAMERA -> BrowserPermissionKind.CAMERA
        Manifest.permission.RECORD_AUDIO -> BrowserPermissionKind.MICROPHONE
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        -> BrowserPermissionKind.LOCATION
        Manifest.permission.POST_NOTIFICATIONS -> BrowserPermissionKind.NOTIFICATIONS
        else -> BrowserPermissionKind.OTHER
    }

    private fun mapContentPermission(permission: Int): BrowserPermissionKind = when (permission) {
        PermissionDelegate.PERMISSION_GEOLOCATION -> BrowserPermissionKind.LOCATION
        PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> BrowserPermissionKind.NOTIFICATIONS
        PermissionDelegate.PERMISSION_PERSISTENT_STORAGE,
        PermissionDelegate.PERMISSION_STORAGE_ACCESS,
        -> BrowserPermissionKind.STORAGE_ACCESS
        PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> BrowserPermissionKind.MEDIA_PROTECTED
        PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE,
        PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE,
        -> BrowserPermissionKind.AUTOPLAY
        else -> BrowserPermissionKind.OTHER
    }

    private fun headerValue(headers: Map<String, String>, name: String): String? {
        headers[name]?.let { return it }
        return headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
    }

    private fun parseSuggestedFileName(contentDisposition: String?, uri: String): String? {
        if (!contentDisposition.isNullOrBlank()) {
            val utf8Match = FILENAME_STAR_REGEX.find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!utf8Match.isNullOrBlank()) {
                return utf8Match.trim().trim('"')
            }
            val basicMatch = FILENAME_REGEX.find(contentDisposition)?.groupValues?.getOrNull(1)
            if (!basicMatch.isNullOrBlank()) {
                return basicMatch.trim().trim('"')
            }
        }
        val pathSegment = uri.substringBefore('?').substringBefore('#').substringAfterLast('/')
        return pathSegment.takeIf { it.isNotBlank() && it.contains('.') }
    }

    private companion object {
        val BLOCKED_SCHEMES = listOf("javascript:", "data:", "file:", "content:", "vbscript:")
        val FILENAME_STAR_REGEX = Regex("filename\\*=UTF-8''([^;]+)", RegexOption.IGNORE_CASE)
        val FILENAME_REGEX = Regex("filename=\"?([^\";]+)\"?", RegexOption.IGNORE_CASE)
    }
}
