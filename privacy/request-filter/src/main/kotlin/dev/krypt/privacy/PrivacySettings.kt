package dev.krypt.privacy

import dev.krypt.core.common.extractHost
import dev.krypt.core.common.isHostMatching

enum class TrackingProtectionLevel {
    STRICT,
    STANDARD,
    OFF,
}

enum class CookiePolicy {
    ISOLATE_CROSS_SITE,
    BLOCK_THIRD_PARTY,
    BLOCK_TRACKERS_ONLY,
    ALLOW_ALL,
}

enum class HttpsOnlyMode {
    HTTPS_ONLY,
    HTTPS_ONLY_PRIVATE,
    OFF,
}

enum class DnsMode(
    val id: String,
    val displayName: String,
    val endpoint: String?,
    val disclosure: String,
) {
    SYSTEM(
        id = "system",
        displayName = "System DNS",
        endpoint = null,
        disclosure = "Uses your device or network resolver. Queries may be visible to your ISP or local network; does not block trackers.",
    ),
    QUAD9_DOH(
        id = "quad9",
        displayName = "Quad9 (DoH)",
        endpoint = "https://dns.quad9.net/dns-query",
        disclosure = "Encrypts DNS lookups to Quad9 and filters known malicious domains. Does not replace in-page tracker blocking.",
    ),
    CLOUDFLARE_DOH(
        id = "cloudflare",
        displayName = "Cloudflare (DoH)",
        endpoint = "https://cloudflare-dns.com/dns-query",
        disclosure = "Encrypts DNS lookups over HTTPS via Cloudflare. Hides queries from local networks but not from the resolver; does not block trackers.",
    ),
    MULLVAD_DOH(
        id = "mullvad",
        displayName = "Mullvad (DoH)",
        endpoint = "https://dns.mullvad.net/dns-query",
        disclosure = "Encrypts DNS lookups over HTTPS via Mullvad with a no-logging policy. Encrypts name resolution only, not full browsing traffic.",
    ),
    CUSTOM(
        id = "custom",
        displayName = "Custom DoH",
        endpoint = null,
        disclosure = "Sends encrypted DNS queries to the HTTPS resolver URL you configure. Trust and logging depend on that provider.",
    ),
    ;

    companion object {
        fun fromId(id: String?): DnsMode {
            if (id.isNullOrBlank()) return SYSTEM
            return entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: SYSTEM
        }
    }
}

data class PrivacySettings(
    val trackingProtectionLevel: TrackingProtectionLevel = TrackingProtectionLevel.STRICT,
    val cookiePolicy: CookiePolicy = CookiePolicy.ISOLATE_CROSS_SITE,
    val httpsOnlyMode: HttpsOnlyMode = HttpsOnlyMode.HTTPS_ONLY,
    val blockFingerprinting: Boolean = true,
    val blockCryptominers: Boolean = true,
    val blockSocialTrackers: Boolean = true,
    val adFilteringEnabled: Boolean = true,
    val clearOnExit: Boolean = false,
    val dnsMode: DnsMode = DnsMode.SYSTEM,
    val customDnsUrl: String = "",
    val siteExceptions: Set<String> = emptySet(),
) {
    fun isSiteExcepted(urlOrHost: String): Boolean {
        val host = normalizeSiteKey(urlOrHost) ?: return false
        return siteExceptions.any { excepted -> isHostMatching(host, excepted) }
    }

    fun toggleSiteException(urlOrHost: String): PrivacySettings {
        val host = normalizeSiteKey(urlOrHost) ?: return this
        val normalizedExceptions = siteExceptions.mapNotNull(::normalizeSiteKey).toMutableSet()
        if (!normalizedExceptions.remove(host)) {
            normalizedExceptions.add(host)
        }
        return copy(siteExceptions = normalizedExceptions)
    }

    private fun normalizeSiteKey(urlOrHost: String): String? {
        val trimmed = urlOrHost.trim()
        if (trimmed.isEmpty()) return null
        val host = if (trimmed.contains("://")) {
            extractHost(trimmed)
        } else {
            extractHost("https://$trimmed") ?: trimmed.lowercase().trimEnd('.')
        }
        return host?.takeIf { it.isNotBlank() }?.lowercase()?.trimEnd('.')
    }
}
