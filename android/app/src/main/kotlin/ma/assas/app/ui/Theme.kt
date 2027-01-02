package ma.assas.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** The colours of the alley the guard lives in: ochre wall, green doors, LED face. */
object AssasColors {
    val Wall = Color(0xFF8A3A26)
    val Paper = Color(0xFFFDECCB)
    val Page = Color(0xFFF4DFB8)
    val Card = Color(0xFFFFF8E9)
    val Soft = Color(0xFFEFD3A2)
    val Ink = Color(0xFF32101B)
    val Green = Color(0xFF0E6A56)
    val Led = Color(0xFFD9FF5C)
    val OnLed = Color(0xFF1C2A06)
    val Gold = Color(0xFFF2B632)
    val Cream = Color(0xFFF9EBCF)
    val Night = Color(0xFF1B1036)
    val NightSoft = Color(0xFF33235C)
    val Wrong = Color(0xFFA32536)
    val Robe = Color(0xFFF6E6C6)
    val Stripe = Color(0xFF8A4A2C)
    val Hood = Color(0xFF6B3320)
    val Face = Color(0xFF0C1A18)
    val Steel = Color(0xFFB8C8C4)
    val Slipper = Color(0xFFF2D23A)
    val Lamplight = Color(0xFFFFD76A)
    val WallLow = Color(0xFF6F2B1D)
    val Street = Color(0xFF2B121D)
}

private val ParentScheme = lightColorScheme(
    primary = AssasColors.Green,
    onPrimary = AssasColors.Cream,
    primaryContainer = AssasColors.Soft,
    onPrimaryContainer = AssasColors.Ink,
    secondary = AssasColors.Wall,
    onSecondary = AssasColors.Cream,
    secondaryContainer = AssasColors.Soft,
    onSecondaryContainer = AssasColors.Ink,
    background = AssasColors.Page,
    onBackground = AssasColors.Ink,
    surface = AssasColors.Page,
    onSurface = AssasColors.Ink,
    surfaceVariant = AssasColors.Soft,
    onSurfaceVariant = AssasColors.Ink,
    surfaceContainer = AssasColors.Soft,
    surfaceContainerHigh = AssasColors.Soft,
    surfaceContainerHighest = AssasColors.Soft,
    surfaceContainerLow = AssasColors.Cream,
    outline = AssasColors.Stripe,
    error = AssasColors.Wrong,
    onError = Color.White,
)

private val GuardScheme = darkColorScheme(
    primary = AssasColors.Led,
    onPrimary = AssasColors.OnLed,
    secondary = AssasColors.Green,
    onSecondary = AssasColors.Cream,
    secondaryContainer = AssasColors.Soft,
    onSecondaryContainer = AssasColors.Ink,
    background = AssasColors.Night,
    onBackground = AssasColors.Cream,
    surface = AssasColors.Paper,
    onSurface = AssasColors.Ink,
    surfaceVariant = AssasColors.Soft,
    onSurfaceVariant = AssasColors.Ink,
    outline = AssasColors.Stripe,
    error = AssasColors.Wrong,
    onError = Color.White,
)

private val AssasShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

/** Light, paper-coloured theme for the parents' screens. */
@Composable
fun ParentTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ParentScheme, shapes = AssasShapes, content = content)
}

/** Night theme for the guard: the same in light and dark mode, so the child always meets the same alley. */
@Composable
fun GuardTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GuardScheme, shapes = AssasShapes, content = content)
}
