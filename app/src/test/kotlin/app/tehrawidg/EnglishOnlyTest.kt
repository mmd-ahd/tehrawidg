package app.tehrawidg

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "fa-rIR-ldrtl-night")
class EnglishOnlyTest {
    private val phone = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `a Persian phone still gets Latin digits and left-to-right layout`() {
        assertEquals("Updated ۵ min ago", phone.getString(R.string.updated_minutes, 5))
        val app = phone.inEnglish()
        assertEquals("Updated 5 min ago", app.getString(R.string.updated_minutes, 5))
        assertEquals("Updated 0 days ago", app.resources.getQuantityString(R.plurals.updated_days, 0, 0))
        assertEquals(View.LAYOUT_DIRECTION_LTR, app.resources.configuration.layoutDirection)
    }

    @Test
    fun `the rest of the phone's settings still apply`() {
        assertEquals(phone.getColor(R.color.window_background), phone.inEnglish().getColor(R.color.window_background))
        assertEquals(phone.resources.configuration.uiMode, phone.inEnglish().resources.configuration.uiMode)
    }
}
