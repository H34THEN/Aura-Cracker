@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.weight

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.data.local.entity.WeightEntryEntity
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.components.MetricTile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class WeightUiState(
    val entries: List<WeightEntryEntity> = emptyList(),
    val latest: WeightEntryEntity? = null,
    val trendDelta: Double? = null,
)

class WeightViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<WeightUiState> = combine(
        container.database.weightEntryDao().observeRecent(),
        container.database.weightEntryDao().observeLatest(),
    ) { entries, latest ->
        val trendDelta = if (entries.size >= 2) {
            entries.first().weightKg - entries.last().weightKg
        } else {
            null
        }
        WeightUiState(entries = entries, latest = latest, trendDelta = trendDelta)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WeightUiState())

    fun addEntry(weightKg: Double) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logWeight(profile, LocalDate.now(), weightKg)
        }
    }

    fun deleteEntry(entry: WeightEntryEntity) {
        viewModelScope.launch {
            container.localWriteRepository.deleteWeightEntry(entry)
        }
    }
}

@Composable
fun WeightScreen(viewModel: WeightViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var weightInput by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Weight") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                HudPanel(title = "Trend") {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "Latest",
                            value = state.latest?.let { "%.1f kg".format(it.weightKg) } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "30d delta",
                            value = state.trendDelta?.let { "%+.1f kg".format(it) } ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item {
                HudPanel(title = "Add entry") {
                    OutlinedTextField(
                        value = weightInput,
                        onValueChange = { weightInput = it },
                        label = { Text("Weight (kg)") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Button(
                        onClick = {
                            weightInput.toDoubleOrNull()?.let {
                                viewModel.addEntry(it)
                                weightInput = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save") }
                }
            }
            items(state.entries, key = { it.id }) { entry ->
                HudPanel(title = "%.1f kg".format(entry.weightKg)) {
                    Text(entry.measuredAt)
                    TextButton(onClick = { viewModel.deleteEntry(entry) }) { Text("Delete") }
                }
            }
        }
    }
}
