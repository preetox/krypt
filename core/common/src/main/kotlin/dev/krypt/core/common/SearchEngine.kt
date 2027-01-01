package dev.krypt.core.common

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class SearchEngine(
    val id: String,
    val displayName: String,
    val homeUrl: String,
    val searchUrlTemplate: String,
    val description: String,
) {
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        homeUrl = "https://duckduckgo.com",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        description = "Private search that does not track or profile your queries.",
    ),
    BRAVE(
        id = "brave",
        displayName = "Brave Search",
        homeUrl = "https://search.brave.com",
        searchUrlTemplate = "https://search.brave.com/search?q=%s",
        description = "Independent search index with no query logging or user tracking.",
    ),
    STARTPAGE(
        id = "startpage",
        displayName = "Startpage",
        homeUrl = "https://www.startpage.com",
        searchUrlTemplate = "https://www.startpage.com/do/search?query=%s",
        description = "Proxies search results without sharing your IP address or identifiers.",
    ),
    MOJEEK(
        id = "mojeek",
        displayName = "Mojeek",
        homeUrl = "https://www.mojeek.com",
        searchUrlTemplate = "https://www.mojeek.com/search?q=%s",
        description = "Independent, crawler-based search engine with no tracking.",
    ),
    KAGI(
        id = "kagi",
        displayName = "Kagi",
        homeUrl = "https://kagi.com",
        searchUrlTemplate = "https://kagi.com/search?q=%s",
        description = "Ad-free, subscription-funded search focused on privacy and signal.",
    ),
    GOOGLE(
        id = "google",
        displayName = "Google",
        homeUrl = "https://www.google.com",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        description = "Broad web index. Queries are processed under Google's privacy policy.",
    ),
    ;

    fun buildSearchUrl(query: String): String {
        val encoded = URLEncoder.encode(query.trim(), StandardCharsets.UTF_8.name())
        return searchUrlTemplate.replace("%s", encoded)
    }

    companion object {
        fun fromId(id: String?): SearchEngine {
            if (id.isNullOrBlank()) return DUCKDUCKGO
            return entries.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) } ?: DUCKDUCKGO
        }
    }
}
