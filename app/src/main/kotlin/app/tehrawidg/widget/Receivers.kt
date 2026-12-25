package app.tehrawidg.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.domain.design.DesignFile
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.work.RefreshScheduler
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    val updater: WidgetUpdater
    val renderer: BackdropRenderer
    val designs: DesignRepository
    val scheduler: RefreshScheduler
    val scope: CoroutineScope

    companion object {
        fun of(context: Context): WidgetEntryPoint =
            EntryPointAccessors.fromApplication(context.applicationContext, WidgetEntryPoint::class.java)
    }
}

/** Every kind of widget in the app. */
val WIDGETS: Map<Class<out TehraWidgetReceiver>, TehraWidget> = mapOf(
    WeatherWidgetReceiver::class.java to WeatherWidget(),
    ClockWidgetReceiver::class.java to ClockWidget(),
    HourlyWidgetReceiver::class.java to HourlyWidget(),
    DailyWidgetReceiver::class.java to DailyWidget(),
    AnalogWidgetReceiver::class.java to AnalogWidget(),
    WorldWidgetReceiver::class.java to WorldWidget(),
    DateWidgetReceiver::class.java to DateWidget(),
    AirWidgetReceiver::class.java to AirWidget(),
    SunWidgetReceiver::class.java to SunWidget(),
    SceneWidgetReceiver::class.java to SceneWidget(),
)

class WeatherWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = WeatherWidget()
}

class ClockWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = ClockWidget()
}

class HourlyWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = HourlyWidget()
}

class DailyWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = DailyWidget()
}

class AnalogWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = AnalogWidget()
}

class WorldWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = WorldWidget()
}

class DateWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = DateWidget()
}

class AirWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = AirWidget()
}

class SunWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = SunWidget()
}

class SceneWidgetReceiver : TehraWidgetReceiver() {
    override val glanceAppWidget = SceneWidget()
}

abstract class TehraWidgetReceiver : GlanceAppWidgetReceiver() {
    abstract override val glanceAppWidget: GlanceAppWidget

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        inBackground(context) { it.designs.forget(appWidgetIds.toSet()) }
    }

    /** On a new phone the launcher gives restored widgets new IDs. Their designs move along. */
    override fun onRestored(context: Context, oldWidgetIds: IntArray, newWidgetIds: IntArray) {
        super.onRestored(context, oldWidgetIds, newWidgetIds)
        inBackground(context) {
            it.designs.move(oldWidgetIds.zip(newWidgetIds.toList()).toMap())
            it.updater.updateAll()
        }
    }

    /** The last widget of this kind is gone. Stops the background refresh unless another kind is still placed. */
    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        inBackground(context) { it.scheduler.stopIfUnused() }
    }
}

/** Redraws the widgets when the light or the date changes, or when the phone's clock, zone or language does. */
class WidgetEventReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        inBackground(context) {
            it.scheduler.recordWake()
            it.updater.updateAll()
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

/** Lets a broadcast finish its work after [BroadcastReceiver.onReceive] has returned. */
private fun BroadcastReceiver.inBackground(context: Context, work: suspend (WidgetEntryPoint) -> Unit) {
    val app = WidgetEntryPoint.of(context)
    // Null when the receiver is called directly instead of through a broadcast.
    val pending: BroadcastReceiver.PendingResult? = goAsync()
    app.scope.launch {
        try {
            work(app)
        } finally {
            pending?.finish()
        }
    }
}

/** Gives a widget the design it was added with. The launcher sends this once the user has placed it. */
class WidgetPinnedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val design = intent.getStringExtra(EXTRA_DESIGN)?.let(DesignFile::decode) ?: return
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
        inBackground(context) {
            // Some launchers open the editor first. What was saved there is newer.
            if (widgetId !in it.designs.placed.first()) it.designs.place(widgetId, design)
            val replaced = intent.getIntExtra(EXTRA_REPLACES, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (replaced != AppWidgetManager.INVALID_APPWIDGET_ID) it.designs.forget(setOf(replaced))
            it.updater.updateAll()
        }
    }

    companion object {
        const val EXTRA_DESIGN = "app.tehrawidg.DESIGN"

        /** The ID of a lost widget that the new one stands for. */
        const val EXTRA_REPLACES = "app.tehrawidg.REPLACES"
    }
}

/** The receiver Android knows a kind of widget by. */
val WidgetKind.receiver: Class<out TehraWidgetReceiver>
    get() = when (this) {
        WidgetKind.WEATHER -> WeatherWidgetReceiver::class.java
        WidgetKind.CLOCK -> ClockWidgetReceiver::class.java
        WidgetKind.HOURLY -> HourlyWidgetReceiver::class.java
        WidgetKind.DAILY -> DailyWidgetReceiver::class.java
        WidgetKind.ANALOG -> AnalogWidgetReceiver::class.java
        WidgetKind.WORLD -> WorldWidgetReceiver::class.java
        WidgetKind.DATE -> DateWidgetReceiver::class.java
        WidgetKind.AIR -> AirWidgetReceiver::class.java
        WidgetKind.SUN -> SunWidgetReceiver::class.java
        WidgetKind.SCENE -> SceneWidgetReceiver::class.java
    }
