package dev.krypt.browser.gecko

import android.content.Context
import android.util.Log
import dev.krypt.browser.engine.BrowserEngine
import dev.krypt.browser.engine.BrowserEngineFactory
import dev.krypt.browser.engine.BrowserSession
import dev.krypt.browser.engine.ClearDataType
import dev.krypt.core.common.extractHost
import dev.krypt.core.common.isHostMatching
import dev.krypt.privacy.PrivacySettings
import dev.krypt.privacy.TrackingProtectionLevel
import java.util.concurrent.CopyOnWriteArraySet
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings

class GeckoBrowserEngineFactory(
    private val context: Context,
    private val isDebug: Boolean = false,
) : BrowserEngineFactory {
    override fun create(privacySettings: PrivacySettings): BrowserEngine {
        return GeckoBrowserEngine(
            context = context.applicationContext,
            initialPrivacy = privacySettings,
            isDebug = isDebug,
        )
    }
}

class GeckoBrowserEngine(
    private val context: Context,
    initialPrivacy: PrivacySettings,
    private val isDebug: Boolean,
) : BrowserEngine {

    override val id: String = "geckoview"
    override val name: String = "Mozilla GeckoView"
    override val version: String = "152.0"

    private val appContext: Context = context.applicationContext
    private val runtimeLock = Any()

    @Volatile
    private var runtime: GeckoRuntime? = null

    @Volatile
    private var currentPrivacy: PrivacySettings = initialPrivacy

    private val activeSessions = CopyOnWriteArraySet<GeckoBrowserSession>()

    override fun createSession(isPrivate: Boolean): BrowserSession {
        val geckoRuntime = getOrCreateRuntime()
        val trackingProtectionEnabled =
            currentPrivacy.trackingProtectionLevel != TrackingProtectionLevel.OFF

        val session = GeckoBrowserSession(
            runtime = geckoRuntime,
            isPrivate = isPrivate,
            initialTrackingProtectionEnabled = trackingProtectionEnabled,
            isTrackingProtectionGloballyEnabled = {
                currentPrivacy.trackingProtectionLevel != TrackingProtectionLevel.OFF
            },
            isHostExcepted = { host -> currentPrivacy.isSiteExcepted(host) },
            onClosed = { closed -> activeSessions.remove(closed) },
        )
        activeSessions.add(session)
        return session
    }

    override fun applyPrivacySettings(settings: PrivacySettings) {
        currentPrivacy = settings

        val existingRuntime = runtime
        if (existingRuntime != null) {
            val runtimeSettings = existingRuntime.settings
            GeckoPrivacyMapper.applyTo(runtimeSettings.contentBlocking, settings)
            runtimeSettings.setAllowInsecureConnections(
                GeckoPrivacyMapper.mapHttpsOnlyMode(settings.httpsOnlyMode),
            )
            val dohConfig = GeckoPrivacyMapper.mapDnsConfig(settings)
            runtimeSettings.setTrustedRecursiveResolverMode(dohConfig.mode)
            if (dohConfig.uri.isNotEmpty()) {
                runtimeSettings.setTrustedRecursiveResolverUri(dohConfig.uri)
            }
        }

        val globalEnabled = settings.trackingProtectionLevel != TrackingProtectionLevel.OFF
        for (session in activeSessions) {
            val currentHost = extractHost(session.state.value.url)
            val excepted = currentHost != null && settings.isSiteExcepted(currentHost)
            session.setTrackingProtectionEnabled(globalEnabled && !excepted)
        }
    }

    override fun clearBrowsingData(types: Set<ClearDataType>, onComplete: () -> Unit) {
        val flags = GeckoPrivacyMapper.mapClearDataFlags(types)
        val existingRuntime = runtime
        if (existingRuntime == null || flags == 0L) {
            onComplete()
            return
        }

        existingRuntime.storageController.clearData(flags).then<Void>(
            {
                onComplete()
                null
            },
            {
                onComplete()
                null
            },
        )
    }

    override fun setSiteException(host: String, excepted: Boolean) {
        val normalizedHost = host.trim().lowercase().trimEnd('.')
        if (normalizedHost.isEmpty()) return

        val updatedExceptions = currentPrivacy.siteExceptions.toMutableSet().apply {
            if (excepted) add(normalizedHost) else removeAll { isHostMatching(normalizedHost, it) }
        }
        currentPrivacy = currentPrivacy.copy(siteExceptions = updatedExceptions)

        val globalEnabled = currentPrivacy.trackingProtectionLevel != TrackingProtectionLevel.OFF
        for (session in activeSessions) {
            val sessionHost = extractHost(session.state.value.url) ?: continue
            if (isHostMatching(sessionHost, normalizedHost)) {
                session.setTrackingProtectionEnabled(globalEnabled && !excepted)
            }
        }
    }

    override fun shutdown() {
        for (session in activeSessions) {
            session.close()
        }
        activeSessions.clear()

        val toShutdown = synchronized(runtimeLock) {
            val current = runtime
            runtime = null
            current
        }
        toShutdown?.shutdown()
    }

    private fun getOrCreateRuntime(): GeckoRuntime {
        runtime?.let { return it }
        return synchronized(runtimeLock) {
            runtime?.let { return@synchronized it }

            val privacy = currentPrivacy
            val dohConfig = GeckoPrivacyMapper.mapDnsConfig(privacy)
            val runtimeSettingsBuilder = GeckoRuntimeSettings.Builder()
                .javaScriptEnabled(true)
                .consoleOutput(isDebug)
                .remoteDebuggingEnabled(isDebug)
                .aboutConfigEnabled(false)
                .contentBlocking(GeckoPrivacyMapper.toContentBlockingSettings(privacy))
                .allowInsecureConnections(GeckoPrivacyMapper.mapHttpsOnlyMode(privacy.httpsOnlyMode))
                .trustedRecursiveResolverMode(dohConfig.mode)
                .preferredColorScheme(GeckoRuntimeSettings.COLOR_SCHEME_DARK)
                .automaticFontSizeAdjustment(true)
                .inputAutoZoomEnabled(false)

            if (dohConfig.uri.isNotEmpty()) {
                runtimeSettingsBuilder.trustedRecursiveResolverUri(dohConfig.uri)
            }

            val runtimeSettings = runtimeSettingsBuilder.build()
            Log.i("KryptGeckoEngine", "Creating shared GeckoRuntime (js=true, dohMode=${dohConfig.mode})")
            GeckoRuntime.create(appContext, runtimeSettings).also { created ->
                runtime = created
            }
        }
    }
}
