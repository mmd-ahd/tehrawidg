package app.tehrawidg.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import app.tehrawidg.domain.design.Swatch
import app.tehrawidg.domain.design.gradientSteps

/** Stands in for the user's wallpaper, which apps can't read. */
@Composable
fun Wallpaper(dark: Boolean, modifier: Modifier = Modifier) {
    val bands = remember(dark) {
        (if (dark) gradientSteps(Swatch.INK.color, Swatch.PLUM.color) else gradientSteps(Swatch.SKY_PALE.color, Swatch.MARBLE_LIT.color)).map { Color(it) }
    }
    Canvas(modifier) {
        val band = size.height / bands.size
        bands.forEachIndexed { index, color -> drawRect(color, Offset(0f, index * band), Size(size.width, band + 1)) }
    }
}
