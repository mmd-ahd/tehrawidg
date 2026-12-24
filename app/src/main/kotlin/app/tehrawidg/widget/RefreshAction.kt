package app.tehrawidg.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback

/** A tap that asks for new weather. The download runs as a job, because a tap may only take a few seconds. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) =
        WidgetEntryPoint.of(context).scheduler.refreshNow()
}
