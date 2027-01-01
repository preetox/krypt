package dev.krypt.browser.tabs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TabManagerTest {

    private fun newManager(startMs: Long = 1_000L): Pair<TabManager, () -> Long> {
        var now = startMs
        var seq = 0
        val manager = TabManager(
            clock = {
                now += 10L
                now
            },
            idGenerator = {
                seq += 1
                "id-$seq"
            },
        )
        return manager to { now }
    }

    @Test
    fun createTabDefaultsAndSelection() {
        val (manager, _) = newManager()

        val blank = manager.createTab()
        assertEquals("New tab", blank.title)
        assertEquals("", blank.url)
        assertFalse(blank.isPrivate)
        assertEquals(blank.id, manager.state.value.activeTabId)
        assertEquals(blank, manager.state.value.activeTab)

        val background = manager.createTab(
            url = "https://example.com",
            title = "Example",
            select = false,
        )
        assertEquals(blank.id, manager.state.value.activeTabId)
        assertEquals(2, manager.state.value.normalCount)
        assertEquals(0, manager.state.value.privateCount)

        val priv = manager.createTab(url = "https://secret.test", isPrivate = true)
        assertEquals("https://secret.test", priv.title)
        assertTrue(priv.isPrivate)
        assertEquals(priv.id, manager.state.value.activeTabId)
        assertEquals(2, manager.state.value.normalCount)
        assertEquals(1, manager.state.value.privateCount)
        assertEquals(listOf(blank.id, background.id), manager.state.value.normalTabs.map { it.id })
        assertEquals(listOf(priv.id), manager.state.value.privateTabs.map { it.id })
    }

    @Test
    fun selectTabUpdatesLastAccessedAndUnsuspends() {
        val (manager, _) = newManager()

        val first = manager.createTab(url = "https://one.test")
        val second = manager.createTab(url = "https://two.test")
        manager.markSuspended(setOf(first.id))

        assertTrue(manager.state.value.tabs.first { it.id == first.id }.isSuspended)
        assertFalse(manager.selectTab("non-existent"))

        assertTrue(manager.selectTab(first.id))
        val refreshed = manager.state.value.activeTab!!
        assertEquals(first.id, refreshed.id)
        assertFalse(refreshed.isSuspended)
        assertTrue(refreshed.lastAccessedAtMs > second.lastAccessedAtMs)
    }

    @Test
    fun closeTabSelectsSamePrivacyNeighborFirstThenFallback() {
        val (manager, _) = newManager()

        val n1 = manager.createTab(url = "https://n1.test")
        val p1 = manager.createTab(url = "https://p1.test", isPrivate = true)
        val n2 = manager.createTab(url = "https://n2.test")
        val p2 = manager.createTab(url = "https://p2.test", isPrivate = true)

        manager.selectTab(n1.id)
        val closedN1 = manager.closeTab(n1.id)
        assertEquals(n1.id, closedN1?.id)
        // Prefers right neighbor of same privacy mode (n2), skipping p1
        assertEquals(n2.id, manager.state.value.activeTabId)

        // Closing last normal tab falls back to left normal tab? None left -> any remaining tab
        manager.closeTab(n2.id)
        assertNotNull(manager.state.value.activeTabId)
        assertTrue(manager.state.value.activeTab!!.isPrivate)

        // Closing p1 when p2 is selected keeps p2 active
        manager.selectTab(p2.id)
        manager.closeTab(p1.id)
        assertEquals(p2.id, manager.state.value.activeTabId)

        // Closing final tab yields null activeTabId
        manager.closeTab(p2.id)
        assertNull(manager.state.value.activeTabId)
        assertTrue(manager.state.value.tabs.isEmpty())
        assertNull(manager.closeTab("missing"))
    }

    @Test
    fun closeTabRecordsOnlyNonPrivateNonBlankTabsCappedAtTwenty() {
        val (manager, _) = newManager()

        val blank = manager.createTab(url = "")
        val priv = manager.createTab(url = "https://private.test", isPrivate = true)
        manager.closeTab(blank.id)
        manager.closeTab(priv.id)
        assertTrue(manager.state.value.recentlyClosed.isEmpty())

        repeat(25) { i ->
            val tab = manager.createTab(url = "https://site-$i.test", title = "Site $i")
            manager.closeTab(tab.id)
        }

        val closed = manager.state.value.recentlyClosed
        assertEquals(20, closed.size)
        assertEquals("https://site-24.test", closed.first().url)
        assertEquals("https://site-5.test", closed.last().url)
    }

    @Test
    fun reopenLastClosedTabRestoresEntryAndExistingGroupOnly() {
        val (manager, _) = newManager()

        assertNull(manager.reopenLastClosedTab())

        val keptGroup = manager.createGroup("Work")
        val deletedGroup = manager.createGroup("Temp")

        val t1 = manager.createTab(url = "https://work.test", title = "Work", groupId = keptGroup.id)
        val t2 = manager.createTab(url = "https://temp.test", title = "Temp", groupId = deletedGroup.id)
        manager.closeTab(t1.id)
        manager.closeTab(t2.id)
        manager.deleteGroup(deletedGroup.id)

        val reopenedTemp = manager.reopenLastClosedTab()!!
        assertEquals("https://temp.test", reopenedTemp.url)
        assertEquals("Temp", reopenedTemp.title)
        assertFalse(reopenedTemp.isPrivate)
        assertNull(reopenedTemp.groupId)
        assertEquals(reopenedTemp.id, manager.state.value.activeTabId)

        val reopenedWork = manager.reopenLastClosedTab()!!
        assertEquals("https://work.test", reopenedWork.url)
        assertEquals(keptGroup.id, reopenedWork.groupId)
        assertTrue(manager.state.value.recentlyClosed.isEmpty())
    }

    @Test
    fun updateTabTransformsMatchingTab() {
        val (manager, _) = newManager()
        val tab = manager.createTab(url = "https://start.test")

        manager.updateTab(tab.id) {
            it.copy(title = "Loaded", progress = 100, isLoading = false, canGoBack = true)
        }
        manager.updateTab("missing") { it.copy(title = "Noop") }

        val updated = manager.state.value.activeTab!!
        assertEquals("Loaded", updated.title)
        assertEquals(100, updated.progress)
        assertTrue(updated.canGoBack)
    }

    @Test
    fun closeAllPrivateTabsNeverRecordsHistory() {
        val (manager, _) = newManager()
        val normal = manager.createTab(url = "https://normal.test")
        val p1 = manager.createTab(url = "https://p1.test", isPrivate = true)
        val p2 = manager.createTab(url = "https://p2.test", isPrivate = true)

        val closedIds = manager.closeAllPrivateTabs()
        assertEquals(listOf(p1.id, p2.id), closedIds)
        assertEquals(listOf(normal.id), manager.state.value.tabs.map { it.id })
        assertEquals(normal.id, manager.state.value.activeTabId)
        assertTrue(manager.state.value.recentlyClosed.isEmpty())
    }

    @Test
    fun closeAllTabsRespectsIncludePrivateFlag() {
        val (manager, _) = newManager()
        val n1 = manager.createTab(url = "https://n1.test")
        val n2 = manager.createTab(url = "https://n2.test")
        val p1 = manager.createTab(url = "https://p1.test", isPrivate = true)

        val closedNormal = manager.closeAllTabs(includePrivate = false)
        assertEquals(listOf(n1.id, n2.id), closedNormal)
        assertEquals(listOf(p1.id), manager.state.value.tabs.map { it.id })
        assertEquals(p1.id, manager.state.value.activeTabId)
        assertEquals(2, manager.state.value.recentlyClosed.size)
        assertEquals("https://n2.test", manager.state.value.recentlyClosed.first().url)

        val closedRest = manager.closeAllTabs(includePrivate = true)
        assertEquals(listOf(p1.id), closedRest)
        assertTrue(manager.state.value.tabs.isEmpty())
        assertNull(manager.state.value.activeTabId)
        assertEquals(2, manager.state.value.recentlyClosed.size)
    }

    @Test
    fun groupsCreateMoveAndDeleteWithoutDeletingTabs() {
        val (manager, _) = newManager()
        val t1 = manager.createTab(url = "https://a.test")
        val t2 = manager.createTab(url = "https://b.test")
        val t3 = manager.createTab(url = "https://c.test")

        val group = manager.createGroup("  Research  ", listOf(t1.id))
        assertEquals("Research", group.name)
        assertEquals(group.id, manager.state.value.tabs.first { it.id == t1.id }.groupId)
        assertNull(manager.state.value.tabs.first { it.id == t2.id }.groupId)

        manager.moveTabToGroup(t2.id, group.id)
        assertEquals(group.id, manager.state.value.tabs.first { it.id == t2.id }.groupId)

        manager.moveTabToGroup(t3.id, "non-existent-group")
        assertNull(manager.state.value.tabs.first { it.id == t3.id }.groupId)

        manager.moveTabToGroup(t1.id, null)
        assertNull(manager.state.value.tabs.first { it.id == t1.id }.groupId)

        manager.deleteGroup(group.id)
        assertTrue(manager.state.value.groups.isEmpty())
        assertEquals(3, manager.state.value.tabs.size)
        assertNull(manager.state.value.tabs.first { it.id == t2.id }.groupId)
    }

    @Test
    fun searchTabsFiltersByPrivacyModeAndCaseInsensitiveQuery() {
        val (manager, _) = newManager()
        val n1 = manager.createTab(url = "https://kotlinlang.org", title = "Kotlin Docs")
        manager.createTab(url = "https://example.com", title = "Example")
        val p1 = manager.createTab(url = "https://kotlin.private", title = "Private Notes", isPrivate = true)

        assertEquals(listOf(n1.id), manager.searchTabs("KOTLIN", privateOnly = false).map { it.id })
        assertEquals(listOf(n1.id), manager.searchTabs("docs", privateOnly = false).map { it.id })
        assertEquals(2, manager.searchTabs("   ", privateOnly = false).size)
        assertEquals(listOf(p1.id), manager.searchTabs("kotlin", privateOnly = true).map { it.id })
        assertTrue(manager.searchTabs("example", privateOnly = true).isEmpty())
    }

    @Test
    fun memoryAwareSuspensionEvictsLruAndNeverSuspendsActiveTab() {
        val (manager, _) = newManager()
        val t1 = manager.createTab(url = "https://1.test")
        val t2 = manager.createTab(url = "https://2.test")
        val t3 = manager.createTab(url = "https://3.test")
        val t4 = manager.createTab(url = "https://4.test")
        val t5 = manager.createTab(url = "https://5.test")

        // Touch t1 so t2 becomes the least recently used background tab
        manager.selectTab(t1.id)
        // Active is t1; background unsuspended order (LRU -> MRU): t2, t3, t4, t5
        val toSuspend = manager.tabsToSuspend(maxActiveBackgroundTabs = 2)
        assertEquals(listOf(t2.id, t3.id), toSuspend)

        // Even if caller passes active tab id to markSuspended, active tab stays alive
        manager.markSuspended(setOf(t1.id, t2.id, t3.id))
        val byId = manager.state.value.tabs.associateBy { it.id }
        assertFalse(byId[t1.id]!!.isSuspended)
        assertTrue(byId[t2.id]!!.isSuspended)
        assertTrue(byId[t3.id]!!.isSuspended)
        assertFalse(byId[t4.id]!!.isSuspended)
        assertFalse(byId[t5.id]!!.isSuspended)

        // Remaining unsuspended background tabs (t4, t5) are within cap 2
        assertTrue(manager.tabsToSuspend(maxActiveBackgroundTabs = 2).isEmpty())

        // Zero cap suspends all remaining background tabs, still keeping active tab alive
        assertEquals(listOf(t4.id, t5.id), manager.tabsToSuspend(maxActiveBackgroundTabs = 0))
    }
}
