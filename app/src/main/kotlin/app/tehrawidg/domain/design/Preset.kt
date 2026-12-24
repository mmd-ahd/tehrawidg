package app.tehrawidg.domain.design

import app.tehrawidg.domain.design.Swatch.ANAR
import app.tehrawidg.domain.design.Swatch.INK
import app.tehrawidg.domain.design.Swatch.LAMP
import app.tehrawidg.domain.design.Swatch.MARBLE_LIT
import app.tehrawidg.domain.design.Swatch.MARBLE_MID
import app.tehrawidg.domain.design.Swatch.MIST
import app.tehrawidg.domain.design.Swatch.NIGHT
import app.tehrawidg.domain.design.Swatch.PLANE
import app.tehrawidg.domain.design.Swatch.PLANE_LIT
import app.tehrawidg.domain.design.Swatch.PLUM
import app.tehrawidg.domain.design.Swatch.SNOW
import app.tehrawidg.domain.design.Swatch.TAXI
import app.tehrawidg.domain.design.Swatch.TILE
import app.tehrawidg.domain.design.Swatch.TILE_DEEP
import app.tehrawidg.domain.design.Swatch.TILE_PALE

/** Ready-made designs. Each one works for every kind of widget, but the scene widget only takes the scenes. */
enum class Preset(val title: String, private val style: WidgetDesign.() -> WidgetDesign) {
    AZADI("Azadi", { this }),
    NIGHT_DRIVE("Night drive", { copy(background = Background.Scene(SceneLight.NIGHT, SceneView.MILAD), face = Face.MONO) }),
    FIRST_LIGHT("First light", { copy(background = Background.Scene(SceneLight.DAWN, SceneView.DAMAVAND), face = Face.SERIF) }),
    GOLDEN_HOUR("Golden hour", { copy(background = Background.Scene(SceneLight.SUNSET, SceneView.VALIASR)) }),
    BRIDGE_LIGHTS("Bridge lights", { copy(background = Background.Scene(SceneLight.NIGHT, SceneView.TABIAT), face = Face.CONDENSED) }),
    POSTCARD("Postcard", {
        copy(
            background = Background.Scene(SceneLight.DAY, SceneView.GOLESTAN), face = Face.PIXEL,
            border = Border.THICK, borderColor = SNOW.color, corners = Corners.R8,
        )
    }),
    MARKET_DAY("Market day", { copy(background = Background.Scene(view = SceneView.BAZAAR), bold = true) }),
    TEAHOUSE("Teahouse", { copy(background = Background.Scene(SceneLight.NIGHT, SceneView.DARBAND), face = Face.SERIF, corners = Corners.R24) }),
    EVERY_DAY("A new place daily", { copy(background = Background.Scene(view = SceneView.ROTATE)) }),
    IN_THE_MOOD("Weather mood", { copy(background = Background.Scene(view = SceneView.MATCH)) }),
    TURQUOISE("Turquoise tile", {
        copy(background = Background.Solid(TILE_DEEP.color), text = TextColor.Custom(TILE_PALE.color), border = Border.THIN, borderColor = TILE.color)
            .centered()
    }),
    TAXI_STAND("Taxi stand", {
        copy(
            background = Background.Solid(TAXI.color), text = TextColor.Custom(INK.color), bold = true,
            border = Border.THICK, borderColor = INK.color, corners = Corners.SQUARE, shadow = true,
        )
    }),
    POMEGRANATE("Pomegranate", {
        copy(background = Background.Gradient(ANAR.color, PLUM.color), text = TextColor.Custom(LAMP.color), vertical = Vertical.BOTTOM)
    }),
    MARBLE("Marble", {
        copy(background = Background.Solid(MARBLE_LIT.color), face = Face.SERIF, border = Border.THIN, borderColor = MARBLE_MID.color).centered()
    }),
    PLANE_TREES("Plane trees", { copy(background = Background.Gradient(PLANE_LIT.color, PLANE.color), text = TextColor.Custom(INK.color)) }),
    DUSK("Alborz dusk", {
        copy(background = Background.Gradient(NIGHT.color, PLUM.color), text = TextColor.Custom(LAMP.color), face = Face.PIXEL, vertical = Vertical.CENTER)
    }),
    INK_WELL("Ink", { copy(background = Background.Solid(INK.color), face = Face.CONDENSED).centered() }),
    FRESH_SNOW("Fresh snow", { copy(background = Background.Gradient(SNOW.color, MIST.color), corners = Corners.R24, align = Align.END) }),
    GLASS("See-through", { copy(background = Background.Transparent) }),
    SMOKED("Smoked glass", { copy(background = Background.Solid(INK.color), opacity = 70, corners = Corners.R24) }),
    WALLPAPER("Wallpaper colors", { copy(background = Background.System).centered() }),
    ;

    fun design(kind: WidgetKind): WidgetDesign = WidgetDesign(kind).style()

    fun suits(kind: WidgetKind) = kind != WidgetKind.SCENE || design(kind).background is Background.Scene
}

private fun WidgetDesign.centered() = copy(align = Align.CENTER, vertical = Vertical.CENTER)
