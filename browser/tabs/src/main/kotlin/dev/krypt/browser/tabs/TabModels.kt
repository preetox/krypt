package dev.krypt.browser.tabs

import dev.krypt.browser.engine.BrowserTab

data class TabGroup(
    val id: String,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

data class ClosedTabEntry(
    val url: String,
    val title: String,
    val groupId: String?,
    val closedAtMs: Long,
)

data class TabsState(
    val tabs: List<BrowserTab> = emptyList(),
    val activeTabId: String? = null,
    val groups: List<TabGroup> = emptyList(),
    val recentlyClosed: List<ClosedTabEntry> = emptyList(),
) {
    val activeTab: BrowserTab?
        get() = tabs.firstOrNull { it.id == activeTabId }

    val normalTabs: List<BrowserTab>
        get() = tabs.filter { !it.isPrivate }

    val privateTabs: List<BrowserTab>
        get() = tabs.filter { it.isPrivate }

    val normalCount: Int
        get() = tabs.count { !it.isPrivate }

    val privateCount: Int
        get() = tabs.count { it.isPrivate }
}
