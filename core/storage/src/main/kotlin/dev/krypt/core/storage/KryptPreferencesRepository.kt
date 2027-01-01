package dev.krypt.core.storage

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.krypt.core.common.BookmarkItem
import dev.krypt.core.common.DefaultShortcuts
import dev.krypt.core.common.HistoryItem
import dev.krypt.core.common.SearchEngine
import dev.krypt.core.common.ShortcutItem
import dev.krypt.privacy.PrivacySettings
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.kryptPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "krypt_preferences",
)

class KryptPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) {
    constructor(context: Context) : this(context.kryptPreferencesDataStore)

    private val safeData: Flow<Preferences> = dataStore.data.catch { throwable ->
        if (throwable is IOException) {
            emit(emptyPreferences())
        } else {
            throw throwable
        }
    }

    val preferences: Flow<BrowserPreferences> = safeData.map { prefs ->
        prefs.toBrowserPreferences()
    }

    val shortcuts: Flow<List<ShortcutItem>> = safeData.map { prefs ->
        decodeShortcutsOrDefault(prefs[Keys.SHORTCUTS_JSON])
    }

    val bookmarks: Flow<List<BookmarkItem>> = safeData.map { prefs ->
        decodeBookmarks(prefs[Keys.BOOKMARKS_JSON])
    }

    val history: Flow<List<HistoryItem>> = safeData.map { prefs ->
        decodeHistory(prefs[Keys.HISTORY_JSON])
    }

    suspend fun updateSearchEngine(engine: SearchEngine) {
        dataStore.edit { prefs ->
            prefs[Keys.SEARCH_ENGINE] = engine.id
        }
    }

    suspend fun updatePrivacy(transform: (PrivacySettings) -> PrivacySettings) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toPrivacySettings())
            prefs[Keys.TRACKING_PROTECTION_LEVEL] = updated.trackingProtectionLevel.name
            prefs[Keys.COOKIE_POLICY] = updated.cookiePolicy.name
            prefs[Keys.HTTPS_ONLY_MODE] = updated.httpsOnlyMode.name
            prefs[Keys.BLOCK_FINGERPRINTING] = updated.blockFingerprinting
            prefs[Keys.BLOCK_CRYPTOMINERS] = updated.blockCryptominers
            prefs[Keys.BLOCK_SOCIAL_TRACKERS] = updated.blockSocialTrackers
            prefs[Keys.AD_FILTERING_ENABLED] = updated.adFilteringEnabled
            prefs[Keys.CLEAR_ON_EXIT] = updated.clearOnExit
            prefs[Keys.DNS_MODE] = updated.dnsMode.name
            val dnsUrl = updated.customDnsUrl
            if (dnsUrl.isBlank()) {
                prefs.remove(Keys.CUSTOM_DNS_URL)
            } else {
                prefs[Keys.CUSTOM_DNS_URL] = dnsUrl.trim()
            }
            prefs[Keys.SITE_EXCEPTIONS] = updated.siteExceptions.toSet()
        }
    }

    suspend fun updateAppearance(transform: (BrowserPreferences) -> BrowserPreferences) {
        dataStore.edit { prefs ->
            val updated = transform(prefs.toBrowserPreferences())
            prefs[Keys.AMOLED_MODE] = updated.amoledMode
            prefs[Keys.REDUCED_MOTION] = updated.reducedMotion
            prefs[Keys.BOTTOM_TOOLBAR] = updated.bottomToolbar
            prefs[Keys.DESKTOP_SITE_DEFAULT] = updated.desktopSiteDefault
            prefs[Keys.SHOW_CLOCK_ON_HOME] = updated.showClockOnHome
            prefs[Keys.SHOW_RECENTLY_VISITED_ON_HOME] = updated.showRecentlyVisitedOnHome
        }
    }

    suspend fun addShortcut(title: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) return
        val cleanTitle = title.trim().ifEmpty { cleanUrl }

        dataStore.edit { prefs ->
            val current = decodeShortcutsOrDefault(prefs[Keys.SHORTCUTS_JSON])
            val updated = current + ShortcutItem(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                url = cleanUrl,
            )
            prefs[Keys.SHORTCUTS_JSON] = encodeShortcuts(updated)
        }
    }

    suspend fun removeShortcut(id: String) {
        dataStore.edit { prefs ->
            val current = decodeShortcutsOrDefault(prefs[Keys.SHORTCUTS_JSON])
            val updated = current.filterNot { it.id == id }
            prefs[Keys.SHORTCUTS_JSON] = encodeShortcuts(updated)
        }
    }

    suspend fun resetShortcuts() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.SHORTCUTS_JSON)
        }
    }

    suspend fun toggleBookmark(title: String, url: String): Boolean {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty() || cleanUrl.equals(ABOUT_BLANK, ignoreCase = true)) {
            return false
        }
        val cleanTitle = title.trim().ifEmpty { cleanUrl }

        var added = false
        dataStore.edit { prefs ->
            val current = decodeBookmarks(prefs[Keys.BOOKMARKS_JSON])
            val existingIndex = current.indexOfFirst { it.url.trim() == cleanUrl }
            val updated = if (existingIndex >= 0) {
                added = false
                current.toMutableList().apply { removeAt(existingIndex) }
            } else {
                added = true
                listOf(
                    BookmarkItem(
                        id = UUID.randomUUID().toString(),
                        title = cleanTitle,
                        url = cleanUrl,
                        createdAtMs = System.currentTimeMillis(),
                    ),
                ) + current
            }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(updated)
        }
        return added
    }

    suspend fun removeBookmark(id: String) {
        dataStore.edit { prefs ->
            val current = decodeBookmarks(prefs[Keys.BOOKMARKS_JSON])
            val updated = current.filterNot { it.id == id }
            prefs[Keys.BOOKMARKS_JSON] = encodeBookmarks(updated)
        }
    }

    suspend fun recordHistory(title: String, url: String, isPrivate: Boolean) {
        if (isPrivate) return
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty() || cleanUrl.equals(ABOUT_BLANK, ignoreCase = true)) return

        dataStore.edit { prefs ->
            val current = decodeHistory(prefs[Keys.HISTORY_JSON])
            val existing = current.firstOrNull { it.url.trim() == cleanUrl }
            val resolvedTitle = title.trim().ifEmpty {
                existing?.title?.trim().orEmpty().ifEmpty { cleanUrl }
            }
            val entry = HistoryItem(
                id = existing?.id ?: UUID.randomUUID().toString(),
                title = resolvedTitle,
                url = cleanUrl,
                visitedAtMs = System.currentTimeMillis(),
            )
            val updated = (listOf(entry) + current.filterNot { it.url.trim() == cleanUrl })
                .take(MAX_HISTORY_ENTRIES)
            prefs[Keys.HISTORY_JSON] = encodeHistory(updated)
        }
    }

    suspend fun removeHistoryItem(id: String) {
        dataStore.edit { prefs ->
            val current = decodeHistory(prefs[Keys.HISTORY_JSON])
            val updated = current.filterNot { it.id == id }
            prefs[Keys.HISTORY_JSON] = encodeHistory(updated)
        }
    }

    suspend fun clearHistory() {
        dataStore.edit { prefs ->
            prefs.remove(Keys.HISTORY_JSON)
        }
    }

    suspend fun clearSiteDataPrefs() {
        clearHistory()
    }

    private fun Preferences.toBrowserPreferences(): BrowserPreferences {
        val defaults = BrowserPreferences()
        return BrowserPreferences(
            searchEngine = SearchEngine.fromId(this[Keys.SEARCH_ENGINE]),
            privacy = toPrivacySettings(),
            amoledMode = this[Keys.AMOLED_MODE] ?: defaults.amoledMode,
            reducedMotion = this[Keys.REDUCED_MOTION] ?: defaults.reducedMotion,
            bottomToolbar = this[Keys.BOTTOM_TOOLBAR] ?: defaults.bottomToolbar,
            desktopSiteDefault = this[Keys.DESKTOP_SITE_DEFAULT] ?: defaults.desktopSiteDefault,
            showClockOnHome = this[Keys.SHOW_CLOCK_ON_HOME] ?: defaults.showClockOnHome,
            showRecentlyVisitedOnHome =
                this[Keys.SHOW_RECENTLY_VISITED_ON_HOME] ?: defaults.showRecentlyVisitedOnHome,
        )
    }

    private fun Preferences.toPrivacySettings(): PrivacySettings {
        val defaults = PrivacySettings()
        return PrivacySettings(
            trackingProtectionLevel = this[Keys.TRACKING_PROTECTION_LEVEL]
                .toEnumOrDefault(defaults.trackingProtectionLevel),
            cookiePolicy = this[Keys.COOKIE_POLICY]
                .toEnumOrDefault(defaults.cookiePolicy),
            httpsOnlyMode = this[Keys.HTTPS_ONLY_MODE]
                .toEnumOrDefault(defaults.httpsOnlyMode),
            blockFingerprinting = this[Keys.BLOCK_FINGERPRINTING] ?: defaults.blockFingerprinting,
            blockCryptominers = this[Keys.BLOCK_CRYPTOMINERS] ?: defaults.blockCryptominers,
            blockSocialTrackers = this[Keys.BLOCK_SOCIAL_TRACKERS] ?: defaults.blockSocialTrackers,
            adFilteringEnabled = this[Keys.AD_FILTERING_ENABLED] ?: defaults.adFilteringEnabled,
            clearOnExit = this[Keys.CLEAR_ON_EXIT] ?: defaults.clearOnExit,
            dnsMode = this[Keys.DNS_MODE].toEnumOrDefault(defaults.dnsMode),
            customDnsUrl = this[Keys.CUSTOM_DNS_URL] ?: defaults.customDnsUrl,
            siteExceptions = this[Keys.SITE_EXCEPTIONS]?.toSet() ?: defaults.siteExceptions,
        )
    }

    private fun decodeShortcutsOrDefault(raw: String?): List<ShortcutItem> {
        if (raw == null) return defaultShortcuts
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    try {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString(FIELD_ID).takeIf { it.isNotBlank() } ?: continue
                        val url = obj.optString(FIELD_URL).takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString(FIELD_TITLE).ifBlank { url }
                        add(ShortcutItem(id = id, title = title, url = url))
                    } catch (_: Exception) {
                        // Skip malformed entry while preserving remaining shortcuts.
                    }
                }
            }
        } catch (_: Exception) {
            defaultShortcuts
        }
    }

    private fun encodeShortcuts(items: List<ShortcutItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put(FIELD_ID, item.id)
                    put(FIELD_TITLE, item.title)
                    put(FIELD_URL, item.url)
                },
            )
        }
        return array.toString()
    }

    private fun decodeBookmarks(raw: String?): List<BookmarkItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    try {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString(FIELD_ID).takeIf { it.isNotBlank() } ?: continue
                        val url = obj.optString(FIELD_URL).takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString(FIELD_TITLE).ifBlank { url }
                        val createdAtMs = obj.optLong(FIELD_CREATED_AT_MS, 0L)
                        add(
                            BookmarkItem(
                                id = id,
                                title = title,
                                url = url,
                                createdAtMs = createdAtMs,
                            ),
                        )
                    } catch (_: Exception) {
                        // Skip malformed entry while preserving remaining bookmarks.
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeBookmarks(items: List<BookmarkItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put(FIELD_ID, item.id)
                    put(FIELD_TITLE, item.title)
                    put(FIELD_URL, item.url)
                    put(FIELD_CREATED_AT_MS, item.createdAtMs)
                },
            )
        }
        return array.toString()
    }

    private fun decodeHistory(raw: String?): List<HistoryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length().coerceAtMost(MAX_HISTORY_ENTRIES)) {
                for (i in 0 until array.length()) {
                    if (size >= MAX_HISTORY_ENTRIES) break
                    try {
                        val obj = array.optJSONObject(i) ?: continue
                        val id = obj.optString(FIELD_ID).takeIf { it.isNotBlank() } ?: continue
                        val url = obj.optString(FIELD_URL).takeIf { it.isNotBlank() } ?: continue
                        val title = obj.optString(FIELD_TITLE).ifBlank { url }
                        val visitedAtMs = obj.optLong(FIELD_VISITED_AT_MS, 0L)
                        add(
                            HistoryItem(
                                id = id,
                                title = title,
                                url = url,
                                visitedAtMs = visitedAtMs,
                            ),
                        )
                    } catch (_: Exception) {
                        // Skip malformed entry while preserving remaining history.
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeHistory(items: List<HistoryItem>): String {
        val array = JSONArray()
        items.take(MAX_HISTORY_ENTRIES).forEach { item ->
            array.put(
                JSONObject().apply {
                    put(FIELD_ID, item.id)
                    put(FIELD_TITLE, item.title)
                    put(FIELD_URL, item.url)
                    put(FIELD_VISITED_AT_MS, item.visitedAtMs)
                },
            )
        }
        return array.toString()
    }

    private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
        if (this == null) {
            default
        } else {
            enumValues<T>().firstOrNull { it.name == this } ?: default
        }

    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")

        val TRACKING_PROTECTION_LEVEL = stringPreferencesKey("tracking_protection_level")
        val COOKIE_POLICY = stringPreferencesKey("cookie_policy")
        val HTTPS_ONLY_MODE = stringPreferencesKey("https_only_mode")
        val BLOCK_FINGERPRINTING = booleanPreferencesKey("block_fingerprinting")
        val BLOCK_CRYPTOMINERS = booleanPreferencesKey("block_cryptominers")
        val BLOCK_SOCIAL_TRACKERS = booleanPreferencesKey("block_social_trackers")
        val AD_FILTERING_ENABLED = booleanPreferencesKey("ad_filtering_enabled")
        val CLEAR_ON_EXIT = booleanPreferencesKey("clear_on_exit")
        val DNS_MODE = stringPreferencesKey("dns_mode")
        val CUSTOM_DNS_URL = stringPreferencesKey("custom_dns_url")
        val SITE_EXCEPTIONS = stringSetPreferencesKey("site_exceptions")

        val AMOLED_MODE = booleanPreferencesKey("amoled_mode")
        val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
        val BOTTOM_TOOLBAR = booleanPreferencesKey("bottom_toolbar")
        val DESKTOP_SITE_DEFAULT = booleanPreferencesKey("desktop_site_default")
        val SHOW_CLOCK_ON_HOME = booleanPreferencesKey("show_clock_on_home")
        val SHOW_RECENTLY_VISITED_ON_HOME = booleanPreferencesKey("show_recently_visited_on_home")

        val SHORTCUTS_JSON = stringPreferencesKey("shortcuts_json")
        val BOOKMARKS_JSON = stringPreferencesKey("bookmarks_json")
        val HISTORY_JSON = stringPreferencesKey("history_json")
    }

    private companion object {
        const val MAX_HISTORY_ENTRIES = 250
        const val ABOUT_BLANK = "about:blank"

        const val FIELD_ID = "id"
        const val FIELD_TITLE = "title"
        const val FIELD_URL = "url"
        const val FIELD_CREATED_AT_MS = "createdAtMs"
        const val FIELD_VISITED_AT_MS = "visitedAtMs"

        val defaultShortcuts: List<ShortcutItem> = DefaultShortcuts.items
    }
}
