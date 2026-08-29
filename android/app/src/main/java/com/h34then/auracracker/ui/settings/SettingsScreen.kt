@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.theme.AuraColorway
import com.h34then.auracracker.ui.theme.ThemeSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val themeSettings: StateFlow<ThemeSettings> = container.themePreferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeSettings())

    val serverUrl: String = container.tokenStore.getServerUrl() ?: "Not configured"

    fun setColorway(colorway: AuraColorway) {
        viewModelScope.launch { container.themePreferences.setColorway(colorway) }
    }

    fun setLowStimulation(enabled: Boolean) {
        viewModelScope.launch { container.themePreferences.setLowStimulation(enabled) }
    }
}

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onEditConnection: () -> Unit,
    onOpenRing: () -> Unit,
) {
    val theme by viewModel.themeSettings.collectAsState()

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HudPanel(title = "Server") {
                Text("Server URL", style = MaterialTheme.typography.labelLarge)
                Text(viewModel.serverUrl, style = MaterialTheme.typography.bodyLarge)
                Text(
                    "API token is stored securely and not shown here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onEditConnection,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Text("Edit Connection")
                }
            }
            HudPanel(title = "Ring") {
                Text(
                    "Direct Oura Ring 4 BLE connection (read-only W7B).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(
                    onClick = onOpenRing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                ) {
                    Text("Open Ring")
                }
            }
            HudPanel(title = "Appearance") {
                Text("Colorway", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuraColorway.entries.forEach { colorway ->
                        FilterChip(
                            selected = theme.colorway == colorway,
                            onClick = { viewModel.setColorway(colorway) },
                            label = { Text(colorway.displayName) },
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Low stimulation mode")
                        Text(
                            "Reduces visual intensity for calmer UI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = theme.lowStimulation,
                        onCheckedChange = viewModel::setLowStimulation,
                    )
                }
            }
        }
    }
}
