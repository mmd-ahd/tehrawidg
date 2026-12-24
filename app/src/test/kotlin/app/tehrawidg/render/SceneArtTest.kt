package app.tehrawidg.render

import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.tehrawidg.domain.DayPart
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
        assertEquals(32, files.size)
        for (file in files) {
            val (scene, part, width, top, moon) = file.nameWithoutExtension.split("-")
            val drawn = art.compose(scene, DayPart.valueOf(part.uppercase()), width.toInt(), top.toInt(), moon.toDouble())
            assertArrayEquals(file.name, pixels(file.readBytes()).argb, drawn.argb)
        }
    }

    @Test
    fun `enlarging keeps every pixel a clean block`() {
        val scene = art.compose("azadi", DayPart.DAY, 160, 0, 0.5)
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

    /** Grid sizes from phones, folded and unfolded foldables and tablets, in dp, at common densities. */
    @Test
    fun `text is readable and memory stays low at every size and time`() {
        val renderer = SceneRenderer(ApplicationProvider.getApplicationContext())
        val sizes = listOf(110 to 110, 146 to 176, 160 to 160, 183 to 212, 250 to 110, 276 to 220, 338 to 176, 376 to 212, 376 to 430, 640 to 300, 800 to 200)
        for (density in listOf(2f, 2.625f, 3f, 3.5f)) for ((w, h) in sizes) for (part in DayPart.entries) {
            val name = "$w x $h dp, density $density, $part"
            val wide = (w * density).toInt()
            val high = (h * density).toInt()
            val image = renderer.render(wide, high, density, part, 0.5, systemRoundsCorners = true)
            assertTrue("$name covers the widget", image.bitmap.width >= wide && image.bitmap.height >= high)
            val fit = SceneFit.of(wide, high, density)
            val bleed = SceneRenderer.BLEED
            val scene = art.compose(fit.scene, part, fit.columns + 2 * bleed, fit.extraTop + bleed, 0.5)
            val contrast = SceneRenderer.worstContrast(
                image.textColor, scene, bleed, art.textSpace(fit.scene, fit.columns, fit.extraTop),
            )
            assertTrue("$name: contrast $contrast", contrast >= 4.5)
            // Android 17 allows 6 bytes per screen pixel for all sizes together. Portrait and landscape make two.
            assertTrue("$name: ${image.bitmap.allocationByteCount} bytes", image.bitmap.allocationByteCount <= 2.6 * wide * high)
        }
    }

    @Test
    fun `pixels are about the same size in a small and a wide widget`() {
        val small = SceneFit.of(480, 556, 2.625f)
        val wide = SceneFit.of(987, 556, 2.625f)
        assertEquals("azadi_square", small.scene)
        assertEquals("azadi", wide.scene)
        assertTrue(abs(small.scale - wide.scale) <= 1)
    }
}
