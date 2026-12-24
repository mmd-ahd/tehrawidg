package app.tehrawidg.domain.design

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** Contrast as WCAG 2 defines it. AA asks for 4.5 to 1. */
object Contrast {
    const val AA = 4.5

    fun of(a: Int, b: Int): Double {
        val (x, y) = luminance(a) to luminance(b)
        return (max(x, y) + 0.05) / (min(x, y) + 0.05)
    }

    fun worst(text: Int, behind: Collection<Int>): Double = behind.minOfOrNull { of(text, it) } ?: 21.0

    /** The solid colour that [share] of [over] on top of [under] looks like. */
    fun blend(over: Int, under: Int, share: Double): Int {
        fun channel(shift: Int): Int {
            val top = over shr shift and 0xFF
            val bottom = under shr shift and 0xFF
            return (top * share + bottom * (1 - share)).toInt().coerceIn(0, 255) shl shift
        }
        return 0xFF000000.toInt() or channel(16) or channel(8) or channel(0)
    }

    /** [wanted], moved towards [dark] or [light] only as far as needed to be readable. Null if neither gets there. */
    fun readable(wanted: Int, behind: Collection<Int>, dark: Int, light: Int): Int? {
        for (step in 0..STEPS) {
            for (goal in listOf(dark, light).sortedByDescending { worst(it, behind) }) {
                val color = blend(goal, wanted, step / STEPS.toDouble())
                if (worst(color, behind) >= AA) return color
            }
        }
        return null
    }

    /** One colour for each of 200 levels of brightness. Contrast only depends on brightness, so that is enough. */
    fun sample(colors: IntArray): List<Int> = colors.distinct().distinctBy { (luminance(it) * 200).toInt() }

    private fun luminance(color: Int): Double {
        fun channel(shift: Int): Double {
            val c = (color shr shift and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    private const val STEPS = 20
}
