package app.tehrawidg.work

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.tehrawidg.settingsStore
import app.tehrawidg.widget.ClockWidgetReceiver
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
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

    private fun states() = workManager.getWorkInfosForUniqueWork(RefreshScheduler.WORK_NAME).get().map { it.state }

    @Test
    fun `nothing runs in the background without a widget`() = runTest {
        val scheduler = RefreshScheduler(context, workManager, settingsStore(folder, backgroundScope))
        scheduler.sync(Duration.ofMinutes(60))
        scheduler.ensureRunning()
        assertEquals(emptyList<Any>(), states())
    }

    @Test
    fun `placing a widget starts one refresh job, however often it is drawn`() = runTest {
        shadowOf(widgets).setAllowedToBindAppWidgets(true)
        assertTrue(widgets.bindAppWidgetIdIfAllowed(1, ComponentName(context, ClockWidgetReceiver::class.java)))
        val scheduler = RefreshScheduler(context, workManager, settingsStore(folder, backgroundScope))
        repeat(3) { scheduler.ensureRunning() }
        assertEquals(listOf(WorkInfo.State.ENQUEUED), states())
        scheduler.stopIfUnused()
        assertEquals("still placed", listOf(WorkInfo.State.ENQUEUED), states())
    }
}
