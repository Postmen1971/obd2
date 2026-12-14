package de.aze.obd.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Statusfarben laut Pflichtenheft – immer zusammen mit Text, nie allein. */
object StatusColors {
    val Red = Color(0xFFFF5A5F)
    val Yellow = Color(0xFFFFB547)
    val Green = Color(0xFF3DDC97)
    val Grey = Color(0xFF8A96AB)
}

val Accent = Color(0xFF4FC3FF)
val AccentDeep = Color(0xFF2A6FDB)
val Violet = Color(0xFF8B7CFF)
val Teal = Color(0xFF2ED3C6)
val CardBorder = Color(0x1FFFFFFF)

/** Hintergrund: tiefes Nachtblau mit leichtem Verlauf. */
val AppBackground = Brush.verticalGradient(listOf(Color(0xFF0B1424), Color(0xFF0E1B33), Color(0xFF0A1220)))

/** Kartenfläche mit feinem Verlauf. */
val CardBrush = Brush.verticalGradient(listOf(Color(0xFF17253F), Color(0xFF121E34)))

val AccentBrush = Brush.linearGradient(listOf(Accent, AccentDeep))

private val colors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF00213A),
    secondary = StatusColors.Yellow,
    background = Color(0xFF0B1424),
    surface = Color(0xFF15223A),
    surfaceVariant = Color(0xFF1C2C4A),
    surfaceContainer = Color(0xFF111D33),
    onBackground = Color(0xFFEAF1FB),
    onSurface = Color(0xFFEAF1FB),
    onSurfaceVariant = Color(0xFFA9B6CC),
    secondaryContainer = Color(0xFF1F3A63),
    onSecondaryContainer = Color(0xFFDCEBFF),
    outline = Color(0x33FFFFFF),
    error = StatusColors.Red,
)

// Etwas größere Schrift als Standard: gut lesbar im Auto und mit Fingerbedienung.
private val typography = Typography(
    displaySmall = TextStyle(fontSize = 38.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.SemiBold, lineHeight = 27.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, lineHeight = 17.sp),
    labelSmall = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.6.sp),
)

@Composable
fun AzeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
