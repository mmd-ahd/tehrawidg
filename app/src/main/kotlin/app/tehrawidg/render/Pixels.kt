package app.tehrawidg.render

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap

/** A small picture as plain colours (0xAARRGGBB), one entry per art pixel. */
class Pixels(val width: Int, val height: Int, val argb: IntArray = IntArray(width * height)) {
    operator fun get(x: Int, y: Int) = argb[y * width + x]

    /** Ignores anything outside the picture. */
    operator fun set(x: Int, y: Int, color: Int) {
        if (x in 0 until width && y in 0 until height) argb[y * width + x] = color
    }

    fun fillRow(y: Int, color: Int) {
        if (y in 0 until height) argb.fill(color, y * width, (y + 1) * width)
    }

    /**
     * Enlarges every pixel to a [scale] x [scale] block, so nothing is ever smoothed.
     * With [cornerSteps] the corners are cut in whole art pixels, for phones that don't round widgets themselves.
     */
    fun toBitmap(scale: Int, cornerSteps: Int = 0): Bitmap =
        enlarge(scale, cornerSteps, if (cornerSteps == 0) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888)

    /** The same for a picture with see-through parts. */
    fun toTransparentBitmap(scale: Int): Bitmap = enlarge(scale, cornerSteps = 0, Bitmap.Config.ARGB_8888)

    private fun enlarge(scale: Int, cornerSteps: Int, config: Bitmap.Config): Bitmap {
        val bitmap = createBitmap(width * scale, height * scale, config)
        // The picture is already in screen pixels. Without this, Android would resize it for the screen's density.
        bitmap.density = Bitmap.DENSITY_NONE
        val block = IntArray(width * scale * scale)
        for (y in 0 until height) {
            val inset = cornerInset(y, cornerSteps)
            for (x in 0 until width) {
                val color = if (x < inset || x >= width - inset) 0 else this[x, y]
                block.fill(color, x * scale, (x + 1) * scale)
            }
            for (row in 1 until scale) block.copyInto(block, row * width * scale, 0, width * scale)
            bitmap.setPixels(block, 0, width * scale, 0, y * scale, width * scale, scale)
        }
        return bitmap
    }

    private fun cornerInset(y: Int, steps: Int): Int {
        val fromEdge = minOf(y, height - 1 - y)
        if (fromEdge >= steps) return 0
        val up = steps - fromEdge - 0.5
        return steps - Math.round(kotlin.math.sqrt(steps * steps - up * up)).toInt()
    }
}
