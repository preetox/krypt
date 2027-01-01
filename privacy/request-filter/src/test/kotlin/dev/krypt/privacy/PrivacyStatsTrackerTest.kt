package dev.krypt.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrivacyStatsTrackerTest {

    @Test
    fun record_normalEventsUpdateTotalsAndSiteStatsByCategory() {
        val tracker = PrivacyStatsTracker()

        tracker.record(
            BlockedEvent(
                timestampMs = 100L,
                pageHost = "https://Example.com/news",
                blockedUri = "https://doubleclick.net/ad.js",
                blockedDomain = "doubleclick.net",
                category = BlockCategory.AD,
                isPrivate = false,
            ),
        )
        tracker.record(
            BlockedEvent(
                timestampMs = 200L,
                pageHost = "example.com",
                blockedUri = "https://google-analytics.com/g.js",
                blockedDomain = "google-analytics.com",
                category = BlockCategory.ANALYTICS,
                isPrivate = false,
            ),
        )
        tracker.record(
            BlockedEvent(
                timestampMs = 300L,
                pageHost = "example.com",
                blockedUri = "https://fpjs.io/agent.js",
                blockedDomain = "fpjs.io",
                category = BlockCategory.FINGERPRINTER,
                isPrivate = false,
            ),
        )
        tracker.record(
            BlockedEvent(
                timestampMs = 400L,
                pageHost = "example.com",
                blockedUri = "https://coinhive.com/lib.js",
                blockedDomain = "coinhive.com",
                category = BlockCategory.CRYPTOMINER,
                isPrivate = false,
            ),
        )
        tracker.record(
            BlockedEvent(
                timestampMs = 500L,
                pageHost = "example.com",
                blockedUri = "https://tracker.net/cookie",
                blockedDomain = "tracker.net",
                category = BlockCategory.COOKIE,
                isPrivate = false,
            ),
        )

        val totals = tracker.totals.value
        assertEquals(5, totals.totalBlocked)
        assertEquals(1, totals.adsBlocked)
        assertEquals(1, totals.trackersBlocked)
        assertEquals(1, totals.fingerprintersBlocked)
        assertEquals(1, totals.cryptominersBlocked)
        assertEquals(1, totals.cookiesBlocked)
        assertEquals(5, totals.recentEvents.size)

        val siteStats = tracker.statsForSite("https://example.com/other", isPrivate = false)
        assertEquals("example.com", siteStats.host)
        assertEquals(5, siteStats.totalBlocked)
        assertEquals(
            listOf("tracker.net", "coinhive.com", "fpjs.io", "google-analytics.com", "doubleclick.net"),
            siteStats.recentDomains,
        )
        assertEquals(0, tracker.privateTotals.value.totalBlocked)
    }

    @Test
    fun record_privateEventsNeverPolluteNormalTotals() {
        val tracker = PrivacyStatsTracker()

        tracker.record(
            BlockedEvent(
                timestampMs = 100L,
                pageHost = "secret.example",
                blockedUri = "https://tracker.example/x",
                blockedDomain = "tracker.example",
                category = BlockCategory.TRACKER,
                isPrivate = true,
            ),
        )

        assertEquals(0, tracker.totals.value.totalBlocked)
        assertTrue(tracker.totals.value.perSite.isEmpty())
        assertTrue(tracker.totals.value.recentEvents.isEmpty())
        assertEquals(0, tracker.statsForSite("secret.example", isPrivate = false).totalBlocked)

        assertEquals(1, tracker.privateTotals.value.totalBlocked)
        assertEquals(1, tracker.privateTotals.value.trackersBlocked)
        assertEquals(1, tracker.statsForSite("secret.example", isPrivate = true).totalBlocked)
    }

    @Test
    fun clearPrivate_onlyClearsPrivateTotals() {
        val tracker = PrivacyStatsTracker()
        tracker.record(BlockedEvent(1L, "a.com", "https://ad.com/1", "ad.com", BlockCategory.AD, isPrivate = false))
        tracker.record(BlockedEvent(2L, "b.com", "https://ad.com/2", "ad.com", BlockCategory.AD, isPrivate = true))

        tracker.clearPrivate()

        assertEquals(1, tracker.totals.value.totalBlocked)
        assertEquals(0, tracker.privateTotals.value.totalBlocked)
    }

    @Test
    fun clearAll_clearsBothNormalAndPrivateTotals() {
        val tracker = PrivacyStatsTracker()
        tracker.record(BlockedEvent(1L, "a.com", "https://ad.com/1", "ad.com", BlockCategory.AD, isPrivate = false))
        tracker.record(BlockedEvent(2L, "b.com", "https://ad.com/2", "ad.com", BlockCategory.AD, isPrivate = true))

        tracker.clearAll()

        assertEquals(0, tracker.totals.value.totalBlocked)
        assertEquals(0, tracker.privateTotals.value.totalBlocked)
    }
}
