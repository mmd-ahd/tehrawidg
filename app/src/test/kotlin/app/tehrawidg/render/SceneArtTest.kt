package app.tehrawidg.render

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.DayPart
import app.tehrawidg.domain.Holiday
import app.tehrawidg.domain.SceneMoment
import app.tehrawidg.domain.SceneWeather
import app.tehrawidg.domain.Season
import app.tehrawidg.domain.design.Contrast
import app.tehrawidg.domain.design.IconStyle
import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.Swatch
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

@RunWith(AndroidJUnit4::class)
class SceneArtTest {
    private val assets = ApplicationProvider.getApplicationContext<android.content.Context>().assets
    private fun pixels(bytes: ByteArray): Pixels {
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        return Pixels(bitmap.width, bitmap.height).also { bitmap.getPixels(it.argb, 0, it.width, 0, 0, it.width, it.height) }
    }
    private fun text(name: String) = assets.open(name).bufferedReader().readText()
    private val art = SceneArt(text("palette.json"), text("scenes.json")) { pixels(assets.open("sprites/$it.png").readBytes()) }

    /** The pictures come from tools/compose.py by way of tools/export_app.py. */
    @Test
    fun `draws the same pixels as the art tools`() {
        val files = File("src/test/resources/scenes").listFiles()!!
        assertEquals(2 * 16 * Landmark.entries.size, files.size)
        for (file in files) {
            val (scene, part, width, top, moon) = file.nameWithoutExtension.split("-")
            val (weather, season, holiday) = file.nameWithoutExtension.split("-").takeLast(3).map(String::uppercase)
            val moment = SceneMoment(
                DayPart.valueOf(part.uppercase()), SceneWeather.valueOf(weather), Season.valueOf(season),
                Holiday.entries.firstOrNull { it.name == holiday }, moon.toDoubleOrNull(),
            )
            assertArrayEquals(file.name, pixels(file.readBytes()).argb, art.compose(scene, moment, width.toInt(), top.toInt()).argb)
        }
    }

    /** Moments that show everything that moves: clouds, rain, snow, dust, fog, stars, lightning and the taxi with its lights. */
    @Test
    fun `a moving scene moves, and starts and ends without a jump`() {
        for (place in Landmark.entries) for ((i, weather) in SceneWeather.entries.withIndex()) {
            val moment = SceneMoment(if (i % 2 == 0) DayPart.NIGHT else DayPart.DAY, weather, moonAge = 0.5)
            // On a clear night only stars twinkle, each one twice a minute.
            val isStarry = weather == SceneWeather.CLEAR && moment.part == DayPart.NIGHT
            val frames = (if (isStarry) 0..300 step 5 else 0..40 step 8).map { art.frame(place.key, moment, 164, it) }
            for (frame in frames) assertEquals(164 to 80, frame.width to frame.height)
            // Smog hides the stars and stands still.
            val moving = isStarry || weather !in setOf(SceneWeather.CLEAR, SceneWeather.SMOG)
            if (moving) assertTrue("$place $weather", frames.any { !it.argb.contentEquals(frames[0].argb) })
        }
        // One step apart, only a small part of the picture is different.
        val rain = SceneMoment(DayPart.DAY, SceneWeather.RAIN)
        val (a, b) = listOf(500, 501).map { art.frame("azadi", rain, 160, it) }
        assertTrue(a.argb.indices.count { a.argb[it] != b.argb[it] } < a.argb.size / 10)
        // The first picture is the still one, except where that keeps room for text.
        val clear = SceneMoment(DayPart.DAY)
        val still = art.compose("azadi", clear, 160, 0)
        val first = art.frame("azadi", clear, 160, 0)
        for (y in 45 until 80) for (x in 0 until 160) assertEquals(still[x, y], first[x, y])
    }

    @Test
    fun `enlarging keeps every pixel a clean block`() {
        val scene = art.compose("azadi", SceneMoment(DayPart.DAY), 160, 0)
        val bitmap = scene.toBitmap(scale = 5, cornerSteps = 3)
        assertEquals(800, bitmap.width)
        assertEquals(400, bitmap.height)
        assertEquals("corner is cut", 0, Color.alpha(bitmap.getPixel(0, 0)))
        for (y in 0 until 80) for (x in 5 until 155) {
            for ((dx, dy) in listOf(0 to 0, 4 to 0, 0 to 4, 4 to 4, 2 to 2)) {
                assertEquals(scene[x, y], bitmap.getPixel(x * 5 + dx, y * 5 + dy))
            }
        }
    }

    /**
     * Grid sizes from phones, folded and unfolded foldables and tablets, in dp, at common densities. Each one meets
     * every place, and over all of them every kind of light, weather and season.
     */
    @Test
    fun `text is readable and memory stays low at every size, place, time and weather`() {
        val renderer = SceneRenderer(ApplicationProvider.getApplicationContext())
        val sizes = listOf(110 to 110, 146 to 176, 160 to 160, 183 to 212, 250 to 110, 276 to 220, 338 to 176, 376 to 212, 376 to 430, 640 to 300, 800 to 200)
        var turn = 0
        for (density in listOf(2f, 2.625f, 3f, 3.5f)) for ((w, h) in sizes) for (place in Landmark.entries) {
            val i = turn++
            val moment = SceneMoment(
                DayPart.entries[i % 4], SceneWeather.entries[i / 4 % 9], Season.entries[i / 3 % 4], if (i % 5 == 0) Holiday.entries[i / 5 % 2] else null, 0.5,
            )
            val name = "$place, $w x $h dp, density $density, $moment"
            val wide = (w * density).toInt()
            val high = (h * density).toInt()
            val sheet = listOf(null, Sheet.LIST, null, Sheet.DISC)[i / 2 % 4]
            val image = renderer.render(wide, high, density, place, moment, sheet, cornerDp = null)
            assertTrue("$name covers the widget", image.bitmap.width >= wide && image.bitmap.height >= high)
            for ((what, colors) in listOfNotNull("text" to image.behindText, image.plate?.let { "$sheet" to it.colors })) {
                val contrast = listOf(Swatch.INK, Swatch.SNOW).maxOf { Contrast.worst(it.color, colors) }
                assertTrue("$name, $what: contrast $contrast", contrast >= 4.5)
            }
            // Android 17 allows 6 bytes per screen pixel for all sizes together. Portrait and landscape make two.
            assertTrue("$name: ${image.bitmap.allocationByteCount} bytes", image.bitmap.allocationByteCount <= 2.6 * wide * high)
        }
    }

    @Test
    fun `pixels are about the same size in a small and a wide widget`() {
        for (place in Landmark.entries) {
            val small = SceneFit.of(place, 480, 556, 2.625f)
            val wide = SceneFit.of(place, 987, 556, 2.625f)
            assertEquals("${place.key}_small", small.scene)
            assertEquals(place.key, wide.scene)
            assertTrue(abs(small.scale - wide.scale) <= 1)
        }
    }

    @Test
    fun `every symbol has a drawing in every style`() {
        val symbols = SymbolRenderer(ApplicationProvider.getApplicationContext(), art::sprite)
        for (symbol in Symbol.entries) for (style in IconStyle.entries) {
            val bitmap = symbols.draw(symbol, style, 48, Swatch.INK.color, edge = null, onLight = true)
            assertTrue("$symbol $style", (0 until bitmap.height).any { y -> (0 until bitmap.width).any { x -> Color.alpha(bitmap.getPixel(x, y)) > 200 } })
        }
        for (condition in Condition.entries) for (day in listOf(true, false)) Symbol.of(condition, day)
    }
}
