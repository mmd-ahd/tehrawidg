package app.tehrawidg.render

import app.tehrawidg.domain.DayPart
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
 * colours change with the time of day. `tools/compose.py` does the same on a computer and SceneArtTest compares both.
 */
class SceneArt(palette: String, scenes: String, private val loadSprite: (String) -> Pixels) {
    private val colors: Map<String, Int> = Json.parseToJsonElement(palette).jsonObject.getValue("colors").jsonArray
        .associate { it.jsonArray[0].text to (0xFF000000.toInt() or it.jsonArray[1].text.drop(1).toInt(16)) }

    private val root = Json.parseToJsonElement(scenes).jsonObject
    private val frameWidth = root.getValue("frame").jsonArray[0].jsonPrimitive.int
    private val frameHeight = root.getValue("frame").jsonArray[1].jsonPrimitive.int
    private val horizon = root.getValue("horizon").jsonPrimitive.int
    private val times = DayPart.entries.associateWith { Time(root.getValue("times").jsonObject.getValue(it.key).jsonObject) }
    private val scenes = root.getValue("scenes").jsonObject.mapValues { Scene(it.value.jsonObject) }
    private val sprites = mutableMapOf<String, Pixels>()

    fun color(name: String): Int = colors.getValue(name)

    /**
     * The part of the picture kept free for text, from the top left corner, in art pixels. Tall pictures also have a
     * headline: a strip above the sun that is nearly as wide as the picture.
     */
    class TextSpace(val right: Int, val bottom: Int, val headlineRight: Int, val headlineBottom: Int) {
        /** [margin] keeps stars and clouds from touching the last line. */
        fun contains(x: Int, y: Int, margin: Int = 0) =
            (x < right + margin / 2 && y < bottom + margin) ||
                (headlineBottom > 0 && x < headlineRight && y < headlineBottom + margin)
    }

    fun textSpace(scene: String, width: Int, extraTop: Int): TextSpace = with(scenes.getValue(scene)) {
        val left = left(width)
        val tall = extraTop >= TALL
        TextSpace(
            right = calm[2] + left,
            bottom = stretch(calm[3], extraTop),
            headlineRight = headline[0] + left,
            headlineBottom = if (tall) stretch(headline[1], extraTop) - 11 else 0,
        )
    }

    /** A wider picture shows more of the scene. [extraTop] rows stretch the sky and leave the ground alone. */
    fun compose(sceneName: String, part: DayPart, width: Int, extraTop: Int, moonAge: Double): Pixels {
        val time = times.getValue(part)
        val scene = scenes.getValue(sceneName)
        val image = Pixels(width, frameHeight + extraTop)
        val left = left(width)
        val text = textSpace(sceneName, width, extraTop)

        drawSky(image, time, extraTop)
        val body = scene.body[part.key]?.let { (x, y) -> x + left to stretch(y, extraTop) } ?: (0 to 0)
        if (time.stars) drawStars(image, text, extraTop, body)
        for (streak in time.streaks) {
            if (!text.contains(streak.x + left, stretch(streak.y, extraTop), margin = 4)) streak.draw(image, left) { stretch(it, extraTop) }
        }
        when (time.body) {
            "low_sun" -> {
                disc(image, body, 8, color("taxi"))
                disc(image, body, 6, color("lamp"))
            }
            "sun" -> {
                disc(image, body, 6, color("lamp"))
                disc(image, body, 4, color("snow"))
            }
            "moon" -> drawMoon(image, body, moonAge)
        }
        for (layer in scene.layers) drawLayer(image, layer, time.swapFor(layer.role), left, extraTop)
        for (light in scene.lights[part.key].orEmpty()) light.draw(image, left) { it + extraTop }
        return image
    }

    private fun left(width: Int) = (width - frameWidth).floorDiv(2)

    private fun stretch(y: Int, extraTop: Int) = if (y <= horizon) y * (horizon + extraTop) / horizon else y + extraTop

    private fun drawSky(image: Pixels, time: Time, extraTop: Int) {
        var y = 0
        for ((color, end) in time.sky) {
            while (y < stretch(end, extraTop)) image.fillRow(y++, color)
        }
        if (!time.soft) return
        for ((above, below) in time.sky.zipWithNext()) {
            val edge = stretch(above.second, extraTop)
            image.fillRow(edge - 4, below.first)
            image.fillRow(edge - 2, below.first)
            image.fillRow(edge + 1, above.first)
        }
    }

    /** The same sky every night, with no stars behind the text or the moon. */
    private fun drawStars(image: Pixels, text: TextSpace, extraTop: Int, moon: Pair<Int, Int>) {
        var seed = 1405L
        fun next(range: Int): Int {
            seed = (seed * 1103515245 + 12345) and 0x7FFFFFFF
            return ((seed shr 8) % range).toInt()
        }
        repeat((26 + extraTop / 2) * image.width / frameWidth) { i ->
            val x = next(image.width)
            val y = 1 + next(30 + extraTop)
            if (!text.contains(x, y, margin = 4) && max(abs(x - moon.first), abs(y - moon.second)) > 9) {
                image[x, y] = color(if (i % 3 == 0) "lamp" else "mist")
            }
        }
    }

    private fun disc(image: Pixels, center: Pair<Int, Int>, r: Int, color: Int) {
        for (y in -r..r) for (x in -r..r) {
            if (5 * (x * x + y * y) <= 5 * r * r + 3 * r) image[center.first + x, center.second + y] = color
        }
    }

    /** As seen from the north: the right side is lit while the moon grows, the left while it shrinks. */
    private fun drawMoon(image: Pixels, center: Pair<Int, Int>, age: Double) {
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

    private fun drawLayer(image: Pixels, layer: Layer, swap: Map<Int, Int>, left: Int, extraTop: Int) {
        val sprite = synchronized(sprites) { sprites.getOrPut(layer.sprite) { loadSprite(layer.sprite) } }
        val w = sprite.width
        val x0 = left + layer.x - w / 2
        // Wide strips repeat as a mirror image where a very wide widget runs past them.
        val columns = if (w > frameWidth) 0 until image.width else max(0, x0) until minOf(image.width, x0 + w)
        for (x in columns) {
            var sx = (x - x0).mod(2 * w)
            if (sx >= w) sx = 2 * w - 1 - sx
            if (layer.flip) sx = w - 1 - sx
            for (sy in 0 until sprite.height) {
                val color = sprite[sx, sy]
                if (color ushr 24 != 0) image[x, sy + layer.y + extraTop] = swap[color] ?: color
            }
        }
    }

    private inner class Time(json: JsonObject) {
        val sky = json.getValue("sky").jsonArray.map { color(it.jsonArray[0].text) to it.jsonArray[1].jsonPrimitive.int }
        val soft = json["soft"]?.jsonPrimitive?.boolean == true
        val stars = json["stars"]?.jsonPrimitive?.boolean == true
        val body = json["body"]?.takeIf { it != JsonNull }?.text
        val streaks = json["streaks"].lines()
        private val common = swap(json.getValue("swap"))
        private val byRole = listOf("background", "landmark", "foreground").associateWith { role -> common + swap(json[role]) }

        fun swapFor(role: String) = byRole.getValue(role)

        private fun swap(json: JsonElement?) =
            json?.jsonObject.orEmpty().entries.associate { (from, to) -> color(from) to color(to.text) }
    }

    private inner class Scene(json: JsonObject) {
        val calm = json.getValue("calm").jsonArray.map { it.jsonPrimitive.int }
        val headline = json.getValue("headline").jsonArray.map { it.jsonPrimitive.int }
        val body = json.getValue("body").jsonObject.mapValues { (_, at) -> at.jsonArray.map { it.jsonPrimitive.int } }
        val layers = json.getValue("layers").jsonArray.map { Layer(it.jsonArray) }
        val lights = json["lights"]?.jsonObject.orEmpty().mapValues { it.value.lines() }
    }

    private class Layer(json: JsonArray) {
        val sprite = json[0].text
        val x = json[1].jsonPrimitive.int
        val y = json[2].jsonPrimitive.int
        val role = json[3].text
        val flip = json.drop(4).any { it.text == "flip" }
    }

    /** A thin horizontal line of one colour: a cloud, a lit window, a headlight. */
    private inner class Line(json: JsonArray) {
        val x = json[0].jsonPrimitive.int
        val y = json[1].jsonPrimitive.int
        private val length = json[2].jsonPrimitive.int
        private val color = color(json[3].text)

        fun draw(image: Pixels, left: Int, row: (Int) -> Int) {
            for (i in 0 until length) image[x + left + i, row(y)] = color
        }
    }

    private fun JsonElement?.lines() = this?.jsonArray.orEmpty().map { Line(it.jsonArray) }

    private companion object {
        /** Extra rows from which a picture counts as tall. */
        const val TALL = 50
        val DayPart.key get() = name.lowercase()
        val JsonElement.text get() = jsonPrimitive.content
    }
}
