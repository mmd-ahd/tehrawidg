package app.tehrawidg.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.graphics.ColorUtils
import app.tehrawidg.domain.DayPart
import kotlin.math.roundToInt

/** A finished background and what the text on top needs to know about it. */
class SceneImage(
    val bitmap: Bitmap,
    val textColor: Int,
    /** The area free for text, measured from the widget's top left corner, in screen pixels. */
    val textRight: Int,
    val textBottom: Int,
    /** On tall widgets, a wider area at the top. Zero high otherwise. */
    val headlineRight: Int,
    val headlineBottom: Int,
)

/** How a scene fills a widget: which drawing, and how many screen pixels one art pixel takes. */
data class SceneFit(val scene: String, val scale: Int, val columns: Int, val rows: Int) {
    val extraTop get() = rows - FRAME_HEIGHT

    companion object {
        const val FRAME_HEIGHT = 80
        private const val WIDE_FRAME = 160
        private const val SMALL_FRAME = 80
        private const val SMALL_BELOW_DP = 260

        /**
         * The largest whole-number scale at which the drawing fits. Narrow widgets get the drawing made for them, so
         * pixels stay about the same size next to a wide widget. Extra room shows more sky and more of the street.
         */
        fun of(widthPx: Int, heightPx: Int, density: Float): SceneFit {
            val small = widthPx / density < SMALL_BELOW_DP
            val frame = if (small) SMALL_FRAME else WIDE_FRAME
            val scale = minOf(widthPx / frame, heightPx / FRAME_HEIGHT).coerceAtLeast(1)
            fun cells(px: Int) = (px + scale - 1) / scale
            return SceneFit(
                scene = if (small) "azadi_square" else "azadi",
                scale = scale,
                columns = cells(widthPx),
                rows = cells(heightPx).coerceAtLeast(FRAME_HEIGHT),
            )
        }
    }
}

class SceneRenderer(context: Context) {
    private val art: SceneArt by lazy {
        fun text(name: String) = context.assets.open(name).bufferedReader().use { it.readText() }
        SceneArt(text("palette.json"), text("scenes.json")) { name ->
            val bitmap = context.assets.open("sprites/$name.png").use(BitmapFactory::decodeStream)
            Pixels(bitmap.width, bitmap.height).also {
                bitmap.getPixels(it.argb, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            }
        }
    }

    fun render(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        part: DayPart,
        moonAge: Double,
        systemRoundsCorners: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    ): SceneImage {
        val fit = SceneFit.of(widthPx, heightPx, density)
        // Launchers don't always tell the exact size. A few pixels more on each side hide a small difference.
        // Phones that need their corners cut can't have them, or the cut would be off screen.
        val bleed = if (systemRoundsCorners) BLEED else 0
        val scene = art.compose(fit.scene, part, fit.columns + 2 * bleed, fit.extraTop + bleed, moonAge)
        val picture = if (bleed == 0) scene else Pixels(scene.width, scene.height + bleed).also {
            scene.argb.copyInto(it.argb)
            for (y in scene.height until it.height) scene.argb.copyInto(
                it.argb, y * it.width, (scene.height - 1) * it.width, scene.height * it.width,
            )
        }
        val text = art.textSpace(fit.scene, fit.columns, fit.extraTop)
        val corner = if (bleed > 0) 0 else (CORNER_DP * density / fit.scale).roundToInt()
        return SceneImage(
            bitmap = picture.toBitmap(fit.scale, corner),
            textColor = readableColor(picture, bleed, text),
            textRight = text.right.coerceIn(0, fit.columns) * fit.scale,
            textBottom = text.bottom * fit.scale,
            headlineRight = text.headlineRight.coerceIn(0, fit.columns) * fit.scale,
            headlineBottom = text.headlineBottom * fit.scale,
        )
    }

    /** Ink or snow, whichever stands out more against the worst pixel behind the text. */
    private fun readableColor(image: Pixels, bleed: Int, space: SceneArt.TextSpace): Int =
        listOf(art.color("ink"), art.color("snow")).maxBy { worstContrast(it, image, bleed, space) }

    companion object {
        const val BLEED = 4
        private const val CORNER_DP = 16

        /** [bleed] is how far the widget's top left corner lies inside [image]. */
        fun worstContrast(text: Int, image: Pixels, bleed: Int, space: SceneArt.TextSpace): Double {
            val behind = HashSet<Int>()
            for (y in bleed until image.height) for (x in bleed until image.width) {
                if (space.contains(x - bleed, y - bleed)) behind += image[x, y]
            }
            return behind.minOf { ColorUtils.calculateContrast(text, it) }
        }
    }
}
