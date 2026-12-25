package app.tehrawidg.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.domain.shownBy
import app.tehrawidg.widget.WidgetUpdater
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class RefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted parameters: WorkerParameters,
    private val places: PlacesRepository,
    private val weather: WeatherRepository,
    private val designs: DesignRepository,
    private val scheduler: RefreshScheduler,
    private val widgets: WidgetUpdater,
) : CoroutineWorker(context, parameters) {

    /** Retries only what a retry can fix soon. Otherwise the next period is early enough. */
    override suspend fun doWork(): Result {
        scheduler.recordWake()
        // Other places are refreshed when the app is opened. That saves battery and calls to the free service.
        val shown = places.places.first().shownBy(designs.placed.first().values)
        val problem = weather.refresh(shown, force = inputData.getBoolean(FORCE, false))
        widgets.updateAll()
        return when (problem) {
            Reason.OFFLINE, Reason.SERVICE_DOWN -> if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.success()
            Reason.RATE_LIMITED, Reason.BAD_DATA, null -> Result.success()
        }
    }

    companion object {
        /** Also refreshes weather that is still recent. */
        const val FORCE = "force"
        private const val MAX_RETRIES = 2
    }
}
