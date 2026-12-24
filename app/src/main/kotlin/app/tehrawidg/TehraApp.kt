package app.tehrawidg

import android.app.Application
import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.work.RefreshScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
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

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun attachBaseContext(base: Context) = super.attachBaseContext(base.inEnglish())

    override fun onCreate() {
        super.onCreate()
        scope.launch { places.addTehranOnFirstRun() }
        scope.launch {
            settings.settings.map { it.refreshEvery }.distinctUntilChanged().collect(scheduler::sync)
        }
    }
}
