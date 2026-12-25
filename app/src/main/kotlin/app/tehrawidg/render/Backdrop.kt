package app.tehrawidg.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Build
import androidx.annotation.ColorRes
import androidx.core.graphics.scale
import app.tehrawidg.R
import app.tehrawidg.data.PhotoStore
import app.tehrawidg.domain.SceneMoment
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Contrast
import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.TextColor
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.gradientSteps
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** A colour, or one that follows the phone's wallpaper and dark mode by itself. */
sealed interface Tone {
    data class Fixed(val color: Int) : Tone
    data class Following(@param:ColorRes val color: Int) : Tone
}

/** What is behind a widget's text, and how the text has to look to be readable on it. */
class Backdrop(
    /** The picture, drawn for the exact size. Null for a flat [fill] or no background at all. */
    val bitmap: Bitmap?,
    val fill: Tone?,
    val text: Tone,
    /** A soft edge around the letters, for when the wallpaper shines through. */
    val halo: Halo,
    /** The room kept free for text, in screen pixels from the top left corner. */
    val textRight: Int,
    val textBottom: Int,
    val headlineRight: Int = 0,
    val headlineBottom: Int = 0,
    val plate: TextPlate? = null,
) {
    enum class Halo {
        NONE, DARK, LIGHT,

        /** Changes together with a text colour that follows the wallpaper and dark mode. */
        FOLLOWING,
    }

    /** A sheet over a scene for lists, in screen pixels. Null when the whole widget is one colour or picture. */
    class TextPlate(val left: Int, val top: Int, val right: Int, val bottom: Int, val text: Tone, val halo: Halo)
}

class BackdropRenderer(private val context: Context, private val scenes: SceneRenderer, private val photos: PhotoStore) {
    val symbols = SymbolRenderer(context, scenes::sprite)

    /** One picture of a moving scene, for the app's screens. */
    fun frame(landmark: Landmark, moment: SceneMoment, columns: Int, tick: Int): Pixels = scenes.frame(landmark, moment, columns, tick)

    /** A drawing of the app itself, for its screens. */
    fun sprite(name: String): Pixels = scenes.sprite(name)

    fun draw(design: WidgetDesign, widthPx: Int, heightPx: Int, density: Float, scene: Pair<Landmark, SceneMoment>?, sheet: Sheet? = null, isPreview: Boolean = false): Backdrop {
        val cornerDp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) null else design.corners.dp ?: SceneRenderer.DEFAULT_CORNER_DP
        fun plain(bitmap: Bitmap?, fill: Tone?, behind: Collection<Int>): Backdrop {
            val (text, halo) = readable(design, bitmap?.shown(behind) ?: behind)
            return Backdrop(bitmap, fill, Tone.Fixed(text), halo, textRight = widthPx, textBottom = heightPx)
        }
        return when (val background = design.background) {
            is Background.Scene -> {
                val (landmark, moment) = requireNotNull(scene) { "A scene needs a place and a moment" }
                val image = scenes.render(widthPx, heightPx, density, landmark, moment, sheet, cornerDp, isPreview)
                val (text, halo) = readable(design, image.bitmap.shown(image.behindText))
                Backdrop(
                    image.bitmap, null, Tone.Fixed(text), halo,
                    image.textRight, image.textBottom, image.headlineRight, image.headlineBottom,
                    image.plate?.let {
                        val (onPlate, plateHalo) = readable(design, image.bitmap.shown(it.colors))
                        Backdrop.TextPlate(it.left, it.top, it.right, it.bottom, Tone.Fixed(onPlate), plateHalo)
                    },
                )
            }
            is Background.Solid -> plain(null, Tone.Fixed(background.color), listOf(background.color))
            is Background.Gradient -> {
                val scale = (GRADIENT_PIXEL_DP * density).roundToInt().coerceAtLeast(1)
                val steps = gradientSteps(background.top, background.bottom)
                plain(picture(widthPx, heightPx, density, scale, cornerDp) { w, h -> gradient(steps, w, h) }, null, steps)
            }
            Background.System -> Backdrop(
                null, Tone.Following(R.color.wallpaper_fill), Tone.Following(R.color.wallpaper_text),
                if (design.opacity < 100) Backdrop.Halo.FOLLOWING else Backdrop.Halo.NONE,
                widthPx, heightPx,
            )
            Background.Transparent -> plain(null, null, emptyList())
            is Background.Photo -> {
                val photo = photos.load(background.file) ?: return plain(null, Tone.Fixed(Swatch.DUSK.color), listOf(Swatch.DUSK.color))
                val scale = (background.pixels.dp * density).roundToInt().coerceAtLeast(1)
                var behind = emptyList<Int>()
                val picture = picture(widthPx, heightPx, density, scale, cornerDp) { w, h ->
                    val pixels = pixelate(photo, w, h)
                    if (background.appColors) pixels.toSwatches()
                    behind = pixels.calmDown(design.text)
                    pixels
                }
                plain(picture, null, behind)
            }
        }
    }

    /** Enlarges a small drawing to the widget's size, with spare pixels around it where the phone cuts the corners. */
    private fun picture(widthPx: Int, heightPx: Int, density: Float, scale: Int, cornerDp: Int?, draw: (Int, Int) -> Pixels): Bitmap {
        val bleed = if (cornerDp == null) 2 * SceneRenderer.BLEED else 0
        fun cells(px: Int) = ceil(px / scale.toFloat()).toInt() + bleed
        return draw(cells(widthPx), cells(heightPx)).toBitmap(scale, ((cornerDp ?: 0) * density / scale).roundToInt())
    }

    /** The colours as they end up in the picture. The small 16-bit format rounds them, which costs a little contrast. */
    private fun Bitmap.shown(colors: Collection<Int>): Collection<Int> = if (config == Bitmap.Config.RGB_565) rounded(colors) else colors

    private fun rounded(colors: Collection<Int>): List<Int> = colors.map { color ->
        fun round(channel: Int, steps: Int) = (channel * steps / 255f).roundToInt() * 255 / steps
        Color.rgb(round(Color.red(color), 31), round(Color.green(color), 63), round(Color.blue(color), 31))
    }

    /** The colour for the text, and a halo if the wallpaper could make it hard to read. */
    private fun readable(design: WidgetDesign, behind: Collection<Int>): Pair<Int, Backdrop.Halo> {
        val wanted = (design.text as? TextColor.Custom)?.color
        val solid = design.opacity == 100 && behind.isNotEmpty()
        // The wallpaper is unknown, so both extremes have to work.
        val possible = if (solid) behind else behind.flatMap { color ->
            listOf(WHITE, BLACK).map { Contrast.blend(color, it, design.opacity / 100.0) }
        }
        if (possible.isNotEmpty()) color(wanted, possible)?.let { return it to Backdrop.Halo.NONE }
        val text = if (behind.isEmpty()) wanted ?: SNOW else color(wanted, behind) ?: wanted ?: SNOW
        return text to if (Contrast.of(text, INK) > Contrast.of(text, SNOW)) Backdrop.Halo.DARK else Backdrop.Halo.LIGHT
    }

    private fun color(wanted: Int?, behind: Collection<Int>): Int? = if (wanted == null) {
        listOf(INK, SNOW).maxBy { Contrast.worst(it, behind) }.takeIf { Contrast.worst(it, behind) >= Contrast.AA }
    } else {
        Contrast.readable(wanted, behind, INK, SNOW)
    }

    /** Flat bands with a checkered edge between them, instead of a smooth blend. */
    private fun gradient(steps: List<Int>, width: Int, height: Int) = Pixels(width, height).also { image ->
        for (y in 0 until height) {
            val place = y / (height - 1f).coerceAtLeast(1f) * (steps.size - 1)
            val step = place.toInt().coerceAtMost(steps.size - 1)
            for (x in 0 until width) {
                val next = place - step > (BAYER[y % 4 * 4 + x % 4] + 0.5f) / 16
                image[x, y] = steps[if (next) (step + 1).coerceAtMost(steps.size - 1) else step]
            }
        }
    }

    /** Cuts the middle of the photo to the widget's shape and averages it down to one colour per pixel. */
    private fun pixelate(photo: Bitmap, width: Int, height: Int): Pixels {
        val zoom = max(width / photo.width.toFloat(), height / photo.height.toFloat())
        val cutWidth = (width / zoom).roundToInt().coerceIn(1, photo.width)
        val cutHeight = (height / zoom).roundToInt().coerceIn(1, photo.height)
        var picture = Bitmap.createBitmap(photo, (photo.width - cutWidth) / 2, (photo.height - cutHeight) / 2, cutWidth, cutHeight)
        // Halving step by step counts every pixel. One big step would skip most of them.
        while (picture.width > 2 * width && picture.height > 2 * height) picture = picture.scale(picture.width / 2, picture.height / 2)
        picture = picture.scale(width, height)
        return Pixels(width, height).also { picture.getPixels(it.argb, 0, width, 0, 0, width, height) }
    }

    private fun Pixels.toSwatches() {
        val swatches = Swatch.entries.map { it.color }
        for (i in argb.indices) argb[i] = swatches.minBy { distance(it, argb[i]) }
    }

    private fun distance(a: Int, b: Int): Int {
        fun channel(shift: Int) = ((a shr shift and 0xFF) - (b shr shift and 0xFF)).let { it * it }
        return 3 * channel(16) + 6 * channel(8) + channel(0)
    }

    /** Darkens or lightens a busy photo just until text can be read anywhere on it. Returns the colours left. */
    private fun Pixels.calmDown(text: TextColor): List<Int> {
        val wanted = (text as? TextColor.Custom)?.color
        val before = argb.copyOf()
        // Light text gets a darker photo and the other way round.
        val lightText = if (wanted != null) Contrast.of(wanted, INK) > Contrast.of(wanted, SNOW)
        else Contrast.of(average(), SNOW) >= Contrast.of(average(), INK)
        val towards = if (lightText) INK else SNOW
        for (step in 0..10) {
            if (step > 0) for (i in argb.indices) argb[i] = Contrast.blend(towards, before[i], step / 10.0)
            val colors = Contrast.sample(argb).let { it + rounded(it) }
            if (color(wanted, colors) != null) return colors
        }
        return Contrast.sample(argb)
    }

    private fun Pixels.average(): Int {
        fun channel(shift: Int) = (argb.sumOf { (it shr shift and 0xFF).toLong() } / argb.size).toInt() shl shift
        return 0xFF000000.toInt() or channel(16) or channel(8) or channel(0)
    }

    private companion object {
        val INK = Swatch.INK.color
        val SNOW = Swatch.SNOW.color
        const val WHITE = 0xFFFFFFFF.toInt()
        const val BLACK = 0xFF000000.toInt()
        const val GRADIENT_PIXEL_DP = 2.5f
        val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
    }
}
