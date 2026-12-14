package de.aze.obd.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Statusfarben laut Pflichtenheft – immer zusammen mit Text, nie allein. */
object StatusColors {
    val Red = Color(0xFFE5484D)
    val Yellow = Color(0xFFFFB020)
    val Green = Color(0xFF30A46C)
    val Grey = Color(0xFF8B95A5)
}

val Accent = Color(0xFF3FB6FF)

private val colors = darkColorScheme(
    primary = Accent,
    onPrimary = Color(0xFF001E30),
    secondary = Color(0xFFFFB020),
    background = Color(0xFF0E1726),
    surface = Color(0xFF16213A),
    surfaceVariant = Color(0xFF1E2B47),
    onBackground = Color(0xFFE8EEF7),
    onSurface = Color(0xFFE8EEF7),
    onSurfaceVariant = Color(0xFFB4C0D3),
    error = StatusColors.Red,
)

// Etwas größere Schrift als Standard: gut lesbar im Auto und mit Fingerbedienung.
private val typography = Typography(
    displaySmall = TextStyle(fontSize = 40.sp, fontWeight = FontWeight.Bold, lineHeight = 44.sp),
    headlineSmall = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.SemiBold, lineHeight = 30.sp),
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, lineHeight = 28.sp),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 18.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    labelLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun AzeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
