package de.aze.obd.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import de.aze.obd.app.AppViewModel
import de.aze.obd.app.Connection
import de.aze.obd.app.UpdateState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun MoreScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var showLog by remember { mutableStateOf(false) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val c = vm.connection
                if (c is Connection.Connected) {
                    SectionCard(accent = if (vm.isDemo) StatusColors.Yellow else StatusColors.Green) {
                        Text("Adapter", style = MaterialTheme.typography.titleLarge)
                        Text(c.adapterName, style = MaterialTheme.typography.bodyLarge)
                        Text("Kennung: ${c.info.identification}", style = MaterialTheme.typography.bodyMedium)
                        Text("Protokoll: ${c.info.protocol}", style = MaterialTheme.typography.bodyMedium)
                        c.info.batteryVoltage?.let { Text("Spannung an der OBD-Buchse: $it", style = MaterialTheme.typography.bodyMedium) }
                        Text("Unterstützte Live-Werte: ${vm.supported.size}", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Fähigkeiten dieser Kombination", style = MaterialTheme.typography.titleMedium)
                        CapabilityRow("Motorsteuergerät erreichbar", "ja", StatusColors.Green)
                        CapabilityRow("Live-Motordaten", if (vm.supported.isNotEmpty()) "unterstützt" else "nicht unterstützt", if (vm.supported.isNotEmpty()) StatusColors.Green else StatusColors.Grey)
                        CapabilityRow("Fehlercodes lesen", if (vm.dtcScan != null) "geprüft" else "nicht geprüft", if (vm.dtcScan != null) StatusColors.Green else StatusColors.Grey)
                        CapabilityRow("Hersteller-Steuergeräte", "folgt in späterer Version", StatusColors.Grey)
                        CapabilityRow("Codierungen schreiben", "in Version 1 gesperrt", StatusColors.Grey)
                        CapabilityRow("Steuergeräte programmieren", "nicht Teil des Projekts", StatusColors.Grey)
                    }
                    if (vm.isDemo) {
                        SectionCard(accent = StatusColors.Yellow) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Demo-Fahrzeug fährt", style = MaterialTheme.typography.titleMedium)
                                    Text("Aus = Zündung an, Motor aus (zum Fehlerlöschen)", style = MaterialTheme.typography.labelMedium)
                                }
                                Switch(checked = vm.demoEngineRunning, onCheckedChange = vm::setDemoEngineRunning)
                            }
                        }
                    }
                    BigButton("Verbindung trennen", onClick = vm::disconnect, outlined = true)
                }

                SectionCard {
                    Text("Messfahrten", style = MaterialTheme.typography.titleLarge)
                    if (vm.recordings.isEmpty()) Text("Noch keine Aufnahmen.", style = MaterialTheme.typography.bodyMedium)
                    vm.recordings.forEach { f ->
                        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(f.nameWithoutExtension, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            TextButton(onClick = { context.startActivity(vm.shareIntent(f, "text/csv")) }) { Text("Teilen") }
                            TextButton(onClick = { vm.deleteRecording(f) }) { Text("Löschen", color = StatusColors.Red) }
                        }
                    }
                }

                UpdateCard(vm)

                SectionCard {
                    Text("Befehlsprotokoll", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Jeder Befehl an das Fahrzeug wird protokolliert. Schreibbefehle sperrt die Diagnose-Engine technisch.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(onClick = { showLog = !showLog }) { Text(if (showLog) "Ausblenden" else "Letzte Befehle anzeigen") }
                    if (showLog) {
                        val fmt = SimpleDateFormat("HH:mm:ss", Locale.GERMANY)
                        vm.commandLog.takeLast(60).reversed().forEach { e ->
                            Text(
                                "${fmt.format(Date(e.timeMs))}  ${e.command.padEnd(8)} ${if (e.blocked) "GESPERRT: " else ""}${e.note}",
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace,
                                color = if (e.blocked) StatusColors.Red else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text(
                    "AZE OBD ${vm.updater.installedVersion}",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(8.dp),
                )
            }
        }
    }
}

@Composable
private fun CapabilityRow(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        StatusChip(value, color)
    }
}

@Composable
fun UpdateCard(vm: AppViewModel) {
    SectionCard {
        Text("App-Update", style = MaterialTheme.typography.titleLarge)
        Text("Installiert: ${vm.updater.installedVersion}", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        when (val s = vm.updateState) {
            UpdateState.Idle -> BigButton("Nach Updates suchen", onClick = { vm.checkForUpdate() }, outlined = true)
            UpdateState.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
            UpdateState.UpToDate -> {
                StatusChip("Die App ist aktuell", StatusColors.Green)
                TextButton(onClick = vm::dismissUpdate) { Text("OK") }
            }
            is UpdateState.Available -> {
                StatusChip("Neue Version ${s.release.version}", StatusColors.Yellow)
                Spacer(Modifier.height(6.dp))
                Text(s.release.notes, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                BigButton("Jetzt aktualisieren", onClick = { vm.downloadUpdate(s.release) })
                Text(
                    "Messfahrten und Berichte bleiben erhalten.",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is UpdateState.Downloading -> {
                Text("Lade Version ${s.release.version} …", style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            is UpdateState.ReadyToInstall -> {
                BigButton("Installieren", onClick = { vm.installUpdate(s.file) }, color = StatusColors.Green)
                Text(
                    "Android fragt beim ersten Mal, ob AZE OBD Apps installieren darf – bitte erlauben und dann erneut „Installieren“ tippen.",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            is UpdateState.Failed -> {
                Text(s.message, color = StatusColors.Yellow, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = vm::dismissUpdate) { Text("OK") }
            }
        }
    }
}
