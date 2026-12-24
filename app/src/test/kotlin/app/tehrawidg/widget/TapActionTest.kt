package app.tehrawidg.widget

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.provider.AlarmClock
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TapActionTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `alarms open a named clock app, which an extra address on the intent can't break`() {
        val clock = ComponentName("org.example.clock", "org.example.clock.Alarms")
        shadowOf(context.packageManager).run {
            addActivityIfNotPresent(clock)
            addIntentFilterForActivity(clock, IntentFilter(AlarmClock.ACTION_SHOW_ALARMS).apply { addCategory(Intent.CATEGORY_DEFAULT) })
        }
        assertEquals(clock, alarms(context)!!.component)
    }

    @Test
    fun `without a clock app there is nothing to open`() = assertNull(alarms(context))
}
