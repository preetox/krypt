package dev.krypt.browser

import android.content.Context
import dev.krypt.browser.engine.BrowserEngine
import dev.krypt.browser.engine.BrowserEngineFactory
import dev.krypt.browser.gecko.GeckoBrowserEngineFactory
import dev.krypt.browser.tabs.TabManager
import dev.krypt.core.storage.KryptPreferencesRepository
import dev.krypt.privacy.PrivacySettings
import dev.krypt.privacy.PrivacyStatsTracker
import java.util.concurrent.ConcurrentHashMap
import dev.krypt.browser.engine.BrowserSession

class KryptAppContainer(context: Context) {
    private val appContext = context.applicationContext

    val preferencesRepository = KryptPreferencesRepository(appContext)
    val privacyStatsTracker = PrivacyStatsTracker()
    val tabManager = TabManager()

    private val engineFactory: BrowserEngineFactory = GeckoBrowserEngineFactory(
        context = appContext,
        isDebug = BuildConfig.DEBUG,
    )

    private val sessions = ConcurrentHashMap<String, BrowserSession>()

    @Volatile
    private var engineInstance: BrowserEngine? = null

    val engineVersion: String
        get() = engineInstance?.version ?: "152.0"

    /**
     * Creates the shared rendering engine lazily on first navigation so cold start
     * renders the KRYPT home screen without waiting on GeckoRuntime startup.
     */
    @Synchronized
    fun getOrCreateEngine(initialPrivacy: PrivacySettings): BrowserEngine {
        return engineInstance ?: engineFactory.create(initialPrivacy).also {
            engineInstance = it
        }
    }

    fun engineIfInitialized(): BrowserEngine? = engineInstance

    fun sessionFor(tabId: String): BrowserSession? = sessions[tabId]

    fun putSession(tabId: String, session: BrowserSession) {
        sessions[tabId] = session
    }

    fun removeSession(tabId: String): BrowserSession? = sessions.remove(tabId)

    fun allSessions(): Collection<BrowserSession> = sessions.values.toList()

    fun suspendBackgroundTabs(maxActiveBackgroundTabs: Int) {
        val toSuspend = tabManager.tabsToSuspend(maxActiveBackgroundTabs)
        if (toSuspend.isEmpty()) return
        toSuspend.forEach { tabId ->
            sessions[tabId]?.setActive(false)
        }
        tabManager.markSuspended(toSuspend.toSet())
    }
}
