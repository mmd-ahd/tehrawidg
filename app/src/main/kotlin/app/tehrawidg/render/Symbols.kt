package app.tehrawidg.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.annotation.DrawableRes
import androidx.core.graphics.createBitmap
import app.tehrawidg.R
import app.tehrawidg.domain.Condition
import app.tehrawidg.domain.design.IconStyle
import app.tehrawidg.domain.design.Swatch

/** A small picture of the weather. */
enum class Symbol(val sprite: String, @param:DrawableRes val outline: Int, @param:DrawableRes val filled: Int) {
    SUN("icon_sun", R.drawable.symbol_sun_outline, R.drawable.symbol_sun_filled),
    MOON("icon_moon", R.drawable.symbol_moon_outline, R.drawable.symbol_moon_filled),
    SUN_CLOUD("icon_sun_cloud", R.drawable.symbol_sun_cloud_outline, R.drawable.symbol_sun_cloud_filled),
    MOON_CLOUD("icon_moon_cloud", R.drawable.symbol_moon_cloud_outline, R.drawable.symbol_moon_cloud_filled),
    CLOUDS("icon_clouds", R.drawable.symbol_clouds_outline, R.drawable.symbol_clouds_filled),
    RAIN("icon_rain", R.drawable.symbol_rain_outline, R.drawable.symbol_rain_filled),
    STORM("icon_storm", R.drawable.symbol_storm_outline, R.drawable.symbol_storm_filled),
    SNOW("icon_snow", R.drawable.symbol_snow_outline, R.drawable.symbol_snow_filled),
    FOG("icon_fog", R.drawable.symbol_fog_outline, R.drawable.symbol_fog_filled),
    DUST("icon_dust", R.drawable.symbol_dust_outline, R.drawable.symbol_dust_filled),
    ;

    companion object {
        fun of(condition: Condition, isDay: Boolean): Symbol = when (condition) {
            Condition.CLEAR, Condition.MOSTLY_CLEAR -> if (isDay) SUN else MOON
            Condition.PARTLY_CLOUDY -> if (isDay) SUN_CLOUD else MOON_CLOUD
            Condition.CLOUDY -> CLOUDS
            Condition.FOG -> FOG
            Condition.DRIZZLE, Condition.RAIN, Condition.HEAVY_RAIN, Condition.FREEZING_RAIN -> RAIN
            Condition.SNOW, Condition.HEAVY_SNOW -> SNOW
            Condition.STORM -> STORM
        }
    }
}

class SymbolRenderer(private val context: Context, private val sprite: (String) -> Pixels) {
    /**
     * Pixel symbols keep their own colours and a whole-number scale, so they may come out a little smaller than [sizePx].
     * The others are drawn in [color]. [edge] goes around everything where the wallpaper shines through.
     */
    fun draw(symbol: Symbol, style: IconStyle, sizePx: Int, color: Int, edge: Int?, onLight: Boolean): Bitmap = when (style) {
        // White clouds would vanish on white, so there they get a dark edge.
        IconStyle.PIXEL -> sprite(symbol.sprite).let { art ->
            (edge ?: Swatch.SLATE.color.takeIf { onLight })?.let(art::outlined) ?: art
        }.toTransparentBitmap((sizePx / SPRITE).coerceAtLeast(1))
        IconStyle.OUTLINE -> vector(symbol.outline, sizePx, color, edge)
        IconStyle.FILLED -> vector(symbol.filled, sizePx, color, edge)
    }

    private fun vector(@DrawableRes id: Int, sizePx: Int, color: Int, edge: Int?): Bitmap = createBitmap(sizePx, sizePx).also { bitmap ->
        val canvas = Canvas(bitmap)
        val image = requireNotNull(context.getDrawable(id)).mutate()
        val width = if (edge == null) 0 else (sizePx / 16).coerceAtLeast(1)
        fun draw(dx: Int, dy: Int, tint: Int) {
            image.setTint(tint)
            image.setBounds(width + dx, width + dy, sizePx - width + dx, sizePx - width + dy)
            image.draw(canvas)
        }
        if (edge != null) for (dx in -1..1) for (dy in -1..1) draw(dx * width, dy * width, edge)
        draw(0, 0, color)
    }

    private companion object {
        /** The side of the drawn symbols with their edge, in art pixels. */
        const val SPRITE = 18
    }
}

/** The same picture, one pixel larger on every side, with an edge around everything in it. */
fun Pixels.outlined(color: Int): Pixels = Pixels(width + 2, height + 2).also { out ->
    fun solid(x: Int, y: Int) = x in 0 until width && y in 0 until height && this[x, y] ushr 24 != 0
    for (y in -1..height) for (x in -1..width) {
        out[x + 1, y + 1] = when {
            solid(x, y) -> this[x, y]
            solid(x - 1, y) || solid(x + 1, y) || solid(x, y - 1) || solid(x, y + 1) -> color
            else -> 0
        }
    }
}
