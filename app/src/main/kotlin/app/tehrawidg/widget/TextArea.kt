package app.tehrawidg.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.util.TypedValue
import android.view.Gravity
import android.widget.RemoteViews
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import app.tehrawidg.R
import app.tehrawidg.domain.design.Align
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.Face
import app.tehrawidg.domain.design.Hours
import app.tehrawidg.domain.design.Vertical
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.render.Backdrop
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
    private val backdrop: Backdrop,
    private val design: WidgetDesign,
    private val vertical: Vertical,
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

    /** How much larger or smaller the user wants the text. */
    val factor get() = design.textSize.factor

    /** 12 sp grows with the area and the user's font size, but never past what [lines] lines leave room for. */
    fun lineSize(lines: Int, within: Float = height): Float =
        minOf(BASE * factor * fontScale * (height / COMFORTABLE).coerceIn(1f, 1.4f), within / lines / LINE_HEIGHT)

    /** [size], or the largest smaller size at which every one of [texts] fits in [within] without being shortened. */
    fun fit(size: Float, texts: List<String>, within: Float = width): Float {
        val widest = texts.maxOfOrNull { widthOf(it, 1f) } ?: return size
        return if (widest * size <= within) size else within / widest
    }

    /** Measured a little generously, because medium weight is wider. */
    fun widthOf(text: String, size: Float, live: Boolean = false): Float =
        paint(live).measureText(text) / 100f * size * 1.04f

    private fun paint(live: Boolean) = Paint().apply {
        val pixel = design.face == Face.PIXEL
        textSize = if (pixel && !live) 100f * PIXEL_SCALE else 100f
        typeface = if (pixel && live) Typeface.SANS_SERIF else this@TextArea.typeface
    }

    /** Lines, rows and clocks below each other, no wider than [room]. */
    fun text(parts: List<RemoteViews?>, room: Float = width): RemoteViews {
        val right = (margins.widgetWidth - margins.left - room - margins.spare).coerceAtLeast(0f)
        return group(R.layout.widget_text, parts, vertical.gravity or design.align.gravity, margins.left, margins.top, right, margins.bottom)
    }

    fun column(parts: List<RemoteViews?>, left: Float = 0f): RemoteViews =
        group(R.layout.widget_column, parts, if (design.align == Align.END) Gravity.END else Gravity.START, left)

    fun row(vararg parts: RemoteViews?): RemoteViews = group(R.layout.widget_row, parts.toList(), Gravity.CENTER_VERTICAL)

    fun line(text: String, size: Float, bold: Boolean = false): RemoteViews {
        if (design.face == Face.PIXEL) return drawn(text, size)
        val layout = when (backdrop.halo) {
            Backdrop.Halo.NONE -> if (bold) R.layout.widget_line_bold else R.layout.widget_line
            Backdrop.Halo.DARK -> if (bold) R.layout.widget_line_bold_dark else R.layout.widget_line_dark
            Backdrop.Halo.LIGHT -> if (bold) R.layout.widget_line_bold_light else R.layout.widget_line_light
        }
        return styled(layout, size).apply { setTextViewText(R.id.line, withFace(text)) }
    }

    /** The phone's time. The launcher keeps it running and picks the digits of the phone's language. */
    fun clock(size: Float): RemoteViews {
        val layout = when (backdrop.halo) {
            Backdrop.Halo.NONE -> R.layout.widget_clock
            Backdrop.Halo.DARK -> R.layout.widget_clock_dark
            Backdrop.Halo.LIGHT -> R.layout.widget_clock_light
        }
        return styled(layout, size).apply {
            setCharSequence(R.id.line, "setFormat12Hour", withFace(if (design.hours == Hours.H24) H24 else H12))
            setCharSequence(R.id.line, "setFormat24Hour", withFace(if (design.hours == Hours.H12) H12 else H24))
        }
    }

    private fun styled(layout: Int, size: Float) = RemoteViews(context.packageName, layout).apply {
        setTone(context, R.id.line, "setTextColor", backdrop.text)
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
    private fun drawn(text: String, size: Float): RemoteViews {
        val paint = Paint().apply {
            typeface = this@TextArea.typeface
            textSize = size * density * PIXEL_SCALE
        }
        val edge = if (backdrop.halo == Backdrop.Halo.NONE) 0f else 2 * density
        val metrics = paint.fontMetrics
        val bitmap = createBitmap(
            ceil(paint.measureText(text) + 2 * edge).toInt().coerceIn(1, px(margins.widgetWidth).coerceAtLeast(1)),
            ceil(size * density * LINE_HEIGHT).toInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        bitmap.density = context.resources.displayMetrics.densityDpi
        val baseline = (bitmap.height - metrics.ascent - metrics.descent) / 2
        val canvas = Canvas(bitmap)
        if (edge > 0) {
            paint.color = context.getColor(if (backdrop.halo == Backdrop.Halo.DARK) R.color.halo_dark else R.color.halo_light)
            for (dx in -1..1) for (dy in -1..1) canvas.drawText(text, edge + dx * edge / 2, baseline + dy * edge / 2, paint)
        }
        paint.color = when (val tone = backdrop.text) {
            is Tone.Fixed -> tone.color
            is Tone.Following -> context.getColor(tone.color)
        }
        canvas.drawText(text, edge, baseline, paint)
        return RemoteViews(context.packageName, R.layout.widget_pixel_line).apply {
            setImageViewBitmap(R.id.line, bitmap)
            setContentDescription(R.id.line, text)
        }
    }

    private fun group(
        layout: Int,
        parts: List<RemoteViews?>,
        gravity: Int,
        left: Float = 0f,
        top: Float = 0f,
        right: Float = 0f,
        bottom: Float = 0f,
    ) = RemoteViews(context.packageName, layout).apply {
        setViewPadding(R.id.content, px(left), px(top), px(right), px(bottom))
        setInt(R.id.content, "setGravity", gravity)
        removeAllViews(R.id.content) // The launcher reuses the views of the last update.
        parts.filterNotNull().forEach { addView(R.id.content, it) }
    }

    private fun px(dp: Float) = (dp * density).roundToInt()

    companion object {
        /** Height of a line of the system font as a share of its size, with a little to spare. */
        const val LINE_HEIGHT = 1.36f
        const val COMFORTABLE = 74f
        private const val BASE = 12f

        /** Makes the pixel font as tall as the system font of the same size. */
        private const val PIXEL_SCALE = 1.33f
        private const val H12 = "h:mm"
        private const val H24 = "HH:mm"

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
                    backdrop, design, Vertical.TOP, context,
                )
            } else {
                TextArea(
                    width = (size.width.value - 2 * side - 2 * halo).coerceAtLeast(MIN),
                    height = (size.height.value - 2 * top).coerceAtLeast(MIN),
                    headline = null,
                    margins = margins(top),
                    backdrop, design, design.vertical, context,
                )
            }
        }

        private const val MIN = 20f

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
