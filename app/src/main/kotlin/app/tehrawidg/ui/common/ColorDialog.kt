package app.tehrawidg.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import app.tehrawidg.R
import app.tehrawidg.ui.theme.PixelCorners
import java.util.Locale
import kotlin.math.roundToInt

private val Hex = Regex("[0-9a-fA-F]{6}")

/** Any colour, by three sliders or by its hex code. */
@Composable
fun ColorDialog(title: String, start: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    var hex by rememberSaveable { mutableStateOf(hexOf(start)) }
    // Kept beside the code, because black and grey have no hue to read back.
    val first = hsv(start)
    var hue by rememberSaveable { mutableIntStateOf(first[0].roundToInt()) }
    var saturation by rememberSaveable { mutableIntStateOf((first[1] * 100).roundToInt()) }
    var brightness by rememberSaveable { mutableIntStateOf((first[2] * 100).roundToInt()) }
    val color = hex.takeIf(Hex::matches)?.let { 0xFF000000.toInt() or it.toInt(16) }
    fun slide() {
        hex = hexOf(android.graphics.Color.HSVToColor(floatArrayOf(hue.toFloat(), saturation / 100f, brightness / 100f)))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Box(
                    Modifier.fillMaxWidth().height(56.dp).background(color?.let { Color(it) } ?: Color.Transparent, PixelCorners())
                        .border(1.dp, MaterialTheme.colorScheme.outline, PixelCorners()),
                )
                SliderRow(stringResource(R.string.color_hue), hue, 0..359, "$hue°", { hue = it; slide() })
                SliderRow(stringResource(R.string.color_saturation), saturation, 0..100, stringResource(R.string.percent, saturation), { saturation = it; slide() })
                SliderRow(stringResource(R.string.color_brightness), brightness, 0..100, stringResource(R.string.percent, brightness), { brightness = it; slide() })
                OutlinedTextField(
                    value = hex,
                    onValueChange = { text ->
                        hex = text.trim().removePrefix("#").take(6)
                        if (Hex.matches(hex)) hsv(0xFF000000.toInt() or hex.toInt(16)).let {
                            hue = it[0].roundToInt()
                            saturation = (it[1] * 100).roundToInt()
                            brightness = (it[2] * 100).roundToInt()
                        }
                    },
                    label = { Text(stringResource(R.string.color_hex)) },
                    prefix = { Text("#") },
                    isError = color == null,
                    supportingText = if (color == null) ({ Text(stringResource(R.string.color_hex_error)) }) else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton({ color?.let(onPick) }, enabled = color != null) { Text(stringResource(R.string.use_color)) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private fun hexOf(color: Int) = String.format(Locale.ENGLISH, "%06X", color and 0xFFFFFF)

private fun hsv(color: Int) = FloatArray(3).also { android.graphics.Color.colorToHSV(color, it) }
