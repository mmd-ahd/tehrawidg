package app.tehrawidg.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.IconStyle
import app.tehrawidg.domain.design.Preset
import app.tehrawidg.domain.design.SceneView
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import kotlinx.coroutines.test.runTest
import org.junit.Test

/** A picture of every widget at every size, of every preset, and of every place. */
class WidgetGalleryTest : WidgetTest() {
    @Test
    fun `the forecast, air and sun widgets at every size`() = runTest {
        for (kind in listOf(WidgetKind.HOURLY, WidgetKind.DAILY, WidgetKind.AIR, WidgetKind.SUN)) picture(kind)
    }

    @Test
    fun `the clock, date and scene widgets at every size`() = runTest {
        for (kind in listOf(WidgetKind.ANALOG, WidgetKind.WORLD, WidgetKind.DATE, WidgetKind.SCENE)) picture(kind)
    }

    private suspend fun picture(kind: WidgetKind) {
        for ((name, size) in sizes + ("tiny" to tiny)) {
            val time = if (name == "large") "21:07" else "12:00"
            view(widget(kind), at(time).fresh(), size).withClock(at(time).now).capture("${kind.name.lowercase()}_$name")
        }
    }

    @Test
    fun `every place on a wide and a small widget`() = runTest {
        for (place in SceneView.entries.filter { it.landmark != null }) for ((name, size) in listOf("wide" to medium, "small" to small)) {
            val design = WidgetDesign(WidgetKind.WEATHER, Background.Scene(view = place))
            view(widget(WidgetKind.WEATHER), at("12:00").fresh(), size, design = design).capture("place_${place.name.lowercase()}_$name")
        }
    }

    @Test
    fun `every preset`() = runTest {
        for (preset in Preset.entries) for (kind in listOf(WidgetKind.WEATHER, WidgetKind.CLOCK)) {
            view(widget(kind), at("12:00").fresh(), DpSize(250.dp, 150.dp), design = preset.design(kind)).withClock(at("12:00").now)
                .capture("preset_${preset.name.lowercase()}_${kind.name.lowercase()}")
        }
    }

    /** On a plain background the lists have the whole widget, and symbols come in three styles. */
    @Test
    fun `forecasts and dials without a scene`() = runTest {
        for ((kind, preset, style) in listOf(
            Triple(WidgetKind.HOURLY, Preset.TURQUOISE, IconStyle.OUTLINE),
            Triple(WidgetKind.DAILY, Preset.FRESH_SNOW, IconStyle.FILLED),
            Triple(WidgetKind.AIR, Preset.MARBLE, IconStyle.PIXEL),
            Triple(WidgetKind.SUN, Preset.DUSK, IconStyle.PIXEL),
            Triple(WidgetKind.ANALOG, Preset.TAXI_STAND, IconStyle.PIXEL),
            Triple(WidgetKind.WORLD, Preset.POMEGRANATE, IconStyle.PIXEL),
            Triple(WidgetKind.DATE, Preset.INK_WELL, IconStyle.PIXEL),
        )) {
            view(widget(kind), at("12:00").fresh(), medium, design = preset.design(kind).copy(icons = style)).withClock(at("12:00").now)
                .capture("plain_${kind.name.lowercase()}")
        }
    }
}
