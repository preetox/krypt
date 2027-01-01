package dev.krypt.browser.engine

import dev.krypt.privacy.BlockedEvent
import dev.krypt.privacy.PrivacySettings
import kotlinx.coroutines.flow.StateFlow

interface BrowserEngine {
    val id: String
    val name: String
    val version: String

    fun createSession(isPrivate: Boolean): BrowserSession
    fun applyPrivacySettings(settings: PrivacySettings)
    fun clearBrowsingData(types: Set<ClearDataType>, onComplete: () -> Unit = {})
    fun setSiteException(host: String, excepted: Boolean)
    fun shutdown()
}

interface BrowserEngineFactory {
    fun create(privacySettings: PrivacySettings): BrowserEngine
}

interface BrowserNavigation {
    fun loadUrl(url: String)
    fun goBack()
    fun goForward()
    fun reload(bypassCache: Boolean = false)
    fun stop()
    fun gotoHistoryIndex(index: Int)
}

interface BrowserSession {
    val sessionId: String
    val isPrivate: Boolean
    val navigation: BrowserNavigation
    val state: StateFlow<BrowserSessionState>
    val engineHandle: Any

    fun setObserver(observer: BrowserSessionObserver?)
    fun setPermissionHandler(handler: BrowserPermissionHandler?)
    fun setDownloadHandler(handler: BrowserDownloadHandler?)
    fun setPrivacyEventListener(listener: ((BlockedEvent) -> Unit)?)
    fun setActive(active: Boolean)
    fun setDesktopMode(enabled: Boolean)
    fun captureSessionState(): String?
    fun restoreSessionState(serialized: String): Boolean
    fun close()
}

interface BrowserSessionObserver {
    fun onLocationChange(url: String) {}
    fun onTitleChange(title: String) {}
    fun onProgressChange(progress: Int) {}
    fun onLoadingStateChange(isLoading: Boolean) {}
    fun onCanGoBackChange(canGoBack: Boolean) {}
    fun onCanGoForwardChange(canGoForward: Boolean) {}
    fun onSecurityChange(securityState: SecurityState) {}
    fun onLoadError(error: LoadError?) {}
    fun onNewTabRequest(url: String, isPrivate: Boolean) {}
    fun onCloseRequest() {}
    fun onExternalUriRequest(uri: String): Boolean = false
    fun onFullScreenChange(fullScreen: Boolean) {}
    fun onHistoryVisit(url: String, title: String) {}
}

interface BrowserPermissionHandler {
    fun onPermissionRequest(request: BrowserPermissionRequest)
}

interface BrowserDownloadHandler {
    fun onDownloadStart(request: BrowserDownloadRequest)
}
