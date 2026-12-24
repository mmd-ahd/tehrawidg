package app.tehrawidg.widget

import androidx.compose.runtime.Composable
import app.tehrawidg.domain.JalaliDate
import app.tehrawidg.domain.WidgetSnapshot
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.render.BackdropRenderer
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The phone's time, run by the launcher itself, so it is right even when the app isn't running. */
class ClockWidget : TehraWidget(WidgetKind.CLOCK) {
    override val previewTime: LocalTime = LocalTime.of(16, 50)

    @Composable
    override fun Show(snapshot: WidgetSnapshot, design: WidgetDesign, renderer: BackdropRenderer) {
        // No description for the whole widget: TalkBack then reads the live clock and the dates themselves.
        Frame(renderer, snapshot, design, snapshot.clockLight, description = null) { room ->
            val area = room.area
            // Dates are dropped from the end when there is no room.
            val lines = when {
                area.height >= TextArea.COMFORTABLE -> 2
                area.height >= ONE_DATE_FROM -> 1
                else -> 0
            }
            val dates = design.layout.filter { it.visible && it.element != Element.TIME }.map { it.element }.take(lines)
            val shown = design.layout.map { it.element }.filter { it == Element.TIME || it in dates }
            val words = dates.associateWith {
                if (it == Element.JALALI) JalaliDate.of(snapshot.today).toString() else snapshot.today.format(GREGORIAN)
            }
            val line = if (words.isEmpty()) 0f
            else area.fit(area.lineSize(lines, within = area.height * 0.45f), words.values.toList())
            val top = area.headline.takeIf { shown.first() == Element.TIME }
            val wide = top?.width?.value ?: area.width
            val height = top?.height?.value ?: (area.height - words.size * line * TextArea.LINE_HEIGHT)
            val clock = area.fitClock(size = height / TextArea.CLOCK_HEIGHT * minOf(1f, area.factor), within = wide)
            area.text(
                parts = shown.map { if (it == Element.TIME) area.clock(clock) else area.line(words.getValue(it), line, bold = it == dates.first()) },
                room = wide,
            )
        }
    }

    private companion object {
        const val ONE_DATE_FROM = 50f
        val GREGORIAN: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    }
}
