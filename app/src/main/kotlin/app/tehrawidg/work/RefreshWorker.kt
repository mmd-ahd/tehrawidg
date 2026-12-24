package app.tehrawidg.work

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.domain.WeatherException.Reason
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
    private val widgets: WidgetUpdater,
) : CoroutineWorker(context, parameters) {

    /** Retries only what a retry can fix soon. Otherwise the next period is early enough. */
    override suspend fun doWork(): Result {
        val problem = weather.refresh(places.places.first(), force = inputData.getBoolean(FORCE, false))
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
