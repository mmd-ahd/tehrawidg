package app.tehrawidg

import android.app.Application
import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.widget.WidgetUpdater
import app.tehrawidg.work.RefreshScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class TehraApp : Application(), Configuration.Provider {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var scope: CoroutineScope
    @Inject lateinit var places: PlacesRepository
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var scheduler: RefreshScheduler
    @Inject lateinit var weather: WeatherRepository
    @Inject lateinit var designs: DesignRepository
    @Inject lateinit var widgets: WidgetUpdater

    private var shownTextSize: Pair<Float, Int>? = null

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inEnglish())

    @OptIn(FlowPreview::class) // debounce
    override fun onCreate() {
        super.onCreate()
        shownTextSize = resources.configuration.let { it.fontScale to it.densityDpi }
        scope.launch { places.addTehranOnFirstRun() }
        scope.launch { widgets.publishPreviews() }
        scope.launch { designs.cleanUpPhotos() }
        scope.launch {
            settings.settings.map { it.refreshEvery }.distinctUntilChanged().collect(scheduler::sync)
        }
        // While the app runs, a change made in it shows up on the home screen at once.
        scope.launch {
            combine(places.places, weather.weather, settings.settings, ::Triple).drop(1).debounce(500).collect { widgets.updateIfChanged() }
        }
    }

    /** Android tells a running app at once. Otherwise the next update brings the new text size. */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val textSize = newConfig.fontScale to newConfig.densityDpi
        if (textSize != shownTextSize) scope.launch { widgets.updateAll() }
        shownTextSize = textSize
    }
}
