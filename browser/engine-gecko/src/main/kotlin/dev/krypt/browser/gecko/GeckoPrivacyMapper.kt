package dev.krypt.browser.gecko

import dev.krypt.browser.engine.ClearDataType
import dev.krypt.browser.engine.LoadError
import dev.krypt.browser.engine.LoadErrorKind
import dev.krypt.core.common.isSecureUrl
import dev.krypt.privacy.BlockCategory
import dev.krypt.privacy.CookiePolicy
import dev.krypt.privacy.DnsMode
import dev.krypt.privacy.HttpsOnlyMode
import dev.krypt.privacy.PrivacySettings
import dev.krypt.privacy.TrackingProtectionLevel
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebRequestError

internal data class DohConfig(
    val mode: Int,
    val uri: String,
)

internal object GeckoPrivacyMapper {

    fun toContentBlockingSettings(settings: PrivacySettings): ContentBlocking.Settings {
        val etpLevel = mapEtpLevel(settings.trackingProtectionLevel)
        val antiTracking = mapAntiTrackingFlags(settings)
        val cookieBehavior = mapCookieBehavior(settings.cookiePolicy)
        val cookieBehaviorPrivate = when (settings.cookiePolicy) {
            CookiePolicy.BLOCK_TRACKERS_ONLY -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
            else -> cookieBehavior
        }
        val strictSocial = settings.trackingProtectionLevel != TrackingProtectionLevel.OFF &&
            settings.blockSocialTrackers

        return ContentBlocking.Settings.Builder()
            .antiTracking(antiTracking)
            .cookieBehavior(cookieBehavior)
            .cookieBehaviorPrivateMode(cookieBehaviorPrivate)
            .enhancedTrackingProtectionLevel(etpLevel)
            .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .strictSocialTrackingProtection(strictSocial)
            .build()
    }

    fun applyTo(target: ContentBlocking.Settings, settings: PrivacySettings) {
        val cookieBehavior = mapCookieBehavior(settings.cookiePolicy)
        val cookieBehaviorPrivate = when (settings.cookiePolicy) {
            CookiePolicy.BLOCK_TRACKERS_ONLY -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
            else -> cookieBehavior
        }
        val strictSocial = settings.trackingProtectionLevel != TrackingProtectionLevel.OFF &&
            settings.blockSocialTrackers

        target
            .setAntiTracking(mapAntiTrackingFlags(settings))
            .setCookieBehavior(cookieBehavior)
            .setCookieBehaviorPrivateMode(cookieBehaviorPrivate)
            .setEnhancedTrackingProtectionLevel(mapEtpLevel(settings.trackingProtectionLevel))
            .setSafeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
            .setStrictSocialTrackingProtection(strictSocial)
    }

    fun mapHttpsOnlyMode(mode: HttpsOnlyMode): Int = when (mode) {
        HttpsOnlyMode.HTTPS_ONLY -> GeckoRuntimeSettings.HTTPS_ONLY
        HttpsOnlyMode.HTTPS_ONLY_PRIVATE -> GeckoRuntimeSettings.HTTPS_ONLY_PRIVATE
        HttpsOnlyMode.OFF -> GeckoRuntimeSettings.ALLOW_ALL
    }

    /**
     * Maps KRYPT's DNS mode to GeckoView's Trusted Recursive Resolver (TRR) settings.
     * Uses TRR_MODE_FIRST so DoH is preferred when available while still allowing fallback
     * on captive portals or restricted networks.
     */
    fun mapDnsConfig(settings: PrivacySettings): DohConfig {
        val endpoint = when (settings.dnsMode) {
            DnsMode.SYSTEM -> null
            DnsMode.QUAD9_DOH,
            DnsMode.CLOUDFLARE_DOH,
            DnsMode.MULLVAD_DOH,
            -> settings.dnsMode.endpoint
            DnsMode.CUSTOM -> settings.customDnsUrl.trim().takeIf { isSecureUrl(it) }
        }
        return if (endpoint != null) {
            DohConfig(mode = GeckoRuntimeSettings.TRR_MODE_FIRST, uri = endpoint)
        } else {
            DohConfig(mode = GeckoRuntimeSettings.TRR_MODE_OFF, uri = "")
        }
    }

    fun mapBlockCategory(event: ContentBlocking.BlockEvent): BlockCategory {
        val safeBrowsing = event.safeBrowsingCategory
        if (safeBrowsing != ContentBlocking.SafeBrowsing.NONE) {
            return BlockCategory.SAFE_BROWSING
        }

        val antiTracking = event.antiTrackingCategory
        if (antiTracking != ContentBlocking.AntiTracking.NONE) {
            return when {
                (antiTracking and ContentBlocking.AntiTracking.CRYPTOMINING) != 0 ->
                    BlockCategory.CRYPTOMINER
                (antiTracking and ContentBlocking.AntiTracking.FINGERPRINTING) != 0 ->
                    BlockCategory.FINGERPRINTER
                (antiTracking and ContentBlocking.AntiTracking.SOCIAL) != 0 ||
                    (antiTracking and ContentBlocking.AntiTracking.STP) != 0 ->
                    BlockCategory.SOCIAL
                (antiTracking and ContentBlocking.AntiTracking.AD) != 0 ->
                    BlockCategory.AD
                (antiTracking and ContentBlocking.AntiTracking.ANALYTIC) != 0 ->
                    BlockCategory.ANALYTICS
                (antiTracking and ContentBlocking.AntiTracking.CONTENT) != 0 ||
                    (antiTracking and ContentBlocking.AntiTracking.TEST) != 0 ->
                    BlockCategory.TRACKER
                else -> BlockCategory.TRACKER
            }
        }

        val cookieCategory = event.cookieBehaviorCategory
        if (cookieCategory != ContentBlocking.CookieBehavior.ACCEPT_ALL) {
            return BlockCategory.COOKIE
        }

        return BlockCategory.OTHER
    }

    /**
     * Maps a GeckoView [WebRequestError] to a user-facing [LoadError].
     * Invalid TLS certificates are always reported honestly as [LoadErrorKind.TLS_CERTIFICATE]
     * and are never auto-accepted or bypassed.
     */
    fun mapLoadError(url: String, error: WebRequestError): LoadError {
        val (kind, title, message, canRetry) = when {
            error.category == WebRequestError.ERROR_CATEGORY_SAFEBROWSING -> ErrorDescriptor(
                kind = LoadErrorKind.BLOCKED_BY_POLICY,
                title = "Blocked for your safety",
                message = "Safe Browsing flagged this page as potentially harmful or deceptive, so KRYPT blocked it.",
                canRetry = false,
            )

            error.code == WebRequestError.ERROR_HTTPS_ONLY -> ErrorDescriptor(
                kind = LoadErrorKind.BLOCKED_BY_POLICY,
                title = "Secure connection unavailable",
                message = "HTTPS-Only Mode is enabled, and this site did not respond with a valid HTTPS connection.",
                canRetry = true,
            )

            error.category == WebRequestError.ERROR_CATEGORY_SECURITY ||
                error.code == WebRequestError.ERROR_SECURITY_BAD_CERT ||
                error.code == WebRequestError.ERROR_SECURITY_SSL -> ErrorDescriptor(
                kind = LoadErrorKind.TLS_CERTIFICATE,
                title = "Connection is not secure",
                message = "The site's TLS certificate could not be verified. To protect your privacy, KRYPT refused to connect.",
                canRetry = false,
            )

            error.code == WebRequestError.ERROR_OFFLINE -> ErrorDescriptor(
                kind = LoadErrorKind.NETWORK_OFFLINE,
                title = "You are offline",
                message = "Check your mobile data or Wi-Fi connection and try again.",
                canRetry = true,
            )

            error.code == WebRequestError.ERROR_UNKNOWN_HOST ||
                error.code == WebRequestError.ERROR_UNKNOWN_PROXY_HOST -> ErrorDescriptor(
                kind = LoadErrorKind.DNS_FAILURE,
                title = "Server not found",
                message = "DNS could not resolve the address for this site. Check the URL or your DNS settings.",
                canRetry = true,
            )

            error.code == WebRequestError.ERROR_CONNECTION_REFUSED ||
                error.code == WebRequestError.ERROR_PROXY_CONNECTION_REFUSED -> ErrorDescriptor(
                kind = LoadErrorKind.CONNECTION_REFUSED,
                title = "Connection refused",
                message = "The server refused the connection. It may be down or blocking requests on this port.",
                canRetry = true,
            )

            error.code == WebRequestError.ERROR_NET_TIMEOUT -> ErrorDescriptor(
                kind = LoadErrorKind.TIMEOUT,
                title = "Connection timed out",
                message = "The server took too long to respond. Try again in a moment.",
                canRetry = true,
            )

            error.category == WebRequestError.ERROR_CATEGORY_PROXY -> ErrorDescriptor(
                kind = LoadErrorKind.CONNECTION_REFUSED,
                title = "Proxy connection failed",
                message = "KRYPT could not reach the site through the configured proxy server.",
                canRetry = true,
            )

            error.category == WebRequestError.ERROR_CATEGORY_URI -> ErrorDescriptor(
                kind = LoadErrorKind.UNKNOWN,
                title = "Cannot open address",
                message = "The web address appears invalid or cannot be loaded by the browser.",
                canRetry = false,
            )

            error.category == WebRequestError.ERROR_CATEGORY_CONTENT -> ErrorDescriptor(
                kind = LoadErrorKind.UNKNOWN,
                title = "Page could not be displayed",
                message = "The page encountered a rendering error or returned unreadable content.",
                canRetry = true,
            )

            else -> ErrorDescriptor(
                kind = LoadErrorKind.UNKNOWN,
                title = "Unable to load page",
                message = "A network error interrupted loading this page (code ${error.code}).",
                canRetry = true,
            )
        }

        return LoadError(
            url = url,
            kind = kind,
            title = title,
            message = message,
            isEngineError = true,
            canRetry = canRetry,
        )
    }

    /**
     * Maps requested [ClearDataType] entries to GeckoView [StorageController.ClearFlags].
     * Note: [ClearDataType.HISTORY] is intentionally omitted here because browsing history is
     * stored in KRYPT's own repository rather than in GeckoView's storage controller.
     */
    fun mapClearDataFlags(types: Set<ClearDataType>): Long {
        var flags = 0L
        for (type in types) {
            flags = flags or when (type) {
                ClearDataType.COOKIES -> StorageController.ClearFlags.COOKIES
                ClearDataType.SITE_STORAGE -> StorageController.ClearFlags.SITE_DATA
                ClearDataType.CACHE -> StorageController.ClearFlags.ALL_CACHES
                ClearDataType.PERMISSIONS -> StorageController.ClearFlags.PERMISSIONS
                ClearDataType.AUTH_SESSIONS -> StorageController.ClearFlags.AUTH_SESSIONS
                ClearDataType.HISTORY -> 0L
            }
        }
        return flags
    }

    private fun mapEtpLevel(level: TrackingProtectionLevel): Int = when (level) {
        TrackingProtectionLevel.STRICT -> ContentBlocking.EtpLevel.STRICT
        TrackingProtectionLevel.STANDARD -> ContentBlocking.EtpLevel.DEFAULT
        TrackingProtectionLevel.OFF -> ContentBlocking.EtpLevel.NONE
    }

    private fun mapAntiTrackingFlags(settings: PrivacySettings): Int {
        if (settings.trackingProtectionLevel == TrackingProtectionLevel.OFF) {
            return ContentBlocking.AntiTracking.NONE
        }

        var flags = ContentBlocking.AntiTracking.ANALYTIC or ContentBlocking.AntiTracking.TEST
        if (settings.adFilteringEnabled) {
            flags = flags or ContentBlocking.AntiTracking.AD
        }
        if (settings.blockSocialTrackers) {
            flags = flags or ContentBlocking.AntiTracking.SOCIAL or ContentBlocking.AntiTracking.STP
        }
        if (settings.blockFingerprinting) {
            flags = flags or ContentBlocking.AntiTracking.FINGERPRINTING
        }
        if (settings.blockCryptominers) {
            flags = flags or ContentBlocking.AntiTracking.CRYPTOMINING
        }
        if (settings.trackingProtectionLevel == TrackingProtectionLevel.STRICT) {
            flags = flags or ContentBlocking.AntiTracking.CONTENT
        }
        return flags
    }

    private fun mapCookieBehavior(policy: CookiePolicy): Int = when (policy) {
        CookiePolicy.ISOLATE_CROSS_SITE -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
        CookiePolicy.BLOCK_THIRD_PARTY -> ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY
        CookiePolicy.BLOCK_TRACKERS_ONLY -> ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
        CookiePolicy.ALLOW_ALL -> ContentBlocking.CookieBehavior.ACCEPT_ALL
    }

    private data class ErrorDescriptor(
        val kind: LoadErrorKind,
        val title: String,
        val message: String,
        val canRetry: Boolean,
    )
}
