package de.aze.obd.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.aze.obd.app.AppViewModel
import de.aze.obd.core.obd.PidCategory
import de.aze.obd.core.obd.PidDef
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var detailKey by remember { mutableStateOf<String?>(null) }
    var chooseTiles by remember { mutableStateOf(false) }
    var savedFile by remember { mutableStateOf<java.io.File?>(null) }
    val gridState = rememberLazyGridState()
    // Beim Umschalten der Ansicht nach oben springen, sonst bleiben neue Elemente oberhalb verborgen
    LaunchedEffect(vm.gaugeMode, vm.category) { gridState.scrollToItem(0) }

    val categories = listOf<PidCategory?>(null) + PidCategory.entries.filter { c -> vm.supported.any { it.category == c } }
    val tiles = vm.supported.filter { it.key !in vm.hiddenTiles && (vm.category == null || it.category == vm.category) }

    Column(Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(categories) { c ->
                FilterChip(
                    selected = vm.category == c,
                    onClick = { vm.category = c },
                    label = { Text(c?.label ?: "Alle", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(vertical = 10.dp)) },
                )
            }
            item {
                FilterChip(
                    selected = vm.gaugeMode,
                    onClick = { vm.gaugeMode = !vm.gaugeMode },
                    label = { Text("Rundinstrumente", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(vertical = 10.dp)) },
                )
            }
            item {
                FilterChip(
                    selected = false,
                    onClick = { chooseTiles = true },
                    label = { Text("Kacheln wählen", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(vertical = 10.dp)) },
                )
            }
        }

        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if (vm.recording) {
                    BigButton("■  Aufnahme stoppen (${vm.recordedSamples})", color = StatusColors.Red, onClick = { savedFile = vm.stopRecording() })
                } else {
                    BigButton("●  Messfahrt aufnehmen", color = StatusColors.Red.copy(alpha = 0.85f), onClick = vm::startRecording)
                }
            }
        }
        Text(
            "Aktualisierung: %.1f × pro Sekunde · Quelle: OBD-II Modus 01".format(Locale.GERMANY, vm.updateRateHz),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
        )

        if (vm.supported.isEmpty()) {
            Text("Das Fahrzeug meldet keine genormten Live-Werte.", modifier = Modifier.padding(16.dp))
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 165.dp),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (vm.gaugeMode) {
                val gauges = vm.supported.filter { it.key == "rpm" || it.key == "speed" }
                items(gauges, key = { "g_" + it.key }) { def ->
                    GaugeTile(def, vm.liveValues[def.key]) { detailKey = def.key }
                }
                if (gauges.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(4.dp)) }
            }
            items(tiles, key = { it.key }) { def ->
                ValueTile(def, vm) { detailKey = def.key }
            }
        }
    }

    detailKey?.let { key ->
        val def = vm.supported.firstOrNull { it.key == key }
        if (def != null) DetailDialog(def, vm) { detailKey = null }
    }

    if (chooseTiles) {
        AlertDialog(
            onDismissRequest = { chooseTiles = false },
            confirmButton = { TextButton(onClick = { chooseTiles = false }) { Text("Fertig", style = MaterialTheme.typography.labelLarge) } },
            title = { Text("Kacheln wählen") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    vm.supported.forEach { def ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { vm.toggleTile(def.key) },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = def.key !in vm.hiddenTiles, onCheckedChange = { vm.toggleTile(def.key) })
                            Text(def.name, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
        )
    }

    savedFile?.let { file ->
        AlertDialog(
            onDismissRequest = { savedFile = null },
            title = { Text("Messfahrt gespeichert") },
            text = { Text("${file.name}\n\nDie Datei öffnet sich direkt in Excel oder LibreOffice.") },
            confirmButton = {
                TextButton(onClick = {
                    context.startActivity(vm.shareIntent(file, "text/csv"))
                    savedFile = null
                }) { Text("Teilen", style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = { TextButton(onClick = { savedFile = null }) { Text("Schließen", style = MaterialTheme.typography.labelLarge) } },
        )
    }
}

fun PidCategory.color(): Color = when (this) {
    PidCategory.ENGINE -> Accent
    PidCategory.TEMPERATURE -> StatusColors.Yellow
    PidCategory.ELECTRICAL -> Teal
    PidCategory.MIXTURE -> Violet
    PidCategory.HYBRID -> StatusColors.Green
}

fun pidIcon(def: PidDef): ImageVector = when (def.key) {
    "rpm", "speed" -> Icons.Filled.Speed
    "coolant", "iat", "ambient" -> Icons.Filled.Thermostat
    "voltage" -> Icons.Filled.ElectricBolt
    "hvsoc" -> Icons.Filled.BatteryChargingFull
    "fuel" -> Icons.Filled.LocalGasStation
    "maf", "map", "throttle" -> Icons.Filled.Air
    "stft1", "ltft1" -> Icons.Filled.Tune
    else -> Icons.Filled.ShowChart
}

@Composable
private fun ValueTile(def: PidDef, vm: AppViewModel, onClick: () -> Unit) {
    val value = vm.liveValues[def.key]
    val series = vm.history[def.key]
    val color = def.category.color()
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardBrush)
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 168.dp),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(pidIcon(def), color, size = 34.dp)
                Spacer(Modifier.width(8.dp))
                Text(def.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
            Spacer(Modifier.height(8.dp))
            if (value == null) {
                Text("nicht verfügbar", style = MaterialTheme.typography.titleMedium, color = StatusColors.Grey)
            } else {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(format(def, value), style = MaterialTheme.typography.displaySmall, maxLines = 1)
                    Text(" " + def.unit, style = MaterialTheme.typography.titleMedium, color = color, modifier = Modifier.padding(bottom = 6.dp))
                }
            }
            series?.let {
                Spacer(Modifier.height(6.dp))
                LineChart(it.points.takeLast(60), Modifier.fillMaxWidth().height(40.dp), color = color, strokeWidth = 4f, grid = false)
                Text(
                    "min ${format(def, it.min)}  ·  max ${format(def, it.max)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GaugeTile(def: PidDef, value: Double?, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(CardBrush)
            .border(1.dp, CardBorder, RoundedCornerShape(22.dp))
            .clickable(onClick = onClick),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).padding(12.dp), contentAlignment = Alignment.Center) {
            Gauge(value, def.min, def.max, Modifier.fillMaxSize())
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp),
            ) {
                Text(value?.let { format(def, it) } ?: "–", style = MaterialTheme.typography.headlineMedium)
                Text(def.unit, style = MaterialTheme.typography.labelMedium, color = def.category.color())
            }
            Text(
                def.name, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

@Composable
private fun DetailDialog(def: PidDef, vm: AppViewModel, onClose: () -> Unit) {
    val series = vm.history[def.key]
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(def.name) },
        text = {
            Column {
                val v = vm.liveValues[def.key]
                Text(v?.let { "${format(def, it)} ${def.unit}" } ?: "nicht verfügbar", style = MaterialTheme.typography.displaySmall)
                Spacer(Modifier.height(12.dp))
                if (series != null && series.points.size > 1) {
                    LineChart(series.points, Modifier.fillMaxWidth().height(200.dp), color = def.category.color())
                    Text(
                        "Verlauf der letzten ${series.points.size} Messungen",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Minimum: ${format(def, series.min)} ${def.unit}", style = MaterialTheme.typography.bodyLarge)
                    Text("Maximum: ${format(def, series.max)} ${def.unit}", style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(8.dp))
                Text("Quelle: ${def.source}", style = MaterialTheme.typography.labelMedium)
                Text(
                    "Es werden keine Sollbereiche angezeigt, solange sie für dieses Fahrzeug nicht verlässlich bekannt sind.",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Schließen", style = MaterialTheme.typography.labelLarge) } },
        dismissButton = { TextButton(onClick = { vm.resetMinMax(def.key) }) { Text("Min/Max zurücksetzen", style = MaterialTheme.typography.labelLarge) } },
    )
}

private fun format(def: PidDef, v: Double): String = String.format(Locale.GERMANY, "%.${def.decimals}f", v)
