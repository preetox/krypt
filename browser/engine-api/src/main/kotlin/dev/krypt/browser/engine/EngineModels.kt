package dev.krypt.browser.engine

enum class SecurityLevel {
    UNKNOWN,
    INSECURE_HTTP,
    SECURE_HTTPS,
    INTERNAL,
    ERROR,
}

data class SecurityState(
    val level: SecurityLevel = SecurityLevel.UNKNOWN,
    val host: String = "",
    val isVerified: Boolean = false,
    val certificateIssuer: String? = null,
    val hasMixedContent: Boolean = false,
)

enum class LoadErrorKind {
    NETWORK_OFFLINE,
    DNS_FAILURE,
    CONNECTION_REFUSED,
    TIMEOUT,
    TLS_CERTIFICATE,
    BLOCKED_BY_POLICY,
    UNKNOWN,
}

data class LoadError(
    val url: String,
    val kind: LoadErrorKind,
    val title: String,
    val message: String,
    val isEngineError: Boolean = false,
    val canRetry: Boolean = true,
)

enum class ClearDataType {
    COOKIES,
    SITE_STORAGE,
    CACHE,
    HISTORY,
    PERMISSIONS,
    AUTH_SESSIONS,
}

enum class BrowserPermissionKind {
    CAMERA,
    MICROPHONE,
    LOCATION,
    NOTIFICATIONS,
    STORAGE_ACCESS,
    MEDIA_PROTECTED,
    AUTOPLAY,
    OTHER,
}

data class BrowserPermissionRequest(
    val origin: String,
    val kinds: Set<BrowserPermissionKind>,
    val onGrant: () -> Unit,
    val onDeny: () -> Unit,
)

data class BrowserDownloadRequest(
    val url: String,
    val suggestedFileName: String?,
    val mimeType: String?,
    val contentLengthBytes: Long,
)

data class BrowserSessionState(
    val url: String = "",
    val title: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val securityState: SecurityState = SecurityState(),
    val error: LoadError? = null,
    val isFullScreen: Boolean = false,
    val isDesktopMode: Boolean = false,
)

data class BrowserTab(
    val id: String,
    val title: String = "New tab",
    val url: String = "",
    val isPrivate: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val securityState: SecurityState = SecurityState(),
    val error: LoadError? = null,
    val groupId: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastAccessedAtMs: Long = System.currentTimeMillis(),
    val isSuspended: Boolean = false,
    val isDesktopMode: Boolean = false,
)
