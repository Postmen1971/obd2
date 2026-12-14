package de.aze.obd.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.aze.obd.core.analysis.FindingStatus
import kotlin.math.cos
import kotlin.math.sin

/** Große, fingerfreundliche Hauptschaltfläche (mind. 64 dp hoch). */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = MaterialTheme.colorScheme.primary,
    outlined: Boolean = false,
) {
    val m = modifier.fillMaxWidth().heightIn(min = 64.dp)
    if (outlined) {
        OutlinedButton(onClick = onClick, modifier = m, enabled = enabled, shape = RoundedCornerShape(18.dp)) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    } else {
        Button(
            onClick = onClick, modifier = m, enabled = enabled, shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = color),
        ) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, accent: Color? = null, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardBrush)
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp)),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            if (accent != null) Box(Modifier.width(5.dp).fillMaxHeight().background(accent))
            Column(Modifier.padding(18.dp)) { content() }
        }
    }
}

/** Rundes Symbol mit farbigem Hintergrund. */
@Composable
fun IconBadge(icon: ImageVector, color: Color, size: Dp = 44.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(size / 3)).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(size * 0.55f))
    }
}

/** Überschrift eines Abschnitts. */
@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    Column(Modifier.padding(top = 6.dp, bottom = 2.dp)) {
        Text(title.uppercase(), style = MaterialTheme.typography.labelSmall, color = Accent)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Große Funktionskachel mit Symbol – wie ein App-Menüpunkt. */
@Composable
fun FeatureTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(22.dp))
            .background(CardBrush)
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 128.dp)
            .padding(16.dp),
    ) {
        Column {
            IconBadge(icon, color)
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

/** Status als Farbe UND Text – Sicherheitsinfo nie nur über Farbe. */
@Composable
fun StatusChip(text: String, color: Color) {
    Row(
        Modifier.background(color.copy(alpha = 0.18f), RoundedCornerShape(50)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(50)))
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
    }
}

fun FindingStatus.color(): Color = when (this) {
    FindingStatus.NOTICEABLE -> StatusColors.Yellow
    FindingStatus.OK -> StatusColors.Green
    FindingStatus.NOT_EVALUABLE -> StatusColors.Grey
}

@Composable
fun BulletList(title: String, items: List<String>) {
    if (items.isEmpty()) return
    Spacer(Modifier.size(8.dp))
    Text(title, style = MaterialTheme.typography.titleMedium)
    items.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 2.dp)) }
}

@Composable
fun ButtonRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/** Verlaufsdiagramm mit Verlaufsfüllung. */
@Composable
fun LineChart(
    points: List<Pair<Long, Double>>,
    modifier: Modifier = Modifier,
    color: Color = Accent,
    minY: Double? = null,
    maxY: Double? = null,
    strokeWidth: Float = 5f,
    grid: Boolean = true,
) {
    Canvas(modifier) {
        if (points.size < 2) return@Canvas
        val t0 = points.first().first
        val t1 = points.last().first
        val span = (t1 - t0).coerceAtLeast(1).toFloat()
        var lo = minY ?: points.minOf { it.second }
        var hi = maxY ?: points.maxOf { it.second }
        if (hi - lo < 1e-6) { lo -= 1.0; hi += 1.0 }
        val pad = (hi - lo) * 0.12
        lo -= pad; hi += pad
        if (grid) for (i in 0..3) {
            val y = size.height * i / 3f
            drawLine(Color.White.copy(alpha = 0.07f), Offset(0f, y), Offset(size.width, y), 2f)
        }
        val path = Path()
        var lastX = 0f
        var lastY = 0f
        points.forEachIndexed { i, (t, v) ->
            val x = (t - t0) / span * size.width
            val y = size.height - ((v - lo) / (hi - lo)).toFloat() * size.height
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            lastX = x; lastY = y
        }
        val fill = Path().apply {
            addPath(path)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0f))))
        drawPath(path, color, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
        drawCircle(color, strokeWidth * 1.3f, Offset(lastX, lastY))
    }
}

/** Rundinstrument (240°). */
@Composable
fun Gauge(value: Double?, min: Double, max: Double, modifier: Modifier = Modifier, color: Color = Accent) {
    Canvas(modifier) {
        val stroke = size.minDimension * 0.09f
        val d = size.minDimension - stroke
        val topLeft = Offset((size.width - d) / 2, (size.height - d) / 2)
        val arcSize = Size(d, d)
        drawArc(Color.White.copy(alpha = 0.12f), 150f, 240f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
        if (value != null) {
            val f = ((value - min) / (max - min)).coerceIn(0.0, 1.0).toFloat()
            drawArc(
                Brush.sweepGradient(listOf(Teal, color, Violet, Teal)), 150f, 240f * f, false, topLeft, arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round),
            )
            val angle = Math.toRadians((150.0 + 240.0 * f))
            val c = Offset(size.width / 2, size.height * 0.44f)
            val r = d / 2 * 0.62f
            drawLine(Color.White, c, Offset(c.x + (r * cos(angle)).toFloat(), c.y + (r * sin(angle)).toFloat()), stroke * 0.35f, StrokeCap.Round)
            drawCircle(Color.White, stroke * 0.45f, c)
        }
    }
}
