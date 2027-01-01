package dev.krypt.browser.tabs

import dev.krypt.browser.engine.BrowserTab
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Engine-independent state manager for tabs, tab groups, recently closed history,
 * and memory-aware background tab suspension.
 */
class TabManager(
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    private val lock = Any()
    private val _state = MutableStateFlow(TabsState())
    val state: StateFlow<TabsState> = _state.asStateFlow()

    fun createTab(
        url: String = "",
        title: String = if (url.isBlank()) "New tab" else url,
        isPrivate: Boolean = false,
        select: Boolean = true,
        groupId: String? = null,
    ): BrowserTab = synchronized(lock) {
        val now = clock()
        val tab = BrowserTab(
            id = idGenerator(),
            title = title,
            url = url,
            isPrivate = isPrivate,
            groupId = groupId,
            createdAtMs = now,
            lastAccessedAtMs = now,
        )
        val current = _state.value
        val nextActiveId = if (select || current.activeTabId == null) tab.id else current.activeTabId
        _state.value = current.copy(
            tabs = current.tabs + tab,
            activeTabId = nextActiveId,
        )
        tab
    }

    fun selectTab(tabId: String): Boolean = synchronized(lock) {
        val current = _state.value
        val targetIndex = current.tabs.indexOfFirst { it.id == tabId }
        if (targetIndex == -1) return false

        val now = clock()
        val updatedTabs = current.tabs.toMutableList()
        val target = updatedTabs[targetIndex]
        updatedTabs[targetIndex] = target.copy(
            lastAccessedAtMs = now,
            isSuspended = false,
        )
        _state.value = current.copy(
            tabs = updatedTabs,
            activeTabId = tabId,
        )
        true
    }

    fun closeTab(tabId: String): BrowserTab? = synchronized(lock) {
        val current = _state.value
        val index = current.tabs.indexOfFirst { it.id == tabId }
        if (index == -1) return null

        val closing = current.tabs[index]
        val remaining = current.tabs.filterNot { it.id == tabId }

        val updatedRecentlyClosed = if (!closing.isPrivate && closing.url.isNotBlank()) {
            val entry = ClosedTabEntry(
                url = closing.url,
                title = closing.title,
                groupId = closing.groupId,
                closedAtMs = clock(),
            )
            (listOf(entry) + current.recentlyClosed).take(MAX_RECENTLY_CLOSED)
        } else {
            current.recentlyClosed
        }

        val nextActiveId = if (current.activeTabId == tabId) {
            pickNeighborTabId(remaining, index, closing.isPrivate)
        } else {
            current.activeTabId
        }

        _state.value = current.copy(
            tabs = remaining,
            activeTabId = nextActiveId,
            recentlyClosed = updatedRecentlyClosed,
        )
        closing
    }

    fun reopenLastClosedTab(): BrowserTab? = synchronized(lock) {
        val current = _state.value
        val entry = current.recentlyClosed.firstOrNull() ?: return null
        val restClosed = current.recentlyClosed.drop(1)
        val restoredGroupId = entry.groupId?.takeIf { gid -> current.groups.any { it.id == gid } }
        val now = clock()

        val reopened = BrowserTab(
            id = idGenerator(),
            title = entry.title.ifBlank { entry.url },
            url = entry.url,
            isPrivate = false,
            groupId = restoredGroupId,
            createdAtMs = now,
            lastAccessedAtMs = now,
        )
        _state.value = current.copy(
            tabs = current.tabs + reopened,
            activeTabId = reopened.id,
            recentlyClosed = restClosed,
        )
        reopened
    }

    fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        synchronized(lock) {
            val current = _state.value
            val index = current.tabs.indexOfFirst { it.id == tabId }
            if (index == -1) return

            val updatedTabs = current.tabs.toMutableList()
            updatedTabs[index] = transform(updatedTabs[index])
            _state.value = current.copy(tabs = updatedTabs)
        }
    }

    fun closeAllPrivateTabs(): List<String> = synchronized(lock) {
        val current = _state.value
        val closedIds = current.tabs.filter { it.isPrivate }.map { it.id }
        if (closedIds.isEmpty()) return emptyList()

        val closedSet = closedIds.toSet()
        val remaining = current.tabs.filterNot { it.id in closedSet }
        val nextActiveId = if (current.activeTabId in closedSet) {
            remaining.lastOrNull()?.id
        } else {
            current.activeTabId
        }

        _state.value = current.copy(
            tabs = remaining,
            activeTabId = nextActiveId,
        )
        closedIds
    }

    fun closeAllTabs(includePrivate: Boolean = false): List<String> = synchronized(lock) {
        val current = _state.value
        val toClose = current.tabs.filter { includePrivate || !it.isPrivate }
        if (toClose.isEmpty()) return emptyList()

        val closedIds = toClose.map { it.id }
        val closedSet = closedIds.toSet()
        val remaining = current.tabs.filterNot { it.id in closedSet }

        val now = clock()
        val recordedEntries = toClose
            .filter { !it.isPrivate && it.url.isNotBlank() }
            .reversed()
            .map { tab ->
                ClosedTabEntry(
                    url = tab.url,
                    title = tab.title,
                    groupId = tab.groupId,
                    closedAtMs = now,
                )
            }
        val updatedRecentlyClosed = (recordedEntries + current.recentlyClosed).take(MAX_RECENTLY_CLOSED)

        val nextActiveId = if (current.activeTabId in closedSet) {
            remaining.lastOrNull()?.id
        } else {
            current.activeTabId
        }

        _state.value = current.copy(
            tabs = remaining,
            activeTabId = nextActiveId,
            recentlyClosed = updatedRecentlyClosed,
        )
        closedIds
    }

    fun createGroup(name: String, tabIds: List<String> = emptyList()): TabGroup = synchronized(lock) {
        val current = _state.value
        val group = TabGroup(
            id = idGenerator(),
            name = name.trim().ifEmpty { "Group" },
            createdAtMs = clock(),
        )
        val targetIds = tabIds.toSet()
        val updatedTabs = if (targetIds.isEmpty()) {
            current.tabs
        } else {
            current.tabs.map { tab ->
                if (tab.id in targetIds) tab.copy(groupId = group.id) else tab
            }
        }

        _state.value = current.copy(
            tabs = updatedTabs,
            groups = current.groups + group,
        )
        group
    }

    fun deleteGroup(groupId: String) {
        synchronized(lock) {
            val current = _state.value
            if (current.groups.none { it.id == groupId }) return

            _state.value = current.copy(
                groups = current.groups.filterNot { it.id == groupId },
                tabs = current.tabs.map { tab ->
                    if (tab.groupId == groupId) tab.copy(groupId = null) else tab
                },
            )
        }
    }

    fun moveTabToGroup(tabId: String, groupId: String?) {
        synchronized(lock) {
            val current = _state.value
            if (groupId != null && current.groups.none { it.id == groupId }) return
            val index = current.tabs.indexOfFirst { it.id == tabId }
            if (index == -1) return

            val updatedTabs = current.tabs.toMutableList()
            updatedTabs[index] = updatedTabs[index].copy(groupId = groupId)
            _state.value = current.copy(tabs = updatedTabs)
        }
    }

    fun searchTabs(query: String, privateOnly: Boolean): List<BrowserTab> {
        val pool = _state.value.tabs.filter { it.isPrivate == privateOnly }
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return pool
        return pool.filter { tab ->
            tab.title.lowercase().contains(normalized) ||
                tab.url.lowercase().contains(normalized)
        }
    }

    fun tabsToSuspend(maxActiveBackgroundTabs: Int = 3): List<String> {
        val current = _state.value
        val cap = maxActiveBackgroundTabs.coerceAtLeast(0)
        val candidates = current.tabs
            .filter { it.id != current.activeTabId && !it.isSuspended }
            .sortedWith(compareBy<BrowserTab>({ it.lastAccessedAtMs }, { it.createdAtMs }))

        val overflow = candidates.size - cap
        if (overflow <= 0) return emptyList()
        return candidates.take(overflow).map { it.id }
    }

    fun markSuspended(tabIds: Set<String>) {
        synchronized(lock) {
            if (tabIds.isEmpty()) return
            val current = _state.value
            val updatedTabs = current.tabs.map { tab ->
                if (tab.id in tabIds && tab.id != current.activeTabId) {
                    tab.copy(isSuspended = true)
                } else {
                    tab
                }
            }
            _state.value = current.copy(tabs = updatedTabs)
        }
    }

    private fun pickNeighborTabId(
        remaining: List<BrowserTab>,
        removedIndex: Int,
        closedWasPrivate: Boolean,
    ): String? {
        if (remaining.isEmpty()) return null

        val rightSameMode = remaining
            .drop(removedIndex)
            .firstOrNull { it.isPrivate == closedWasPrivate }
        if (rightSameMode != null) return rightSameMode.id

        val leftSameMode = remaining
            .take(removedIndex)
            .lastOrNull { it.isPrivate == closedWasPrivate }
        if (leftSameMode != null) return leftSameMode.id

        return remaining[removedIndex.coerceAtMost(remaining.lastIndex)].id
    }

    private companion object {
        const val MAX_RECENTLY_CLOSED = 20
    }
}
