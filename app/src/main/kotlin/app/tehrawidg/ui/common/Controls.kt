package app.tehrawidg.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.tehrawidg.R
import app.tehrawidg.domain.design.Contrast
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.ui.theme.Palette
import app.tehrawidg.ui.theme.PixelCorners
import kotlin.math.roundToInt

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(top = 16.dp, bottom = 4.dp).semantics { heading() }, style = MaterialTheme.typography.labelLarge)

@Composable
fun Note(text: String, modifier: Modifier = Modifier) = Text(
    text, modifier.padding(vertical = 4.dp),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium,
)

/** One of a few options. They wrap to more lines when the font is large. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> Choice(options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (option in options) {
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = { Text(label(option)) },
                shape = PixelCorners(),
                colors = FilterChipDefaults.filterChipColors(labelColor = MaterialTheme.colorScheme.onSurface),
                border = if (option == selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.semantics { role = Role.RadioButton },
            )
        }
    }
}

@Composable
fun <T> TitledChoice(title: String, options: List<T>, selected: T, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    SectionTitle(title)
    Choice(options, selected, label, onSelect)
}

@Composable
fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, note: String? = null, enabled: Boolean = true) {
    Row(
        modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, onValueChange = onChange).heightIn(min = 56.dp).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            if (note != null) Note(note, Modifier.padding(0.dp))
        }
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

/** [onChange] runs while the thumb moves and [onDone] when it is let go. */
@Composable
fun SliderRow(title: String, value: Int, range: IntRange, valueText: String, onChange: (Int) -> Unit, onDone: () -> Unit = {}, step: Int = 1) {
    Row(Modifier.padding(top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text(valueText, style = MaterialTheme.typography.bodyMedium)
    }
    val slider = remember(range) { SliderState(value.toFloat(), trackRange = range.first.toFloat()..range.last.toFloat()) }
    fun snap(at: Float) = range.first + ((at - range.first) / step).roundToInt() * step
    // Follows undo and other changes from outside. A thumb between two steps is left alone.
    LaunchedEffect(value) { if (snap(slider.value) != value) slider.value = value.toFloat() }
    Slider(
        state = slider,
        onValueChange = {
            slider.value = it
            onChange(snap(it).coerceIn(range))
        },
        onValueChangeFinished = onDone,
        colors = SliderDefaults.colors(inactiveTrackColor = MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.semantics {
            contentDescription = title
            stateDescription = valueText
        },
    )
}

/** The 32 colours of the art, plus any other. [onAuto] adds a first choice that leaves the colour to the app. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SwatchPicker(selected: Int?, onPick: (Int) -> Unit, onCustom: () -> Unit, onAuto: (() -> Unit)? = null) {
    val own = Swatch.entries.none { it.color == selected } && selected != null
    Column(Modifier.selectableGroup()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onAuto != null) Chip(stringResource(R.string.color_auto), selected == null, onAuto)
            Chip(stringResource(R.string.color_custom), own, onCustom, dot = selected.takeIf { own })
        }
        FlowRow {
            for (swatch in Swatch.entries) {
                val chosen = swatch.color == selected
                Box(
                    Modifier.size(48.dp).selectable(chosen, role = Role.RadioButton) { onPick(swatch.color) }
                        .semantics { contentDescription = swatch.label }.padding(4.dp)
                        .clip(PixelCorners()).background(Color(swatch.color))
                        .border(1.dp, MaterialTheme.colorScheme.outline, PixelCorners()),
                    Alignment.Center,
                ) {
                    if (chosen) {
                        val mark = if (Contrast.of(swatch.color, Swatch.INK.color) > Contrast.of(swatch.color, Swatch.SNOW.color)) Palette.Ink else Palette.Snow
                        Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = mark)
                    }
                }
            }
        }
    }
}

@Composable
private fun Chip(text: String, selected: Boolean, onClick: () -> Unit, dot: Int? = null) = FilterChip(
    selected = selected,
    onClick = onClick,
    label = { Text(text) },
    leadingIcon = dot?.let { { Box(Modifier.size(18.dp).background(Color(it)).border(1.dp, MaterialTheme.colorScheme.outline)) } },
    shape = PixelCorners(),
    colors = FilterChipDefaults.filterChipColors(labelColor = MaterialTheme.colorScheme.onSurface),
    border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
)

@Composable
fun MainButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Button(onClick, modifier.heightIn(min = 52.dp), enabled, shape = PixelCorners()) { Text(text, textAlign = TextAlign.Center) }

@Composable
fun SideButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) = OutlinedButton(
    onClick, modifier.heightIn(min = 52.dp), enabled,
    shape = PixelCorners(),
    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
    border = BorderStroke(2.dp, MaterialTheme.colorScheme.outline),
) { Text(text, textAlign = TextAlign.Center) }
