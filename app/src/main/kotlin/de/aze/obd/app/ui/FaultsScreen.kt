package de.aze.obd.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.unit.dp
import de.aze.obd.app.AppViewModel
import de.aze.obd.app.ClearStep
import de.aze.obd.app.VehicleSystem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CarRepair
import androidx.compose.foundation.layout.width
import de.aze.obd.core.knowledge.DtcKnowledge
import de.aze.obd.core.obd.Dtc
import de.aze.obd.core.obd.DtcKind
import de.aze.obd.core.obd.MonitorState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FaultsScreen(vm: AppViewModel) {
    val context = LocalContext.current
    val scan = vm.dtcScan

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BigButton(if (scan == null) "Fehler auslesen" else "Erneut auslesen", onClick = vm::readFaults, enabled = !vm.faultsBusy)
                if (vm.faultsBusy) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.padding(end = 12.dp))
                    Text("Lese Fehlerspeicher …", style = MaterialTheme.typography.bodyLarge)
                }
                vm.faultsError?.let { SectionCard(accent = StatusColors.Red) { Text(it, style = MaterialTheme.typography.bodyLarge) } }
            }
        }

        if (scan != null) {
            item {
                Column(Modifier.widthIn(max = 720.dp)) {
                    val time = SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY).format(Date(scan.timeMs))
                    SectionCard(accent = if (scan.dtcs.isEmpty()) StatusColors.Green else StatusColors.Red) {
                        Text(
                            if (scan.dtcs.isEmpty()) "Keine Fehler gespeichert" else "${scan.dtcs.size} Fehlercode(s) gefunden",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text("Ausgelesen: $time", style = MaterialTheme.typography.labelMedium)
                        scan.readiness?.let { r ->
                            Spacer(Modifier.height(8.dp))
                            if (r.milOn) StatusChip("Motorkontrollleuchte AN", StatusColors.Red)
                            else StatusChip("Motorkontrollleuchte aus", StatusColors.Green)
                        }
                        if (scan.unanswered.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Nicht beantwortet (nicht unterstützt oder nicht erreichbar): " + scan.unanswered.joinToString { it.label },
                                style = MaterialTheme.typography.labelMedium, color = StatusColors.Grey,
                            )
                        }
                    }
                }
            }

            items(scan.dtcs, key = { it.kind.name + it.code }) { dtc ->
                Column(Modifier.widthIn(max = 720.dp)) { DtcCard(dtc) }
            }

            scan.readiness?.let { r ->
                item {
                    Column(Modifier.widthIn(max = 720.dp)) {
                        SectionCard {
                            Text("Bereitschaftstests (Readiness)", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Wichtig für die AU: Nicht abgeschlossene Tests müssen erst durch normales Fahren wieder durchlaufen.",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(8.dp))
                            r.monitors.forEach { m ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(m.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                    if (m.state == MonitorState.COMPLETE) StatusChip("fertig", StatusColors.Green)
                                    else StatusChip("offen", StatusColors.Yellow)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigButton("Bericht speichern und teilen", outlined = true, onClick = {
                        vm.saveCurrentReport()?.let { context.startActivity(vm.shareIntent(it, "text/plain")) }
                    })
                    if (scan.dtcs.isNotEmpty()) {
                        BigButton("Fehler löschen …", color = StatusColors.Red, onClick = vm::beginClear, enabled = vm.clearStep == ClearStep.None)
                    }
                    Text(
                        "Ursachen sind Möglichkeiten – keine gesicherte Diagnose. Ein Fehlercode allein beweist kein defektes Bauteil.",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    ClearDialogs(vm)
}

@Composable
private fun DtcCard(dtc: Dtc) {
    var expanded by remember { mutableStateOf(false) }
    val info = DtcKnowledge.explain(dtc.code)
    val color = when (dtc.kind) {
        DtcKind.STORED, DtcKind.PERMANENT -> StatusColors.Red
        DtcKind.PENDING -> StatusColors.Yellow
    }
    SectionCard(Modifier.clickable { expanded = !expanded }, accent = color) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val sys = VehicleSystem.entries.firstOrNull { it.matches(dtc.code) }
            IconBadge(sys?.icon() ?: Icons.Filled.CarRepair, color)
            Spacer(Modifier.width(12.dp))
            Text(dtc.code, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            StatusChip(dtc.kind.label, color)
        }
        Text(info.title, style = MaterialTheme.typography.titleMedium)
        Text(info.system, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (dtc.kind == DtcKind.PENDING) {
            Text("Ausstehend: einmal erkannt, noch nicht bestätigt.", style = MaterialTheme.typography.labelMedium, color = StatusColors.Yellow)
        }
        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Text(info.meaning, style = MaterialTheme.typography.bodyMedium)
            BulletList("Mögliche Ursachen (nicht gesichert)", info.possibleCauses)
            BulletList("Sinnvolle Prüfschritte", info.checks)
            Spacer(Modifier.height(8.dp))
            Text("Datenbasis: ${info.source}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Sicherheit: ${info.certainty}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("Antippen für Erklärung", style = MaterialTheme.typography.labelMedium, color = Accent)
        }
    }
}

@Composable
private fun ClearDialogs(vm: AppViewModel) {
    when (val step = vm.clearStep) {
        ClearStep.None -> Unit
        ClearStep.Checking, ClearStep.Running -> AlertDialog(
            onDismissRequest = {},
            confirmButton = {},
            title = { Text(if (step == ClearStep.Checking) "Prüfe Voraussetzungen …" else "Lösche und lese neu aus …") },
            text = { CircularProgressIndicator() },
        )
        is ClearStep.NotReady -> AlertDialog(
            onDismissRequest = vm::cancelClear,
            title = { Text("Noch nicht bereit") },
            text = {
                Column {
                    step.pre.problems.forEach { Text("•  $it", style = MaterialTheme.typography.bodyLarge) }
                    if (vm.isDemo) {
                        Spacer(Modifier.height(12.dp))
                        BigButton("Demo: Motor aus, Zündung an", color = StatusColors.Yellow, onClick = {
                            vm.switchDemoEngine(false)
                            vm.beginClear()
                        })
                    }
                }
            },
            confirmButton = { TextButton(onClick = vm::beginClear) { Text("Erneut prüfen", style = MaterialTheme.typography.labelLarge) } },
            dismissButton = { TextButton(onClick = vm::cancelClear) { Text("Abbrechen", style = MaterialTheme.typography.labelLarge) } },
        )
        ClearStep.Warning -> {
            var understood by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = vm::cancelClear,
                title = { Text("Fehler wirklich löschen?") },
                text = {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        Text("Das passiert beim Löschen:", style = MaterialTheme.typography.titleMedium)
                        BulletList(
                            "",
                            listOf(
                                "Vorher wird automatisch ein Bericht mit allen Fehlern gespeichert.",
                                "Freeze-Frame-Daten im Steuergerät gehen verloren.",
                                "Bereitschaftstests werden zurückgesetzt – direkt danach besteht das Auto die AU/HU nicht, bis es wieder einige Zeit normal gefahren wurde.",
                                "Löschen repariert nichts. Kommt ein Fehler wieder, ist der Defekt echt.",
                                "Manche Fehler (z. B. aktive Defekte, permanente Codes) lassen sich nicht löschen.",
                            ),
                        )
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { understood = !understood }.padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = understood, onCheckedChange = { understood = it })
                            Text("Ich habe das verstanden.", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = vm::confirmClear, enabled = understood) {
                        Text("Jetzt löschen", style = MaterialTheme.typography.labelLarge, color = if (understood) StatusColors.Red else StatusColors.Grey)
                    }
                },
                dismissButton = { TextButton(onClick = vm::cancelClear) { Text("Abbrechen", style = MaterialTheme.typography.labelLarge) } },
            )
        }
        is ClearStep.Done -> AlertDialog(
            onDismissRequest = vm::cancelClear,
            title = { Text("Ergebnis") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(step.result.message, style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    if (step.result.cleared.isNotEmpty()) {
                        StatusChip("Gelöscht: " + step.result.cleared.joinToString { it.code }, StatusColors.Green)
                        Spacer(Modifier.height(6.dp))
                    }
                    if (step.result.remaining.isNotEmpty()) {
                        StatusChip("Noch/wieder vorhanden: " + step.result.remaining.joinToString { it.code }, StatusColors.Red)
                        Text(
                            "Diese Fehler sind sofort wieder da – das spricht für einen echten, aktiven Defekt.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Tipp: Nach einer Probefahrt erneut auslesen. Gespeicherter Bericht: ${step.reportFile}",
                        style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = vm::cancelClear) { Text("OK", style = MaterialTheme.typography.labelLarge) } },
        )
        is ClearStep.Failed -> AlertDialog(
            onDismissRequest = vm::cancelClear,
            title = { Text("Löschen nicht möglich") },
            text = { Text(step.message, style = MaterialTheme.typography.bodyLarge) },
            confirmButton = { TextButton(onClick = vm::cancelClear) { Text("OK", style = MaterialTheme.typography.labelLarge) } },
        )
    }
}
