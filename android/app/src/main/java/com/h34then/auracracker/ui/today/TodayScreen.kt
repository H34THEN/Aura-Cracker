@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.data.repository.TodaySnapshot
import com.h34then.auracracker.domain.DailySummaryParser
import com.h34then.auracracker.domain.FastingElapsedTime
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.components.MetricTile
import com.h34then.auracracker.ui.components.SectionHeader
import com.h34then.auracracker.ui.components.StatusChip
import com.h34then.auracracker.ui.components.StatusChipTone
import com.h34then.auracracker.ui.components.SyncIndicator
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TodayUiState(
    val snapshot: TodaySnapshot? = null,
    val pendingCount: Int = 0,
    val isOnline: Boolean = false,
)

class TodayViewModel(private val container: AppContainer) : ViewModel() {
    private val today = LocalDate.now()

    val uiState: StateFlow<TodayUiState> = combine(
        container.todayRepository.observeToday(today),
        container.database.outboxDao().observePendingCount(),
        container.networkMonitor.isOnline,
    ) { snapshot, pending, online ->
        TodayUiState(snapshot = snapshot, pendingCount = pending, isOnline = online)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TodayUiState())

    val profileId: StateFlow<String?> = kotlinx.coroutines.flow.flow {
        emit(container.database.profileDao().getProfile()?.id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun quickLogHabit(habitId: String) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logHabitEntry(habitId, profile, today, 1.0)
        }
    }

    fun quickStartFast() {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.startFast(profile, today)
        }
    }

    fun requestSync(onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = container.syncCoordinator.fullSync(today)
            onComplete(result)
        }
    }
}

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onNavigateSync: () -> Unit,
    onNavigateTrack: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val snapshot = state.snapshot
    val oura = DailySummaryParser.parseOura(snapshot?.summaryJson)
    val nutrition = DailySummaryParser.parseNutritionTotals(snapshot?.summaryJson)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Today") },
                actions = {
                    SyncIndicator(
                        pendingCount = state.pendingCount,
                        isOnline = state.isOnline,
                    )
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.pendingCount > 0) {
                StatusChip("${state.pendingCount} changes pending sync", StatusChipTone.Warning)
            }

            HudPanel(title = "Oura") {
                if (oura == null) {
                    Text("No Oura scores — sync to fetch", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricTile("Sleep", oura.sleepScore?.toString() ?: "—", modifier = Modifier.weight(1f))
                        MetricTile("Ready", oura.readinessScore?.toString() ?: "—", modifier = Modifier.weight(1f))
                        MetricTile("Steps", oura.steps?.toString() ?: "—", modifier = Modifier.weight(1f))
                    }
                }
                Button(onClick = { onNavigateTrack("oura") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Oura details")
                }
            }

            HudPanel(title = "Habits") {
                val habits = snapshot?.habits.orEmpty()
                val entries = snapshot?.habitEntries.orEmpty()
                val done = habits.count { h -> entries.any { it.habitId == h.id } }
                SectionHeader(title = "$done / ${habits.size} complete")
                habits.take(5).forEach { habit ->
                    val logged = entries.any { it.habitId == habit.id }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(habit.name)
                        if (logged) {
                            StatusChip("Done", StatusChipTone.Success)
                        } else {
                            Button(onClick = { viewModel.quickLogHabit(habit.id) }) { Text("Log") }
                        }
                    }
                }
                Button(onClick = { onNavigateTrack("habits") }, modifier = Modifier.fillMaxWidth()) {
                    Text("All habits")
                }
            }

            HudPanel(title = "Nutrition") {
                MetricTile("Kcal", nutrition?.energyKcal?.let { "%.0f".format(it) } ?: "—")
                Text("${snapshot?.foodDiary?.size ?: 0} entries today")
                Button(onClick = { onNavigateTrack("nutrition") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Food diary")
                }
            }

            HudPanel(title = "Fasting") {
                val active = snapshot?.fastSessions?.firstOrNull { it.endedAt == null }
                if (active != null) {
                    val elapsed = FastingElapsedTime.formatElapsed(
                        FastingElapsedTime.elapsedSeconds(active.startedAt),
                    )
                    MetricTile("Active", elapsed, subtitle = active.presetLabel)
                } else {
                    Text("No active fast")
                    Button(onClick = viewModel::quickStartFast) { Text("Start fast") }
                }
                Button(onClick = { onNavigateTrack("fasting") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Fasting")
                }
            }

            HudPanel(title = "Weight & Workouts") {
                val latestWeight = snapshot?.weightEntries?.firstOrNull()
                Text("Weight: ${latestWeight?.weightKg?.let { "%.1f kg".format(it) } ?: "—"}")
                Text("Workouts: ${snapshot?.workouts?.size ?: 0} today")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onNavigateTrack("weight") }) { Text("Weight") }
                    Button(onClick = { onNavigateTrack("workouts") }) { Text("Workouts") }
                }
            }

            Button(onClick = { viewModel.requestSync() }, modifier = Modifier.fillMaxWidth()) {
                Text("Sync now")
            }
            Button(onClick = onNavigateSync, modifier = Modifier.fillMaxWidth()) {
                Text("Sync & diagnostics")
            }
        }
    }
}
