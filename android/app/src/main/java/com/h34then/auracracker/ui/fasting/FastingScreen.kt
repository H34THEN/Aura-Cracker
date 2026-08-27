@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.fasting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.data.local.entity.FastSessionEntity
import com.h34then.auracracker.domain.FastingElapsedTime
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.components.MetricTile
import com.h34then.auracracker.ui.components.StatusChip
import com.h34then.auracracker.ui.components.StatusChipTone
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class FastingUiState(
    val active: FastSessionEntity? = null,
    val history: List<FastSessionEntity> = emptyList(),
)

class FastingViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<FastingUiState> = combine(
        container.database.fastSessionDao().observeActive(),
        container.database.fastSessionDao().observeRecent(),
    ) { active, history ->
        FastingUiState(active = active, history = history.filter { it.endedAt != null })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), FastingUiState())

    fun startFast() {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.startFast(profile, LocalDate.now())
        }
    }

    fun endFast(session: FastSessionEntity) {
        viewModelScope.launch {
            container.localWriteRepository.endFast(session)
        }
    }
}

@Composable
fun FastingScreen(viewModel: FastingViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var elapsedSeconds by remember { mutableLongStateOf(0L) }

    LaunchedEffect(state.active?.startedAt) {
        while (true) {
            val active = state.active
            elapsedSeconds = if (active != null) {
                FastingElapsedTime.elapsedSeconds(active.startedAt)
            } else {
                0L
            }
            delay(1_000)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Fasting") },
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
                HudPanel(title = "Active fast") {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (state.active != null) {
                            StatusChip("Active", StatusChipTone.Success)
                            MetricTile(
                                label = "Elapsed",
                                value = FastingElapsedTime.formatElapsed(elapsedSeconds),
                            )
                            state.active?.presetLabel?.let { Text("Preset: $it") }
                            Button(onClick = { state.active?.let(viewModel::endFast) }) {
                                Text("End fast")
                            }
                        } else {
                            Text("No active fast")
                            Button(onClick = viewModel::startFast, modifier = Modifier.fillMaxWidth()) {
                                Text("Start 16:8 fast")
                            }
                        }
                    }
                }
            }
            item { Text("History") }
            if (state.history.isEmpty()) {
                item { Text("No completed fasts yet.") }
            } else {
                items(state.history, key = { it.id }) { session ->
                    val elapsed = FastingElapsedTime.elapsedSeconds(session.startedAt, endedAt = session.endedAt)
                    HudPanel(title = session.presetLabel ?: "Fast") {
                        Text("Duration: ${FastingElapsedTime.formatElapsed(elapsed)}")
                        Text("Started: ${session.startedAt}")
                    }
                }
            }
        }
    }
}
