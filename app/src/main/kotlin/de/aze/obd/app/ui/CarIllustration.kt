@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package de.aze.obd.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Markierung auf der Fahrzeuggrafik.
 * Position in Grafik-Koordinaten (0..1000 × 0..420).
 */
data class CarMarker(val x: Float, val y: Float, val label: String, val color: Color, val labelBelow: Boolean = false)

/** Feste Marker-Positionen für die Systemübersicht (generische Darstellung, kein bestimmtes Modell). */
object CarSpots {
    val ENGINE = Offset(230f, 196f)
    val COOLING = Offset(90f, 262f)
    val MIXTURE = Offset(365f, 205f)
    val ELECTRIC = Offset(520f, 250f)
    val HYBRID = Offset(640f, 282f)
    val EXHAUST = Offset(912f, 290f)

    /** Beschriftung unter dem Marker, damit sich Nachbarn nicht überdecken. */
    val BELOW = setOf(COOLING, MIXTURE, HYBRID)
}

/**
 * Eigene, generische Fahrzeug-Illustration (kompaktes SUV, Seitenansicht),
 * komplett im Code gezeichnet – keine fremden Bilder.
 */
@Composable
fun CarIllustration(
    modifier: Modifier = Modifier,
    markers: List<CarMarker> = emptyList(),
    bodyTop: Color = Color(0xFF5CC8FF),
    bodyBottom: Color = Color(0xFF1C5DB8),
) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier.aspectRatio(1000f / 420f)) {
        val s = size.width / 1000f
        withTransform({ scale(s, s, pivot = Offset.Zero) }) {
            drawCar(bodyTop, bodyBottom)
        }
        // Marker in Bildschirm-Koordinaten zeichnen, damit Text scharf bleibt
        markers.forEach { m ->
            val c = Offset(m.x * s, m.y * s)
            drawCircle(m.color.copy(alpha = 0.22f), radius = 26f * s, center = c)
            drawCircle(m.color.copy(alpha = 0.45f), radius = 16f * s, center = c)
            drawCircle(m.color, radius = 9f * s, center = c)
            drawCircle(Color.White, radius = 9f * s, center = c, style = Stroke(2.5f * s))
            if (m.label.isNotEmpty()) {
                val layout = textMeasurer.measure(
                    m.label,
                    TextStyle(color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                )
                val padX = 10f
                val padY = 5f
                val w = layout.size.width + 2 * padX
                val h = layout.size.height + 2 * padY
                var left = c.x - w / 2
                left = left.coerceIn(0f, size.width - w)
                val top = if (m.labelBelow) (c.y + 26f * s + 4f).coerceAtMost(size.height - h) else (c.y - 26f * s - h - 4f).coerceAtLeast(0f)
                drawRoundRect(
                    Color(0xE6101A2C), topLeft = Offset(left, top), size = Size(w, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2, h / 2),
                )
                drawRoundRect(
                    m.color, topLeft = Offset(left, top), size = Size(w, h),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(h / 2, h / 2), style = Stroke(2f),
                )
                drawText(layout, topLeft = Offset(left + padX, top + padY))
            }
        }
    }
}

private fun DrawScope.drawCar(bodyTop: Color, bodyBottom: Color) {
    // Bodenschatten
    drawOval(
        Brush.radialGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), center = Offset(500f, 392f), radius = 470f),
        topLeft = Offset(40f, 360f), size = Size(920f, 60f),
    )

    val frontWheel = Offset(215f, 318f)
    val rearWheel = Offset(775f, 318f)
    val archR = 84f

    // Karosserie
    val body = Path().apply {
        moveTo(70f, 318f)
        lineTo(52f, 300f)
        cubicTo(42f, 280f, 44f, 250f, 58f, 232f)
        cubicTo(72f, 216f, 100f, 210f, 135f, 206f)
        lineTo(335f, 190f)
        cubicTo(372f, 187f, 398f, 178f, 430f, 152f)
        lineTo(505f, 98f)
        cubicTo(525f, 85f, 550f, 80f, 590f, 79f)
        lineTo(790f, 82f)
        cubicTo(832f, 84f, 858f, 96f, 880f, 126f)
        lineTo(930f, 188f)
        cubicTo(950f, 200f, 960f, 218f, 960f, 242f)
        lineTo(956f, 296f)
        cubicTo(954f, 310f, 945f, 318f, 930f, 318f)
        lineTo(rearWheel.x + archR, 318f)
        arcTo(Rect(rearWheel, archR), 0f, -180f, false)
        lineTo(frontWheel.x + archR, 318f)
        arcTo(Rect(frontWheel, archR), 0f, -180f, false)
        close()
    }
    drawPath(body, Brush.verticalGradient(listOf(bodyTop, bodyBottom), startY = 80f, endY = 320f))

    // Glanzlicht auf der Motorhaube und Gürtellinie
    val shine = Path().apply {
        moveTo(140f, 214f)
        lineTo(340f, 198f)
        cubicTo(380f, 195f, 405f, 186f, 432f, 166f)
    }
    drawPath(shine, Color.White.copy(alpha = 0.55f), style = Stroke(5f, cap = StrokeCap.Round))
    drawLine(Color.White.copy(alpha = 0.25f), Offset(300f, 212f), Offset(930f, 206f), 4f, StrokeCap.Round)

    // Seitlicher Schweller (dunkel)
    val sill = Path().apply {
        moveTo(frontWheel.x + archR + 6f, 318f)
        lineTo(rearWheel.x - archR - 6f, 318f)
        lineTo(rearWheel.x - archR - 10f, 300f)
        lineTo(frontWheel.x + archR + 10f, 300f)
        close()
    }
    drawPath(sill, Color(0xFF0B1220).copy(alpha = 0.55f))

    // Radlauf-Verkleidung (Crossover-Look)
    for (w in listOf(frontWheel, rearWheel)) {
        drawArc(
            Color(0xFF0B1220).copy(alpha = 0.75f), 180f, 180f, false,
            topLeft = Offset(w.x - archR - 2f, w.y - archR - 2f), size = Size(2 * archR + 4f, 2 * archR + 4f),
            style = Stroke(16f, cap = StrokeCap.Round),
        )
    }

    // Fenster
    val glass = Path().apply {
        moveTo(452f, 166f)
        lineTo(520f, 110f)
        cubicTo(536f, 99f, 556f, 95f, 592f, 95f)
        lineTo(784f, 98f)
        cubicTo(816f, 100f, 838f, 110f, 855f, 134f)
        lineTo(888f, 176f)
        lineTo(470f, 176f)
        close()
    }
    drawPath(glass, Brush.linearGradient(listOf(Color(0xFF0E1A2E), Color(0xFF2B4A6F)), start = Offset(450f, 176f), end = Offset(760f, 90f)))
    // Spiegelung im Glas
    val glare = Path().apply {
        moveTo(560f, 172f); lineTo(610f, 98f); lineTo(650f, 98f); lineTo(600f, 172f); close()
    }
    drawPath(glare, Color.White.copy(alpha = 0.10f))
    // B- und C-Säule
    drawLine(Color(0xFF0B1220), Offset(665f, 96f), Offset(665f, 178f), 12f)
    drawLine(Color(0xFF0B1220), Offset(810f, 100f), Offset(835f, 176f), 10f)

    // Türfugen
    val seam = Color(0xFF0B1220).copy(alpha = 0.45f)
    drawLine(seam, Offset(470f, 180f), Offset(462f, 300f), 2.5f)
    drawLine(seam, Offset(665f, 180f), Offset(668f, 300f), 2.5f)
    drawLine(seam, Offset(845f, 182f), Offset(862f, 270f), 2.5f)
    // Türgriffe
    drawRoundRect(Color.White.copy(alpha = 0.6f), Offset(560f, 214f), Size(46f, 8f), androidx.compose.ui.geometry.CornerRadius(4f, 4f))
    drawRoundRect(Color.White.copy(alpha = 0.6f), Offset(735f, 212f), Size(46f, 8f), androidx.compose.ui.geometry.CornerRadius(4f, 4f))

    // Außenspiegel
    val mirror = Path().apply {
        moveTo(445f, 178f); cubicTo(430f, 168f, 420f, 182f, 428f, 194f); lineTo(462f, 192f); close()
    }
    drawPath(mirror, Color(0xFF0B1220))

    // Dachreling
    drawLine(Color(0xFF0B1220).copy(alpha = 0.8f), Offset(540f, 80f), Offset(800f, 82f), 7f, StrokeCap.Round)

    // Scheinwerfer (LED-Linie) und Rückleuchte
    val headlight = Path().apply {
        moveTo(56f, 236f); cubicTo(80f, 222f, 120f, 216f, 150f, 214f); lineTo(146f, 228f); cubicTo(112f, 232f, 82f, 240f, 60f, 252f); close()
    }
    drawPath(headlight, Brush.horizontalGradient(listOf(Color.White, Color(0xFFBFE9FF))))
    val taillight = Path().apply {
        moveTo(925f, 192f); lineTo(956f, 222f); lineTo(957f, 246f); lineTo(920f, 228f); close()
    }
    drawPath(taillight, Brush.verticalGradient(listOf(Color(0xFFFF5A5F), Color(0xFFB3141B)), startY = 190f, endY = 246f))

    // Kühlergrill / Stoßfänger unten
    drawLine(Color(0xFF0B1220).copy(alpha = 0.7f), Offset(52f, 282f), Offset(120f, 282f), 8f, StrokeCap.Round)
    drawLine(Color(0xFF0B1220).copy(alpha = 0.7f), Offset(900f, 296f), Offset(955f, 290f), 8f, StrokeCap.Round)

    drawWheel(frontWheel)
    drawWheel(rearWheel)
}

private fun DrawScope.drawWheel(c: Offset) {
    drawCircle(Color(0xFF05080F), 72f, c)
    drawCircle(Color(0xFF1B2333), 72f, c, style = Stroke(6f))
    drawCircle(Brush.radialGradient(listOf(Color(0xFFE9EEF5), Color(0xFF8C99AB)), center = c, radius = 50f), 50f, c)
    // Speichen
    for (i in 0 until 5) {
        val a = (i * 72.0 - 90.0) * PI / 180.0
        val end = Offset(c.x + (46 * cos(a)).toFloat(), c.y + (46 * sin(a)).toFloat())
        drawLine(Color(0xFF3B4658), c, end, 11f, StrokeCap.Round)
    }
    drawCircle(Color(0xFF3B4658), 50f, c, style = Stroke(4f))
    drawCircle(Color(0xFFD7DEE8), 12f, c)
    drawCircle(Color(0xFF3B4658), 5f, c)
}
