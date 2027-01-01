package dev.krypt.browser

import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import dev.krypt.browser.engine.BrowserDownloadHandler
import dev.krypt.browser.engine.BrowserDownloadRequest
import dev.krypt.browser.engine.BrowserPermissionHandler
import dev.krypt.browser.engine.BrowserPermissionRequest
import dev.krypt.browser.engine.BrowserSession
import dev.krypt.browser.engine.BrowserSessionObserver
import dev.krypt.browser.engine.BrowserTab
import dev.krypt.browser.engine.ClearDataType
import dev.krypt.browser.engine.LoadError
import dev.krypt.browser.engine.SecurityState
import dev.krypt.browser.tabs.TabsState
import dev.krypt.core.common.BookmarkItem
import dev.krypt.core.common.HistoryItem
import dev.krypt.core.common.ParsedInput
import dev.krypt.core.common.SearchEngine
import dev.krypt.core.common.ShortcutItem
import dev.krypt.core.common.extractHost
import dev.krypt.core.common.isInternalUrl
import dev.krypt.core.common.looksLikeUrl
import dev.krypt.core.storage.BrowserPreferences
import dev.krypt.features.settings.LibraryTab
import dev.krypt.privacy.PrivacySettings
import dev.krypt.privacy.PrivacyTotals
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class KryptDestination {
    HOME,
    BROWSER,
}

sealed interface KryptOverlay {
    data class Tabs(val privateOnly: Boolean = false) : KryptOverlay
    data object PrivacyDashboard : KryptOverlay
    data object Settings : KryptOverlay
    data class Library(val initialTab: LibraryTab) : KryptOverlay
}

data class KryptUiState(
    val destination: KryptDestination = KryptDestination.HOME,
    val overlay: KryptOverlay? = null,
    val preferences: BrowserPreferences = BrowserPreferences(),
    val tabsState: TabsState = TabsState(),
    val shortcuts: List<ShortcutItem> = emptyList(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val privacyTotals: PrivacyTotals = PrivacyTotals(),
    val privatePrivacyTotals: PrivacyTotals = PrivacyTotals(),
    val clipboardUrl: String? = null,
    val activeSession: BrowserSession? = null,
    val pendingPermission: BrowserPermissionRequest? = null,
    val engineVersion: String = "152.0",
)

class KryptBrowserController(
    private val context: Context,
    private val container: KryptAppContainer,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiState = MutableStateFlow(
        KryptUiState(engineVersion = container.engineVersion),
    )
    val uiState: StateFlow<KryptUiState> = _uiState.asStateFlow()

    init {
        if (container.tabManager.state.value.tabs.isEmpty()) {
            container.tabManager.createTab(isPrivate = false, select = true)
        }
        observeFlows()
    }

    private fun observeFlows() {
        scope.launch {
            container.preferencesRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
                container.engineIfInitialized()?.applyPrivacySettings(prefs.privacy)
            }
        }
        scope.launch {
            container.preferencesRepository.shortcuts.collect { shortcuts ->
                _uiState.update { it.copy(shortcuts = shortcuts) }
            }
        }
        scope.launch {
            container.preferencesRepository.bookmarks.collect { bookmarks ->
                _uiState.update { it.copy(bookmarks = bookmarks) }
            }
        }
        scope.launch {
            container.preferencesRepository.history.collect { history ->
                _uiState.update { it.copy(history = history) }
            }
        }
        scope.launch {
            container.tabManager.state.collect { tabsState ->
                val activeId = tabsState.activeTabId
                val activeSession = activeId?.let { container.sessionFor(it) }
                _uiState.update {
                    it.copy(
                        tabsState = tabsState,
                        activeSession = activeSession,
                    )
                }
            }
        }
        scope.launch {
            container.privacyStatsTracker.totals.collect { totals ->
                _uiState.update { it.copy(privacyTotals = totals) }
            }
        }
        scope.launch {
            container.privacyStatsTracker.privateTotals.collect { totals ->
                _uiState.update { it.copy(privatePrivacyTotals = totals) }
            }
        }
    }

    fun refreshClipboardHint() {
        try {
            val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = manager?.primaryClip
            if (clip == null || clip.itemCount == 0) {
                _uiState.update { it.copy(clipboardUrl = null) }
                return
            }
            val text = clip.getItemAt(0).coerceToText(context)?.toString()?.trim().orEmpty()
            val candidate = if (text.length in 4..2048 && looksLikeUrl(text)) {
                when (val parsed = RustCoreBridge.parseInput(text, _uiState.value.preferences.searchEngine)) {
                    is ParsedInput.Navigate -> parsed.url
                    else -> null
                }
            } else {
                null
            }
            _uiState.update { it.copy(clipboardUrl = candidate) }
        } catch (_: Exception) {
            _uiState.update { it.copy(clipboardUrl = null) }
        }
    }

    fun clearClipboardHint() {
        _uiState.update { it.copy(clipboardUrl = null) }
    }

    fun submitInput(raw: String) {
        val parsed = RustCoreBridge.parseInput(raw, _uiState.value.preferences.searchEngine)
        when (parsed) {
            is ParsedInput.Navigate -> openUrl(parsed.url)
            is ParsedInput.Search -> openUrl(parsed.url)
            ParsedInput.Empty -> Unit
        }
    }

    fun openUrl(rawUrl: String, inNewTab: Boolean = false, isPrivate: Boolean? = null) {
        val sanitized = RustCoreBridge.sanitizeExternalUrl(rawUrl)
            ?: if (rawUrl.equals("about:blank", ignoreCase = true)) "about:blank" else null
        if (sanitized == null) {
            showToast("Blocked unsupported link scheme")
            return
        }

        val currentTab = container.tabManager.state.value.activeTab
        val targetTab = if (inNewTab || currentTab == null) {
            container.tabManager.createTab(
                url = sanitized,
                isPrivate = isPrivate ?: currentTab?.isPrivate ?: false,
                select = true,
            )
        } else {
            container.tabManager.updateTab(currentTab.id) {
                it.copy(url = sanitized, error = null)
            }
            currentTab
        }

        val session = try {
            ensureSession(targetTab)
        } catch (t: Throwable) {
            android.util.Log.e("KryptController", "Failed to create browser session", t)
            container.tabManager.updateTab(targetTab.id) {
                it.copy(
                    isLoading = false,
                    error = LoadError(
                        url = sanitized,
                        kind = dev.krypt.browser.engine.LoadErrorKind.UNKNOWN,
                        title = "Browser engine failed to start",
                        message = t.message ?: "GeckoView could not initialize on this device.",
                        isEngineError = true,
                        canRetry = true,
                    ),
                )
            }
            _uiState.update {
                it.copy(
                    destination = KryptDestination.BROWSER,
                    overlay = null,
                    activeSession = null,
                )
            }
            return
        }
        activateSession(targetTab.id)
        _uiState.update {
            it.copy(
                destination = KryptDestination.BROWSER,
                overlay = null,
                activeSession = session,
                engineVersion = container.engineVersion,
            )
        }
        session.navigation.loadUrl(sanitized)
    }

    fun goHome() {
        _uiState.update {
            it.copy(
                destination = KryptDestination.HOME,
                overlay = null,
            )
        }
    }

    fun selectTab(tabId: String) {
        if (!container.tabManager.selectTab(tabId)) return
        val tab = container.tabManager.state.value.activeTab ?: return
        val hadExistingSession = container.sessionFor(tab.id) != null
        val session = if (tab.url.isNotBlank() && !isInternalUrl(tab.url)) {
            ensureSession(tab).also {
                activateSession(tab.id)
                if (!hadExistingSession) {
                    it.navigation.loadUrl(tab.url)
                }
            }
        } else {
            container.sessionFor(tab.id)
        }
        val dest = if (tab.url.isBlank()) KryptDestination.HOME else KryptDestination.BROWSER
        _uiState.update {
            it.copy(
                destination = dest,
                overlay = null,
                activeSession = session,
            )
        }
    }

    fun createTab(isPrivate: Boolean) {
        val tab = container.tabManager.createTab(isPrivate = isPrivate, select = true)
        _uiState.update {
            it.copy(
                destination = KryptDestination.HOME,
                overlay = null,
                activeSession = container.sessionFor(tab.id),
            )
        }
    }

    fun closeTab(tabId: String) {
        container.removeSession(tabId)?.close()
        val remainingActive = container.tabManager.closeTab(tabId)
        if (remainingActive == null) {
            val fresh = container.tabManager.createTab(isPrivate = false, select = true)
            _uiState.update {
                it.copy(
                    destination = KryptDestination.HOME,
                    activeSession = container.sessionFor(fresh.id),
                )
            }
        } else {
            val nextSession = container.sessionFor(remainingActive.id)
            if (nextSession != null) activateSession(remainingActive.id)
            _uiState.update {
                it.copy(
                    activeSession = nextSession,
                    destination = if (remainingActive.url.isBlank() && it.overlay == null) {
                        KryptDestination.HOME
                    } else {
                        it.destination
                    },
                )
            }
        }
        if (container.tabManager.state.value.privateCount == 0) {
            container.privacyStatsTracker.clearPrivate()
        }
    }

    fun reopenClosedTab() {
        val reopened = container.tabManager.reopenLastClosedTab() ?: return
        if (reopened.url.isNotBlank()) {
            val session = ensureSession(reopened)
            activateSession(reopened.id)
            session.navigation.loadUrl(reopened.url)
            _uiState.update {
                it.copy(
                    destination = KryptDestination.BROWSER,
                    overlay = null,
                    activeSession = session,
                )
            }
        }
    }

    fun closeAllTabs(privateOnly: Boolean) {
        val closedIds = if (privateOnly) {
            container.tabManager.closeAllPrivateTabs()
        } else {
            container.tabManager.closeAllTabs(includePrivate = false)
        }
        closedIds.forEach { id ->
            container.removeSession(id)?.close()
        }
        if (privateOnly) {
            container.privacyStatsTracker.clearPrivate()
        }
        if (container.tabManager.state.value.tabs.isEmpty()) {
            container.tabManager.createTab(isPrivate = false, select = true)
            _uiState.update { it.copy(destination = KryptDestination.HOME, overlay = null) }
        }
    }

    fun navigateBack() {
        val tab = container.tabManager.state.value.activeTab ?: return
        if (tab.canGoBack) {
            container.sessionFor(tab.id)?.navigation?.goBack()
        } else if (tab.error != null) {
            container.tabManager.updateTab(tab.id) { it.copy(error = null) }
        } else {
            goHome()
        }
    }

    fun navigateForward() {
        val tab = container.tabManager.state.value.activeTab ?: return
        if (tab.canGoForward) {
            container.sessionFor(tab.id)?.navigation?.goForward()
        }
    }

    fun reload() {
        val tab = container.tabManager.state.value.activeTab ?: return
        container.tabManager.updateTab(tab.id) { it.copy(error = null) }
        container.sessionFor(tab.id)?.navigation?.reload()
    }

    fun stopLoading() {
        val tab = container.tabManager.state.value.activeTab ?: return
        container.sessionFor(tab.id)?.navigation?.stop()
    }

    fun toggleDesktopMode() {
        val tab = container.tabManager.state.value.activeTab ?: return
        val next = !tab.isDesktopMode
        container.tabManager.updateTab(tab.id) { it.copy(isDesktopMode = next) }
        container.sessionFor(tab.id)?.setDesktopMode(next)
    }

    fun toggleBookmark() {
        val tab = container.tabManager.state.value.activeTab ?: return
        if (tab.url.isBlank() || isInternalUrl(tab.url)) return
        scope.launch {
            val added = container.preferencesRepository.toggleBookmark(
                title = tab.title.ifBlank { tab.url },
                url = tab.url,
            )
            showToast(if (added) "Bookmarked" else "Bookmark removed")
        }
    }

    fun removeBookmark(id: String) {
        scope.launch { container.preferencesRepository.removeBookmark(id) }
    }

    fun removeHistoryItem(id: String) {
        scope.launch { container.preferencesRepository.removeHistoryItem(id) }
    }

    fun clearHistory() {
        scope.launch { container.preferencesRepository.clearHistory() }
    }

    fun addShortcut(title: String, rawUrl: String) {
        val parsed = RustCoreBridge.parseInput(rawUrl, _uiState.value.preferences.searchEngine)
        val url = when (parsed) {
            is ParsedInput.Navigate -> parsed.url
            else -> return
        }
        scope.launch { container.preferencesRepository.addShortcut(title, url) }
    }

    fun removeShortcut(id: String) {
        scope.launch { container.preferencesRepository.removeShortcut(id) }
    }

    fun openOverlay(overlay: KryptOverlay) {
        _uiState.update { it.copy(overlay = overlay) }
    }

    fun dismissOverlay() {
        _uiState.update { it.copy(overlay = null) }
    }

    fun updateSearchEngine(engine: SearchEngine) {
        scope.launch { container.preferencesRepository.updateSearchEngine(engine) }
    }

    fun updatePrivacy(transform: (PrivacySettings) -> PrivacySettings) {
        scope.launch { container.preferencesRepository.updatePrivacy(transform) }
    }

    fun updateAppearance(transform: (BrowserPreferences) -> BrowserPreferences) {
        scope.launch { container.preferencesRepository.updateAppearance(transform) }
    }

    fun toggleSiteException(urlOrHost: String) {
        val host = extractHost(urlOrHost)?.lowercase() ?: return
        val currentlyExcepted = _uiState.value.preferences.privacy.isSiteExcepted(host)
        scope.launch {
            container.preferencesRepository.updatePrivacy { it.toggleSiteException(host) }
            container.engineIfInitialized()?.setSiteException(host, !currentlyExcepted)
        }
    }

    fun removeSiteException(host: String) {
        val normalized = extractHost(host)?.lowercase() ?: host.lowercase()
        scope.launch {
            container.preferencesRepository.updatePrivacy { current ->
                current.copy(siteExceptions = current.siteExceptions - normalized)
            }
            container.engineIfInitialized()?.setSiteException(normalized, false)
        }
    }

    fun clearBrowsingData(types: Set<ClearDataType>) {
        if (types.isEmpty()) return
        if (ClearDataType.HISTORY in types) {
            scope.launch { container.preferencesRepository.clearHistory() }
        }
        container.privacyStatsTracker.clearAll()
        container.engineIfInitialized()?.clearBrowsingData(types) {
            showToast("Selected data cleared")
        } ?: showToast("Selected data cleared")
    }

    fun shareUrl(url: String) {
        val safeUrl = RustCoreBridge.sanitizeExternalUrl(url) ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, safeUrl)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            val chooser = Intent.createChooser(intent, "Share link").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            showToast("No app available to share")
        }
    }

    fun openExternal(url: String) {
        val safeUrl = RustCoreBridge.sanitizeExternalUrl(url) ?: return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            showToast("No external app can open this link")
        }
    }

    fun resolvePermission(grant: Boolean) {
        val pending = _uiState.value.pendingPermission ?: return
        _uiState.update { it.copy(pendingPermission = null) }
        if (grant) pending.onGrant() else pending.onDeny()
    }

    /**
     * Handles Android back gesture / button.
     * Returns true if consumed by KRYPT, false to let the system exit the app.
     */
    fun handleBack(): Boolean {
        val state = _uiState.value
        if (state.pendingPermission != null) {
            resolvePermission(false)
            return true
        }
        if (state.overlay != null) {
            dismissOverlay()
            return true
        }
        if (state.destination == KryptDestination.BROWSER) {
            val tab = state.tabsState.activeTab
            if (tab != null && tab.canGoBack) {
                container.sessionFor(tab.id)?.navigation?.goBack()
            } else {
                goHome()
            }
            return true
        }
        return false
    }

    fun onAppDestroy() {
        if (_uiState.value.preferences.privacy.clearOnExit) {
            container.engineIfInitialized()?.clearBrowsingData(
                setOf(ClearDataType.COOKIES, ClearDataType.SITE_STORAGE, ClearDataType.CACHE),
            )
            scope.launch { container.preferencesRepository.clearHistory() }
        }
        scope.cancel()
    }

    private fun ensureSession(tab: BrowserTab): BrowserSession {
        container.sessionFor(tab.id)?.let { return it }

        val engine = container.getOrCreateEngine(_uiState.value.preferences.privacy)
        val session = engine.createSession(isPrivate = tab.isPrivate)
        if (_uiState.value.preferences.desktopSiteDefault || tab.isDesktopMode) {
            session.setDesktopMode(true)
        }

        session.setObserver(object : BrowserSessionObserver {
            override fun onLocationChange(url: String) {
                container.tabManager.updateTab(tab.id) { it.copy(url = url) }
            }

            override fun onTitleChange(title: String) {
                container.tabManager.updateTab(tab.id) { it.copy(title = title) }
            }

            override fun onProgressChange(progress: Int) {
                container.tabManager.updateTab(tab.id) { it.copy(progress = progress) }
            }

            override fun onLoadingStateChange(isLoading: Boolean) {
                container.tabManager.updateTab(tab.id) { it.copy(isLoading = isLoading) }
            }

            override fun onCanGoBackChange(canGoBack: Boolean) {
                container.tabManager.updateTab(tab.id) { it.copy(canGoBack = canGoBack) }
            }

            override fun onCanGoForwardChange(canGoForward: Boolean) {
                container.tabManager.updateTab(tab.id) { it.copy(canGoForward = canGoForward) }
            }

            override fun onSecurityChange(securityState: SecurityState) {
                container.tabManager.updateTab(tab.id) { it.copy(securityState = securityState) }
            }

            override fun onLoadError(error: LoadError?) {
                container.tabManager.updateTab(tab.id) { it.copy(error = error, isLoading = false) }
            }

            override fun onNewTabRequest(url: String, isPrivate: Boolean) {
                openUrl(url, inNewTab = true, isPrivate = isPrivate)
            }

            override fun onCloseRequest() {
                closeTab(tab.id)
            }

            override fun onExternalUriRequest(uri: String): Boolean {
                // Do not auto-launch arbitrary schemes silently; handle only safe web links explicitly.
                val safe = RustCoreBridge.sanitizeExternalUrl(uri)
                return if (safe != null) {
                    openUrl(safe)
                    true
                } else {
                    showToast("Blocked unsupported external link")
                    true
                }
            }

            override fun onHistoryVisit(url: String, title: String) {
                if (tab.isPrivate || isInternalUrl(url)) return
                scope.launch {
                    val tabTitle = container.tabManager.state.value.tabs
                        .firstOrNull { it.id == tab.id }?.title.orEmpty()
                    container.preferencesRepository.recordHistory(
                        title = title.ifBlank { tabTitle },
                        url = url,
                        isPrivate = false,
                    )
                }
            }
        })

        session.setPrivacyEventListener { event ->
            container.privacyStatsTracker.record(event)
        }

        session.setPermissionHandler(object : BrowserPermissionHandler {
            override fun onPermissionRequest(request: BrowserPermissionRequest) {
                _uiState.update { it.copy(pendingPermission = request) }
            }
        })

        session.setDownloadHandler(object : BrowserDownloadHandler {
            override fun onDownloadStart(request: BrowserDownloadRequest) {
                enqueueDownload(request)
            }
        })

        container.putSession(tab.id, session)
        return session
    }

    private fun activateSession(activeTabId: String) {
        container.sessionFor(activeTabId)?.setActive(true)
        container.suspendBackgroundTabs(maxActiveBackgroundTabs = 3)
    }

    private fun enqueueDownload(request: BrowserDownloadRequest) {
        val safeUrl = RustCoreBridge.sanitizeExternalUrl(request.url) ?: run {
            showToast("Cannot download from unsupported URL")
            return
        }
        try {
            val fileName = request.suggestedFileName
                ?.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                ?.take(120)
                .takeUnless { it.isNullOrBlank() }
                ?: "download"
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            val dmRequest = DownloadManager.Request(Uri.parse(safeUrl)).apply {
                setTitle(fileName)
                setDescription("Downloading via KRYPT")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                if (!request.mimeType.isNullOrBlank()) {
                    setMimeType(request.mimeType)
                }
            }
            dm?.enqueue(dmRequest)
            showToast("Downloading $fileName")
        } catch (_: Exception) {
            showToast("Download failed to start")
        }
    }

    private fun showToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
