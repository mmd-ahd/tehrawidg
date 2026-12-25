package app.tehrawidg.domain.design

import app.tehrawidg.domain.TemperatureUnit
import app.tehrawidg.domain.WindUnit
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
    val layout: List<Slot> = kind.elements.map { Slot(it, visible = it !in kind.optional) },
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
    val wind: WindChoice = WindChoice.APP,
    val icons: IconStyle = IconStyle.PIXEL,
    /** The cities of a world clock, in order. */
    val cities: List<City> = if (kind == WidgetKind.WORLD) City.FIRST_CHOICE else emptyList(),
    /** Null means the first saved place. */
    val placeId: String? = null,
    val tap: TapAction = TapAction.OpenApp,
) {
    fun shows(element: Element) = layout.any { it.element == element && it.visible }

    /** Downloaded data must say how old it is, and a clock must show the time. Something has to be left, except on a scene. */
    fun isRequired(element: Element) = kind != WidgetKind.SCENE &&
        (element in REQUIRED || layout.filter { it.visible }.map { it.element } == listOf(element))

    /** The same design with everything in range, whatever file it came from. */
    fun repaired(): WidgetDesign {
        val known = layout.filter { it.element in kind.elements }.distinctBy { it.element }
        val missing = kind.elements - known.map { it.element }.toSet()
        return copy(
            background = if (kind == WidgetKind.SCENE && background !is Background.Scene) Background.Scene() else background.repaired(),
            text = if (text is TextColor.Custom) TextColor.Custom(opaque(text.color)) else text,
            layout = (known + missing.map { Slot(it, visible = false) }).let { slots ->
                val empty = kind != WidgetKind.SCENE && slots.none { it.visible || it.element in REQUIRED }
                slots.mapIndexed { i, slot -> if (isRequired(slot.element) || empty && i == 0) slot.copy(visible = true) else slot }
            },
            padding = padding.coerceIn(PADDING),
            borderColor = opaque(borderColor),
            opacity = opacity.coerceIn(OPACITY),
            cities = if (kind == WidgetKind.WORLD) City.repaired(cities) else emptyList(),
        )
    }

    companion object {
        const val INK = 0xFF12141F.toInt()
        val PADDING = 4..28
        val OPACITY = 20..100
        private val REQUIRED = setOf(Element.AGE, Element.TIME, Element.AQI)
    }
}

private fun opaque(color: Int) = color or 0xFF000000.toInt()

/** [optional] elements start out hidden. */
@Serializable
enum class WidgetKind(val elements: List<Element>, val optional: Set<Element> = emptySet()) {
    @SerialName("weather")
    WEATHER(listOf(Element.TEMPERATURE, Element.PLACE, Element.RANGE, Element.CONDITION, Element.AGE, Element.ICON, Element.WIND), setOf(Element.ICON, Element.WIND)),

    @SerialName("clock")
    CLOCK(listOf(Element.TIME, Element.JALALI, Element.GREGORIAN)),

    @SerialName("hourly")
    HOURLY(listOf(Element.PLACE, Element.TEMPERATURE, Element.AGE, Element.RAIN)),

    @SerialName("daily")
    DAILY(listOf(Element.PLACE, Element.TEMPERATURE, Element.AGE, Element.RAIN)),

    @SerialName("analog")
    ANALOG(listOf(Element.TIME, Element.JALALI, Element.GREGORIAN)),

    @SerialName("world")
    WORLD(listOf(Element.TIME, Element.DAY)),

    @SerialName("date")
    DATE(listOf(Element.JALALI, Element.GREGORIAN, Element.WEEKDAY)),

    @SerialName("air")
    AIR(listOf(Element.AQI, Element.LEVEL, Element.PLACE, Element.ADVICE, Element.AGE, Element.PARTICLES), setOf(Element.PARTICLES)),

    @SerialName("sun")
    SUN(listOf(Element.SUN, Element.DAYLIGHT, Element.MOON, Element.PLACE)),

    /** The art itself, with nothing on it unless the user asks. */
    @SerialName("scene")
    SCENE(listOf(Element.TIME, Element.TEMPERATURE, Element.JALALI, Element.GREGORIAN), Element.entries.toSet()),
    ;

    /** Shows something about one city. */
    val hasPlace get() = this in setOf(WEATHER, HOURLY, DAILY, AIR, SUN, SCENE)
    val hasTemperature get() = this in setOf(WEATHER, HOURLY, DAILY, SCENE)
    val hasIcons get() = this in setOf(WEATHER, HOURLY, DAILY)

    /** Writes a time of day somewhere, even if only the age of its data. */
    val hasTimes get() = this != ANALOG && this != DATE

    /** One block of text that can stand at the top, in the middle or at the bottom. The others fill the widget. */
    val isOneBlock get() = this in setOf(WEATHER, CLOCK, DATE)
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
    @SerialName("icon") ICON,
    @SerialName("rain") RAIN,
    @SerialName("day") DAY,
    @SerialName("weekday") WEEKDAY,
    @SerialName("aqi") AQI,
    @SerialName("level") LEVEL,
    @SerialName("advice") ADVICE,
    @SerialName("particles") PARTICLES,
    @SerialName("sun") SUN,
    @SerialName("daylight") DAYLIGHT,
    @SerialName("moon") MOON,
    @SerialName("wind") WIND,
}

@Serializable
data class Slot(val element: Element, val visible: Boolean = true)

@Serializable
sealed interface Background {
    fun repaired(): Background = this

    @Serializable
    @SerialName("scene")
    data class Scene(
        val light: SceneLight = SceneLight.REAL,
        val view: SceneView = SceneView.AZADI,
        /** Clouds, rain, snow, dust and smog as they are outside. */
        val weather: Boolean = true,
        /** Seasons, Nowruz and Yalda. */
        val calendar: Boolean = true,
    ) : Background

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

/** A place in Tehran, or a rule that picks one. */
@Serializable
enum class SceneView(val landmark: Landmark?) {
    @SerialName("azadi") AZADI(Landmark.AZADI),
    @SerialName("milad") MILAD(Landmark.MILAD),
    @SerialName("tabiat") TABIAT(Landmark.TABIAT),
    @SerialName("damavand") DAMAVAND(Landmark.DAMAVAND),
    @SerialName("valiasr") VALIASR(Landmark.VALIASR),
    @SerialName("bazaar") BAZAAR(Landmark.BAZAAR),
    @SerialName("golestan") GOLESTAN(Landmark.GOLESTAN),
    @SerialName("darband") DARBAND(Landmark.DARBAND),

    /** Another place every day. */
    @SerialName("rotate") ROTATE(null),

    /** The place that suits the weather outside. */
    @SerialName("match") MATCH(null),
}

/** How weather symbols are drawn. */
@Serializable
enum class IconStyle {
    @SerialName("pixel") PIXEL,
    @SerialName("outline") OUTLINE,
    @SerialName("filled") FILLED,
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
enum class WindChoice(val unit: WindUnit?) {
    @SerialName("app") APP(null),
    @SerialName("kmh") KMH(WindUnit.KMH),
    @SerialName("ms") MS(WindUnit.MS),
    @SerialName("mph") MPH(WindUnit.MPH),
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
