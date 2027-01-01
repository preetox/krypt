package dev.krypt.core.common

data class ShortcutItem(
    val id: String,
    val title: String,
    val url: String,
)

data class BookmarkItem(
    val id: String,
    val title: String,
    val url: String,
    val createdAtMs: Long,
)

data class HistoryItem(
    val id: String,
    val title: String,
    val url: String,
    val visitedAtMs: Long,
)

object DefaultShortcuts {
    val items: List<ShortcutItem> = listOf(
        ShortcutItem(
            id = "duckduckgo",
            title = "DuckDuckGo",
            url = "https://duckduckgo.com",
        ),
        ShortcutItem(
            id = "wikipedia",
            title = "Wikipedia",
            url = "https://www.wikipedia.org",
        ),
        ShortcutItem(
            id = "github",
            title = "GitHub",
            url = "https://github.com",
        ),
        ShortcutItem(
            id = "mdn",
            title = "MDN",
            url = "https://developer.mozilla.org",
        ),
        ShortcutItem(
            id = "hackernews",
            title = "Hacker News",
            url = "https://news.ycombinator.com",
        ),
        ShortcutItem(
            id = "proton",
            title = "Proton",
            url = "https://proton.me",
        ),
    )
}
