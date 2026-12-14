package de.aze.obd.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.aze.obd.app.ui.AnalysisScreen
import de.aze.obd.app.ui.AzeTheme
import de.aze.obd.app.ui.ConnectScreen
import de.aze.obd.app.ui.FaultsScreen
import de.aze.obd.app.ui.LiveScreen
import de.aze.obd.app.ui.MoreScreen
import de.aze.obd.app.ui.StatusColors

class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AzeTheme {
                AppRoot(vm)
            }
        }
    }
}

@Composable
private fun AppRoot(vm: AppViewModel) {
    val connected = vm.connection is Connection.Connected
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (connected && vm.isDemo) {
                Box(
                    Modifier.fillMaxWidth().background(StatusColors.Yellow).padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("DEMO – keine echten Fahrzeugdaten", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        },
        bottomBar = {
            if (connected) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Screen.entries.forEach { s ->
                        NavigationBarItem(
                            selected = vm.screen == s,
                            onClick = { vm.screen = s },
                            icon = {
                                Icon(
                                    when (s) {
                                        Screen.LIVE -> Icons.Filled.Home
                                        Screen.FAULTS -> Icons.Filled.Build
                                        Screen.ANALYSIS -> Icons.Filled.Search
                                        Screen.MORE -> Icons.Filled.Menu
                                    },
                                    contentDescription = s.label,
                                )
                            },
                            label = { Text(s.label, style = MaterialTheme.typography.labelLarge) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (!connected) {
                ConnectScreen(vm)
            } else {
                when (vm.screen) {
                    Screen.LIVE -> LiveScreen(vm)
                    Screen.FAULTS -> FaultsScreen(vm)
                    Screen.ANALYSIS -> AnalysisScreen(vm)
                    Screen.MORE -> MoreScreen(vm)
                }
            }
        }
    }
}
