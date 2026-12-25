package app.tehrawidg.work

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.tehrawidg.Noon
import app.tehrawidg.data.settings.SettingsStore
import app.tehrawidg.data.settings.WakeLog
import app.tehrawidg.domain.Wake
import app.tehrawidg.domain.WakeHistory
import app.tehrawidg.preferences
import app.tehrawidg.widget.ClockWidgetReceiver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class RefreshWorkTest {
    @get:Rule val folder = TemporaryFolder()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val widgets = context.getSystemService(AppWidgetManager::class.java)
    private val workManager by lazy { WorkManager.getInstance(context) }

    @Before
    fun setUp() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    private fun scheduler(scope: CoroutineScope) = preferences(folder, scope).let {
        wakes = WakeLog(it) { wake }
        RefreshScheduler(context, workManager, SettingsStore(it), wakes)
    }

    private lateinit var wakes: WakeLog
    private var wake = Wake(Noon, boot = 1, running = Duration.ZERO, awake = Duration.ZERO)

    private fun states() = workManager.getWorkInfosForUniqueWork(RefreshScheduler.WORK_NAME).get().map { it.state }

    @Test
    fun `nothing runs in the background without a widget`() = runTest {
        val scheduler = scheduler(backgroundScope)
        scheduler.sync(Duration.ofMinutes(60))
        scheduler.ensureRunning()
        assertEquals(emptyList<Any>(), states())
    }

    @Test
    fun `placing a widget starts one refresh job, however often it is drawn`() = runTest {
        shadowOf(widgets).setAllowedToBindAppWidgets(true)
        assertTrue(widgets.bindAppWidgetIdIfAllowed(1, ComponentName(context, ClockWidgetReceiver::class.java)))
        val scheduler = scheduler(backgroundScope)
        repeat(3) { scheduler.ensureRunning() }
        assertEquals(listOf(WorkInfo.State.ENQUEUED), states())
        scheduler.stopIfUnused()
        assertEquals("still placed", listOf(WorkInfo.State.ENQUEUED), states())
    }

    /** Four days without a run, with the phone in use for ten hours: what a sleeping app on a Galaxy phone looks like. */
    private fun sleep() {
        val days = Duration.ofDays(4)
        wake = wake.copy(at = wake.at + days, running = wake.running + days, awake = wake.awake + Duration.ofHours(10))
    }

    @Test
    fun `the guide appears once the app was kept asleep, and never again after it is closed`() = runTest {
        shadowOf(widgets).setAllowedToBindAppWidgets(true)
        assertTrue(widgets.bindAppWidgetIdIfAllowed(1, ComponentName(context, ClockWidgetReceiver::class.java)))
        val scheduler = scheduler(backgroundScope)
        scheduler.recordWake()
        assertFalse(wakes.showGuide.first())
        sleep()
        scheduler.recordWake()
        assertTrue(wakes.showGuide.first())
        assertEquals(2, wakes.history.first().late.size)
        wakes.closeGuide()
        sleep()
        scheduler.recordWake()
        assertFalse(wakes.showGuide.first())
    }

    @Test
    fun `time without a widget is never late`() = runTest {
        val scheduler = scheduler(backgroundScope)
        scheduler.recordWake()
        sleep()
        scheduler.recordWake()
        assertEquals(WakeHistory(), wakes.history.first())
    }
}
