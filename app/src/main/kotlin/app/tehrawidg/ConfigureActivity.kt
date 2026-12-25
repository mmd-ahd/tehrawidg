package app.tehrawidg

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer
import app.tehrawidg.ui.common.LocalPreviews
import app.tehrawidg.ui.common.Previews
import app.tehrawidg.ui.editor.EditorKey
import app.tehrawidg.ui.editor.EditorRoute
import app.tehrawidg.ui.theme.ChosenTheme
import app.tehrawidg.widget.receiver
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * The editor, opened by the launcher for one placed widget. Before Android 12 the launcher also opens it while a widget is
 * being added, and leaves the widget out if the result isn't OK.
 */
@AndroidEntryPoint
class ConfigureActivity : ComponentActivity() {
    @Inject lateinit var renderer: BackdropRenderer
    @Inject lateinit var settings: SettingsStore

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(newBase)
        applyOverrideConfiguration(englishOverride())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        setResult(Activity.RESULT_CANCELED, result)
        // Any app can start this activity, so the ID has to belong to one of our widgets.
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider?.takeIf { it.packageName == packageName }
        val kind = WidgetKind.entries.firstOrNull { it.receiver.name == provider?.className }
        if (kind == null) return finish()

        enableEdgeToEdge()
        val previews = Previews(renderer)
        setContent {
            CompositionLocalProvider(LocalPreviews provides previews) {
                ChosenTheme(settings) {
                    EditorRoute(EditorKey(kind, widgetId = widgetId), onClose = ::finish, onWidgetSaved = {
                        setResult(Activity.RESULT_OK, result)
                        finish()
                    })
                }
            }
        }
    }
}
