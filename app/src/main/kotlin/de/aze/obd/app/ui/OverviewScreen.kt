package de.aze.obd.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CarRepair
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Co2
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.ElectricCar
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.aze.obd.app.AppViewModel
import de.aze.obd.app.Connection
import de.aze.obd.app.Health
import de.aze.obd.app.Screen
import de.aze.obd.app.SystemHealth
import de.aze.obd.app.SystemStatus
import de.aze.obd.app.VehicleSystem
import de.aze.obd.core.analysis.FindingStatus
import de.aze.obd.core.obd.Pids
import java.util.Locale

fun Health.color(): Color = when (this) {
    Health.FAULT -> StatusColors.Red
    Health.WARNING -> StatusColors.Yellow
    Health.OK -> StatusColors.Green
    Health.UNKNOWN -> StatusColors.Grey
}

fun VehicleSystem.icon(): ImageVector = when (this) {
    VehicleSystem.ENGINE -> Icons.Filled.Speed
    VehicleSystem.MIXTURE -> Icons.Filled.Air
    VehicleSystem.COOLING -> Icons.Filled.Thermostat
    VehicleSystem.EXHAUST -> Icons.Filled.Co2
    VehicleSystem.ELECTRIC -> Icons.Filled.ElectricBolt
    VehicleSystem.HYBRID -> Icons.Filled.BatteryChargingFull
}

private fun VehicleSystem.spot() = when (this) {
    VehicleSystem.ENGINE -> CarSpots.ENGINE
    VehicleSystem.MIXTURE -> CarSpots.MIXTURE
    VehicleSystem.COOLING -> CarSpots.COOLING
    VehicleSystem.EXHAUST -> CarSpots.EXHAUST
    VehicleSystem.ELECTRIC -> CarSpots.ELECTRIC
    VehicleSystem.HYBRID -> CarSpots.HYBRID
}

private val shortName = mapOf(
    VehicleSystem.ENGINE to "Motor",
    VehicleSystem.MIXTURE to "Gemisch",
    VehicleSystem.COOLING to "Kühlung",
    VehicleSystem.EXHAUST to "Abgas",
    VehicleSystem.ELECTRIC to "Elektrik",
    VehicleSystem.HYBRID to "Hybrid",
)

@Composable
fun OverviewScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val hasHybrid = vm.isDemo || vm.supported.any { it.key == "hvsoc" }
    val systems = SystemStatus.evaluate(vm.dtcScan, vm.findings, listOf(vm.misfireFinding, vm.hybridFinding), hasHybrid)
    val faults = vm.dtcScan?.dtcs?.size ?: 0
    val hints = (vm.findings + listOfNotNull(vm.misfireFinding, vm.hybridFinding)).count { it.status == FindingStatus.NOTICEABLE }
    val adapterName = (vm.connection as? Connection.Connected)?.adapterName ?: ""

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 760.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // ---------------------------------------------------------------- Kopf mit Fahrzeug
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF1A3157), Color(0xFF101C33))))
                    .border(1.dp, CardBorder, RoundedCornerShape(28.dp))
                    .padding(18.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (vm.isDemo) "Demo-Fahrzeug" else "Mein Fahrzeug", style = MaterialTheme.typography.headlineMedium)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Bluetooth, null, tint = StatusColors.Green, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(adapterName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                        Icon(Icons.Filled.ElectricCar, null, tint = Accent.copy(alpha = 0.8f), modifier = Modifier.size(30.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    val markers = systems
                        .filter { it.health == Health.FAULT || it.health == Health.WARNING }
                        .map { CarMarker(it.system.spot().x, it.system.spot().y, shortName.getValue(it.system), it.health.color(), it.system.spot() in CarSpots.BELOW) }
                    CarIllustration(Modifier.fillMaxWidth().padding(top = 18.dp), markers = markers)
                    Text(
                        "Generische Darstellung – Marker zeigen das betroffene System, nicht die genaue Bauteilposition.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatBox("Fehler", if (vm.dtcScan == null) "–" else faults.toString(), if (faults > 0) StatusColors.Red else StatusColors.Green, Modifier.weight(1f))
                        StatBox("Hinweise", hints.toString(), if (hints > 0) StatusColors.Yellow else StatusColors.Green, Modifier.weight(1f))
                        StatBox(
                            "Geprüft", "${systems.count { it.health != Health.UNKNOWN }}/${systems.size}",
                            Accent, Modifier.weight(1f),
                        )
                    }
                }
            }

            if (vm.dtcScan == null) {
                if (vm.faultsBusy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Schnelltest läuft …", style = MaterialTheme.typography.bodyLarge)
                    }
                } else {
                    BigButton("Schnelltest starten", onClick = vm::readFaults)
                }
            }

            // ---------------------------------------------------------------- Live-Kurzwerte
            SectionHeader("Live", "Aktuelle Werte vom Steuergerät")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("rpm", Icons.Filled.Speed, Accent),
                    Triple("coolant", Icons.Filled.Thermostat, StatusColors.Yellow),
                    Triple("voltage", Icons.Filled.ElectricBolt, Teal),
                ).forEach { (key, icon, color) ->
                    val def = Pids.byKey(key)
                    val v = vm.liveValues[key]
                    MiniValue(
                        icon, color,
                        value = if (def != null && v != null) String.format(Locale.GERMANY, "%.${def.decimals}f", v) else "–",
                        unit = def?.unit ?: "",
                        modifier = Modifier.weight(1f).clickable { vm.screen = Screen.LIVE },
                    )
                }
            }

            // ---------------------------------------------------------------- Funktionen
            SectionHeader("Funktionen")
            BoxWithConstraints {
                val cols = if (maxWidth > 560.dp) 3 else 2
                val tiles = listOf(
                    FeatureSpec(Icons.Filled.CarRepair, "Fehlerspeicher", "Lesen, erklären, löschen", StatusColors.Red) { vm.screen = Screen.FAULTS },
                    FeatureSpec(Icons.Filled.Speed, "Live-Daten", "Dashboard & Diagramme", Accent) { vm.screen = Screen.LIVE },
                    FeatureSpec(Icons.Filled.Insights, "Live-Analyse", "Auffälligkeiten erkennen", Violet) { vm.screen = Screen.ANALYSIS },
                    FeatureSpec(Icons.Filled.FiberManualRecord, "Messfahrt", if (vm.recording) "Aufnahme läuft" else "Aufzeichnen als CSV", StatusColors.Red) {
                        if (!vm.recording) vm.startRecording()
                        vm.screen = Screen.LIVE
                    },
                    FeatureSpec(Icons.Filled.Description, "Bericht", "Diagnose teilen", Teal) {
                        if (vm.dtcScan == null) vm.screen = Screen.FAULTS
                        else vm.saveCurrentReport()?.let { context.startActivity(vm.shareIntent(it, "text/plain")) }
                    },
                    FeatureSpec(Icons.Filled.Settings, "Adapter & App", "Verbindung, Updates", StatusColors.Grey) { vm.screen = Screen.MORE },
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    tiles.chunked(cols).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            row.forEach { t -> FeatureTile(t.icon, t.title, t.subtitle, t.color, Modifier.weight(1f), t.onClick) }
                            repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }

            // ---------------------------------------------------------------- Systeme
            SectionHeader("Systeme", "Grün erscheint nur nach einer echten Prüfung")
            systems.forEach { SystemRow(it) { vm.screen = if (it.health == Health.FAULT) Screen.FAULTS else Screen.ANALYSIS } }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private class FeatureSpec(val icon: ImageVector, val title: String, val subtitle: String, val color: Color, val onClick: () -> Unit)

@Composable
private fun StatBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.06f)).padding(vertical = 10.dp, horizontal = 12.dp),
    ) {
        Text(value, style = MaterialTheme.typography.headlineSmall, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MiniValue(icon: ImageVector, color: Color, value: String, unit: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(CardBrush).border(1.dp, CardBorder, RoundedCornerShape(18.dp)).padding(12.dp),
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(6.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
        Text(unit, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SystemRow(s: SystemHealth, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(CardBrush)
            .border(1.dp, CardBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(s.system.icon(), s.health.color())
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(s.system.title, style = MaterialTheme.typography.titleMedium)
            Text(s.detail, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        StatusChip(s.health.label, s.health.color())
        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
