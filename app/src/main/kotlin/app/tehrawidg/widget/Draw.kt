package app.tehrawidg.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer

val WidgetKind.widget: TehraWidget get() = WIDGETS.getValue(receiver)

/** Builds the views a launcher would get for a widget of this [size]. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class) // Glance's only way to draw a widget outside the home screen.
suspend fun WidgetDesign.draw(context: Context, snapshot: WidgetSnapshot, size: DpSize, renderer: BackdropRenderer, isPreview: Boolean = false): RemoteViews =
    GlanceRemoteViews().compose(context, size) {
        CompositionLocalProvider(LocalIsPreview provides isPreview) { kind.widget.Content(snapshot, this@draw, renderer) }
    }.remoteViews

/** The size a placed widget has when the phone is held upright. Null if the launcher hasn't said. */
fun AppWidgetManager.placedSize(widgetId: Int): DpSize? {
    val options = getAppWidgetOptions(widgetId) ?: return null
    val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
    val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
    return if (width > 0 && height > 0) DpSize(width.dp, height.dp) else null
}
