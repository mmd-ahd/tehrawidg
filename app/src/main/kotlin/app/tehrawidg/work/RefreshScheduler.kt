package app.tehrawidg.work

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Duration
import javax.inject.Inject

/** Background refresh runs only while at least one widget is placed. The app refreshes by itself when opened. */
class RefreshScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val workManager: WorkManager,
) {
    fun sync(refreshEvery: Duration) {
        if (!hasWidgets()) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<RefreshWorker>(refreshEvery)
            .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
            .build()
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    private fun hasWidgets(): Boolean {
        // Null on devices without widget support.
        val widgets: AppWidgetManager = context.getSystemService(AppWidgetManager::class.java) ?: return false
        return widgets.getInstalledProvidersForPackage(context.packageName, null)
            .any { widgets.getAppWidgetIds(it.provider).isNotEmpty() }
    }

    companion object {
        const val WORK_NAME = "refresh-weather"
    }
}
