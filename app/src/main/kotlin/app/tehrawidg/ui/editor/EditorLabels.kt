package app.tehrawidg.ui.editor

import androidx.annotation.StringRes
import app.tehrawidg.R
import app.tehrawidg.domain.design.Align
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.Corners
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.Face
import app.tehrawidg.domain.design.Hours
import app.tehrawidg.domain.design.PixelSize
import app.tehrawidg.domain.design.SceneLight
import app.tehrawidg.domain.design.TextSize
import app.tehrawidg.domain.design.UnitChoice
import app.tehrawidg.domain.design.Vertical
import app.tehrawidg.domain.design.WidgetKind

@get:StringRes
val WidgetKind.label: Int
    get() = when (this) {
        WidgetKind.WEATHER -> R.string.kind_weather
        WidgetKind.CLOCK -> R.string.kind_clock
    }

@get:StringRes
val SceneLight.label: Int
    get() = when (this) {
        SceneLight.REAL -> R.string.light_real
        SceneLight.DAWN -> R.string.light_dawn
        SceneLight.DAY -> R.string.light_day
        SceneLight.SUNSET -> R.string.light_sunset
        SceneLight.NIGHT -> R.string.light_night
    }

@get:StringRes
val PixelSize.label: Int
    get() = when (this) {
        PixelSize.SMALL -> R.string.size_small
        PixelSize.MEDIUM -> R.string.size_medium
        PixelSize.LARGE -> R.string.size_large
    }

@get:StringRes
val Face.label: Int
    get() = when (this) {
        Face.SANS -> R.string.font_sans
        Face.CONDENSED -> R.string.font_condensed
        Face.SERIF -> R.string.font_serif
        Face.MONO -> R.string.font_mono
        Face.PIXEL -> R.string.font_pixel
    }

@get:StringRes
val TextSize.label: Int
    get() = when (this) {
        TextSize.SMALL -> R.string.size_small
        TextSize.NORMAL -> R.string.text_normal
        TextSize.LARGE -> R.string.size_large
    }

@get:StringRes
val Align.label: Int
    get() = when (this) {
        Align.START -> R.string.align_start
        Align.CENTER -> R.string.align_center
        Align.END -> R.string.align_end
    }

@get:StringRes
val Vertical.label: Int
    get() = when (this) {
        Vertical.TOP -> R.string.vertical_top
        Vertical.CENTER -> R.string.vertical_center
        Vertical.BOTTOM -> R.string.vertical_bottom
    }

@get:StringRes
val Border.label: Int
    get() = when (this) {
        Border.NONE -> R.string.border_none
        Border.THIN -> R.string.border_thin
        Border.THICK -> R.string.border_thick
    }

@get:StringRes
val UnitChoice.label: Int
    get() = when (this) {
        UnitChoice.APP -> R.string.unit_app
        UnitChoice.CELSIUS -> R.string.celsius
        UnitChoice.FAHRENHEIT -> R.string.fahrenheit
    }

@get:StringRes
val Hours.label: Int
    get() = when (this) {
        Hours.PHONE -> R.string.hours_phone
        Hours.H12 -> R.string.hours_12
        Hours.H24 -> R.string.hours_24
    }

@get:StringRes
val Element.label: Int
    get() = when (this) {
        Element.TEMPERATURE -> R.string.line_temperature
        Element.PLACE -> R.string.line_place
        Element.RANGE -> R.string.line_range
        Element.CONDITION -> R.string.line_condition
        Element.AGE -> R.string.line_age
        Element.TIME -> R.string.line_time
        Element.JALALI -> R.string.line_jalali
        Element.GREGORIAN -> R.string.line_gregorian
    }

/** Null for corners with a size, which is shown as a number. */
@get:StringRes
val Corners.label: Int?
    get() = when (this) {
        Corners.SYSTEM -> R.string.corners_system
        Corners.SQUARE -> R.string.corners_square
        else -> null
    }
