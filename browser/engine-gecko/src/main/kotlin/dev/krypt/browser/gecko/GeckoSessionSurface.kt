package dev.krypt.browser.gecko

import android.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.krypt.browser.engine.BrowserSession
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView

private const val SURFACE_BACKGROUND_COLOR = 0xFF050507.toInt()

@Composable
fun GeckoSessionSurface(
    session: BrowserSession?,
    modifier: Modifier = Modifier,
) {
    val targetGeckoSession = session?.engineHandle as? GeckoSession
    var geckoViewRef by remember { mutableStateOf<GeckoView?>(null) }

    DisposableEffect(geckoViewRef) {
        onDispose {
            geckoViewRef?.takeIf { it.session != null }?.releaseSession()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            GeckoView(context).apply {
                setBackgroundColor(SURFACE_BACKGROUND_COLOR)
                coverUntilFirstPaint(Color.rgb(5, 5, 7))
                if (targetGeckoSession != null) {
                    setSession(targetGeckoSession)
                }
                geckoViewRef = this
            }
        },
        update = { view ->
            geckoViewRef = view
            val currentlyAttached = view.session
            if (currentlyAttached !== targetGeckoSession) {
                // GeckoView requires releasing the previous session before attaching a new one.
                if (currentlyAttached != null) {
                    view.releaseSession()
                }
                if (targetGeckoSession != null) {
                    view.setSession(targetGeckoSession)
                }
            }
        },
        onRelease = { view ->
            if (view.session != null) {
                view.releaseSession()
            }
            if (geckoViewRef === view) {
                geckoViewRef = null
            }
        },
    )
}
