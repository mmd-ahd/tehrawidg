package app.tehrawidg.ui.editor

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.tehrawidg.R
import app.tehrawidg.domain.Place
import app.tehrawidg.domain.design.Align
import app.tehrawidg.domain.design.Background
import app.tehrawidg.domain.design.Border
import app.tehrawidg.domain.design.City
import app.tehrawidg.domain.design.Corners
import app.tehrawidg.domain.design.Element
import app.tehrawidg.domain.design.Face
import app.tehrawidg.domain.design.Hours
import app.tehrawidg.domain.design.IconStyle
import app.tehrawidg.domain.design.PixelSize
import app.tehrawidg.domain.design.SceneLight
import app.tehrawidg.domain.design.SceneView
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.TapAction
import app.tehrawidg.domain.design.TextColor
import app.tehrawidg.domain.design.TextSize
import app.tehrawidg.domain.design.UnitChoice
import app.tehrawidg.domain.design.Vertical
import app.tehrawidg.domain.design.WidgetDesign
import app.tehrawidg.domain.design.WidgetKind
import app.tehrawidg.domain.design.WindChoice
import app.tehrawidg.ui.common.ColorDialog
import app.tehrawidg.ui.common.Note
import app.tehrawidg.ui.common.SectionTitle
import app.tehrawidg.ui.common.SideButton
import app.tehrawidg.ui.common.SliderRow
import app.tehrawidg.ui.common.SwatchPicker
import app.tehrawidg.ui.common.SwitchRow
import app.tehrawidg.ui.common.TitledChoice

enum class EditorTab(val title: Int) {
    SCENE(R.string.editor_tab_scene),
    COLOR(R.string.editor_tab_color),
    TEXT(R.string.editor_tab_text),
    LAYOUT(R.string.editor_tab_layout),
    SHAPE(R.string.editor_tab_shape),
    MORE(R.string.editor_tab_more),
}

/** How the controls change the design. */
class DesignEdits(
    val change: ((WidgetDesign) -> WidgetDesign) -> Unit,
    val slide: (String, (WidgetDesign) -> WidgetDesign) -> Unit,
    val slideDone: () -> Unit,
    val choosePhoto: () -> Unit,
    val installedApps: suspend () -> List<InstalledApp>,
)

@Composable
fun EditorControls(tab: EditorTab, design: WidgetDesign, places: List<Place>, edits: DesignEdits, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        when (tab) {
            EditorTab.SCENE -> SceneTab(design, edits)
            EditorTab.COLOR -> ColorTab(design, edits)
            EditorTab.TEXT -> TextTab(design, edits)
            EditorTab.LAYOUT -> LayoutTab(design, edits)
            EditorTab.SHAPE -> ShapeTab(design, edits)
            EditorTab.MORE -> MoreTab(design, places, edits)
        }
    }
}

private enum class Kind(val label: Int) {
    SCENE(R.string.background_scene),
    PHOTO(R.string.background_photo),
    SOLID(R.string.background_solid),
    GRADIENT(R.string.background_gradient),
    SYSTEM(R.string.background_system),
    TRANSPARENT(R.string.background_transparent),
}

private val Background.kind
    get() = when (this) {
        is Background.Scene -> Kind.SCENE
        is Background.Photo -> Kind.PHOTO
        is Background.Solid -> Kind.SOLID
        is Background.Gradient -> Kind.GRADIENT
        Background.System -> Kind.SYSTEM
        Background.Transparent -> Kind.TRANSPARENT
    }

@Composable
private fun SceneTab(design: WidgetDesign, edits: DesignEdits) {
    val background = design.background
    fun set(new: Background) = edits.change { it.copy(background = new) }
    val kinds = Kind.entries.filter { it != Kind.SYSTEM || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S || background == Background.System }
    // The scene widget is the picture itself.
    if (design.kind != WidgetKind.SCENE) TitledChoice(stringResource(R.string.background), kinds, background.kind, { stringResource(it.label) }, { kind ->
        if (kind != background.kind) when (kind) {
            Kind.SCENE -> set(Background.Scene())
            Kind.PHOTO -> edits.choosePhoto()
            Kind.SOLID -> set(Background.Solid((background as? Background.Gradient)?.top ?: Swatch.TILE_DEEP.color))
            Kind.GRADIENT -> set(Background.Gradient((background as? Background.Solid)?.color ?: Swatch.NIGHT.color, Swatch.PLUM.color))
            Kind.SYSTEM -> set(Background.System)
            Kind.TRANSPARENT -> set(Background.Transparent)
        }
    })
    when (background) {
        is Background.Scene -> {
            TitledChoice(stringResource(R.string.scene_view), SceneView.entries, background.view, { stringResource(it.label) }) { set(background.copy(view = it)) }
            if (background.view == SceneView.ROTATE) Note(stringResource(R.string.scene_rotate_note))
            if (background.view == SceneView.MATCH) Note(stringResource(R.string.scene_match_note))
            TitledChoice(stringResource(R.string.scene_light), SceneLight.entries, background.light, { stringResource(it.label) }) { set(background.copy(light = it)) }
            if (background.light == SceneLight.REAL) Note(stringResource(R.string.scene_light_note))
            SwitchRow(stringResource(R.string.scene_weather), background.weather, { set(background.copy(weather = it)) }, Modifier.padding(top = 8.dp), note = stringResource(R.string.scene_weather_note))
            SwitchRow(stringResource(R.string.scene_calendar), background.calendar, { set(background.copy(calendar = it)) }, note = stringResource(R.string.scene_calendar_note))
        }
        is Background.Photo -> {
            SideButton(stringResource(R.string.change_photo), edits.choosePhoto, Modifier.padding(top = 8.dp))
            Note(stringResource(R.string.photo_note))
            TitledChoice(stringResource(R.string.pixel_size), PixelSize.entries, background.pixels, { stringResource(it.label) }) { set(background.copy(pixels = it)) }
            SwitchRow(stringResource(R.string.app_colors), background.appColors, { set(background.copy(appColors = it)) }, note = stringResource(R.string.app_colors_note))
        }
        is Background.Solid -> ColorSetting(R.string.color_background, background.color) { set(Background.Solid(it)) }
        is Background.Gradient -> {
            ColorSetting(R.string.color_top, background.top) { set(background.copy(top = it)) }
            ColorSetting(R.string.color_bottom, background.bottom) { set(background.copy(bottom = it)) }
        }
        Background.System -> Note(stringResource(R.string.background_system_note))
        Background.Transparent -> Note(stringResource(R.string.background_transparent_note))
    }
}

@Composable
private fun ColorSetting(title: Int, selected: Int?, onAuto: (() -> Unit)? = null, onPick: (Int) -> Unit) {
    var custom by rememberSaveable(title) { mutableStateOf(false) }
    val name = stringResource(title)
    SectionTitle(name)
    SwatchPicker(selected, onPick, { custom = true }, onAuto)
    if (custom) ColorDialog(name, selected ?: Swatch.TILE.color, { custom = false; onPick(it) }, { custom = false })
}

@Composable
private fun ColorTab(design: WidgetDesign, edits: DesignEdits) {
    if (design.background == Background.System) {
        Note(stringResource(R.string.background_system_note), Modifier.padding(top = 12.dp))
    } else {
        ColorSetting(
            R.string.color_text, (design.text as? TextColor.Custom)?.color,
            onAuto = { edits.change { it.copy(text = TextColor.Auto) } },
        ) { color -> edits.change { it.copy(text = TextColor.Custom(color)) } }
        Note(stringResource(R.string.color_text_note))
    }
    when (val background = design.background) {
        is Background.Solid -> ColorSetting(R.string.color_background, background.color) { color -> edits.change { it.copy(background = Background.Solid(color)) } }
        is Background.Gradient -> {
            ColorSetting(R.string.color_top, background.top) { color -> edits.change { it.copy(background = background.copy(top = color)) } }
            ColorSetting(R.string.color_bottom, background.bottom) { color -> edits.change { it.copy(background = background.copy(bottom = color)) } }
        }
        else -> {}
    }
    if (design.border != Border.NONE) BorderColor(design, edits)
}

@Composable
private fun BorderColor(design: WidgetDesign, edits: DesignEdits) =
    ColorSetting(R.string.color_border, design.borderColor) { color -> edits.change { it.copy(borderColor = color) } }

@Composable
private fun TextTab(design: WidgetDesign, edits: DesignEdits) {
    TitledChoice(stringResource(R.string.font), Face.entries, design.face, { stringResource(it.label) }) { face -> edits.change { it.copy(face = face) } }
    if (design.face == Face.PIXEL && Element.TIME in design.kind.elements) Note(stringResource(R.string.font_pixel_clock_note))
    TitledChoice(stringResource(R.string.text_size), TextSize.entries, design.textSize, { stringResource(it.label) }) { size -> edits.change { it.copy(textSize = size) } }
    SwitchRow(stringResource(R.string.text_bold), design.bold, { bold -> edits.change { it.copy(bold = bold) } }, Modifier.padding(top = 8.dp))
}

@Composable
private fun LayoutTab(design: WidgetDesign, edits: DesignEdits) {
    SectionTitle(stringResource(R.string.layout_lines))
    design.layout.forEachIndexed { index, slot ->
        val name = stringResource(slot.element.label)
        val required = design.isRequired(slot.element)
        fun move(by: Int) = edits.change { it.copy(layout = it.layout.toMutableList().apply { add(index + by, removeAt(index)) }) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ move(-1) }, enabled = index > 0) {
                Icon(painterResource(R.drawable.ic_up), stringResource(R.string.move_line_up, name))
            }
            IconButton({ move(1) }, enabled = index < design.layout.lastIndex) {
                Icon(painterResource(R.drawable.ic_down), stringResource(R.string.move_line_down, name))
            }
            SwitchRow(
                name, slot.visible,
                { visible -> edits.change { it.copy(layout = it.layout.map { s -> if (s.element == slot.element) s.copy(visible = visible) else s }) } },
                Modifier.weight(1f).padding(start = 8.dp),
                note = when {
                    !required -> null
                    slot.element == Element.AGE -> stringResource(R.string.always_shown_age)
                    else -> stringResource(R.string.always_shown)
                },
                enabled = !required,
            )
        }
    }
    if (design.kind != WidgetKind.WORLD) Note(stringResource(R.string.layout_note))
    if (design.kind != WidgetKind.WORLD) TitledChoice(stringResource(R.string.align), Align.entries, design.align, { stringResource(it.label) }) { align -> edits.change { it.copy(align = align) } }
    if (!design.kind.isOneBlock) {
        // Fills the widget, so there is nothing to move up or down.
    } else if (design.background is Background.Scene) {
        SectionTitle(stringResource(R.string.vertical))
        Note(stringResource(R.string.vertical_scene_note))
    } else {
        TitledChoice(stringResource(R.string.vertical), Vertical.entries, design.vertical, { stringResource(it.label) }) { place -> edits.change { it.copy(vertical = place) } }
    }
    SliderRow(
        stringResource(R.string.padding), design.padding, WidgetDesign.PADDING, stringResource(R.string.dp, design.padding),
        { padding -> edits.slide("padding") { it.copy(padding = padding) } }, edits.slideDone, step = 2,
    )
}

@Composable
private fun ShapeTab(design: WidgetDesign, edits: DesignEdits) {
    if (design.kind.hasIcons) {
        TitledChoice(stringResource(R.string.icons), IconStyle.entries, design.icons, { stringResource(it.label) }) { icons -> edits.change { it.copy(icons = icons) } }
    }
    TitledChoice(
        stringResource(R.string.corners), Corners.entries, design.corners,
        { corners -> corners.label?.let { stringResource(it) } ?: stringResource(R.string.dp, corners.dp ?: 0) },
    ) { corners -> edits.change { it.copy(corners = corners) } }
    Note(stringResource(R.string.corners_note))
    TitledChoice(stringResource(R.string.border), Border.entries, design.border, { stringResource(it.label) }) { border -> edits.change { it.copy(border = border) } }
    if (design.border != Border.NONE) BorderColor(design, edits)
    if (design.background != Background.Transparent) {
        SwitchRow(stringResource(R.string.shadow), design.shadow, { shadow -> edits.change { it.copy(shadow = shadow) } }, Modifier.padding(top = 8.dp))
        SliderRow(
            stringResource(R.string.opacity), design.opacity, WidgetDesign.OPACITY, stringResource(R.string.percent, design.opacity),
            { opacity -> edits.slide("opacity") { it.copy(opacity = opacity) } }, edits.slideDone, step = 5,
        )
    }
}

@Composable
private fun MoreTab(design: WidgetDesign, places: List<Place>, edits: DesignEdits) {
    if (design.kind == WidgetKind.WORLD) CitiesSetting(design.cities, places) { cities -> edits.change { it.copy(cities = cities) } }
    if (design.kind.hasPlace) {
        val names = places.associate { it.id to it.name }
        TitledChoice(
            stringResource(R.string.city), listOf(null) + places.map { it.id }, design.placeId.takeIf { it in names },
            { id -> names[id] ?: stringResource(R.string.city_first) },
        ) { id -> edits.change { it.copy(placeId = id) } }
    }
    if (design.kind.hasTemperature) {
        TitledChoice(stringResource(R.string.unit), UnitChoice.entries, design.unit, { stringResource(it.label) }) { unit -> edits.change { it.copy(unit = unit) } }
    }
    if (Element.WIND in design.kind.elements) {
        TitledChoice(stringResource(R.string.wind_unit), WindChoice.entries, design.wind, { stringResource(it.label) }) { wind -> edits.change { it.copy(wind = wind) } }
    }
    if (design.kind.hasTimes) {
        TitledChoice(stringResource(R.string.hours), Hours.entries, design.hours, { stringResource(it.label) }) { hours -> edits.change { it.copy(hours = hours) } }
    }
    SectionTitle(stringResource(R.string.tap))
    TapChoice(design, edits)
}

/** The cities of a world clock in order, and the ones that can be added: the user's places first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CitiesSetting(cities: List<City>, places: List<Place>, onChange: (List<City>) -> Unit) {
    SectionTitle(stringResource(R.string.cities))
    Note(stringResource(R.string.cities_note))
    cities.forEachIndexed { index, city ->
        fun move(by: Int) = onChange(cities.toMutableList().apply { add(index + by, removeAt(index)) })
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton({ move(-1) }, enabled = index > 0) { Icon(painterResource(R.drawable.ic_up), stringResource(R.string.move_line_up, city.name)) }
            IconButton({ move(1) }, enabled = index < cities.lastIndex) { Icon(painterResource(R.drawable.ic_down), stringResource(R.string.move_line_down, city.name)) }
            Text(city.name, Modifier.weight(1f).padding(start = 8.dp))
            TextButton({ onChange(cities - city) }, enabled = cities.size > City.COUNT.first) { Text(stringResource(R.string.remove)) }
        }
    }
    SectionTitle(stringResource(R.string.add_other_city))
    if (cities.size == City.COUNT.last) {
        Note(stringResource(R.string.cities_full))
    } else {
        val more = (places.map { City(it.name, it.zoneId) } + City.SUGGESTED).filter { it.zone != null }.distinctBy { it.name } - cities.toSet()
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (city in more) AssistChip({ onChange(cities + city) }, { Text(city.name) })
        }
    }
}

@Composable
private fun TapChoice(design: WidgetDesign, edits: DesignEdits) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val apps by produceState<List<InstalledApp>?>(null) { value = edits.installedApps() }
    val chosen = design.tap as? TapAction.OtherApp
    fun set(tap: TapAction) = edits.change { it.copy(tap = tap) }
    Column(Modifier.selectableGroup()) {
        TapRow(R.string.tap_open, design.tap == TapAction.OpenApp) { set(TapAction.OpenApp) }
        if (design.kind.hasPlace || design.tap == TapAction.Refresh) TapRow(R.string.tap_refresh, design.tap == TapAction.Refresh) { set(TapAction.Refresh) }
        TapRow(R.string.tap_alarms, design.tap == TapAction.Alarms) { set(TapAction.Alarms) }
        val name = chosen?.let { app -> apps?.firstOrNull { it.packageName == app.packageName }?.name }
        TapRow(if (name == null) stringResource(R.string.tap_app) else stringResource(R.string.tap_app_chosen, name), chosen != null) { choosing = true }
        TapRow(R.string.tap_nothing, design.tap == TapAction.Nothing) { set(TapAction.Nothing) }
    }
    if (choosing) AppDialog(apps, { choosing = false; set(TapAction.OtherApp(it.packageName)) }, { choosing = false })
}

@Composable
private fun TapRow(text: Int, selected: Boolean, onClick: () -> Unit) = TapRow(stringResource(text), selected, onClick)

@Composable
private fun TapRow(text: String, selected: Boolean, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 48.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(selected, onClick = null, Modifier.size(24.dp))
    Text(text)
}

@Composable
private fun AppDialog(apps: List<InstalledApp>?, onPick: (InstalledApp) -> Unit, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.choose_app)) },
    text = {
        if (apps == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LazyColumn {
            items(apps, key = { it.packageName }) { app ->
                Row(Modifier.fillMaxWidth().clickable { onPick(app) }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) { Text(app.name) }
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)
