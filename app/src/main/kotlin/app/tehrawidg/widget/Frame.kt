package app.tehrawidg.widget

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.AlarmClock
import android.widget.RemoteViews
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.size
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import app.tehrawidg.MainActivity
import app.tehrawidg.R
import app.tehrawidg.domain.Spot
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.Corners
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.TapAction
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.render.Sheet
import app.tehrawidg.render.Tone
import kotlin.math.roundToInt

private const val SHADOW_DP = 4
private const val SHADOW_ALPHA = 110

/** The room for text on one widget. */
class Room(val area: TextArea, val plate: TextArea?) {
    /** Where rows of text or a dial go when there is no heading. */
    val sheet get() = plate ?: area

    /**
     * A heading and the rows below it. On a scene the heading stands in the sky and the rows on a plate. Everywhere else
     * they share the whole widget, and the heading takes [heading] dp of it.
     */
    fun halves(heading: Float): Pair<TextArea, TextArea> = if (plate != null) area to plate else area.split(heading)
}

/**
 * Shadow, background and border of a widget, with [content] on top in the room the background leaves for text.
 * [sheet] adds a plate for rows of text or a dial to a scene.
 */
@Composable
fun Frame(
    renderer: BackdropRenderer,
    snapshot: WidgetSnapshot,
    design: WidgetDesign,
    light: Spot,
    description: String?,
    sheet: Sheet? = null,
    content: (Room) -> RemoteViews,
) {
    val context = LocalContext.current
    val metrics = context.resources.displayMetrics
    val shadow = if (design.shadow) SHADOW_DP else 0
    val size = LocalSize.current.let { DpSize(it.width - shadow.dp, it.height - shadow.dp) }
    val scene = (design.background as? Background.Scene)?.let { snapshot.scene(it, light) }
    val isPreview = LocalIsPreview.current
    val backdrop = remember(size, design.background, design.text, design.opacity, design.corners, scene, sheet) {
        renderer.draw(
            design = design,
            widthPx = (size.width.value * metrics.density).roundToInt(),
            heightPx = (size.height.value * metrics.density).roundToInt(),
            density = metrics.density,
            scene = scene,
            sheet = sheet,
            isPreview = isPreview,
        )
    }

    var root = GlanceModifier.fillMaxSize()
    action(context, design.tap)?.let { root = root.clickable(it) }
    if (description != null) root = root.semantics { contentDescription = description }
    Box(root) {
        if (design.shadow) {
            Box(GlanceModifier.fillMaxSize().padding(start = shadow.dp, top = shadow.dp)) {
                Layer(design.corners.fill, Tone.Fixed(Swatch.INK.color), SHADOW_ALPHA)
            }
        }
        Box(GlanceModifier.fillMaxSize().padding(end = shadow.dp, bottom = shadow.dp)) {
            Box(GlanceModifier.fillMaxSize().appWidgetBackground().rounded(design.corners)) {
                val alpha = design.opacity * 255 / 100
                if (backdrop.bitmap != null) {
                    val picture = RemoteViews(context.packageName, if (isPreview && scene == null) R.layout.widget_fill_preview else R.layout.widget_scene)
                    picture.setImageViewBitmap(R.id.scene, backdrop.bitmap)
                    picture.setInt(R.id.scene, "setImageAlpha", alpha)
                    AndroidRemoteViews(picture, GlanceModifier.fillMaxSize())
                } else if (backdrop.fill != null) {
                    Layer(design.corners.fill, backdrop.fill, alpha)
                }
                design.border.shape(design.corners)?.let { Layer(it, Tone.Fixed(design.borderColor), 255) }
                val area = TextArea.of(context, design, backdrop, size, isScene = scene != null)
                val text = content(Room(area, TextArea.onPlate(context, design, backdrop, size)))
                // In a preview the text stays with the picture, whatever room the launcher gives them.
                if (isPreview && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    Box(GlanceModifier.fillMaxSize(), Alignment.Center) { AndroidRemoteViews(text, GlanceModifier.size(size.width, size.height)) }
                } else {
                    AndroidRemoteViews(text, GlanceModifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun Layer(@DrawableRes shape: Int, tone: Tone, alpha: Int) {
    val context = LocalContext.current
    val layer = RemoteViews(context.packageName, R.layout.widget_layer)
    layer.setImageViewResource(R.id.scene, shape)
    layer.setTone(context, R.id.scene, "setColorFilter", tone)
    layer.setInt(R.id.scene, "setImageAlpha", alpha)
    AndroidRemoteViews(layer, GlanceModifier.fillMaxSize())
}

/** A following tone is looked up by the launcher, so it changes with the wallpaper without an update from the app. */
fun RemoteViews.setTone(context: Context, id: Int, method: String, tone: Tone) = when (tone) {
    is Tone.Fixed -> setInt(id, method, tone.color)
    is Tone.Following ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setColor(id, method, tone.color) else setInt(id, method, context.getColor(tone.color))
}

/** Phones before Android 12 can't round a widget. There the corners are part of the picture. */
private fun GlanceModifier.rounded(corners: Corners): GlanceModifier = when {
    Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> this
    corners.dp == null -> cornerRadius(R.dimen.widget_radius)
    else -> cornerRadius(corners.dp.dp)
}

private val Corners.fill: Int
    get() = when (this) {
        Corners.SYSTEM -> R.drawable.fill_system
        Corners.SQUARE -> R.drawable.fill_square
        Corners.R8 -> R.drawable.fill_r8
        Corners.R16 -> R.drawable.fill_r16
        Corners.R24 -> R.drawable.fill_r24
        Corners.R32 -> R.drawable.fill_r32
    }

private fun Border.shape(corners: Corners): Int? = when (this) {
    Border.NONE -> null
    Border.THIN -> when (corners) {
        Corners.SYSTEM -> R.drawable.border_thin_system
        Corners.SQUARE -> R.drawable.border_thin_square
        Corners.R8 -> R.drawable.border_thin_r8
        Corners.R16 -> R.drawable.border_thin_r16
        Corners.R24 -> R.drawable.border_thin_r24
        Corners.R32 -> R.drawable.border_thin_r32
    }
    Border.THICK -> when (corners) {
        Corners.SYSTEM -> R.drawable.border_thick_system
        Corners.SQUARE -> R.drawable.border_thick_square
        Corners.R8 -> R.drawable.border_thick_r8
        Corners.R16 -> R.drawable.border_thick_r16
        Corners.R24 -> R.drawable.border_thick_r24
        Corners.R32 -> R.drawable.border_thick_r32
    }
}

/** Opens this app instead when the chosen one is gone, so a tap never does nothing by mistake. */
private fun action(context: Context, tap: TapAction): Action? {
    val intent = when (tap) {
        TapAction.Nothing -> return null
        TapAction.Refresh -> return actionRunCallback<RefreshAction>()
        TapAction.OpenApp -> null
        TapAction.Alarms -> alarms(context)
        is TapAction.OtherApp -> context.packageManager.getLaunchIntentForPackage(tap.packageName)
    } ?: return actionStartActivity<MainActivity>()
    return actionStartActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

/** Names the clock app, because Glance adds an address of its own to the intent and then no app would match it. */
internal fun alarms(context: Context): Intent? {
    val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)
    val clock = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull()?.activityInfo ?: return null
    // Some clock apps only let apps with a permission in. Their normal screen is open to all.
    val allowed = clock.permission == null || context.checkSelfPermission(clock.permission) == PackageManager.PERMISSION_GRANTED
    return if (allowed) intent.setClassName(clock.packageName, clock.name) else context.packageManager.getLaunchIntentForPackage(clock.packageName)
}
