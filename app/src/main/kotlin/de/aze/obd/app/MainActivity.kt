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
import androidx.compose.material.icons.filled.CarRepair
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Speed
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.NavigationBarItemDefaults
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
import de.aze.obd.app.ui.StatusChip
import de.aze.obd.app.ui.OverviewScreen
import de.aze.obd.app.ui.AppBackground
import de.aze.obd.app.ui.Accent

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
internal fun AppRoot(vm: AppViewModel) {
    val connected = vm.connection is Connection.Connected
    Box(Modifier.fillMaxSize().background(AppBackground)) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                Column {
                    if (connected && vm.isDemo) {
                        Box(
                            Modifier.fillMaxWidth().background(StatusColors.Yellow).padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("DEMO – keine echten Fahrzeugdaten", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (connected) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(vm.screen.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                            StatusChip("Verbunden", StatusColors.Green)
                        }
                    }
                }
            },
            bottomBar = {
                if (connected) {
                    NavigationBar(containerColor = Color(0xFF0D182B), tonalElevation = 0.dp) {
                        Screen.entries.forEach { s ->
                            NavigationBarItem(
                                selected = vm.screen == s,
                                onClick = { vm.screen = s },
                                icon = {
                                    Icon(
                                        when (s) {
                                            Screen.OVERVIEW -> Icons.Filled.Dashboard
                                            Screen.LIVE -> Icons.Filled.Speed
                                            Screen.FAULTS -> Icons.Filled.CarRepair
                                            Screen.ANALYSIS -> Icons.Filled.Insights
                                            Screen.MORE -> Icons.Filled.Menu
                                        },
                                        contentDescription = s.label,
                                    )
                                },
                                label = { Text(s.label, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color(0xFF00213A),
                                    indicatorColor = Accent,
                                    selectedTextColor = Accent,
                                ),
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
                        Screen.OVERVIEW -> OverviewScreen(vm)
                        Screen.LIVE -> LiveScreen(vm)
                        Screen.FAULTS -> FaultsScreen(vm)
                        Screen.ANALYSIS -> AnalysisScreen(vm)
                        Screen.MORE -> MoreScreen(vm)
                    }
                }
            }
        }
    }
}
