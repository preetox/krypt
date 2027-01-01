package dev.krypt.core.common

import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchEngineTest {

    @Test
    fun buildSearchUrl_encodesUtf8SpecialCharacters() {
        val query = "privacy & security café 100%?"
        val url = SearchEngine.DUCKDUCKGO.buildSearchUrl(query)

        assertTrue(url.startsWith("https://duckduckgo.com/?q="))
        val encodedPart = url.substringAfter("?q=")
        val decoded = URLDecoder.decode(encodedPart, StandardCharsets.UTF_8.name())
        assertEquals(query, decoded)
    }

    @Test
    fun buildSearchUrl_trimsLeadingAndTrailingWhitespace() {
        assertEquals(
            "https://search.brave.com/search?q=krypt+browser",
            SearchEngine.BRAVE.buildSearchUrl("  krypt browser  "),
        )
    }

    @Test
    fun fromId_matchesCaseInsensitivelyAndFallsBackToDuckDuckGo() {
        assertEquals(SearchEngine.DUCKDUCKGO, SearchEngine.fromId("duckduckgo"))
        assertEquals(SearchEngine.BRAVE, SearchEngine.fromId("BRAVE"))
        assertEquals(SearchEngine.STARTPAGE, SearchEngine.fromId("startpage"))
        assertEquals(SearchEngine.MOJEEK, SearchEngine.fromId("mojeek"))
        assertEquals(SearchEngine.KAGI, SearchEngine.fromId("Kagi"))
        assertEquals(SearchEngine.GOOGLE, SearchEngine.fromId("google"))
        assertEquals(SearchEngine.DUCKDUCKGO, SearchEngine.fromId(null))
        assertEquals(SearchEngine.DUCKDUCKGO, SearchEngine.fromId(""))
        assertEquals(SearchEngine.DUCKDUCKGO, SearchEngine.fromId("unknown-engine"))
    }
}
