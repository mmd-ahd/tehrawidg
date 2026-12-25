package app.tehrawidg.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.DesignFile
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/** Asks the launcher to place a widget with a design that is already chosen. */
@Singleton
class WidgetPinner @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val renderer: BackdropRenderer,
) {
    /** The design of the last request, for launchers that open the editor before they report the new widget. */
    var requested: WidgetDesign? = null
        private set

    private val requests = AtomicInteger()

    /**
     * Android shows its own dialog next. Returns false if this launcher can't add widgets on request. A lost widget that
     * the new one [replaces] is forgotten once it is placed.
     */
    suspend fun pin(design: WidgetDesign, snapshot: WidgetSnapshot, replaces: Int? = null): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        if (!manager.isRequestPinAppWidgetSupported) return false
        val intent = Intent(context, WidgetPinnedReceiver::class.java)
            .putExtra(WidgetPinnedReceiver.EXTRA_DESIGN, DesignFile.encode(design))
            .putExtra(WidgetPinnedReceiver.EXTRA_REPLACES, replaces ?: AppWidgetManager.INVALID_APPWIDGET_ID)
        // Mutable, because Android adds the widget's ID. It names its receiver, so it can't be sent anywhere else.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val placed = PendingIntent.getBroadcast(
            context, requests.incrementAndGet(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_ONE_SHOT or mutable,
        )
        val preview = design.draw(context, snapshot, if (design.kind == WidgetKind.ANALOG) TehraWidget.SQUARE else TehraWidget.WIDE, renderer, isPreview = true)
        requested = design
        return manager.requestPinAppWidget(
            ComponentName(context, design.kind.receiver),
            Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview) },
            placed,
        )
    }
}
