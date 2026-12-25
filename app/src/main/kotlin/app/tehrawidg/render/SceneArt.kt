package app.tehrawidg.render

import app.tehrawidg.domain.DayPart
import app.tehrawidg.domain.SceneMoment
import app.tehrawidg.domain.SceneWeather
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Draws a scene from the files in `art/app`: a palette, sprites and `scenes.json`, which says what goes where and how
 * colours change with the time of day, the weather and the season. `tools/compose.py` explains the format and does the
 * same on a computer. SceneArtTest compares both, pixel by pixel.
 */
class SceneArt(palette: String, scenes: String, private val loadSprite: (String) -> Pixels) {
    private val colors: Map<String, Int> = Json.parseToJsonElement(palette).jsonObject.getValue("colors").jsonArray
        .associate { it.jsonArray[0].text to (0xFF000000.toInt() or it.jsonArray[1].text.drop(1).toInt(16)) }

    private val root = Json.parseToJsonElement(scenes).jsonObject
    private val frameWidth = root.getValue("frame").jsonArray[0].jsonPrimitive.int
    private val frameHeight = root.getValue("frame").jsonArray[1].jsonPrimitive.int
    private val times = root.getValue("times").jsonObject.keys.associateWith { Time(named("times", it)) }
    private val weathers = root.getValue("weather").jsonObject.mapValues { Weather(it.value.jsonObject) }
    private val scenes = root.getValue("scenes").jsonObject.keys.associateWith { Scene(named("scenes", it)) }
    private val holidays = root.getValue("holidays").jsonObject.mapValues { it.value.jsonArray.map { layer -> Layer(layer.jsonArray, hasRole = false) } }
    private val seasons = root.getValue("seasons").jsonObject.mapValues { season -> season.value.jsonObject.mapValues { swap(it.value) } }
    private val sprites = mutableMapOf<String, Pixels>()

    fun color(name: String): Int = colors.getValue(name)

    fun sprite(name: String): Pixels = synchronized(sprites) { sprites.getOrPut(name) { loadSprite(name) } }

    /** An entry with everything it takes over from another one. */
    private fun named(group: String, key: String): JsonObject {
        val entry = root.getValue(group).jsonObject.getValue(key).jsonObject
        return JsonObject(entry["from"]?.let { named(group, it.text) }.orEmpty() + entry)
    }

    /**
     * The part of the picture kept free for text, from the top left corner, in art pixels. Tall pictures also have a
     * headline: a strip above the sun that is nearly as wide as the picture.
     */
    class TextSpace(val right: Int, val bottom: Int, val headlineRight: Int, val headlineBottom: Int) {
        /** [margin] keeps stars, clouds and rain from touching the last line. Pictures with a bleed need at least as much. */
        fun contains(x: Int, y: Int, margin: Int = 0) =
            (x < right + margin / 2 && y < bottom + margin) ||
                (headlineBottom > 0 && x < headlineRight && y < headlineBottom + margin)
    }

    /** [bleed] is how many columns more the picture has on each side than the widget it is for. */
    fun textSpace(sceneName: String, width: Int, extraTop: Int, bleed: Int): TextSpace =
        scenes.getValue(sceneName).let { it.textSpace(it.left(width + 2 * bleed) - bleed, extraTop) }

    private fun Scene.textSpace(left: Int, extraTop: Int) = TextSpace(
        right = calm[2] + left,
        bottom = stretch(calm[3], extraTop),
        headlineRight = headline[0] + left,
        headlineBottom = if (extraTop >= TALL) stretch(headline[1], extraTop) - 11 else 0,
    )

    /**
     * A wider picture shows more of the scene. [extraTop] rows stretch the sky and leave the ground alone. The sun or
     * moon is left out where it would be [isCovered] by something.
     */
    fun compose(sceneName: String, moment: SceneMoment, width: Int, extraTop: Int, isCovered: (Int, Int) -> Boolean = { _, _ -> false }): Pixels =
        Painter(scenes.getValue(sceneName), moment, width, extraTop, isCovered).paint()

    /**
     * One picture of a moving scene, for the app's own screens. Widgets can't move. No room is kept for text, and
     * everything starts from where it is in the still picture. Meant for about ten pictures a second.
     */
    fun frame(sceneName: String, moment: SceneMoment, width: Int, tick: Int): Pixels =
        Painter(scenes.getValue(sceneName), moment, width, extraTop = 0, isCovered = { _, _ -> false }, tick).paint()

    /** Extra width goes to both sides, unless high mountains at the left would get behind the text. */
    private fun Scene.left(width: Int) = minOf((width - frameWidth).floorDiv(2), mostLeft)

    /** One picture in the making. */
    private inner class Painter(val scene: Scene, val moment: SceneMoment, val width: Int, val extraTop: Int, val isCovered: (Int, Int) -> Boolean, val tick: Int? = null) {
        val height = frameHeight + extraTop
        val image = Pixels(width, height)
        val left = scene.left(width)
        val text = scene.textSpace(left, extraTop)
        val part = moment.part.key
        val season = moment.season.name.lowercase()
        val weather = if (moment.weather == SceneWeather.CLEAR) Weather.CLEAR else weathers.getValue(moment.weather.name.lowercase())
        val time = times.getValue(
            when {
                weather.lights == null -> scene.light[part] ?: part
                moment.part == DayPart.DAY -> weather.lights[0]
                moment.part == DayPart.NIGHT -> weather.lights[2]
                else -> weather.lights[1]
            },
        )

        /** Frame row to picture row. */
        fun stretch(y: Int) = scene.stretch(y, extraTop)

        /** Where stars, clouds and rain have to stay away. */
        private fun isText(x: Int, y: Int) = tick == null && text.contains(x, y, margin = 4)

        /** Moves [start] on by [by] and brings it back at the other side, [size] being all the way round. */
        private fun around(start: Int, by: Int, size: Int) = if (tick == null) start else (start + by).mod(size)

        /** Whole numbers that look random and are the same every time. */
        inner class Dice(var seed: Long) {
            fun roll(range: Int): Int {
                seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
                return ((seed shr 8) % range).toInt()
            }
        }

        fun paint(): Pixels {
            drawSky()
            val at = scene.body[part].takeIf { time.body != null && (moment.part != DayPart.NIGHT || moment.moonAge != null) }
            val body = at?.let { (x, y) -> x + left to stretch(y) }?.takeUnless { (x, y) -> isCovered(x, y) }
            if (time.stars) drawStars(body)
            for (streak in time.streaks) {
                if (!isText(streak.x + left, stretch(streak.y))) streak.draw(stretch(streak.y))
            }
            if (body != null) when (time.body) {
                "low_sun" -> {
                    disc(body, 8, color("taxi"))
                    disc(body, 6, color("lamp"))
                }
                "sun" -> {
                    disc(body, 6, color("lamp"))
                    disc(body, 4, color("snow"))
                }
                "moon" -> drawMoon(body, moment.moonAge ?: 0.0)
            }
            drawClouds()
            drawGround()
            for (light in scene.lights[part].orEmpty()) light.draw(light.y + extraTop, if (light.isOfTaxi) drive else 0)
            for (thing in holidays[moment.holiday?.name?.lowercase()].orEmpty()) draw(thing, thing.x, thing.y + extraTop, "holiday")
            drawAir()
            return image
        }

        private fun drawSky() {
            var y = 0
            for ((color, end) in time.sky) {
                while (y < stretch(end)) image.fillRow(y++, color)
            }
            if (!time.soft) return
            for ((above, below) in time.sky.zipWithNext()) {
                val edge = stretch(above.second)
                image.fillRow(edge - 4, below.first)
                image.fillRow(edge - 2, below.first)
                image.fillRow(edge + 1, above.first)
            }
        }

        /** The same sky every night, with no stars behind the text or the moon. */
        private fun drawStars(moon: Pair<Int, Int>?) {
            val dice = Dice(1405)
            repeat((26 + extraTop / 2) * width / frameWidth) { i ->
                val x = dice.roll(width)
                val y = 1 + dice.roll(30 + extraTop)
                val clear = moon == null || max(abs(x - moon.first), abs(y - moon.second)) > 9
                val twinkles = tick != null && tick > 0 && (tick / 5 + 7 * i) % 60 == 0
                if (clear && !twinkles && !isText(x, y)) image[x, y] = color(if (i % 3 == 0) "lamp" else "mist")
            }
        }

        private fun disc(center: Pair<Int, Int>, r: Int, color: Int) {
            for (y in -r..r) for (x in -r..r) {
                if (5 * (x * x + y * y) <= 5 * r * r + 3 * r) image[center.first + x, center.second + y] = color
            }
        }

        /** As seen from the north: the right side is lit while the moon grows, the left while it shrinks. */
        private fun drawMoon(center: Pair<Int, Int>, age: Double) {
            val r = 6
            val edge = cos(2 * PI * age)
            for (y in -r..r) {
                val half = sqrt(r * r + 0.6 * r - y * y)
                for (x in -r..r) {
                    val lit = if (age < 0.5) x > edge * half else x < -edge * half
                    if (abs(x) <= half && lit) image[center.first + x, center.second + y] = color("lamp")
                }
            }
        }

        /** Clouds never touch the text. In wide pictures the same ones come again. */
        private fun drawClouds() {
            val drift = (tick ?: 0) / 8 % frameWidth
            for (cloud in weather.clouds) {
                // Lightning strikes about every five seconds.
                if (cloud.sprite == "bolt" && tick != null && tick % 50 >= 5) continue
                val art = sprite(cloud.sprite)
                for (again in -2..2) {
                    val x = cloud.x + again * frameWidth + drift
                    val y = stretch(cloud.y) - art.height / 2
                    if (!isText(left + x - art.width / 2, y)) draw(cloud, x, y, "cloud")
                }
            }
        }

        private fun drawGround() {
            var veiled = weather.veil == null
            for (layer in scene.layers) {
                if (!layer.isHere(season, weather)) continue
                if (!veiled && layer.role !in FAR) {
                    drawVeil(weather.veil!!)
                    veiled = true
                }
                draw(layer, layer.x + if (layer.sprite == TAXI) drive else 0, layer.y + extraTop, layer.role, snowy = weather.cover && "bare" !in layer.tags)
            }
        }

        /** Fog and smog get thicker towards the ground, in front of everything far away. */
        private fun drawVeil(veil: List<Int>) {
            val (first, last, most) = veil
            for (y in max(0, first + extraTop) until last + extraTop) for (x in 0 until width) {
                if (BAYER[y % 4 * 4 + x % 4] * (last - first) < most * (y - extraTop - first) && !isText(x, y)) {
                    image[x, y] = time.bank
                }
            }
        }

        private val now = tick ?: 0

        /** How far the taxi is from its place at the kerb. After the edge of the picture there is a gap until the next one. */
        private val drive: Int = scene.layers.firstOrNull { it.sprite == TAXI }?.let { taxi ->
            val w = sprite(TAXI).width
            val start = left + taxi.x - w / 2 + w
            around(start, now, width + 2 * w) - start
        } ?: 0

        private val Line.isOfTaxi get() = scene.layers.any { it.sprite == TAXI && x - it.x in 10..20 && y - it.y in 0..10 }

        private fun drawAir() {
            val dice = Dice(57)
            val area = width * height
            repeat(weather.rain * area / (frameWidth * frameHeight)) {
                val x = around(dice.roll(width + 2), -2 * now, width + 2)
                val y = around(dice.roll(height), 4 * now, height)
                for (k in 0 until 4) if (!isText(x - k / 2, y + k)) image[x - k / 2, y + k] = time.drop
            }
            repeat(weather.specks * area / (frameWidth * frameHeight)) { i ->
                // Snow falls, the larger flakes faster. Dust blows past.
                val x = around(dice.roll(width), if (weather.cover) now / 6 else 2 * now, width)
                val y = around(dice.roll(height), if (weather.cover) now * (if (i % weather.double == 0) 2 else 1) / 2 else 0, height)
                for (k in 0 until if (i % weather.double == 0) 2 else 1) {
                    if (!isText(x + k, y)) image[x + k, y] = time.drop
                }
            }
            repeat(weather.banks * width / frameWidth) {
                val x = around(dice.roll(width + 20), now / 6, width + 20) - 20
                val y = scene.horizon + extraTop - 8 + dice.roll(frameHeight - scene.horizon + 4)
                val length = 10 + dice.roll(24)
                for (k in 0 until length) {
                    if (isText(x + k, y - 1)) continue
                    image[x + k, y] = time.bank
                    if (k > 3 && k < length - 5) image[x + k, y - 1] = time.bank
                }
            }
        }

        /** [x] is the centre in the frame, [y] the first row in the picture. */
        private fun draw(layer: Layer, x: Int, y: Int, role: String, snowy: Boolean = false) {
            val art = sprite(layer.sprite)
            val swap = swaps.getOrPut(role to layer.tags) { swapFor(role, layer.tags) }
            val snow = time.common.of(color("snow"))
            val w = art.width
            val x0 = left + x - w / 2
            // Wide strips repeat as a mirror image where a very wide widget runs past them.
            val columns = if (w > frameWidth) 0 until width else max(0, x0) until minOf(width, x0 + w)
            for (column in columns) {
                var sx = (column - x0).mod(2 * w)
                if (sx >= w) sx = 2 * w - 1 - sx
                if (layer.flip) sx = w - 1 - sx
                for (sy in 0 until art.height) {
                    val color = art[sx, sy]
                    if (color ushr 24 == 0) continue
                    val fallen = snowy && (sy == 0 || art[sx, sy - 1] ushr 24 == 0)
                    image[column, sy + y] = if (fallen) snow else swap[color] ?: color
                }
            }
        }

        private val swaps = mutableMapOf<Pair<String, List<String>>, Map<Int, Int>>()

        /** The colours that change: first with the season, then the weather, then the light. */
        private fun swapFor(role: String, tags: List<String>): Map<Int, Int> {
            val steps = tags.mapNotNull { seasons[season]?.get(it) } +
                listOfNotNull(weather.swap[role]) + (time.common + time.byRole[role].orEmpty())
            return colors.values.associateWith { steps.fold(it) { color, step -> step.of(color) } }
        }

        private fun Line.draw(row: Int, by: Int = 0) {
            for (i in 0 until length) image[x + left + by + i, row] = color
        }
    }

    private fun Map<Int, Int>.of(color: Int) = this[color] ?: color

    private fun swap(json: JsonElement?) =
        json?.jsonObject.orEmpty().entries.associate { (from, to) -> color(from) to color(to.text) }

    private inner class Time(json: JsonObject) {
        val sky = json.getValue("sky").jsonArray.map { color(it.jsonArray[0].text) to it.jsonArray[1].jsonPrimitive.int }
        val soft = json["soft"]?.jsonPrimitive?.boolean == true
        val stars = json["stars"]?.jsonPrimitive?.boolean == true
        val body = json["body"]?.takeIf { it != JsonNull }?.text
        val streaks = json["streaks"].lines()
        val drop = color(json["drop"]?.text ?: "snow")
        val bank = color(json["bank"]?.text ?: "mist")
        val common = swap(json.getValue("swap"))
        val byRole = ROLES.associateWith { swap(json[it]) }
    }

    private class Weather(json: JsonObject) {
        /** The kinds of light by day, at dawn and dusk, and at night. Null leaves the light as it is. */
        val lights = json["lights"]?.jsonArray?.map { it.text }
        val clouds = json["clouds"]?.jsonArray.orEmpty().map { Layer(it.jsonArray, hasRole = false) }
        val veil = json["veil"]?.jsonArray?.map { it.jsonPrimitive.int }
        val rain = json.count("rain")
        val specks = json.count("specks")
        val double = json.count("double")
        val banks = json.count("banks")
        val cover = json["cover"]?.jsonPrimitive?.boolean == true
        val wet = json["wet"]?.jsonPrimitive?.boolean == true
        lateinit var swap: Map<String, Map<Int, Int>>

        private fun JsonObject.count(key: String) = this[key]?.jsonPrimitive?.int ?: 0

        companion object {
            val CLEAR = Weather(JsonObject(emptyMap())).also { it.swap = emptyMap() }
        }
    }

    init {
        for ((name, weather) in weathers) {
            weather.swap = root.getValue("weather").jsonObject.getValue(name).jsonObject["swap"]?.jsonObject.orEmpty().mapValues { swap(it.value) }
        }
    }

    private inner class Scene(json: JsonObject) {
        val horizon = (json["horizon"] ?: root.getValue("horizon")).jsonPrimitive.int
        val calm = json.getValue("calm").jsonArray.map { it.jsonPrimitive.int }
        val mostLeft = json["most_left"]?.jsonPrimitive?.int ?: Int.MAX_VALUE
        val headline = json.getValue("headline").jsonArray.map { it.jsonPrimitive.int }
        val body = json.getValue("body").jsonObject.mapValues { (_, at) -> at.jsonArray.map { it.jsonPrimitive.int } }
        val light = json["light"]?.jsonObject.orEmpty().mapValues { it.value.text }
        val layers = json.getValue("layers").jsonArray.map { Layer(it.jsonArray, hasRole = true) }
        val lights = json["lights"]?.jsonObject.orEmpty().mapValues { it.value.lines() }

        fun stretch(y: Int, extraTop: Int) = if (y <= horizon) y * (horizon + extraTop) / horizon else y + extraTop
    }

    private class Layer(json: JsonArray, hasRole: Boolean) {
        val sprite = json[0].text
        val x = json[1].jsonPrimitive.int
        val y = json[2].jsonPrimitive.int
        val role = if (hasRole) json[3].text else ""
        val tags = json.drop(if (hasRole) 4 else 3).map { it.text }
        val flip = "flip" in tags
        private val only = tags.filter { it.startsWith("only:") }.map { it.removePrefix("only:") }

        fun isHere(season: String, weather: Weather) =
            (only.isEmpty() || season in only) && "not:$season" !in tags && !("dry" in tags && weather.wet)
    }

    /** A thin horizontal line of one colour: a cloud, a lit window, a headlight. */
    private inner class Line(json: JsonArray) {
        val x = json[0].jsonPrimitive.int
        val y = json[1].jsonPrimitive.int
        val length = json[2].jsonPrimitive.int
        val color = color(json[3].text)
    }

    private fun JsonElement?.lines() = this?.jsonArray.orEmpty().map { Line(it.jsonArray) }

    private companion object {
        /** Extra rows from which a picture counts as tall. */
        const val TALL = 50
        const val TAXI = "taxi"
        val FAR = setOf("background", "city", "mountain")
        val ROLES = FAR + setOf("landmark", "truss", "water", "tree", "foreground", "cloud", "holiday")
        val BAYER = intArrayOf(0, 8, 2, 10, 12, 4, 14, 6, 3, 11, 1, 9, 15, 7, 13, 5)
        val DayPart.key get() = name.lowercase()
        val JsonElement.text get() = jsonPrimitive.content
    }
}
