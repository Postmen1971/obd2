package de.aze.obd.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import de.aze.obd.app.AppViewModel
import de.aze.obd.core.analysis.Finding

@Composable
fun AnalysisScreen(vm: AppViewModel) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Column(Modifier.widthIn(max = 720.dp)) {
                Text("Diagnose über Live-Werte", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Läuft automatisch im Hintergrund, solange verbunden ist. Ergebnisse sind Hinweise zur Prüfung – keine gesicherte Diagnose.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (vm.findings.isEmpty()) {
            item { Text("Sammle Messwerte …", style = MaterialTheme.typography.bodyLarge) }
        }
        items(vm.findings, key = { it.ruleId }) { f ->
            Column(Modifier.widthIn(max = 720.dp)) { FindingCard(f) }
        }

        item {
            Column(Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Spacer(Modifier.height(4.dp))
                Text("Geführte Prüfungen", style = MaterialTheme.typography.titleLarge)
                BigButton("Zündaussetzer je Zylinder prüfen", onClick = vm::runMisfireCheck, enabled = !vm.analysisBusy, outlined = true)
                if (vm.analysisBusy) Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.padding(end = 12.dp))
                    Text("Lese Modus-06-Testergebnisse …")
                }
                vm.misfireFinding?.let { FindingCard(it) }

                Spacer(Modifier.height(4.dp))
                Text("Hybridbatterie", style = MaterialTheme.typography.titleLarge)
                val hybrid = vm.hybridFinding
                if (hybrid != null) {
                    FindingCard(hybrid)
                    if (vm.isDemo) BigButton("Blockspannungen neu messen (Demo)", onClick = vm::refreshHybridBlocks, outlined = true)
                } else {
                    SectionCard(accent = StatusColors.Grey) {
                        Text("Noch nicht freigeschaltet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Blockspannungen sind herstellerspezifische Toyota-Werte. Sie werden erst angezeigt, " +
                                "wenn die Abfragen für den C-HR am echten Fahrzeug geprüft sind (Toyota-Hybrid-Modul). " +
                                "Der genormte Ladezustand (PID 0x5B) steht – falls vom Fahrzeug geliefert – im Live-Dashboard unter „Hybrid“.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FindingCard(f: Finding) {
    SectionCard(accent = f.status.color()) {
        Text(f.title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        StatusChip(f.status.label, f.status.color())
        Spacer(Modifier.height(8.dp))
        Text(f.summary, style = MaterialTheme.typography.bodyLarge)
        BulletList("Mögliche Ursachen (nicht gesichert)", f.possibleCauses)
        BulletList("Nächste Prüfschritte", f.nextChecks)
        Spacer(Modifier.height(8.dp))
        Text("Bewertungsgrundlage: ${f.basis}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
