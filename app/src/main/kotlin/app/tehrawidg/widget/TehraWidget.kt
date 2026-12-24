package app.tehrawidg.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import app.tehrawidg.R
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.inEnglish
import app.tehrawidg.render.BackdropRenderer
import kotlinx.coroutines.flow.first
import java.time.LocalTime

/** True in the launcher's widget picker, which doesn't tell the app how much room it gives a preview. */
val LocalIsPreview = staticCompositionLocalOf { false }

/** What every widget has in common: a design of its own, live data and a frame. */
abstract class TehraWidget(val kind: WidgetKind) : GlanceAppWidget() {
    /** Backgrounds are drawn for the exact size, because pixel art must never be resized afterwards. */
    override val sizeMode = SizeMode.Exact
    override val previewSizeMode = SizeMode.Responsive(setOf(SQUARE, WIDE))

    /** The time of day in the launcher's widget picker. */
    protected open val previewTime: LocalTime = LocalTime.NOON

    /** The editor and the home screen both draw widgets with this, so they always look the same. */
    @Composable
    fun Content(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) =
        Show(snapshot.forDesign(design), design, renderer)

    /** [snapshot] already has the design's own place and unit. */
    @Composable
    protected abstract fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer)

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = WidgetEntryPoint.of(context)
        app.scheduler.ensureRunning()
        val widgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val first = app.updater.snapshots.first()
        provideContent {
            val snapshot by app.updater.snapshots.collectAsState(first)
            LaunchedEffect(snapshot) { app.updater.scheduleNextChange(snapshot) }
            Content(snapshot, snapshot.designs[widgetId] ?: WidgetDesign(kind), app.renderer)
        }
    }

    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val snapshot = previewSnapshot(previewTime)
        provideContent {
            CompositionLocalProvider(LocalIsPreview provides true) {
                Content(snapshot, WidgetDesign(kind), WidgetEntryPoint.of(context).renderer)
            }
        }
    }

    /** Keeps a drawing problem from leaving a broken widget behind. */
    override fun onCompositionError(context: Context, glanceId: GlanceId, appWidgetId: Int, throwable: Throwable) {
        Log.e("TehraWidg", "Could not draw widget $appWidgetId", throwable)
        val message = RemoteViews(context.packageName, R.layout.widget_error)
        message.setTextViewText(R.id.message, context.inEnglish().getString(R.string.widget_error))
        AppWidgetManager.getInstance(context).updateAppWidget(appWidgetId, message)
    }

    companion object {
        /** Previews of two by two and four by two cells, a little smaller than most launchers show them. */
        val SQUARE = DpSize(180.dp, 180.dp)
        val WIDE = DpSize(340.dp, 180.dp)
    }
}
