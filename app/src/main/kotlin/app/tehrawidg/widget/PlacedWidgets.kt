package app.tehrawidg.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.domain.design.WidgetKind
import java.io.File

/** The app's widgets on any home screen of this phone, by kind. Empty on devices without widget support. */
fun Context.placedWidgets(): Map<WidgetKind, List<Int>> {
    val manager: AppWidgetManager = getSystemService(AppWidgetManager::class.java) ?: return emptyMap()
    return WidgetKind.entries.associateWith { manager.getAppWidgetIds(ComponentName(this, it.receiver)).toList() }.filterValues { it.isNotEmpty() }
}

/** Knows this phone by an empty file that backups leave out. */
class ThisPhone(private val context: Context) : DesignRepository.Phone {
    private val mark get() = File(context.noBackupFilesDir, "this-phone")
    override val isKnown get() = mark.exists()

    override fun remember() {
        mark.createNewFile()
    }

    override fun widgetIds() = context.placedWidgets().values.flatten().toSet()
}
