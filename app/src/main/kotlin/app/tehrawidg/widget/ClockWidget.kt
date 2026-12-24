package app.tehrawidg.widget

import androidx.compose.runtime.Composable
import app.tehrawidg.domain.JalaliDate
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.render.SceneRenderer
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The phone's time, run by the launcher itself, so it is right even when the app isn't running. */
class ClockWidget : SceneWidget() {
    override val previewTime: LocalTime = LocalTime.of(16, 50)

    @Composable
    override fun Content(snapshot: WidgetSnapshot, renderer: SceneRenderer) {
        val dates = listOf(JalaliDate.of(snapshot.today).toString(), snapshot.today.format(GREGORIAN))
        // No description for the whole widget: TalkBack then reads the live clock and the dates themselves.
        Scene(renderer, snapshot, snapshot.clockLight, description = null) { area ->
            val lines = when {
                area.height >= TextArea.COMFORTABLE -> 2
                area.height >= ONE_DATE_FROM -> 1
                else -> 0
            }
            val line = if (lines == 0) 0f else area.fit(area.lineSize(lines, within = area.height * 0.45f), dates)
            val room = area.headline?.width?.value ?: area.width
            val height = area.headline?.height?.value ?: (area.height - lines * line * TextArea.LINE_HEIGHT)
            val clock = area.fit(size = height / CLOCK_HEIGHT, texts = WIDEST_TIMES, within = room)
            area.text(area.clock(clock), *dates.take(lines).mapIndexed { i, date -> area.line(date, line, bold = i == 0) }.toTypedArray(), room = room)
        }
    }

    private companion object {
        const val ONE_DATE_FROM = 50f

        /** Height of the clock as a share of its text size. It has no space above and below for accents. */
        const val CLOCK_HEIGHT = 1.2f

        /** The launcher uses the digits of the phone's language: Latin, Persian or Arabic. */
        val WIDEST_TIMES = listOf("00:00", "۰۰:۰۰", "۲۳:۵۶", "٠٠:٠٠", "٢٣:٥٦")
        val GREGORIAN: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    }
}
