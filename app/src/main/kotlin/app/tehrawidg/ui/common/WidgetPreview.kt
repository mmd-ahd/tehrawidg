package app.tehrawidg.ui.common

import android.content.Context
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.viewinterop.AndroidView
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.widget.draw
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Draws widgets inside the app, away from the main thread. */
class Previews(val renderer: BackdropRenderer, val dispatcher: CoroutineDispatcher = Dispatchers.Default)

val LocalPreviews = staticCompositionLocalOf<Previews> { error("No previews") }

/**
 * The widget itself, inflated from the same RemoteViews the launcher gets. With [scale] below 1 it is laid out at its
 * full [size] and then shown smaller.
 */
@Composable
fun WidgetPreview(design: WidgetDesign, snapshot: WidgetSnapshot, size: DpSize, description: String, modifier: Modifier = Modifier, scale: Float = 1f) {
    val context = LocalContext.current
    val previews = LocalPreviews.current
    // The last picture stays until the next one is ready, so a dragged slider doesn't flicker.
    val views by produceState<RemoteViews?>(null, design, snapshot, size, LocalConfiguration.current) {
        value = withContext(previews.dispatcher) { design.draw(context, snapshot, size, previews.renderer) }
    }
    Box(modifier.size(size.width * scale, size.height * scale).clearAndSetSemantics { contentDescription = description }, Alignment.Center) {
        AndroidView(
            factory = ::Stage,
            update = { it.show(views) },
            modifier = Modifier.requiredSize(size).graphicsLayer { scaleX = scale; scaleY = scale },
        )
    }
}

/** Shows a widget that can't be touched. Taps go to whatever is around it. */
private class Stage(context: Context) : FrameLayout(context) {
    private var shown: RemoteViews? = null

    init {
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        descendantFocusability = FOCUS_BLOCK_DESCENDANTS
    }

    fun show(views: RemoteViews?) {
        if (views == null || views === shown) return
        shown = views
        removeAllViews()
        addView(views.apply(context, this), LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
    }

    override fun dispatchTouchEvent(event: MotionEvent) = false
}
