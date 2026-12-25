package app.tehrawidg.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import android.os.Build
import app.tehrawidg.domain.SceneMoment
import app.tehrawidg.domain.design.Contrast
import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.Swatch
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** A finished background and what the text on top needs to know about it. */
class SceneImage(
    val bitmap: Bitmap,
    /** Every colour that can be behind the text. */
    val behindText: Set<Int>,
    /** The area free for text, measured from the widget's top left corner, in screen pixels. */
    val textRight: Int,
    val textBottom: Int,
    /** On tall widgets, a wider area at the top. Zero high otherwise. */
    val headlineRight: Int,
    val headlineBottom: Int,
    /** The plate for lists, when one was asked for. */
    val plate: Plate? = null,
)

/** What a widget puts on a scene: rows of text, or a dial. */
enum class Sheet { LIST, DISC }

/** A half see-through sheet drawn over a scene, so that rows of text can stand on it. In screen pixels. */
class Plate(val left: Int, val top: Int, val right: Int, val bottom: Int, val colors: Set<Int>)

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
        fun of(landmark: Landmark, widthPx: Int, heightPx: Int, density: Float): SceneFit {
            val small = widthPx / density < SMALL_BELOW_DP
            val frame = if (small) SMALL_FRAME else WIDE_FRAME
            val scale = minOf(widthPx / frame, heightPx / FRAME_HEIGHT).coerceAtLeast(1)
            fun cells(px: Int) = (px + scale - 1) / scale
            return SceneFit(
                scene = if (small) "${landmark.key}_small" else landmark.key,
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
        landmark: Landmark,
        moment: SceneMoment,
        /** Adds a [Plate] of this shape. */
        sheet: Sheet? = null,
        /** How round to cut the corners, or null when the phone rounds the widget itself. */
        cornerDp: Int? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) null else DEFAULT_CORNER_DP,
        /** The launcher may show it in a much larger space than it was drawn for. */
        isPreview: Boolean = false,
    ): SceneImage {
        val fit = SceneFit.of(landmark, widthPx, heightPx, density)
        // Launchers don't always tell the exact size. A few pixels more on each side hide a small difference.
        // Phones that need their corners cut can't have them, or the cut would be off screen.
        val bleed = if (cornerDp != null) 0 else if (isPreview) (PREVIEW_BLEED_DP * density / fit.scale).roundToInt() else BLEED
        val text = art.textSpace(fit.scene, fit.columns, fit.extraTop, bleed)
        val area = sheet?.let { plateArea(it, fit, text, density) }
        val scene = art.compose(fit.scene, moment, fit.columns + 2 * bleed, fit.extraTop + bleed) { x, y ->
            area != null && x - bleed in area.left - BODY until area.right + BODY && y - bleed in area.top - BODY until area.bottom + BODY
        }
        val picture = if (bleed == 0) scene else Pixels(scene.width, scene.height + bleed).also {
            scene.argb.copyInto(it.argb)
            for (y in scene.height until it.height) scene.argb.copyInto(
                it.argb, y * it.width, (scene.height - 1) * it.width, scene.height * it.width,
            )
        }
        val behindText = behind(picture, bleed, text)
        val plate = area?.let { drawPlate(picture, bleed, fit.scale, sheet, it, behindText) }
        val corner = ((cornerDp ?: 0) * density / fit.scale).roundToInt()
        return SceneImage(
            bitmap = picture.toBitmap(fit.scale, corner),
            behindText = behindText,
            textRight = text.right.coerceIn(0, fit.columns) * fit.scale,
            textBottom = text.bottom * fit.scale,
            headlineRight = text.headlineRight.coerceIn(0, fit.columns) * fit.scale,
            headlineBottom = text.headlineBottom * fit.scale,
            plate = plate,
        )
    }

    /** One picture of a moving scene, [columns] wide and as high as the drawing. */
    fun frame(landmark: Landmark, moment: SceneMoment, columns: Int, tick: Int): Pixels =
        art.frame(if (columns < WIDE_FROM) "${landmark.key}_small" else landmark.key, moment, columns, tick)

    /** A sprite enlarged on its own, for icons. */
    fun sprite(name: String): Pixels = art.sprite(name)

    /** In art pixels. Low pictures get the sheet in front of the street. Tall ones have room for it in the sky, above the landmark. */
    private fun plateArea(sheet: Sheet, fit: SceneFit, text: SceneArt.TextSpace, density: Float): Rect {
        val edge = (PLATE_EDGE_DP * density / fit.scale).roundToInt().coerceAtLeast(2)
        val tall = text.headlineBottom > 0
        return when (sheet) {
            Sheet.LIST ->
                if (tall) Rect(edge, text.headlineBottom + 2, fit.columns - edge, fit.extraTop + 4)
                else Rect(edge, maxOf(text.bottom + 2, fit.rows - edge - PLATE_ROWS), fit.columns - edge, fit.rows - edge)
            Sheet.DISC -> {
                // Beside the landmark in a wide picture, in the sky of a tall one and over the middle of a small one.
                val size = when {
                    tall -> minOf(fit.columns - 2 * edge, fit.extraTop)
                    fit.columns >= WIDE_FROM -> fit.rows - 2 * edge
                    else -> minOf(fit.columns, fit.rows) * 3 / 4
                }
                val left = if (tall) (fit.columns - size) / 2 else edge
                Rect(left, edge, left + size, edge + size)
            }
        }
    }

    /** It is dark where the text on the sky is light, and the other way round. */
    private fun drawPlate(image: Pixels, bleed: Int, scale: Int, sheet: Sheet, area: Rect, behindText: Set<Int>): Plate {
        val dark = Contrast.worst(Swatch.SNOW.color, behindText) >= Contrast.worst(Swatch.INK.color, behindText)
        val tone = if (dark) Swatch.INK.color else Swatch.SNOW.color
        val colors = mutableSetOf<Int>()
        val radius = area.height() / 2.0
        for (y in 0 until area.height()) {
            val inset = when (sheet) {
                // Corners in steps of whole art pixels.
                Sheet.LIST -> (2 - minOf(y, area.height() - 1 - y)).coerceAtLeast(0)
                Sheet.DISC -> (radius - sqrt(radius * radius - (y + 0.5 - radius) * (y + 0.5 - radius))).roundToInt()
            }
            for (x in area.left + inset until area.right - inset) {
                val color = Contrast.blend(tone, image[x + bleed, area.top + y + bleed], PLATE_SHARE)
                image[x + bleed, area.top + y + bleed] = color
                colors += color
            }
        }
        return Plate(area.left * scale, area.top * scale, area.right * scale, area.bottom * scale, colors)
    }

    companion object {
        const val BLEED = 4
        const val DEFAULT_CORNER_DP = 16
        private const val PREVIEW_BLEED_DP = 28
        private const val PLATE_EDGE_DP = 7
        private const val PLATE_ROWS = 40
        private const val WIDE_FROM = 160

        /** The radius of the low sun, the largest thing in the sky. */
        private const val BODY = 8
        private const val PLATE_SHARE = 0.8

        /** The colours in the text area. [bleed] is how far the widget's top left corner lies inside [image]. */
        fun behind(image: Pixels, bleed: Int, space: SceneArt.TextSpace): Set<Int> = buildSet {
            for (y in bleed until image.height) for (x in bleed until image.width) {
                if (space.contains(x - bleed, y - bleed)) add(image[x, y])
            }
        }
    }
}
