package dev.krypt.browser

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.krypt.browser.gecko.GeckoSessionSurface
import dev.krypt.core.common.sanitizeExternalUrl
import dev.krypt.core.designsystem.theme.KryptColors
import dev.krypt.core.designsystem.theme.KryptTheme
import dev.krypt.features.browser.BrowserChromeState
import dev.krypt.features.browser.BrowserScreen
import dev.krypt.features.home.HomeScreen
import dev.krypt.features.home.HomeUiState
import dev.krypt.features.settings.LibraryScreen
import dev.krypt.features.settings.LibraryTab
import dev.krypt.features.settings.PrivacyDashboardScreen
import dev.krypt.features.settings.SettingsScreen
import dev.krypt.features.tabs.TabManagerScreen

class MainActivity : ComponentActivity() {

    private lateinit var controller: KryptBrowserController

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )
        super.onCreate(savedInstanceState)

        val appContainer = (application as KryptApplication).container
        controller = KryptBrowserController(this, appContainer)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (!controller.handleBack()) {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                        isEnabled = true
                    }
                }
            },
        )

        handleIncomingIntent(intent)

        setContent {
            val state by controller.uiState.collectAsStateWithLifecycle()

            KryptTheme(
                amoled = state.preferences.amoledMode,
                reducedMotion = state.preferences.reducedMotion,
            ) {
                val activeTab = state.tabsState.activeTab
                val isPrivate = activeTab?.isPrivate == true
                val activeTotals = if (isPrivate) state.privatePrivacyTotals else state.privacyTotals
                val activeSiteStats = remember(activeTab?.url, activeTotals, isPrivate) {
                    val url = activeTab?.url.orEmpty()
                    if (url.isBlank()) {
                        null
                    } else {
                        appContainer.privacyStatsTracker.statsForSite(url, isPrivate)
                    }
                }

                when (val overlay = state.overlay) {
                    is KryptOverlay.Tabs -> {
                        TabManagerScreen(
                            tabsState = state.tabsState,
                            initialPrivateOnly = overlay.privateOnly,
                            onSelectTab = controller::selectTab,
                            onCloseTab = controller::closeTab,
                            onCreateTab = controller::createTab,
                            onReopenClosed = controller::reopenClosedTab,
                            onCloseAll = controller::closeAllTabs,
                            onDismiss = controller::dismissOverlay,
                        )
                    }

                    KryptOverlay.PrivacyDashboard -> {
                        PrivacyDashboardScreen(
                            settings = state.preferences.privacy,
                            totals = activeTotals,
                            currentSiteUrl = activeTab?.url,
                            currentSiteStats = activeSiteStats,
                            isPrivateTab = isPrivate,
                            onToggleSiteException = controller::toggleSiteException,
                            onClearBrowsingData = controller::clearBrowsingData,
                            onOpenSettings = { controller.openOverlay(KryptOverlay.Settings) },
                            onDismiss = controller::dismissOverlay,
                        )
                    }

                    KryptOverlay.Settings -> {
                        SettingsScreen(
                            preferences = state.preferences,
                            appVersion = BuildConfig.VERSION_NAME,
                            engineVersion = state.engineVersion,
                            onUpdateAppearance = controller::updateAppearance,
                            onUpdatePrivacy = controller::updatePrivacy,
                            onUpdateSearchEngine = controller::updateSearchEngine,
                            onRemoveSiteException = controller::removeSiteException,
                            onClearBrowsingData = controller::clearBrowsingData,
                            onOpenPrivacyDashboard = {
                                controller.openOverlay(KryptOverlay.PrivacyDashboard)
                            },
                            onDismiss = controller::dismissOverlay,
                        )
                    }

                    is KryptOverlay.Library -> {
                        LibraryScreen(
                            bookmarks = state.bookmarks,
                            history = state.history,
                            initialTab = overlay.initialTab,
                            onOpenUrl = { url -> controller.openUrl(url) },
                            onRemoveBookmark = controller::removeBookmark,
                            onRemoveHistoryItem = controller::removeHistoryItem,
                            onClearHistory = controller::clearHistory,
                            onDismiss = controller::dismissOverlay,
                        )
                    }

                    null -> {
                        when (state.destination) {
                            KryptDestination.HOME -> {
                                HomeScreen(
                                    state = HomeUiState(
                                        searchEngine = state.preferences.searchEngine,
                                        trackingProtectionLevel = state.preferences.privacy.trackingProtectionLevel,
                                        totalBlocked = state.privacyTotals.totalBlocked,
                                        shortcuts = state.shortcuts,
                                        recentlyVisited = state.history.take(4),
                                        tabCount = state.tabsState.normalCount,
                                        privateTabCount = state.tabsState.privateCount,
                                        isPrivateMode = isPrivate,
                                        showClock = state.preferences.showClockOnHome,
                                        showRecentlyVisited = state.preferences.showRecentlyVisitedOnHome,
                                        clipboardUrl = state.clipboardUrl,
                                    ),
                                    onSubmitInput = controller::submitInput,
                                    onOpenUrl = { url -> controller.openUrl(url) },
                                    onOpenTabs = {
                                        controller.openOverlay(KryptOverlay.Tabs(privateOnly = isPrivate))
                                    },
                                    onOpenPrivacy = {
                                        controller.openOverlay(KryptOverlay.PrivacyDashboard)
                                    },
                                    onOpenSettings = {
                                        controller.openOverlay(KryptOverlay.Settings)
                                    },
                                    onOpenBookmarks = {
                                        controller.openOverlay(
                                            KryptOverlay.Library(LibraryTab.BOOKMARKS),
                                        )
                                    },
                                    onOpenNewPrivateTab = { controller.createTab(isPrivate = true) },
                                    onAddShortcut = controller::addShortcut,
                                    onRemoveShortcut = controller::removeShortcut,
                                    onClearClipboardHint = controller::clearClipboardHint,
                                )
                            }

                            KryptDestination.BROWSER -> {
                                if (activeTab != null) {
                                    val isBookmarked = remember(activeTab.url, state.bookmarks) {
                                        state.bookmarks.any { it.url == activeTab.url }
                                    }
                                    val isSiteExcepted = remember(
                                        activeTab.url,
                                        state.preferences.privacy.siteExceptions,
                                    ) {
                                        state.preferences.privacy.isSiteExcepted(activeTab.url)
                                    }

                                    BrowserScreen(
                                        state = BrowserChromeState(
                                            activeTab = activeTab,
                                            tabCount = state.tabsState.normalCount + state.tabsState.privateCount,
                                            isBookmarked = isBookmarked,
                                            siteBlockedCount = activeSiteStats?.totalBlocked ?: 0,
                                            isSiteExcepted = isSiteExcepted,
                                            searchEngine = state.preferences.searchEngine,
                                            bottomToolbar = state.preferences.bottomToolbar,
                                            trackingProtectionLevel = state.preferences.privacy.trackingProtectionLevel,
                                        ),
                                        webContent = { webModifier ->
                                            GeckoSessionSurface(
                                                session = state.activeSession,
                                                modifier = webModifier.fillMaxSize(),
                                            )
                                        },
                                        onSubmitInput = controller::submitInput,
                                        onBack = controller::navigateBack,
                                        onForward = controller::navigateForward,
                                        onReload = controller::reload,
                                        onStop = controller::stopLoading,
                                        onHome = controller::goHome,
                                        onToggleBookmark = controller::toggleBookmark,
                                        onOpenTabs = {
                                            controller.openOverlay(
                                                KryptOverlay.Tabs(privateOnly = isPrivate),
                                            )
                                        },
                                        onOpenPrivacy = {
                                            controller.openOverlay(KryptOverlay.PrivacyDashboard)
                                        },
                                        onOpenSettings = {
                                            controller.openOverlay(KryptOverlay.Settings)
                                        },
                                        onOpenBookmarks = {
                                            controller.openOverlay(
                                                KryptOverlay.Library(LibraryTab.BOOKMARKS),
                                            )
                                        },
                                        onOpenHistory = {
                                            controller.openOverlay(
                                                KryptOverlay.Library(LibraryTab.HISTORY),
                                            )
                                        },
                                        onNewTab = controller::createTab,
                                        onToggleDesktopMode = controller::toggleDesktopMode,
                                        onShareUrl = controller::shareUrl,
                                        onOpenExternal = controller::openExternal,
                                        onDismissErrorAndBack = controller::navigateBack,
                                    )
                                }
                            }
                        }
                    }
                }

                state.pendingPermission?.let { permission ->
                    val kindNames = permission.kinds.joinToString(", ") {
                        it.name.lowercase().replace('_', ' ')
                    }
                    AlertDialog(
                        onDismissRequest = { controller.resolvePermission(false) },
                        containerColor = KryptColors.ElevatedSurface,
                        titleContentColor = KryptColors.PrimaryText,
                        textContentColor = KryptColors.SecondaryText,
                        title = { Text("Permission request") },
                        text = {
                            Text("${permission.origin.ifBlank { "This website" }} is requesting: $kindNames")
                        },
                        confirmButton = {
                            TextButton(onClick = { controller.resolvePermission(true) }) {
                                Text("Allow", color = KryptColors.PrimaryText)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { controller.resolvePermission(false) }) {
                                Text("Deny", color = KryptColors.SecondaryText)
                            }
                        },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::controller.isInitialized) {
            controller.refreshClipboardHint()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onDestroy() {
        if (::controller.isInitialized && isFinishing) {
            controller.onAppDestroy()
        }
        super.onDestroy()
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_VIEW) return
        val url = sanitizeExternalUrl(intent.dataString) ?: return
        controller.openUrl(url, inNewTab = true, isPrivate = false)
    }
}
