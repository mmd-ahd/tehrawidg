package app.tehrawidg.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import app.tehrawidg.render.SceneRenderer
import app.tehrawidg.work.RefreshScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    val updater: WidgetUpdater
    val renderer: SceneRenderer
    val scheduler: RefreshScheduler
    val scope: CoroutineScope

    companion object {
        fun of(context: Context): WidgetEntryPoint =
            EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
    }
}

/** Every kind of widget in the app. */
val WIDGETS: Map<Class<out SceneWidgetReceiver>, SceneWidget> = mapOf(
    WeatherWidgetReceiver::class.java to WeatherWidget(),
    ClockWidgetReceiver::class.java to ClockWidget(),
)

class WeatherWidgetReceiver : SceneWidgetReceiver() {
    override val glanceAppWidget = WeatherWidget()
}

class ClockWidgetReceiver : SceneWidgetReceiver() {
    override val glanceAppWidget = ClockWidget()
}

abstract class SceneWidgetReceiver : GlanceAppWidgetReceiver() {
    abstract override val glanceAppWidget: GlanceAppWidget

    /** The last widget of this kind is gone. Stops the background refresh unless another kind is still placed. */
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetEntryPoint.of(context).scheduler.stopIfUnused()
    }
}

/** Redraws the widgets when the light or the date changes, or when the phone's clock, zone or language does. */
class WidgetEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        val entryPoint = WidgetEntryPoint.of(context)
        val pending = goAsync()
        entryPoint.scope.launch {
            try {
                entryPoint.updater.updateAll()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_CHANGE = "app.tehrawidg.WIDGET_CHANGE"
        private val ACTIONS = setOf(
            ACTION_CHANGE,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_LOCALE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
