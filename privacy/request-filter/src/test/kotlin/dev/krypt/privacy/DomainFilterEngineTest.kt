package dev.krypt.privacy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainFilterEngineTest {

    @Test
    fun parseRules_ignoresCommentsBlanksAndCosmeticRules() {
        val lines = sequenceOf(
            "",
            "! Comment line",
            "[Adblock Plus 2.0]",
            "example.com##.ad-banner",
            "example.com#@#.allowed-banner",
            "||tracker.com^",
            "||ads.example.net^\$third-party,script",
            "@@||allowed.tracker.com^",
        )

        val engine = DomainFilterEngine.parseRules(lines, defaultCategory = BlockCategory.TRACKER)

        assertEquals(2, engine.blockRuleCount)
        assertEquals(1, engine.exceptionRuleCount)
    }

    @Test
    fun shouldBlock_matchesExactAndSubdomainButNotSuffixLookalike() {
        val engine = DomainFilterEngine.parseRules(
            sequenceOf("||tracker.com^"),
            defaultCategory = BlockCategory.TRACKER,
        )

        val exact = engine.shouldBlock("https://tracker.com/pixel.js", "https://news.example.org")
        val sub = engine.shouldBlock("https://sub.tracker.com/beacon", "https://news.example.org")
        val lookalike = engine.shouldBlock("https://nottracker.com/app.js", "https://news.example.org")

        assertTrue(exact.blocked)
        assertEquals("tracker.com", exact.matchedDomain)
        assertEquals(BlockCategory.TRACKER, exact.category)

        assertTrue(sub.blocked)
        assertEquals("tracker.com", sub.matchedDomain)

        assertFalse(lookalike.blocked)
    }

    @Test
    fun shouldBlock_exceptionRuleOverridesBlockRule() {
        val engine = DomainFilterEngine.parseRules(
            sequenceOf(
                "||tracker.com^",
                "@@||cdn.tracker.com^",
            ),
            defaultCategory = BlockCategory.ANALYTICS,
        )

        val blocked = engine.shouldBlock("https://analytics.tracker.com/a.js", "https://site.example")
        val allowed = engine.shouldBlock("https://cdn.tracker.com/lib.js", "https://site.example")

        assertTrue(blocked.blocked)
        assertFalse(allowed.blocked)
        assertEquals("cdn.tracker.com", allowed.matchedDomain)
    }

    @Test
    fun shouldBlock_respectsThirdPartyAndResourceTypeOptions() {
        val engine = DomainFilterEngine.parseRules(
            sequenceOf("||media.example.com^\$third-party,script,xmlhttprequest"),
            defaultCategory = BlockCategory.AD,
        )

        val firstPartyScript = engine.shouldBlock(
            requestUrl = "https://media.example.com/ad.js",
            pageUrl = "https://www.example.com/article",
            resourceType = ResourceType.SCRIPT,
        )
        val thirdPartyImage = engine.shouldBlock(
            requestUrl = "https://media.example.com/banner.png",
            pageUrl = "https://other.org/page",
            resourceType = ResourceType.IMAGE,
        )
        val thirdPartyScript = engine.shouldBlock(
            requestUrl = "https://media.example.com/ad.js",
            pageUrl = "https://other.org/page",
            resourceType = ResourceType.SCRIPT,
        )
        val thirdPartyXhr = engine.shouldBlock(
            requestUrl = "https://media.example.com/track",
            pageUrl = "https://other.org/page",
            resourceType = ResourceType.XHR,
        )

        assertFalse(firstPartyScript.blocked)
        assertFalse(thirdPartyImage.blocked)
        assertTrue(thirdPartyScript.blocked)
        assertTrue(thirdPartyXhr.blocked)
    }

    @Test
    fun shouldBlock_respectsPrivacySettingsAndSiteExceptions() {
        val engine = StarterFilterLists.buildDefaultEngine()

        val disabled = PrivacySettings(trackingProtectionLevel = TrackingProtectionLevel.OFF)
        assertFalse(
            engine.shouldBlock("https://doubleclick.net/ad.js", "https://news.example.com", privacySettings = disabled).blocked,
        )

        val noAds = PrivacySettings(adFilteringEnabled = false)
        assertFalse(
            engine.shouldBlock("https://doubleclick.net/ad.js", "https://news.example.com", privacySettings = noAds).blocked,
        )
        assertTrue(
            engine.shouldBlock("https://coinhive.com/miner.js", "https://news.example.com", privacySettings = noAds).blocked,
        )

        val excepted = PrivacySettings().toggleSiteException("https://news.example.com/story")
        assertTrue(excepted.isSiteExcepted("news.example.com"))
        assertFalse(
            engine.shouldBlock("https://doubleclick.net/ad.js", "https://news.example.com/story", privacySettings = excepted).blocked,
        )
    }

    @Test
    fun shouldBlock_standardModeAllowsFirstPartyRuleWhileStrictBlocks() {
        val engine = DomainFilterEngine.parseRules(
            sequenceOf("||metrics.example.com^"),
            defaultCategory = BlockCategory.ANALYTICS,
        )

        val strictResult = engine.shouldBlock(
            requestUrl = "https://metrics.example.com/collect",
            pageUrl = "https://www.example.com/home",
            privacySettings = PrivacySettings(trackingProtectionLevel = TrackingProtectionLevel.STRICT),
        )
        val standardResult = engine.shouldBlock(
            requestUrl = "https://metrics.example.com/collect",
            pageUrl = "https://www.example.com/home",
            privacySettings = PrivacySettings(trackingProtectionLevel = TrackingProtectionLevel.STANDARD),
        )

        assertTrue(strictResult.blocked)
        assertFalse(standardResult.blocked)
    }
}
