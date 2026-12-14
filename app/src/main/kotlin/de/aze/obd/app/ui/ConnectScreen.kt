package de.aze.obd.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import de.aze.obd.app.AppViewModel
import de.aze.obd.app.Connection

@Composable
fun ConnectScreen(vm: AppViewModel) {
    val context = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionDenied = !granted
        refresh++
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF1A3157), Color(0xFF101C33))))
                    .border(1.dp, CardBorder, RoundedCornerShape(28.dp))
                    .padding(20.dp),
            ) {
                Text("AZE OBD", style = MaterialTheme.typography.displaySmall)
                Text("Fahrzeugdiagnose – verständlich erklärt", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CarIllustration(Modifier.fillMaxWidth().padding(vertical = 12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusChip("Live-Daten", Accent)
                    StatusChip("Fehler", StatusColors.Red)
                    StatusChip("Analyse", Violet)
                }
            }

            when (val c = vm.connection) {
                is Connection.Connecting -> SectionCard {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text(c.message, style = MaterialTheme.typography.bodyLarge)
                    Text("Die automatische Protokollsuche kann bis zu 10 Sekunden dauern.", style = MaterialTheme.typography.bodyMedium)
                }
                is Connection.Failed -> SectionCard(accent = StatusColors.Red) {
                    Text("Verbindung fehlgeschlagen", style = MaterialTheme.typography.titleMedium)
                    Text(c.message, style = MaterialTheme.typography.bodyMedium)
                }
                else -> Unit
            }

            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Filled.Bluetooth, Accent)
                    Spacer(Modifier.width(12.dp))
                    Text("Mit Adapter verbinden", style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "1. OBD-Adapter in die Buchse stecken, Zündung an.\n" +
                        "2. Adapter einmalig in den Android-Bluetooth-Einstellungen koppeln (PIN meist 1234 oder 0000).\n" +
                        "3. Hier antippen.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                key(refresh) {
                    when {
                        !vm.hasBluetoothPermission() -> {
                            BigButton("Bluetooth-Zugriff erlauben", onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                    permissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                }
                            })
                            if (permissionDenied) Text("Ohne Bluetooth-Zugriff kann AZE OBD keinen Adapter erreichen.", color = StatusColors.Yellow)
                        }
                        !vm.bluetoothEnabled() -> {
                            Text("Bluetooth ist ausgeschaltet.", color = StatusColors.Yellow)
                            Spacer(Modifier.height(8.dp))
                            BigButton("Bluetooth-Einstellungen öffnen", outlined = true, onClick = {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            })
                        }
                        else -> {
                            val devices = vm.pairedDevices()
                            if (devices.isEmpty()) {
                                Text("Keine gekoppelten Geräte gefunden.", color = StatusColors.Yellow)
                            }
                            devices.forEach { d ->
                                SectionCard(
                                    Modifier.padding(vertical = 4.dp).clickable(enabled = vm.connection !is Connection.Connecting) {
                                        vm.connectBluetooth(d.address)
                                    },
                                ) {
                                    Text(d.name, style = MaterialTheme.typography.titleMedium)
                                    Text(d.address, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            BigButton("Adapter koppeln (Bluetooth-Einstellungen)", outlined = true, onClick = {
                                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                            })
                            BigButton("Liste aktualisieren", outlined = true, onClick = { refresh++ }, modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Bluetooth Low Energy und USB-C folgen in einer späteren Version.",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Filled.PlayArrow, StatusColors.Yellow)
                    Spacer(Modifier.width(12.dp))
                    Text("Demo-Modus", style = MaterialTheme.typography.titleLarge)
                }
                Text(
                    "Simuliertes Hybridfahrzeug mit Adapter – alle Funktionen ausprobieren, ohne Auto. " +
                        "Klar als DEMO gekennzeichnet.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                BigButton("Demo starten", onClick = vm::connectDemo, enabled = vm.connection !is Connection.Connecting, color = StatusColors.Yellow)
            }
            UpdateCard(vm)
            Spacer(Modifier.fillMaxWidth().height(24.dp))
        }
    }
}

@Composable
private fun key(value: Int, content: @Composable () -> Unit) = androidx.compose.runtime.key(value) { content() }
