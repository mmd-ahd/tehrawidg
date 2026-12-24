package app.tehrawidg.work

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
class RefreshWorkTest {
    @Test
    fun `nothing runs in the background without a widget`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WorkManagerTestInitHelper.initializeTestWorkManager(context)
        val workManager = WorkManager.getInstance(context)
        assertEquals(0, context.getSystemService(AppWidgetManager::class.java).installedProviders.size)
        RefreshScheduler(context, workManager).sync(Duration.ofMinutes(60))
        assertEquals(emptyList<Any>(), workManager.getWorkInfosForUniqueWork(RefreshScheduler.WORK_NAME).get())
    }
}
