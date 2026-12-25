package app.tehrawidg.work

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker.Result
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
import app.tehrawidg.FakeClock
import app.tehrawidg.FakeWeatherProvider
import app.tehrawidg.Isfahan
import app.tehrawidg.Noon
import app.tehrawidg.data.DesignRepository
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.data.PlacesRepository
import app.tehrawidg.data.WeatherRepository
import app.tehrawidg.data.db.TehraDatabase
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.data.settings.WakeLog
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.Wake
import app.tehrawidg.domain.WeatherException
import app.tehrawidg.domain.WeatherException.Reason
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.preferences
import app.tehrawidg.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

/** The job Android starts in the background, with everything real but the weather service. */
@RunWith(RobolectricTestRunner::class)
class RefreshWorkerTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val clock = FakeClock()
    private val provider = FakeWeatherProvider(clock)
    private val database = Room.inMemoryDatabaseBuilder(context, TehraDatabase::class.java).build()
    private val store by lazy { preferences(folder, scope) }
    private val settings by lazy { SettingsStore(store) }
    private val places by lazy { PlacesRepository(database.places(), database.weather(), settings) }
    private val weather by lazy { WeatherRepository(provider, database.weather(), places, settings, clock) }
    private val designs = DesignRepository(database.designs(), PhotoStore(context, clock), clock)

    @Before
    fun setUp() = runBlocking {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        places.addTehranOnFirstRun()
    }

    @After
    fun tearDown() {
        scope.cancel()
        database.close()
    }

    private fun run(attempt: Int = 0, force: Boolean = false): Result = runBlocking {
        val scheduler = RefreshScheduler(context, WorkManager.getInstance(context), settings, WakeLog(store) { Wake(Noon, 1, Duration.ZERO, Duration.ZERO) })
        val widgets = WidgetUpdater(context, places, weather, designs, settings, clock)
        TestListenableWorkerBuilder<RefreshWorker>(context, workDataOf(RefreshWorker.FORCE to force), runAttemptCount = attempt)
            .setWorkerFactory(object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters) =
                    RefreshWorker(appContext, workerParameters, places, weather, designs, scheduler, widgets)
            }).build().doWork()
    }

    @Test
    fun `new weather is stored, and only a tap repeats the download`() = runBlocking {
        assertEquals(Result.success(), run())
        assertNotNull(weather.weather.first().getValue(Place.Tehran.id).forecast)
        run()
        assertEquals(1, provider.forecastCalls)
        clock += Duration.ofMinutes(5)
        run(force = true)
        assertEquals(2, provider.forecastCalls)
    }

    @Test
    fun `it tries again soon when offline, but not for ever`() {
        provider.forecastFailure = WeatherException(Reason.OFFLINE)
        assertEquals(listOf(Result.retry(), Result.retry(), Result.success()), List(3) { run(it) })
    }

    @Test
    fun `after a limit it waits for the next period`() {
        provider.forecastFailure = WeatherException(Reason.RATE_LIMITED, Duration.ofHours(1))
        assertEquals(Result.success(), run())
        assertEquals(Result.success(), run())
        assertEquals("nothing is sent before the limit opens", 1, provider.forecastCalls)
    }

    @Test
    fun `places that no widget shows cost no downloads`() = runBlocking {
        places.add(Isfahan)
        designs.place(1, WidgetDesign(WidgetKind.WEATHER))
        run()
        assertEquals(setOf(Place.Tehran.id), weather.weather.first().keys)
    }
}
