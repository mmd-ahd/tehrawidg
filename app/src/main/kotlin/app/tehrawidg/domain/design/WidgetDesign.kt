package app.tehrawidg.domain.design

import app.tehrawidg.domain.TemperatureUnit
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * How one widget looks and what it does. Every placed widget has its own copy.
 *
 * Saved as JSON on the phone and in exported files, so names here are part of the file format.
 */
@Serializable
data class WidgetDesign(
    val kind: WidgetKind,
    val background: Background = Background.Scene(),
    val text: TextColor = TextColor.Auto,
    val face: Face = Face.SANS,
    val textSize: TextSize = TextSize.NORMAL,
    val bold: Boolean = false,
    /** Every element of the kind once, in display order. */
    val layout: List<Slot> = kind.elements.map(::Slot),
    val align: Align = Align.START,
    /** Scenes keep their text in the open sky at the top, so this only counts for other backgrounds. */
    val vertical: Vertical = Vertical.TOP,
    val padding: Int = 12,
    val corners: Corners = Corners.SYSTEM,
    val border: Border = Border.NONE,
    val borderColor: Int = INK,
    val shadow: Boolean = false,
    /** Of the background, in percent. Text is always solid. */
    val opacity: Int = 100,
    val unit: UnitChoice = UnitChoice.APP,
    val hours: Hours = Hours.PHONE,
    /** Null means the first saved place. */
    val placeId: String? = null,
    val tap: TapAction = TapAction.OpenApp,
) {
    fun shows(element: Element) = layout.any { it.element == element && it.visible }

    /** Weather must say how old it is, and a clock must show the time. The editor can't hide these. */
    fun isRequired(element: Element) = when (kind) {
        WidgetKind.WEATHER -> element == Element.AGE
        WidgetKind.CLOCK -> element == Element.TIME
    }

    /** The same design with everything in range, whatever file it came from. */
    fun repaired(): WidgetDesign {
        val known = layout.filter { it.element in kind.elements }.distinctBy { it.element }
        val missing = kind.elements - known.map { it.element }.toSet()
        return copy(
            background = background.repaired(),
            text = if (text is TextColor.Custom) TextColor.Custom(opaque(text.color)) else text,
            layout = (known + missing.map { Slot(it, visible = false) }).map { if (isRequired(it.element)) it.copy(visible = true) else it },
            padding = padding.coerceIn(PADDING),
            borderColor = opaque(borderColor),
            opacity = opacity.coerceIn(OPACITY),
        )
    }

    companion object {
        const val INK = 0xFF12141F.toInt()
        val PADDING = 4..28
        val OPACITY = 20..100
    }
}

private fun opaque(color: Int) = color or 0xFF000000.toInt()

@Serializable
enum class WidgetKind(val elements: List<Element>) {
    @SerialName("weather")
    WEATHER(listOf(Element.TEMPERATURE, Element.PLACE, Element.RANGE, Element.CONDITION, Element.AGE)),

    @SerialName("clock")
    CLOCK(listOf(Element.TIME, Element.JALALI, Element.GREGORIAN)),
}

@Serializable
enum class Element {
    @SerialName("temperature") TEMPERATURE,
    @SerialName("place") PLACE,
    @SerialName("range") RANGE,
    @SerialName("condition") CONDITION,
    @SerialName("age") AGE,
    @SerialName("time") TIME,
    @SerialName("jalali") JALALI,
    @SerialName("gregorian") GREGORIAN,
}

@Serializable
data class Slot(val element: Element, val visible: Boolean = true)

@Serializable
sealed interface Background {
    fun repaired(): Background = this

    @Serializable
    @SerialName("scene")
    data class Scene(val light: SceneLight = SceneLight.REAL) : Background

    @Serializable
    @SerialName("solid")
    data class Solid(val color: Int) : Background {
        override fun repaired() = Solid(opaque(color))
    }

    @Serializable
    @SerialName("gradient")
    data class Gradient(val top: Int, val bottom: Int) : Background {
        override fun repaired() = Gradient(opaque(top), opaque(bottom))
    }

    /** The phone's wallpaper colours, on Android 12 and later. */
    @Serializable
    @SerialName("system")
    data object System : Background

    @Serializable
    @SerialName("transparent")
    data object Transparent : Background

    /** [file] is a name in the app's own photo folder. It is never exported. */
    @Serializable
    @SerialName("photo")
    data class Photo(val file: String, val pixels: PixelSize = PixelSize.MEDIUM, val appColors: Boolean = false) : Background
}

@Serializable
enum class SceneLight {
    /** The light outside right now. */
    @SerialName("real") REAL,
    @SerialName("dawn") DAWN,
    @SerialName("day") DAY,
    @SerialName("sunset") SUNSET,
    @SerialName("night") NIGHT,
}

/** The side of one drawn pixel, in dp. */
@Serializable
enum class PixelSize(val dp: Float) {
    @SerialName("small") SMALL(2.5f),
    @SerialName("medium") MEDIUM(5f),
    @SerialName("large") LARGE(9f),
}

@Serializable
sealed interface TextColor {
    /** Ink or snow, whichever is easier to read. */
    @Serializable
    @SerialName("auto")
    data object Auto : TextColor

    /** Made a little lighter or darker where it would be hard to read. */
    @Serializable
    @SerialName("custom")
    data class Custom(val color: Int) : TextColor
}

/** Android widgets can only use the phone's own fonts for text that runs by itself, like a clock. */
@Serializable
enum class Face {
    @SerialName("sans") SANS,
    @SerialName("condensed") CONDENSED,
    @SerialName("serif") SERIF,
    @SerialName("mono") MONO,

    /** Drawn as a picture by the app. The live clock keeps the phone's font. */
    @SerialName("pixel") PIXEL,
}

@Serializable
enum class TextSize(val factor: Float) {
    @SerialName("small") SMALL(0.85f),
    @SerialName("normal") NORMAL(1f),
    @SerialName("large") LARGE(1.25f),
}

@Serializable
enum class Align {
    @SerialName("start") START,
    @SerialName("center") CENTER,
    @SerialName("end") END,
}

@Serializable
enum class Vertical {
    @SerialName("top") TOP,
    @SerialName("center") CENTER,
    @SerialName("bottom") BOTTOM,
}

@Serializable
enum class Corners(val dp: Int?) {
    @SerialName("system") SYSTEM(null),
    @SerialName("square") SQUARE(0),
    @SerialName("r8") R8(8),
    @SerialName("r16") R16(16),
    @SerialName("r24") R24(24),
    @SerialName("r32") R32(32),
}

@Serializable
enum class Border {
    @SerialName("none") NONE,
    @SerialName("thin") THIN,
    @SerialName("thick") THICK,
}

@Serializable
enum class UnitChoice(val unit: TemperatureUnit?) {
    @SerialName("app") APP(null),
    @SerialName("celsius") CELSIUS(TemperatureUnit.CELSIUS),
    @SerialName("fahrenheit") FAHRENHEIT(TemperatureUnit.FAHRENHEIT),
}

@Serializable
enum class Hours {
    @SerialName("phone") PHONE,
    @SerialName("h12") H12,
    @SerialName("h24") H24,
}

@Serializable
sealed interface TapAction {
    @Serializable
    @SerialName("open")
    data object OpenApp : TapAction

    @Serializable
    @SerialName("refresh")
    data object Refresh : TapAction

    @Serializable
    @SerialName("alarms")
    data object Alarms : TapAction

    @Serializable
    @SerialName("app")
    data class OtherApp(val packageName: String) : TapAction

    @Serializable
    @SerialName("nothing")
    data object Nothing : TapAction
}
