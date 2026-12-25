package app.tehrawidg.ui.gallery

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.tehrawidg.R
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.SceneView
import app.tehrawidg.render.SceneFit
import app.tehrawidg.ui.common.LocalPreviews
import app.tehrawidg.ui.editor.label
import app.tehrawidg.ui.theme.PixelCorners
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * The scene of the day as it is outside, with moving clouds, rain and a taxi. It only moves while it is on screen and
 * [canMove], and the user can stop it.
 */
@Composable
fun TehranNow(snapshot: WidgetSnapshot, canMove: Boolean, modifier: Modifier = Modifier) {
    val (landmark, moment) = remember(snapshot) { snapshot.scene(Background.Scene(view = SceneView.ROTATE), snapshot.weatherLight) }
    val previews = LocalPreviews.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val name = stringResource(landmark.label)
    val description = stringResource(R.string.widget_scene_of, name)
    var paused by rememberSaveable { mutableStateOf(false) }
    var tick by rememberSaveable { mutableIntStateOf(0) }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }

    Column(modifier) {
        BoxWithConstraints(Modifier.fillMaxWidth().clip(PixelCorners())) {
            val density = LocalDensity.current
            val width = constraints.maxWidth
            // Whole screen pixels for each art pixel. Wide screens show more of the scene instead of larger pixels.
            val scale = minOf(width / COLUMNS, with(density) { MOST_HEIGHT.roundToPx() } / SceneFit.FRAME_HEIGHT).coerceAtLeast(1)
            val columns = (width + scale - 1) / scale
            LaunchedEffect(landmark, moment, columns, paused, canMove) {
                suspend fun draw() {
                    picture = withContext(previews.dispatcher) { previews.renderer.frame(landmark, moment, columns, tick).toBitmap(1).asImageBitmap() }
                }
                draw()
                if (canMove && !paused) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    while (true) {
                        delay(STEP_MILLIS)
                        tick++
                        draw()
                    }
                }
            }
            // The picture is read while drawing, so a new one doesn't compose the screen again.
            Canvas(Modifier.fillMaxWidth().height(with(density) { (SceneFit.FRAME_HEIGHT * scale).toDp() }).semantics { contentDescription = description }) {
                picture?.let { drawImage(it, dstSize = IntSize(it.width * scale, it.height * scale), filterQuality = FilterQuality.None) }
            }
        }
        Row(Modifier.padding(start = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.labelLarge)
                Text(stringResource(R.string.scene_of_the_day), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            if (canMove) IconButton({ paused = !paused }) {
                Icon(painterResource(if (paused) R.drawable.ic_play else R.drawable.ic_pause), stringResource(if (paused) R.string.scene_play else R.string.scene_pause))
            }
        }
    }
}

private const val COLUMNS = 160
private const val STEP_MILLIS = 100L
private val MOST_HEIGHT = 240.dp
