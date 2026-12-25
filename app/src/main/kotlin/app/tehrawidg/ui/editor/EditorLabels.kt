package app.tehrawidg.ui.editor

import androidx.annotation.StringRes
import app.tehrawidg.R
import app.tehrawidg.domain.design.Align
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.Corners
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.Face
import app.tehrawidg.domain.design.Hours
import app.tehrawidg.domain.design.IconStyle
import app.tehrawidg.domain.design.Landmark
import app.tehrawidg.domain.design.PixelSize
import app.tehrawidg.domain.design.SceneLight
import app.tehrawidg.domain.design.SceneView
import app.tehrawidg.domain.design.TextSize
import app.tehrawidg.domain.design.UnitChoice
import app.tehrawidg.domain.design.Vertical
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.domain.design.WindChoice
import app.tehrawidg.ui.places.label

@get:StringRes
val WidgetKind.label: Int
    get() = when (this) {
        WidgetKind.WEATHER -> R.string.widget_weather_name
        WidgetKind.CLOCK -> R.string.widget_clock_name
        WidgetKind.HOURLY -> R.string.widget_hourly_name
        WidgetKind.DAILY -> R.string.widget_daily_name
        WidgetKind.ANALOG -> R.string.widget_analog_name
        WidgetKind.WORLD -> R.string.widget_world_name
        WidgetKind.DATE -> R.string.widget_date_name
        WidgetKind.AIR -> R.string.widget_air_name
        WidgetKind.SUN -> R.string.widget_sun_name
        WidgetKind.SCENE -> R.string.widget_scene_name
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
val WindChoice.label: Int
    get() = unit?.label ?: R.string.unit_app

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
        Element.ICON -> R.string.line_icon
        Element.RAIN -> R.string.line_rain
        Element.DAY -> R.string.line_day
        Element.WEEKDAY -> R.string.line_weekday
        Element.AQI -> R.string.line_aqi
        Element.LEVEL -> R.string.line_level
        Element.ADVICE -> R.string.line_advice
        Element.PARTICLES -> R.string.line_particles
        Element.SUN -> R.string.line_sun
        Element.DAYLIGHT -> R.string.line_daylight
        Element.MOON -> R.string.line_moon
        Element.WIND -> R.string.line_wind
    }

/** Null for corners with a size, which is shown as a number. */
@get:StringRes
val Corners.label: Int?
    get() = when (this) {
        Corners.SYSTEM -> R.string.corners_system
        Corners.SQUARE -> R.string.corners_square
        else -> null
    }

@get:StringRes
val Landmark.label: Int
    get() = when (this) {
        Landmark.AZADI -> R.string.scene_azadi
        Landmark.MILAD -> R.string.scene_milad
        Landmark.TABIAT -> R.string.scene_tabiat
        Landmark.DAMAVAND -> R.string.scene_damavand
        Landmark.VALIASR -> R.string.scene_valiasr
        Landmark.BAZAAR -> R.string.scene_bazaar
        Landmark.GOLESTAN -> R.string.scene_golestan
        Landmark.DARBAND -> R.string.scene_darband
    }

@get:StringRes
val SceneView.label: Int
    get() = landmark?.label ?: if (this == SceneView.ROTATE) R.string.scene_rotate else R.string.scene_match

@get:StringRes
val IconStyle.label: Int
    get() = when (this) {
        IconStyle.PIXEL -> R.string.icons_pixel
        IconStyle.OUTLINE -> R.string.icons_outline
        IconStyle.FILLED -> R.string.icons_filled
    }
