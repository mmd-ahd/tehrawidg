package app.tehrawidg.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tehrawidg.R

/** The colours the app's screens use from art/app/palette.json. */
object Palette {
    val Ink = Color(0xFF12141F)
    val Night = Color(0xFF1E2440)
    val Slate = Color(0xFF53648C)
    val Haze = Color(0xFF8296B4)
    val Mist = Color(0xFFB4C4D6)
    val Snow = Color(0xFFF4F7F5)
    val TileDeep = Color(0xFF0E5468)
    val TilePale = Color(0xFF6CCBC0)
    val MarbleLit = Color(0xFFE6DFD0)
    val MarbleMid = Color(0xFF968B7E)
    val MarbleDim = Color(0xFF625B5C)
    val Taxi = Color(0xFFF7BE2B)
    val Amber = Color(0xFFEE8A33)
    val Ember = Color(0xFFD9543A)
    val Anar = Color(0xFFA3223B)
    val Rose = Color(0xFFE98C92)
    val Plum = Color(0xFF6A3560)
    val Plane = Color(0xFF5E8C40)
}

private val Light = lightColorScheme(
    primary = Palette.TileDeep,
    onPrimary = Palette.Snow,
    secondaryContainer = Palette.Taxi,
    onSecondaryContainer = Palette.Ink,
    background = Palette.Snow,
    onBackground = Palette.Ink,
    surface = Palette.Snow,
    onSurface = Palette.Ink,
    onSurfaceVariant = Palette.MarbleDim,
    surfaceContainerLow = Palette.MarbleLit,
    surfaceContainer = Palette.MarbleLit,
    surfaceContainerHigh = Palette.MarbleLit,
    surfaceContainerHighest = Palette.MarbleLit,
    outline = Palette.MarbleDim,
    outlineVariant = Palette.MarbleMid,
    error = Palette.Anar,
    onError = Palette.Snow,
    inverseSurface = Palette.Ink,
    inverseOnSurface = Palette.Snow,
    inversePrimary = Palette.TilePale,
)

private val Dark = darkColorScheme(
    primary = Palette.TilePale,
    onPrimary = Palette.Ink,
    secondaryContainer = Palette.Taxi,
    onSecondaryContainer = Palette.Ink,
    background = Palette.Ink,
    onBackground = Palette.Snow,
    surface = Palette.Ink,
    onSurface = Palette.Snow,
    onSurfaceVariant = Palette.Mist,
    surfaceContainerLow = Palette.Night,
    surfaceContainer = Palette.Night,
    surfaceContainerHigh = Palette.Night,
    surfaceContainerHighest = Palette.Night,
    outline = Palette.Haze,
    outlineVariant = Palette.Slate,
    error = Palette.Rose,
    onError = Palette.Ink,
    inverseSurface = Palette.Snow,
    inverseOnSurface = Palette.Ink,
    inversePrimary = Palette.TileDeep,
)

private val Pixelify = FontFamily(Font(R.font.pixelify_sans))

/** The pixel font is for screen titles and large numbers only. */
private val Type = Typography(
    headlineLarge = TextStyle(fontFamily = Pixelify, fontSize = 32.sp, lineHeight = 40.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
)

@Composable
fun TehraTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = if (dark) Dark else Light,
    typography = Type,
    shapes = Shapes(medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(12.dp)),
    content = content,
)
