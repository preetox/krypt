package dev.krypt.browser.gecko

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.krypt.browser.engine.BrowserSession
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

private const val TAG = "KryptGeckoSurface"
private const val SURFACE_BACKGROUND_COLOR = 0xFF050507.toInt()

@Composable
fun GeckoSessionSurface(
    session: BrowserSession?,
    modifier: Modifier = Modifier,
) {
    val targetGeckoSession = session?.engineHandle as? GeckoSession

    AndroidView(
        modifier = modifier,
        factory = { context ->
            GeckoView(context).apply {
                setBackgroundColor(SURFACE_BACKGROUND_COLOR)
                // TextureView integrates cleanly with Jetpack Compose layout, clipping,
                // overlays, and tab transitions without SurfaceView z-order blank frames.
                setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW)
                if (targetGeckoSession != null) {
                    Log.d(TAG, "Attaching initial session on view creation")
                    setSession(targetGeckoSession)
                    targetGeckoSession.setActive(true)
                }
            }
        },
        update = { view ->
            val currentlyAttached = view.session
            if (currentlyAttached !== targetGeckoSession) {
                // GeckoView requires releasing the previous session before attaching a new one.
                if (currentlyAttached != null) {
                    Log.d(TAG, "Releasing previous session before switch")
                    view.releaseSession()
                }
                if (targetGeckoSession != null) {
                    Log.d(TAG, "Attaching session to GeckoView")
                    view.setSession(targetGeckoSession)
                    targetGeckoSession.setActive(true)
                }
            } else if (targetGeckoSession != null) {
                targetGeckoSession.setActive(true)
            }
        },
        onRelease = { view ->
            if (view.session != null) {
                Log.d(TAG, "Releasing session on AndroidView release")
                view.releaseSession()
            }
        },
    )
}
