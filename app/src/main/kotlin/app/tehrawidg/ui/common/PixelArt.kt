package app.tehrawidg.ui.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext

/** The cat of the empty screens. Decoration only, the text next to it says everything. */
@Composable
fun EmptyCat(modifier: Modifier = Modifier) {
    val previews = LocalPreviews.current
    val density = LocalDensity.current
    // A whole number of screen pixels for each art pixel keeps it sharp.
    val scale = with(density) { (WIDTH_DP.dp.toPx() / COLUMNS).toInt().coerceAtLeast(1) }
    val picture by produceState<ImageBitmap?>(null, scale) {
        value = withContext(previews.dispatcher) { previews.renderer.sprite("empty_cat").toTransparentBitmap(scale).asImageBitmap() }
    }
    val size = with(density) { modifier.size((COLUMNS * scale).toDp(), (ROWS * scale).toDp()) }
    picture?.let { Image(it, contentDescription = null, size, filterQuality = FilterQuality.None) } ?: Spacer(size)
}

private const val COLUMNS = 48
private const val ROWS = 40
private const val WIDTH_DP = 150
