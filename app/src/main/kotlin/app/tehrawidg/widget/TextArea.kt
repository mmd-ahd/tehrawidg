package app.tehrawidg.widget

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Icon
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.applyCanvas
import androidx.core.graphics.createBitmap
import app.tehrawidg.R
import app.tehrawidg.domain.design.Align
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.Contrast
import app.tehrawidg.domain.design.Face
import app.tehrawidg.domain.design.Hours
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.Vertical
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.render.Backdrop
import app.tehrawidg.render.Symbol
import app.tehrawidg.render.SymbolRenderer
import app.tehrawidg.render.Tone
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * The room for text, in dp. Text sizes are given in dp too and already include the user's font size.
 *
 * The text is made of plain RemoteViews, because Glance's layouts turn around on a Persian or Arabic phone.
 */
class TextArea private constructor(
    val width: Float,
    val height: Float,
    /** The wider strip at the top of tall scenes, or null. It is part of [height]. */
    val headline: DpSize?,
    private val margins: Margins,
    private val tone: Tone,
    private val halo: Backdrop.Halo,
    private val design: WidgetDesign,
    private val vertical: Vertical,
    private val align: Align,
    private val context: Context,
) {
    private data class Margins(val left: Float, val top: Float, val widgetWidth: Float, val bottom: Float, val spare: Float)

    private val fontScale = context.resources.configuration.fontScale
    private val density = context.resources.displayMetrics.density
    private val typeface: Typeface = when (design.face) {
        Face.PIXEL -> context.resources.getFont(R.font.jersey_10)
        else -> Typeface.create(design.face.family ?: "sans-serif", if (design.bold) Typeface.BOLD else Typeface.NORMAL)
    }

    /** One screen pixel in dp. */
    val pixel = 1 / density

    /** Room that the soft edge of each line of text takes from its width. */
    val edges get() = margins.spare

    /** How much larger or smaller the user wants the text. */
    val factor get() = design.textSize.factor

    /** How much larger rows and columns get for a user with a large font. There are fewer of them then. */
    val grow get() = fontScale.coerceIn(1f, 1.6f)

    /** 12 sp grows with the area and the user's font size, but never past what [lines] lines leave room for. */
    fun lineSize(lines: Int, within: Float = height): Float =
        minOf(BASE * factor * fontScale * (height / COMFORTABLE).coerceIn(1f, 1.4f), within / lines / LINE_HEIGHT)

    /** [size], or the largest smaller size at which every one of [texts] fits in [within] without being shortened. */
    fun fit(size: Float, texts: List<String>, within: Float = width): Float {
        val widest = texts.maxOfOrNull { widthOf(it, 1f) } ?: return size
        return if (widest * size <= within) size else within / widest
    }

    /** The same for a live clock, whatever time it shows. */
    fun fitClock(size: Float, within: Float = width): Float = minOf(size, within / WIDEST_TIMES.maxOf { widthOf(it, size = 1f, live = true) })

    /** Measured a little generously, because medium weight is wider. */
    fun widthOf(text: String, size: Float, live: Boolean = false): Float =
        paint(live).measureText(text) / 100f * size * 1.04f

    private fun paint(live: Boolean) = Paint().apply {
        val pixel = design.face == Face.PIXEL
        textSize = if (pixel && !live) 100f * PIXEL_SCALE else 100f
        typeface = if (pixel && live) Typeface.SANS_SERIF else this@TextArea.typeface
    }

    /** Cuts off the top [heading] dp for a heading. What is left starts below it. */
    fun split(heading: Float): Pair<TextArea, TextArea> {
        fun part(top: Float, height: Float, bottom: Float, vertical: Vertical) = TextArea(
            width, height.coerceAtLeast(MIN), headline = null, margins.copy(top = margins.top + top, bottom = bottom), tone, halo, design, vertical, align, context,
        )
        return part(0f, heading, margins.bottom + height - heading, Vertical.TOP) to part(heading, height - heading, margins.bottom, Vertical.CENTER)
    }

    /** A part of this area with centered text, measured from its top left corner. */
    fun part(left: Float, top: Float, width: Float, height: Float): TextArea = TextArea(
        width.coerceAtLeast(1f), height.coerceAtLeast(1f), headline = null,
        margins.copy(left = margins.left + left, top = margins.top + top, bottom = margins.bottom + this.height - top - height),
        tone, halo, design, Vertical.CENTER, Align.CENTER, context,
    )

    /** Lines, rows and clocks below each other, no wider than [room]. */
    fun text(parts: List<RemoteViews?>, room: Float = width): RemoteViews {
        val right = (margins.widgetWidth - margins.left - room - margins.spare).coerceAtLeast(0f)
        return group(R.layout.widget_text, parts, vertical.gravity or align.gravity, margins.left, margins.top, right, margins.bottom)
    }

    fun column(parts: List<RemoteViews?>, left: Float = 0f): RemoteViews =
        group(R.layout.widget_column, parts, if (align == Align.END) Gravity.END else Gravity.START, left)

    fun row(vararg parts: RemoteViews?): RemoteViews = group(R.layout.widget_row, parts.toList(), Gravity.CENTER_VERTICAL)

    /** Columns of equal width across the whole area. */
    fun cells(cells: List<List<RemoteViews?>>, gravity: (Int) -> Int = { Gravity.CENTER_HORIZONTAL }): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_cells).apply {
            removeAllViews(R.id.content)
            cells.forEachIndexed { i, parts -> addView(R.id.content, group(R.layout.widget_cell, parts, gravity(i))) }
        }

    /** Whole layers on top of each other, such as a heading and the rows on a plate. */
    fun stack(vararg layers: RemoteViews?): RemoteViews = group(R.layout.widget_stack, layers.toList(), gravity = null)

    /** The colours of text at one moment, for pictures drawn to match it. */
    class Ink(val color: Int, val halo: Int?) {
        /** Dark text means a light background. */
        val isOnLight: Boolean get() = Contrast.of(color, Swatch.SNOW.color) > Contrast.of(color, Swatch.INK.color)
    }

    private fun ink(from: Context) = Ink(
        color = when (tone) {
            is Tone.Fixed -> tone.color
            is Tone.Following -> from.getColor(tone.color)
        },
        halo = when (halo) {
            Backdrop.Halo.NONE -> null
            Backdrop.Halo.DARK -> Swatch.INK.color
            Backdrop.Halo.LIGHT -> Swatch.SNOW.color
            Backdrop.Halo.FOLLOWING -> from.getColor(R.color.halo_wallpaper)
        },
    )

    /**
     * Puts a picture made for its exact size on [views]. Where the text follows dark mode the launcher gets one picture
     * for each mode, because it changes the mode without asking the app.
     */
    private fun put(views: RemoteViews, draw: (Ink) -> Bitmap) {
        fun drawn(from: Context) = draw(ink(from)).also { it.density = context.resources.displayMetrics.densityDpi }
        if (tone is Tone.Following && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            fun mode(night: Int) = context.createConfigurationContext(Configuration(context.resources.configuration).apply {
                uiMode = uiMode and Configuration.UI_MODE_NIGHT_MASK.inv() or night
            })
            views.setIcon(
                R.id.line, "setImageIcon",
                Icon.createWithBitmap(drawn(mode(Configuration.UI_MODE_NIGHT_NO))), Icon.createWithBitmap(drawn(mode(Configuration.UI_MODE_NIGHT_YES))),
            )
        } else {
            views.setImageViewBitmap(R.id.line, drawn(context))
        }
    }

    /** A picture made for its exact size. */
    fun icon(draw: (Ink) -> Bitmap): RemoteViews = RemoteViews(context.packageName, R.layout.widget_icon).apply { put(this, draw) }

    /** A weather symbol, as high as [size] or a little less. */
    fun symbol(symbols: SymbolRenderer, symbol: Symbol, size: Float): RemoteViews {
        // The same picture is shared, because Android limits the memory of a widget's pictures.
        return icon { ink ->
            drawnSymbols.getOrPut(Triple(symbol, px(size), ink.color)) {
                symbols.draw(symbol, design.icons, px(size), ink.color, edge = ink.halo, onLight = ink.isOnLight)
            }
        }
    }

    /** Hands that Android moves by itself, as large as the area allows. */
    fun analog(): RemoteViews {
        val layout = if (ink(context).isOnLight) R.layout.widget_analog_dark else R.layout.widget_analog_light
        return RemoteViews(context.packageName, layout).apply {
            setViewPadding(R.id.content, px(margins.left), px(margins.top), px(margins.widgetWidth - margins.left - width), px(margins.bottom))
            // Older phones keep ink or snow, because only Android 12 and later can colour the hands.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) for (part in listOf("setDialTintList", "setHourHandTintList", "setMinuteHandTintList")) {
                when (tone) {
                    is Tone.Fixed -> setColorStateList(R.id.clock, part, ColorStateList.valueOf(tone.color))
                    is Tone.Following -> setColorStateList(R.id.clock, part, tone.color)
                }
            }
        }
    }

    /** [spoken] is what TalkBack says for text that is shortened or made of signs. */
    fun line(text: String, size: Float, bold: Boolean = false, spoken: String = text): RemoteViews {
        if (design.face == Face.PIXEL) return drawn(text, size, spoken)
        val layout = when (halo) {
            Backdrop.Halo.NONE -> if (bold) R.layout.widget_line_bold else R.layout.widget_line
            Backdrop.Halo.DARK -> if (bold) R.layout.widget_line_bold_dark else R.layout.widget_line_dark
            Backdrop.Halo.LIGHT -> if (bold) R.layout.widget_line_bold_light else R.layout.widget_line_light
            Backdrop.Halo.FOLLOWING -> if (bold) R.layout.widget_line_bold_following else R.layout.widget_line_following
        }
        return styled(layout, size).apply {
            setTextViewText(R.id.line, withFace(text))
            setContentDescription(R.id.line, spoken.takeIf { it != text })
        }
    }

    /** The time on the phone or in [zone]. The launcher keeps it running and picks the digits of the phone's language. */
    fun clock(size: Float, zone: String? = null): RemoteViews {
        val layout = when (halo) {
            Backdrop.Halo.NONE -> R.layout.widget_clock
            Backdrop.Halo.DARK -> R.layout.widget_clock_dark
            Backdrop.Halo.LIGHT -> R.layout.widget_clock_light
            Backdrop.Halo.FOLLOWING -> R.layout.widget_clock_following
        }
        return styled(layout, size).apply {
            setCharSequence(R.id.line, "setFormat12Hour", withFace(if (design.hours == Hours.H24) H24 else H12))
            setCharSequence(R.id.line, "setFormat24Hour", withFace(if (design.hours == Hours.H12) H12 else H24))
            // Launchers reuse views, so a zone from an earlier design must be taken away again.
            setString(R.id.line, "setTimeZone", zone)
        }
    }

    private fun styled(layout: Int, size: Float) = RemoteViews(context.packageName, layout).apply {
        setTone(context, R.id.line, "setTextColor", tone)
        setTextViewTextSize(R.id.line, TypedValue.COMPLEX_UNIT_DIP, size)
    }

    /** RemoteViews can't change a font, but text can carry one. */
    private fun withFace(text: String): CharSequence {
        val family = design.face.family
        if (family == null && !design.bold) return text
        return SpannableString(text).apply {
            if (family != null) setSpan(TypefaceSpan(family), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            if (design.bold) setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        }
    }

    /** Text in the pixel font, as a picture with a description. */
    private fun drawn(text: String, size: Float, spoken: String): RemoteViews {
        val paint = Paint().apply {
            typeface = this@TextArea.typeface
            textSize = size * density * PIXEL_SCALE
        }
        val edge = if (halo == Backdrop.Halo.NONE) 0f else 2 * density
        val metrics = paint.fontMetrics
        val width = ceil(paint.measureText(text) + 2 * edge).toInt().coerceIn(1, px(margins.widgetWidth).coerceAtLeast(1))
        val height = ceil(size * density * LINE_HEIGHT).toInt().coerceAtLeast(1)
        val baseline = (height - metrics.ascent - metrics.descent) / 2
        return RemoteViews(context.packageName, R.layout.widget_pixel_line).apply {
            put(this) { ink ->
                createBitmap(width, height).applyCanvas {
                    if (ink.halo != null) {
                        paint.color = ink.halo
                        for (dx in -1..1) for (dy in -1..1) drawText(text, edge + dx * edge / 2, baseline + dy * edge / 2, paint)
                    }
                    paint.color = ink.color
                    drawText(text, edge, baseline, paint)
                }
            }
            setContentDescription(R.id.line, spoken)
        }
    }

    private fun group(
        layout: Int,
        parts: List<RemoteViews?>,
        gravity: Int?,
        left: Float = 0f,
        top: Float = 0f,
        right: Float = 0f,
        bottom: Float = 0f,
    ) = RemoteViews(context.packageName, layout).apply {
        setViewPadding(R.id.content, px(left), px(top), px(right), px(bottom))
        if (gravity != null) setInt(R.id.content, "setGravity", gravity)
        removeAllViews(R.id.content) // The launcher reuses the views of the last update.
        parts.filterNotNull().forEach { addView(R.id.content, it) }
    }

    fun px(dp: Float) = (dp * density).roundToInt()

    private val drawnSymbols = mutableMapOf<Triple<Symbol, Int, Int>, Bitmap>()

    companion object {
        /** Height of a line of the system font as a share of its size, with a little to spare. */
        const val LINE_HEIGHT = 1.36f
        const val COMFORTABLE = 74f
        private const val BASE = 12f

        /** Makes the pixel font as tall as the system font of the same size. */
        private const val PIXEL_SCALE = 1.33f

        /** Height of a live clock as a share of its text size. It has no space above and below for accents. */
        const val CLOCK_HEIGHT = 1.2f

        /** The launcher uses the digits of the phone's language: Latin, Persian or Arabic. */
        private val WIDEST_TIMES = listOf("00:00", "۰۰:۰۰", "۲۳:۵۶", "٠٠:٠٠", "٢٣:٥٦")
        private const val H12 = "h:mm"
        private const val H24 = "HH:mm"

        /** The room on the sheet a scene has for lists, or null when there is none. */
        fun onPlate(context: Context, design: WidgetDesign, backdrop: Backdrop, size: DpSize): TextArea? = backdrop.plate?.let { plate ->
            val density = context.resources.displayMetrics.density
            val halo = if (plate.halo == Backdrop.Halo.NONE || design.face == Face.PIXEL) 0f else HALO
            fun dp(px: Int) = px / density
            TextArea(
                width = (dp(plate.right - plate.left) - 2 * PLATE_SIDE - 2 * halo).coerceAtLeast(MIN),
                height = (dp(plate.bottom - plate.top) - 2 * PLATE_TOP).coerceAtLeast(MIN),
                headline = null,
                margins = Margins(dp(plate.left) + PLATE_SIDE, dp(plate.top) + PLATE_TOP, size.width.value, size.height.value - dp(plate.bottom) + PLATE_TOP, spare = 2 * halo),
                plate.text, plate.halo, design, Vertical.CENTER, design.align, context,
            )
        }

        fun of(context: Context, design: WidgetDesign, backdrop: Backdrop, size: DpSize, isScene: Boolean): TextArea {
            val density = context.resources.displayMetrics.density
            val border = when (design.border) {
                Border.NONE -> 0f
                Border.THIN -> 2f
                Border.THICK -> 4f
            }
            // A wide edge would leave a small widget no room for text.
            val padding = minOf(design.padding.toFloat(), minOf(size.width, size.height).value * 0.11f)
            val side = padding + border
            // Lines have air of their own above and below, so less is needed there.
            val top = padding * 2 / 3f + border
            // The soft edge needs room beside the letters, so the lines start a little earlier and are padded instead.
            val halo = if (backdrop.halo == Backdrop.Halo.NONE || design.face == Face.PIXEL) 0f else HALO
            val margins = { bottom: Float -> Margins((side - halo).coerceAtLeast(0f), top, size.width.value, bottom, spare = 2 * halo) }
            fun dp(px: Int) = px / density
            return if (isScene) {
                // Never more than a part of the sky, which is low in small widgets.
                @Suppress("NAME_SHADOWING") val top = minOf(top, dp(backdrop.textBottom) * 0.25f)
                TextArea(
                    width = (dp(backdrop.textRight) - side - 2 * halo).coerceAtLeast(MIN),
                    height = (dp(backdrop.textBottom) - top).coerceAtLeast(MIN),
                    headline = DpSize((dp(backdrop.headlineRight) - side).dp, (dp(backdrop.headlineBottom) - top).dp).takeIf { it.height > 40.dp },
                    margins = margins(0f).copy(top = top),
                    backdrop.text, backdrop.halo, design, Vertical.TOP, design.align, context,
                )
            } else {
                TextArea(
                    width = (size.width.value - 2 * side - 2 * halo).coerceAtLeast(MIN),
                    height = (size.height.value - 2 * top).coerceAtLeast(MIN),
                    headline = null,
                    margins = margins(top),
                    backdrop.text, backdrop.halo, design, design.vertical, design.align, context,
                )
            }
        }

        private const val MIN = 20f
        private const val PLATE_SIDE = 6f
        private const val PLATE_TOP = 4f

        /** The side padding of the text layouts with a soft edge. */
        private const val HALO = 4f

        private val Face.family: String?
            get() = when (this) {
                Face.SANS, Face.PIXEL -> null
                Face.CONDENSED -> "sans-serif-condensed"
                Face.SERIF -> "serif"
                Face.MONO -> "monospace"
            }

        // The layouts are always left to right, so start is left.
        private val Align.gravity
            get() = when (this) {
                Align.START -> Gravity.START
                Align.CENTER -> Gravity.CENTER_HORIZONTAL
                Align.END -> Gravity.END
            }

        private val Vertical.gravity
            get() = when (this) {
                Vertical.TOP -> Gravity.TOP
                Vertical.CENTER -> Gravity.CENTER_VERTICAL
                Vertical.BOTTOM -> Gravity.BOTTOM
            }
    }
}
