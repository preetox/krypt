package dev.krypt.browser

import android.app.Application
import android.content.ComponentCallbacks2

class KryptApplication : Application() {

    lateinit var container: KryptAppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = KryptAppContainer(this)
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (!::container.isInitialized) return
        val maxActiveBackground = when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> 0
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> 1
            level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> 2
            else -> return
        }
        container.suspendBackgroundTabs(maxActiveBackground)
    }
}
