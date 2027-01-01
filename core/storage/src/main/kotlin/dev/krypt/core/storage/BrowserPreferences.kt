package dev.krypt.core.storage

import dev.krypt.core.common.SearchEngine
import dev.krypt.privacy.PrivacySettings

data class BrowserPreferences(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val privacy: PrivacySettings = PrivacySettings(),
    val amoledMode: Boolean = true,
    val reducedMotion: Boolean = false,
    val bottomToolbar: Boolean = true,
    val desktopSiteDefault: Boolean = false,
    val showClockOnHome: Boolean = true,
    val showRecentlyVisitedOnHome: Boolean = true,
)
