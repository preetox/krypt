package dev.krypt.privacy

import dev.krypt.core.common.extractHost
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BlockCategory {
    AD,
    TRACKER,
    ANALYTICS,
    SOCIAL,
    FINGERPRINTER,
    CRYPTOMINER,
    COOKIE,
    SAFE_BROWSING,
    OTHER,
}

data class BlockedEvent(
    val timestampMs: Long,
    val pageHost: String,
    val blockedUri: String,
    val blockedDomain: String,
    val category: BlockCategory,
    val isPrivate: Boolean,
)

data class SitePrivacyStats(
    val host: String,
    val totalBlocked: Int = 0,
    val trackersBlocked: Int = 0,
    val adsBlocked: Int = 0,
    val fingerprintersBlocked: Int = 0,
    val cryptominersBlocked: Int = 0,
    val cookiesBlocked: Int = 0,
    val recentDomains: List<String> = emptyList(),
)

data class PrivacyTotals(
    val totalBlocked: Int = 0,
    val trackersBlocked: Int = 0,
    val adsBlocked: Int = 0,
    val fingerprintersBlocked: Int = 0,
    val cryptominersBlocked: Int = 0,
    val cookiesBlocked: Int = 0,
    val perSite: Map<String, SitePrivacyStats> = emptyMap(),
    val recentEvents: List<BlockedEvent> = emptyList(),
)

class PrivacyStatsTracker(
    private val maxRecentDomainsPerSite: Int = 20,
    private val maxRecentEvents: Int = 200,
) {
    private val _totals = MutableStateFlow(PrivacyTotals())
    val totals: StateFlow<PrivacyTotals> = _totals.asStateFlow()

    // Ephemeral in-memory storage for private browsing sessions; never merged into normal totals or persisted.
    private val _privateTotals = MutableStateFlow(PrivacyTotals())
    val privateTotals: StateFlow<PrivacyTotals> = _privateTotals.asStateFlow()

    fun record(event: BlockedEvent) {
        val target = if (event.isPrivate) _privateTotals else _totals
        val normalizedPageHost = normalizeKey(event.pageHost)
        val normalizedBlockedDomain = normalizeKey(event.blockedDomain)

        target.update { current ->
            val currentSite = current.perSite[normalizedPageHost] ?: SitePrivacyStats(host = normalizedPageHost)
            val updatedDomains = buildList {
                if (normalizedBlockedDomain.isNotEmpty()) add(normalizedBlockedDomain)
                for (existing in currentSite.recentDomains) {
                    if (existing != normalizedBlockedDomain && size < maxRecentDomainsPerSite) {
                        add(existing)
                    }
                }
            }

            val updatedSite = currentSite.copy(
                totalBlocked = currentSite.totalBlocked + 1,
                trackersBlocked = currentSite.trackersBlocked + if (isTrackerLike(event.category)) 1 else 0,
                adsBlocked = currentSite.adsBlocked + if (event.category == BlockCategory.AD) 1 else 0,
                fingerprintersBlocked = currentSite.fingerprintersBlocked + if (event.category == BlockCategory.FINGERPRINTER) 1 else 0,
                cryptominersBlocked = currentSite.cryptominersBlocked + if (event.category == BlockCategory.CRYPTOMINER) 1 else 0,
                cookiesBlocked = currentSite.cookiesBlocked + if (event.category == BlockCategory.COOKIE) 1 else 0,
                recentDomains = updatedDomains,
            )

            val updatedPerSite = current.perSite.toMutableMap().apply {
                put(normalizedPageHost, updatedSite)
            }

            val sanitizedEvent = event.copy(
                pageHost = normalizedPageHost,
                blockedDomain = normalizedBlockedDomain,
            )
            val updatedEvents = buildList {
                add(sanitizedEvent)
                val keepCount = (maxRecentEvents - 1).coerceAtLeast(0)
                addAll(current.recentEvents.take(keepCount))
            }

            current.copy(
                totalBlocked = current.totalBlocked + 1,
                trackersBlocked = current.trackersBlocked + if (isTrackerLike(event.category)) 1 else 0,
                adsBlocked = current.adsBlocked + if (event.category == BlockCategory.AD) 1 else 0,
                fingerprintersBlocked = current.fingerprintersBlocked + if (event.category == BlockCategory.FINGERPRINTER) 1 else 0,
                cryptominersBlocked = current.cryptominersBlocked + if (event.category == BlockCategory.CRYPTOMINER) 1 else 0,
                cookiesBlocked = current.cookiesBlocked + if (event.category == BlockCategory.COOKIE) 1 else 0,
                perSite = updatedPerSite,
                recentEvents = updatedEvents,
            )
        }
    }

    fun statsForSite(urlOrHost: String, isPrivate: Boolean = false): SitePrivacyStats {
        val host = normalizeKey(urlOrHost)
        val source = if (isPrivate) _privateTotals.value else _totals.value
        return source.perSite[host] ?: SitePrivacyStats(host = host)
    }

    fun clearAll() {
        _totals.value = PrivacyTotals()
        _privateTotals.value = PrivacyTotals()
    }

    fun clearPrivate() {
        _privateTotals.value = PrivacyTotals()
    }

    private fun isTrackerLike(category: BlockCategory): Boolean {
        return category == BlockCategory.TRACKER ||
            category == BlockCategory.ANALYTICS ||
            category == BlockCategory.SOCIAL
    }

    private fun normalizeKey(urlOrHost: String): String {
        val trimmed = urlOrHost.trim()
        if (trimmed.isEmpty()) return ""
        val extracted = if (trimmed.contains("://")) extractHost(trimmed) else null
        return (extracted ?: trimmed).lowercase().trimEnd('.')
    }
}
