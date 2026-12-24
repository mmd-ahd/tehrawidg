package app.tehrawidg.domain.design

import kotlin.random.Random

/** Rolls a new look that can be read. What the widget shows and does stays as it was. */
fun WidgetDesign.surprise(random: Random = Random.Default): WidgetDesign {
    fun <T> pick(from: List<T>) = from[random.nextInt(from.size)]
    val swatches = Swatch.entries.map { it.color }

    val scene = Background.Scene(pick(SceneLight.entries), pick(SceneView.entries))
    val background = if (kind == WidgetKind.SCENE) scene else when (random.nextInt(10)) {
        in 0..3 -> scene
        in 4..6 -> Background.Solid(pick(swatches))
        // Two colours that share a readable text colour. Most pairs do.
        else -> generateSequence { Background.Gradient(pick(swatches), pick(swatches)) }
            .first { it.top != it.bottom && Contrast.readable(Swatch.SNOW.color, it.colors(), Swatch.INK.color, Swatch.SNOW.color) != null }
    }
    val readable = swatches.filter { Contrast.worst(it, background.colors()) >= Contrast.AA }
    val color = if (readable.isEmpty() || random.nextInt(3) == 0) TextColor.Auto else TextColor.Custom(pick(readable))
    val onScene = background is Background.Scene
    val border = pick(listOf(Border.NONE, Border.NONE, Border.THIN, Border.THICK))
    return copy(
        background = background,
        text = if (onScene) TextColor.Auto else color,
        face = pick(Face.entries),
        textSize = TextSize.NORMAL,
        bold = random.nextInt(4) == 0,
        align = if (onScene) Align.START else pick(Align.entries),
        vertical = pick(Vertical.entries),
        padding = pick(listOf(12, 16, 20)),
        corners = pick(Corners.entries),
        border = border,
        borderColor = pick(swatches),
        shadow = random.nextInt(4) == 0,
        opacity = 100,
        icons = pick(IconStyle.entries),
    )
}

/** What can be behind the text. Empty when only the drawing knows. */
fun Background.colors(): List<Int> = when (this) {
    is Background.Solid -> listOf(color)
    // The steps in between are what the widget really draws.
    is Background.Gradient -> gradientSteps(top, bottom)
    else -> emptyList()
}

/** The flat bands of a pixel gradient, from top to bottom. */
fun gradientSteps(top: Int, bottom: Int, steps: Int = 8): List<Int> =
    List(steps) { Contrast.blend(bottom, top, it / (steps - 1.0)) }
