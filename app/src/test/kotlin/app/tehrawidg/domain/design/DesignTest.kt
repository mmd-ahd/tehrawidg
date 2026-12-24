package app.tehrawidg.domain.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class DesignTest {
    private val everything = WidgetDesign(
        kind = WidgetKind.CLOCK,
        background = Background.Gradient(Swatch.ANAR.color, Swatch.PLUM.color),
        text = TextColor.Custom(Swatch.LAMP.color),
        face = Face.MONO,
        textSize = TextSize.LARGE,
        bold = true,
        layout = listOf(Slot(Element.JALALI), Slot(Element.TIME), Slot(Element.GREGORIAN, visible = false)),
        align = Align.CENTER,
        vertical = Vertical.BOTTOM,
        padding = 20,
        corners = Corners.R16,
        border = Border.THICK,
        borderColor = Swatch.TAXI.color,
        shadow = true,
        opacity = 60,
        hours = Hours.H24,
        tap = TapAction.OtherApp("org.example.calendar"),
    )
    private val all = Preset.entries.flatMap { preset -> WidgetKind.entries.filter(preset::suits).map(preset::design) }

    @Test
    fun `a design survives being stored`() {
        for (design in all + everything) assertEquals(design, DesignFile.decode(DesignFile.encode(design)))
    }

    /** The exact text of an old file, so a renamed property or option can't break designs people have. */
    @Test
    fun `reads a file of the first version`() {
        val file = """{"tehrawidg":1,"name":"Night clock","design":{"kind":"clock","background":{"type":"scene","light":"night"},
            "text":{"type":"custom","color":-5715},"face":"pixel","textSize":"large","bold":true,
            "layout":[{"element":"jalali","visible":true},{"element":"time","visible":true},{"element":"gregorian","visible":false}],
            "align":"center","vertical":"bottom","padding":16,"corners":"r24","border":"thin","borderColor":-590027,"shadow":true,
            "opacity":80,"unit":"celsius","hours":"h24","placeId":null,"tap":{"type":"refresh"}}}"""
        val import = DesignFile.import(file) { true } as DesignFile.Import.Ok
        assertEquals("Night clock", import.name)
        val expected = WidgetDesign(
            WidgetKind.CLOCK, Background.Scene(SceneLight.NIGHT), TextColor.Custom(-5715), Face.PIXEL, TextSize.LARGE, true,
            listOf(Slot(Element.JALALI), Slot(Element.TIME), Slot(Element.GREGORIAN, false)), Align.CENTER, Vertical.BOTTOM, 16,
            Corners.R24, Border.THIN, -590027, true, 80, UnitChoice.CELSIUS, Hours.H24, tap = TapAction.Refresh,
        )
        assertEquals(expected, import.design)
    }

    @Test
    fun `an exported design comes back the same`() {
        val import = DesignFile.import(DesignFile.export("Mine", everything)) { true }
        assertEquals(DesignFile.Import.Ok("Mine", everything, lostPhoto = false), import)
    }

    @Test
    fun `export leaves out what only belongs to this phone`() {
        val text = DesignFile.export("Photo", WidgetDesign(WidgetKind.WEATHER, Background.Photo("secret.jpg"), placeId = "geonames:112931"))
        assertFalse(text, "secret" in text || "112931" in text)
        val import = DesignFile.import(text) { true } as DesignFile.Import.Ok
        assertTrue(import.lostPhoto)
        assertEquals(Background.Scene(), import.design.background)
    }

    @Test
    fun `an app that is not installed is not opened`() {
        val import = DesignFile.import(DesignFile.export("Mine", everything)) { false } as DesignFile.Import.Ok
        assertEquals(TapAction.OpenApp, import.design.tap)
    }

    @Test
    fun `other files are refused, newer ones by name`() {
        val good = DesignFile.export("Mine", everything)
        assertEquals(DesignFile.Import.Newer, DesignFile.import(good.replace("\"tehrawidg\": 2", "\"tehrawidg\": 3")) { true })
        val others = listOf("", "hello", "[]", "{}", "null", "{\"tehrawidg\":\"x\"}", "{\"tehrawidg\":1}", good.dropLast(20), good.replace("clock", "toaster"))
        for (other in others) assertEquals(other, DesignFile.Import.NotADesign, DesignFile.import(other) { true })
    }

    @Test
    fun `a damaged design is repaired`() {
        val broken = everything.copy(
            layout = listOf(Slot(Element.TEMPERATURE), Slot(Element.TIME, visible = false), Slot(Element.TIME)),
            padding = 900, opacity = -4, borderColor = 0x00FF0000, background = Background.Solid(0x11223344),
        )
        val fixed = DesignFile.decode(DesignFile.encode(broken))!!
        assertEquals(listOf(Slot(Element.TIME), Slot(Element.JALALI, false), Slot(Element.GREGORIAN, false)), fixed.layout)
        assertEquals(28 to 20, fixed.padding to fixed.opacity)
        assertEquals(0xFFFF0000.toInt(), fixed.borderColor)
        assertEquals(Background.Solid(0xFF223344.toInt()), fixed.background)
    }

    @Test
    fun `the age of the weather and the time can't be hidden`() {
        for (kind in WidgetKind.entries) {
            val hidden = WidgetDesign(kind).let { d -> d.copy(layout = d.layout.map { it.copy(visible = false) }) }.repaired()
            val left = hidden.layout.filter { it.visible }.map { it.element }
            when (kind) {
                WidgetKind.WEATHER, WidgetKind.HOURLY, WidgetKind.DAILY -> assertEquals(listOf(Element.AGE), left)
                WidgetKind.AIR -> assertEquals(listOf(Element.AQI, Element.AGE), left)
                WidgetKind.CLOCK, WidgetKind.ANALOG, WidgetKind.WORLD -> assertEquals(listOf(Element.TIME), left)
                WidgetKind.DATE, WidgetKind.SUN -> assertEquals("$kind keeps one line", 1, left.size)
                WidgetKind.SCENE -> assertEquals("a scene can be just a picture", emptyList<Element>(), left)
            }
        }
    }

    @Test
    fun `a world clock has two to four cities, each once`() {
        val clock = WidgetDesign(WidgetKind.WORLD)
        assertEquals("Tehran", clock.cities.first().name)
        assertTrue(clock.cities.size in 2..4)
        val twice = clock.copy(cities = List(9) { clock.cities.first() }).repaired().cities
        assertEquals(twice, twice.distinct())
        assertTrue("$twice", twice.size in 2..4)
        assertTrue(clock.copy(cities = emptyList()).repaired().cities.size in 2..4)
        assertTrue("a zone this phone doesn't know", clock.copy(cities = clock.cities.map { it.copy(zoneId = "Mars/Base") }).repaired().cities.all { it.zone != null })
        assertEquals(emptyList<City>(), WidgetDesign(WidgetKind.CLOCK).copy(cities = clock.cities).repaired().cities)
    }

    @Test
    fun `a scene widget always has a scene`() {
        assertEquals(Background.Scene(), WidgetDesign(WidgetKind.SCENE, Background.Solid(1)).repaired().background)
        repeat(300) { assertTrue(WidgetDesign(WidgetKind.SCENE).surprise(Random(it)).background is Background.Scene) }
    }

    @Test
    fun `undo and redo`() {
        val start = History(1)
        assertEquals(start, start.undo().redo().change(1))
        val history = start.change(2).change(3)
        assertEquals(2, history.undo().current)
        assertEquals(1, history.undo().undo().undo().current)
        assertEquals(3, history.undo().undo().redo().redo().redo().current)
        assertFalse("a new change drops what was undone", history.undo().change(9).canRedo)
        val dragged = start.change(5).change(6, merge = true).change(7, merge = true)
        assertEquals("a dragged slider is one step", 1, dragged.undo().current)
        val long = (2..200).fold(start) { h, i -> h.change(i) }
        assertEquals(150, generateSequence(long) { h -> h.undo().takeIf { h.canUndo } }.last().current)
    }

    @Test
    fun `contrast follows WCAG`() {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        assertEquals(21.0, Contrast.of(white, black), 0.01)
        assertEquals(4.54, Contrast.of(0xFF767676.toInt(), white), 0.01)
        assertEquals("a readable colour is left alone", Swatch.TILE_DEEP.color, Contrast.readable(Swatch.TILE_DEEP.color, listOf(white), black, white))
        val fixed = Contrast.readable(Swatch.TAXI.color, listOf(white), black, white)!!
        assertTrue(Contrast.of(fixed, white) >= Contrast.AA)
        assertNull("nothing is readable on both", Contrast.readable(Swatch.TAXI.color, listOf(white, black, 0xFF777777.toInt()), black, white))
    }

    @Test
    fun `every surprise can be read and keeps what the widget does`() {
        val before = everything.copy(kind = WidgetKind.WEATHER, layout = WidgetDesign(WidgetKind.WEATHER).layout.reversed(), placeId = "x")
        repeat(2_000) { seed ->
            val design = before.surprise(Random(seed))
            val behind = design.background.colors()
            if (behind.isNotEmpty()) {
                val text = (design.text as? TextColor.Custom)?.let { listOf(it.color) } ?: listOf(Swatch.INK.color, Swatch.SNOW.color)
                assertTrue("seed $seed: $design", text.maxOf { Contrast.worst(it, behind) } >= Contrast.AA)
            }
            val content = { d: WidgetDesign -> listOf(d.kind, d.layout, d.unit, d.hours, d.placeId, d.tap) }
            assertEquals(content(before), content(design))
        }
    }

    @Test
    fun `there are enough presets and no two look the same`() {
        assertTrue(Preset.entries.size >= 12)
        for (kind in WidgetKind.entries) assertEquals(Preset.entries.size, Preset.entries.map { it.design(kind) }.toSet().size)
        assertTrue(Preset.entries.filter { it.suits(WidgetKind.SCENE) }.all { it.design(WidgetKind.SCENE).background is Background.Scene })
        val places = Preset.entries.mapNotNull { (it.design(WidgetKind.CLOCK).background as? Background.Scene)?.view }
        assertEquals("every place has a preset", SceneView.entries.toSet(), places.toSet())
        for (design in all) assertNotNull(DesignFile.decode(DesignFile.encode(design)))
    }

    @Test
    fun `the swatches are the palette of the art`() {
        val palette = Regex("\"([a-z_]+)\",\\s*\"#([0-9A-Fa-f]{6})\"").findAll(File("../art/app/palette.json").readText())
            .associate { it.groupValues[1].uppercase() to (0xFF000000.toInt() or it.groupValues[2].toInt(16)) }
        assertEquals(palette, Swatch.entries.associate { it.name to it.color })
    }
}
