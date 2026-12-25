package app.tehrawidg.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.data.settings.WakeLog
import app.tehrawidg.widget.placedWidgets
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.Duration
import javax.inject.Inject

/** Background refresh runs only while at least one widget is placed. The app refreshes by itself when opened. */
class RefreshScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val workManager: WorkManager,
    private val settings: SettingsStore,
    private val wakes: WakeLog,
) {
    /** Applies a changed interval. */
    fun sync(refreshEvery: Duration) {
        if (hasWidgets()) enqueue(refreshEvery, ExistingPeriodicWorkPolicy.UPDATE) else workManager.cancelUniqueWork(WORK_NAME)
    }

    /** Starts refreshing when the first widget is placed. The first run follows at once if there is a connection. */
    suspend fun ensureRunning() {
        if (hasWidgets()) enqueue(settings.settings.first().refreshEvery, ExistingPeriodicWorkPolicy.KEEP)
    }

    /** For a tap on a widget. Taps while a refresh is waiting or running are ignored. */
    fun refreshNow() {
        val request = OneTimeWorkRequestBuilder<RefreshWorker>()
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .setInputData(workDataOf(RefreshWorker.FORCE to true))
            .build()
        workManager.enqueueUniqueWork(REFRESH_NOW, ExistingWorkPolicy.KEEP, request)
    }

    suspend fun stopIfUnused() {
        if (hasWidgets()) return
        workManager.cancelUniqueWork(WORK_NAME)
        wakes.forget()
    }

    /** Notes that Android let the app run. */
    suspend fun recordWake() {
        if (hasWidgets()) wakes.record() else wakes.forget()
    }

    private fun enqueue(refreshEvery: Duration, policy: ExistingPeriodicWorkPolicy) {
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(refreshEvery)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    private fun hasWidgets() = context.placedWidgets().isNotEmpty()

    companion object {
        const val WORK_NAME = "refresh-weather"
        const val REFRESH_NOW = "refresh-weather-now"
    }
}
