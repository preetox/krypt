package dev.krypt.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlUtilsTest {

    @Test
    fun parseInput_blankOrWhitespace_returnsEmpty() {
        assertEquals(ParsedInput.Empty, parseInput(""))
        assertEquals(ParsedInput.Empty, parseInput("   \t\n  "))
    }

    @Test
    fun parseInput_aboutBlank_returnsNavigate() {
        assertEquals(ParsedInput.Navigate("about:blank"), parseInput("about:blank"))
        assertEquals(ParsedInput.Navigate("about:blank"), parseInput("  ABOUT:BLANK  "))
    }

    @Test
    fun parseInput_explicitHttpAndHttps_returnsNavigateWithNormalizedScheme() {
        assertEquals(
            ParsedInput.Navigate("https://example.com/Path?a=1"),
            parseInput("  HTTPS://example.com/Path?a=1  "),
        )
        assertEquals(
            ParsedInput.Navigate("http://example.com"),
            parseInput("HTTP://example.com"),
        )
    }

    @Test
    fun parseInput_bareDomainsAndPaths_upgradesToHttps() {
        assertEquals(ParsedInput.Navigate("https://example.com"), parseInput("example.com"))
        assertEquals(ParsedInput.Navigate("https://github.com/mozilla"), parseInput("github.com/mozilla"))
        assertEquals(ParsedInput.Navigate("https://sub.domain.co.uk/test?q=1#top"), parseInput("sub.domain.co.uk/test?q=1#top"))
        assertEquals(ParsedInput.Navigate("https://192.168.1.1"), parseInput("192.168.1.1"))
        assertEquals(ParsedInput.Navigate("https://example.com:8443/app"), parseInput("example.com:8443/app"))
    }

    @Test
    fun parseInput_localhostAndLoopback_upgradesToHttp() {
        assertEquals(ParsedInput.Navigate("http://localhost"), parseInput("localhost"))
        assertEquals(ParsedInput.Navigate("http://localhost:3000"), parseInput("localhost:3000"))
        assertEquals(ParsedInput.Navigate("http://localhost:5173/dev"), parseInput("localhost:5173/dev"))
        assertEquals(ParsedInput.Navigate("http://127.0.0.1"), parseInput("127.0.0.1"))
        assertEquals(ParsedInput.Navigate("http://127.0.0.1:8080/api"), parseInput("127.0.0.1:8080/api"))
    }

    @Test
    fun parseInput_dangerousSchemes_alwaysReturnSearch() {
        val dangerous = listOf(
            "javascript:alert(1)",
            "JAVASCRIPT:alert(document.cookie)",
            "file:///etc/passwd",
            "data:text/html,<script>alert(1)</script>",
            "content://settings/secure",
            "vbscript:msgbox(1)",
        )
        for (input in dangerous) {
            val result = parseInput(input, SearchEngine.BRAVE)
            assertTrue("Expected Search for $input but got $result", result is ParsedInput.Search)
            val search = result as ParsedInput.Search
            assertEquals(input, search.query)
            assertEquals(SearchEngine.BRAVE.buildSearchUrl(input), search.url)
        }
    }

    @Test
    fun parseInput_plainQueriesAndInvalidDomains_returnSearch() {
        val queries = listOf(
            "kotlin coroutines",
            "hello",
            "foo:bar",
            "999.999.999.999",
            "example.com:99999",
            "https://",
            ".example.com",
            "example.123",
        )
        for (query in queries) {
            val result = parseInput(query)
            assertTrue("Expected Search for '$query' but got $result", result is ParsedInput.Search)
            assertEquals(query, (result as ParsedInput.Search).query)
        }
    }

    @Test
    fun extractHost_stripsSchemeUserInfoPortAndLowercases() {
        assertEquals("example.com", extractHost("https://EXAMPLE.COM:8443/path?x=1"))
        assertEquals("example.com", extractHost("https://user:pass@Example.com:443/path"))
        assertEquals("sub_domain.example.com", extractHost("https://sub_domain.example.com/resource"))
        assertEquals("localhost", extractHost("http://localhost:3000/test"))
        assertEquals("example.com", extractHost("https://example.com./path"))
        assertNull(extractHost(""))
        assertNull(extractHost("javascript:alert(1)"))
    }

    @Test
    fun displayHost_cleansWwwAndPreservesSpecialUrls() {
        assertEquals("wikipedia.org", displayHost("https://www.wikipedia.org/wiki/Privacy"))
        assertEquals("github.com", displayHost("https://github.com/mozilla"))
        assertEquals("about:blank", displayHost("about:blank"))
        assertEquals("krypt://settings", displayHost("krypt://settings"))
        assertEquals("", displayHost("   "))
    }

    @Test
    fun isSecureUrl_onlyTrueForValidHttps() {
        assertTrue(isSecureUrl("https://example.com"))
        assertTrue(isSecureUrl("HTTPS://example.com/path"))
        assertFalse(isSecureUrl("http://example.com"))
        assertFalse(isSecureUrl("https://"))
        assertFalse(isSecureUrl("about:blank"))
        assertFalse(isSecureUrl("javascript:alert(1)"))
    }

    @Test
    fun isInternalUrl_detectsAboutBlankAndKryptScheme() {
        assertTrue(isInternalUrl("about:blank"))
        assertTrue(isInternalUrl("ABOUT:BLANK"))
        assertTrue(isInternalUrl("krypt://home"))
        assertFalse(isInternalUrl("https://krypt.dev"))
        assertFalse(isInternalUrl("about:config"))
    }

    @Test
    fun sanitizeExternalUrl_allowsOnlyValidHttpAndHttps() {
        assertEquals("https://example.com/a?b=1", sanitizeExternalUrl("  https://example.com/a?b=1  "))
        assertEquals("http://example.org", sanitizeExternalUrl("HTTP://example.org"))
        assertNull(sanitizeExternalUrl(null))
        assertNull(sanitizeExternalUrl(""))
        assertNull(sanitizeExternalUrl("javascript:alert(1)"))
        assertNull(sanitizeExternalUrl("file:///data/data/dev.krypt"))
        assertNull(sanitizeExternalUrl("intent://example.com#Intent;end"))
        assertNull(sanitizeExternalUrl("data:text/html,hi"))
        assertNull(sanitizeExternalUrl("content://provider/item"))
        assertNull(sanitizeExternalUrl("https://"))
        assertNull(sanitizeExternalUrl("https://example.com/\nheader"))
    }

    @Test
    fun looksLikeUrl_identifiesClipboardUrlsSafely() {
        assertTrue(looksLikeUrl("https://example.com/article"))
        assertTrue(looksLikeUrl("http://localhost:8080"))
        assertTrue(looksLikeUrl("github.com/mozilla"))
        assertTrue(looksLikeUrl("127.0.0.1:3000"))
        assertFalse(looksLikeUrl("just some copied text"))
        assertFalse(looksLikeUrl("javascript:alert(1)"))
        assertFalse(looksLikeUrl("file:///etc/passwd"))
        assertFalse(looksLikeUrl("https://example.com with spaces"))
        assertFalse(looksLikeUrl(""))
    }

    @Test
    fun isHostMatching_matchesExactAndSubdomainOnly() {
        assertTrue(isHostMatching("tracker.com", "tracker.com"))
        assertTrue(isHostMatching("sub.tracker.com", "tracker.com"))
        assertTrue(isHostMatching("a.b.tracker.com", "tracker.com"))
        assertTrue(isHostMatching("SUB.TRACKER.COM.", ".tracker.com."))
        assertFalse(isHostMatching("nottracker.com", "tracker.com"))
        assertFalse(isHostMatching("tracker.com.evil.org", "tracker.com"))
        assertFalse(isHostMatching("", "tracker.com"))
        assertFalse(isHostMatching("tracker.com", ""))
    }
}
