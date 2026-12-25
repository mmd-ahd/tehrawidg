package app.tehrawidg.ui.gallery

import android.animation.ValueAnimator
import android.os.PowerManager
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.tehrawidg.R
import app.tehrawidg.data.settings.WakeLog
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.platform.Samsung
import app.tehrawidg.platform.openBatterySettings
import app.tehrawidg.ui.common.Choice
import app.tehrawidg.ui.common.ScreenTitle
import app.tehrawidg.ui.common.Wallpaper
import app.tehrawidg.ui.common.WidgetPreview
import app.tehrawidg.ui.editor.label
import app.tehrawidg.ui.theme.LocalIsDark
import app.tehrawidg.ui.theme.PixelCorners
import app.tehrawidg.widget.WidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class GalleryViewModel @Inject constructor(updater: WidgetUpdater, private val wakes: WakeLog) : ViewModel() {
    val showGuide: StateFlow<Boolean> = wakes.showGuide.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun closeGuide() {
        viewModelScope.launch { wakes.closeGuide() }
    }

    val snapshot: StateFlow<WidgetSnapshot?> = updater.snapshots.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun GalleryRoute(onOpen: (WidgetKind, Preset) -> Unit, viewModel: GalleryViewModel = hiltViewModel()) {
    val snapshot by viewModel.snapshot.collectAsStateWithLifecycle()
    val showGuide by viewModel.showGuide.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var canMove by remember { mutableStateOf(false) }
    // Both can change while the app is in the background.
    LifecycleResumeEffect(context) {
        canMove = ValueAnimator.areAnimatorsEnabled() && !context.getSystemService(PowerManager::class.java).isPowerSaveMode
        onPauseOrDispose {}
    }
    val guide: (@Composable () -> Unit)? = if (!showGuide) null else { { BatteryGuide(Samsung.isThisPhone, context::openBatterySettings, viewModel::closeGuide) } }
    snapshot?.let { GalleryScreen(it, canMove, guide, onOpen) }
}

@Composable
fun GalleryScreen(snapshot: WidgetSnapshot, canMove: Boolean = false, guide: (@Composable () -> Unit)? = null, onOpen: (WidgetKind, Preset) -> Unit) {
    var only by rememberSaveable { mutableStateOf<WidgetKind?>(null) }
    // First one of each kind, in different looks. A chosen kind shows every look it has.
    val cards = only?.let { kind -> Preset.entries.filter { it.suits(kind) }.map { kind to it } } ?: FIRST_LOOKS.toList()
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { insets ->
        CardGrid(insets) {
            item(key = "title", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.padding(top = 24.dp)) {
                    ScreenTitle(stringResource(R.string.gallery_title))
                    guide?.invoke()
                    TehranNow(snapshot, canMove, Modifier.padding(top = 12.dp))
                    Choice(
                        listOf(null) + WidgetKind.entries, only,
                        { stringResource(it?.label ?: R.string.filter_all) }, { only = it }, Modifier.padding(top = 8.dp),
                    )
                }
            }
            items(cards, key = { (kind, preset) -> "$kind $preset" }, contentType = { DesignCardType }) { (kind, preset) ->
                DesignCard(preset.design(kind), snapshot, preset.title, stringResource(kind.label), { onOpen(kind, preset) }, Modifier.animateItem())
            }
        }
    }
}

/** Shown once, when Android often kept the app from running. */
@Composable
fun BatteryGuide(isSamsung: Boolean, onOpen: () -> Unit, onClose: () -> Unit) {
    Surface(Modifier.fillMaxWidth().padding(top = 12.dp), PixelCorners(), MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)) {
            Text(stringResource(R.string.guide_title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.guide_body), Modifier.padding(top = 4.dp))
            Text(stringResource(if (isSamsung) R.string.battery_samsung else R.string.battery_other), Modifier.padding(top = 8.dp))
            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onOpen) { Text(stringResource(if (isSamsung) R.string.battery_open_samsung else R.string.battery_open)) }
                TextButton(onClose) { Text(stringResource(R.string.guide_close)) }
            }
        }
    }
}

private val FIRST_LOOKS = mapOf(
    WidgetKind.SCENE to Preset.EVERY_DAY,
    WidgetKind.WEATHER to Preset.AZADI,
    WidgetKind.CLOCK to Preset.NIGHT_DRIVE,
    WidgetKind.HOURLY to Preset.GOLDEN_HOUR,
    WidgetKind.DAILY to Preset.FIRST_LIGHT,
    WidgetKind.ANALOG to Preset.TURQUOISE,
    WidgetKind.DATE to Preset.POSTCARD,
    WidgetKind.WORLD to Preset.BRIDGE_LIGHTS,
    WidgetKind.AIR to Preset.FRESH_SNOW,
    WidgetKind.SUN to Preset.DUSK,
)

/** Tells grids that all their widget cards can be reused for one another. */
object DesignCardType

@Composable
fun CardGrid(insets: PaddingValues, content: LazyGridScope.() -> Unit) = LazyVerticalGrid(
    columns = GridCells.Adaptive(160.dp),
    modifier = Modifier.fillMaxSize().consumeWindowInsets(insets),
    contentPadding = PaddingValues(
        start = 16.dp + insets.calculateStartPadding(LayoutDirection.Ltr),
        top = insets.calculateTopPadding(),
        end = 16.dp + insets.calculateEndPadding(LayoutDirection.Ltr),
        bottom = 24.dp + insets.calculateBottomPadding(),
    ),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    content = content,
)

/** A widget drawn for the width of the card, never scaled, so its pixels stay sharp. */
@Composable
fun DesignCard(
    design: WidgetDesign,
    snapshot: WidgetSnapshot,
    title: String,
    detail: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp,
    menu: (@Composable () -> Unit)? = null,
) {
    Column(modifier.clip(PixelCorners()).clickable(role = Role.Button, onClick = onClick)) {
        BoxWithConstraints {
            if (design.background == Background.Transparent || design.opacity < 100) Wallpaper(LocalIsDark.current, Modifier.matchParentSize().clip(PixelCorners()))
            WidgetPreview(design, snapshot, DpSize(maxWidth, height), stringResource(R.string.preview_of, title))
        }
        Row(Modifier.padding(start = 4.dp, top = 8.dp, bottom = 4.dp)) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.labelLarge)
                Text(detail, Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            menu?.invoke()
        }
    }
}
