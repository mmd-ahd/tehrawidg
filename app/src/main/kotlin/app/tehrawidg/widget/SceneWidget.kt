package app.tehrawidg.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Paint
import android.os.Build
import android.util.Log
import android.util.TypedValue
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import app.tehrawidg.MainActivity
import app.tehrawidg.R
import app.tehrawidg.domain.Spot
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.dayPart
import app.tehrawidg.domain.moonAge
import app.tehrawidg.inEnglish
import app.tehrawidg.render.SceneRenderer
import kotlinx.coroutines.flow.first
import java.time.LocalTime
import kotlin.math.roundToInt

/** True in the launcher's widget picker, which doesn't tell the app how much room it gives a preview. */
private val LocalIsPreview = staticCompositionLocalOf { false }

/** A widget made of a scene with text in its calm corner. */
abstract class SceneWidget : GlanceAppWidget() {
    /** The scene is drawn for the exact size, because pixel art must never be resized afterwards. */
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(DpSize(180.dp, 180.dp), DpSize(340.dp, 180.dp)))

    /** The time of day in the launcher's widget picker. */
    protected open val previewTime: LocalTime = LocalTime.NOON

    @Composable
    abstract fun Content(snapshot: WidgetSnapshot, renderer: SceneRenderer)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = WidgetEntryPoint.of(context)
        app.scheduler.ensureRunning()
        val first = app.updater.snapshots.first()
        provideContent {
            val snapshot by app.updater.snapshots.collectAsState(first)
            LaunchedEffect(snapshot) { app.updater.scheduleNextChange(snapshot) }
            Content(snapshot, app.renderer)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val snapshot = previewSnapshot(previewTime)
        provideContent {
            CompositionLocalProvider(LocalIsPreview provides true) { Content(snapshot, WidgetEntryPoint.of(context).renderer) }
        }
    }

    /** Keeps a drawing problem from leaving a broken widget behind. Tapping it opens the app, as always. */
    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        Log.e("TehraWidg", "Could not draw widget $appWidgetId", throwable)
        val message = RemoteViews(context.packageName, R.layout.widget_error)
        message.setTextViewText(R.id.message, context.inEnglish().getString(R.string.widget_error))
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, message)
    }
}

/**
 * What the text can use, in dp. Text sizes are given in dp too and already include the user's font size.
 *
 * The text is made of plain RemoteViews, because Glance's layouts turn around on a Persian or Arabic phone.
 */
class TextArea(
    val width: Float,
    val height: Float,
    /** The wider strip at the top of tall widgets, or null. It is part of [height]. */
    val headline: DpSize?,
    private val color: Int,
    private val widgetWidth: Float,
    private val context: Context,
) {
    private val fontScale = context.resources.configuration.fontScale
    private val density = context.resources.displayMetrics.density

    /** 12 sp grows with the area and the user's font size, but never past what [lines] lines leave room for. */
    fun lineSize(lines: Int, within: Float = height): Float =
        minOf(BASE * fontScale * (height / COMFORTABLE).coerceIn(1f, 1.4f), within / lines / LINE_HEIGHT)

    /** [size], or the largest smaller size at which every one of [texts] fits in [within] without being shortened. */
    fun fit(size: Float, texts: List<String>, within: Float = width): Float {
        val widest = texts.maxOfOrNull { widthOf(it, 1f) } ?: return size
        return if (widest * size <= within) size else within / widest
    }

    /** Measured with the system font, a little generously because medium weight is wider. */
    fun widthOf(text: String, size: Float): Float = Paint().apply { textSize = 100f }.measureText(text) / 100f * size * 1.04f

    /** Lines, rows and clocks below each other, no wider than [room]. */
    fun text(vararg parts: RemoteViews?, room: Float = width): RemoteViews =
        group(R.layout.widget_text, parts, left = PADDING, top = TOP, right = (widgetWidth - PADDING - room).coerceAtLeast(0f))

    fun column(vararg parts: RemoteViews?, left: Float = 0f): RemoteViews = group(R.layout.widget_column, parts, left)

    fun row(vararg parts: RemoteViews?): RemoteViews = group(R.layout.widget_row, parts)

    fun line(text: String, size: Float, bold: Boolean = false): RemoteViews =
        styled(if (bold) R.layout.widget_line_bold else R.layout.widget_line, size).apply { setTextViewText(R.id.line, text) }

    /** The phone's time. The launcher keeps it running and picks the digits of the phone's language. */
    fun clock(size: Float): RemoteViews = styled(R.layout.widget_clock, size)

    private fun styled(layout: Int, size: Float) = RemoteViews(context.packageName, layout).apply {
        setTextColor(R.id.line, color)
        setTextViewTextSize(R.id.line, TypedValue.COMPLEX_UNIT_DIP, size)
    }

    private fun group(layout: Int, parts: Array<out RemoteViews?>, left: Float = 0f, top: Float = 0f, right: Float = 0f) =
        RemoteViews(context.packageName, layout).apply {
            setViewPadding(R.id.content, px(left), px(top), px(right), 0)
            removeAllViews(R.id.content) // The launcher reuses the views of the last update.
            parts.filterNotNull().forEach { addView(R.id.content, it) }
        }

    private fun px(dp: Float) = (dp * density).roundToInt()

    companion object {
        /** Height of a line of the system font as a share of its size, with a little to spare. */
        const val LINE_HEIGHT = 1.36f
        const val COMFORTABLE = 74f
        const val PADDING = 12f
        const val TOP = 8f
        private const val BASE = 12f
    }
}

/** Fills the widget with the scene for [light] and lays [content] over the area kept free for text. */
@Composable
fun Scene(
    renderer: SceneRenderer,
    snapshot: WidgetSnapshot,
    light: Spot,
    description: String?,
    content: (TextArea) -> RemoteViews,
) {
    val context = LocalContext.current
    val size = LocalSize.current
    val metrics = context.resources.displayMetrics
    val part = light.dayPart(snapshot.now)
    // One step of the drawn moon is about a day, so a new picture isn't needed more often.
    val moon = (moonAge(snapshot.now) * 30).roundToInt() / 30.0
    val image = remember(size, part, moon) {
        renderer.render(
            widthPx = (size.width.value * metrics.density).roundToInt(),
            heightPx = (size.height.value * metrics.density).roundToInt(),
            density = metrics.density,
            part = part,
            moonAge = moon.mod(1.0),
        )
    }
    var root = GlanceModifier.fillMaxSize().appWidgetBackground().clickable(actionStartActivity<MainActivity>())
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) root = root.cornerRadius(android.R.dimen.system_app_widget_background_radius)
    if (description != null) root = root.semantics { contentDescription = description }
    Box(root) {
        val picture = RemoteViews(context.packageName, if (LocalIsPreview.current) R.layout.widget_scene_preview else R.layout.widget_scene)
        picture.setImageViewBitmap(R.id.scene, image.bitmap)
        AndroidRemoteViews(picture, GlanceModifier.fillMaxSize())
        val area = TextArea(
            width = image.textRight / metrics.density - TextArea.PADDING,
            height = image.textBottom / metrics.density - TextArea.TOP,
            headline = DpSize(
                width = (image.headlineRight / metrics.density - TextArea.PADDING).dp,
                height = (image.headlineBottom / metrics.density - TextArea.TOP).dp,
            ).takeIf { it.height > 40.dp },
            color = image.textColor,
            widgetWidth = size.width.value,
            context = context,
        )
        AndroidRemoteViews(content(area), GlanceModifier.fillMaxSize())
    }
}
