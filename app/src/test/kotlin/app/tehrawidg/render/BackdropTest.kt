package app.tehrawidg.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.set
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.tehrawidg.FakeClock
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.domain.DayPart
import app.tehrawidg.domain.SceneMoment
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Contrast
import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.PixelSize
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.TextColor
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
class BackdropTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val photos = PhotoStore(context, FakeClock())
    private val renderer = BackdropRenderer(context, SceneRenderer(context), photos)

    private fun draw(design: WidgetDesign) = renderer.draw(design, 600, 400, 2f, Landmark.AZADI to SceneMoment(DayPart.DAY, moonAge = 0.5))

    private fun Bitmap.colors() = IntArray(width * height).also { getPixels(it, 0, width, 0, 0, width, height) }.filter { Color.alpha(it) == 255 }.toSet()

    private val Backdrop.textColor get() = (text as Tone.Fixed).color

    @Test
    fun `any text colour can be read on any colour`() {
        val swatches = Swatch.entries.map { it.color }
        for (behind in swatches) for (text in swatches.map(TextColor::Custom) + TextColor.Auto) {
            val drawn = draw(WidgetDesign(WidgetKind.CLOCK, Background.Solid(behind), text))
            assertEquals(Backdrop.Halo.NONE, drawn.halo)
            assertTrue(Contrast.of(drawn.textColor, behind) >= Contrast.AA)
        }
    }

    /** Between two very different colours no text colour works everywhere, so the letters get a dark or light edge. */
    @Test
    fun `text on two colours can be read or has an edge`() {
        val swatches = Swatch.entries.map { it.color }
        for (top in swatches) for (bottom in swatches.filterIndexed { i, _ -> i % 4 == 0 }) {
            val drawn = draw(WidgetDesign(WidgetKind.CLOCK, Background.Gradient(top, bottom)))
            if (drawn.halo == Backdrop.Halo.NONE) Contrast.worst(drawn.textColor, drawn.bitmap!!.colors()).let { assertTrue("$top $bottom: $it", it >= Contrast.AA) }
        }
    }

    @Test
    fun `a see-through widget is readable on black and white wallpaper, or has an edge`() {
        for (swatch in Swatch.entries) for (opacity in 20..95 step 15) {
            val drawn = draw(WidgetDesign(WidgetKind.CLOCK, Background.Solid(swatch.color), opacity = opacity))
            if (drawn.halo != Backdrop.Halo.NONE) continue
            for (wallpaper in listOf(Color.WHITE, Color.BLACK)) {
                assertTrue(Contrast.of(drawn.textColor, Contrast.blend(swatch.color, wallpaper, opacity / 100.0)) >= Contrast.AA)
            }
        }
        assertTrue(draw(WidgetDesign(WidgetKind.CLOCK, Background.Transparent)).halo != Backdrop.Halo.NONE)
    }

    @Test
    fun `text on a busy photo can be read, whatever its colour`() = runTest {
        val random = Random(1)
        val noise = Bitmap.createBitmap(90, 60, Bitmap.Config.ARGB_8888)
        for (y in 0 until 60) for (x in 0 until 90) noise[x, y] = if (random.nextBoolean()) Color.WHITE else Color.rgb(random.nextInt(256), random.nextInt(256), random.nextInt(256))
        val file = File(context.cacheDir, "noise.png").apply { outputStream().use { noise.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        val name = photos.add(file.toUri())!!
        for (pixels in PixelSize.entries) for (palette in listOf(false, true)) for (text in listOf(TextColor.Auto, TextColor.Custom(Swatch.TAXI.color), TextColor.Custom(Swatch.TILE_DEEP.color))) {
            val drawn = draw(WidgetDesign(WidgetKind.CLOCK, Background.Photo(name, pixels, palette), text))
            val worst = Contrast.worst(drawn.textColor, drawn.bitmap!!.colors())
            assertTrue("$pixels $palette $text: $worst", worst >= 4.4) // 4.5 for the sampled colours, a hair less between them
            assertEquals(Backdrop.Halo.NONE, drawn.halo)
        }
    }

    @Test
    fun `a photo that is gone leaves a plain widget`() {
        val drawn = draw(WidgetDesign(WidgetKind.CLOCK, Background.Photo("gone.jpg")))
        assertEquals(Tone.Fixed(Swatch.DUSK.color), drawn.fill)
    }
}
