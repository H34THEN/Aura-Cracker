@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.data.repository.TodaySnapshot
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class TodayViewModel(private val container: AppContainer) : ViewModel() {
    private val today = LocalDate.now()

    val snapshot: StateFlow<TodaySnapshot?> = container.todayRepository
        .observeToday(today)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val profileId: StateFlow<String?> = kotlinx.coroutines.flow.flow {
        emit(container.database.profileDao().getProfile()?.id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun quickLogHabit(habitId: String) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logHabitEntry(habitId, profile, today, 1.0)
        }
    }

    fun quickLogFood(name: String, kcal: Double) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logFoodDiary(profile, today, name, kcal)
        }
    }

    fun quickStartFast() {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.startFast(profile, today)
        }
    }

    fun quickLogWeight(kg: Double) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logWeight(profile, today, kg)
        }
    }

    fun quickLogWorkout(title: String) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logWorkout(profile, today, title)
        }
    }
}

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    onNavigateSync: () -> Unit,
    onRequestSync: () -> Unit,
) {
    val snapshot by viewModel.snapshot.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Today") })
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
            SectionCard("Habits") {
                val habits = snapshot?.habits.orEmpty()
                val entries = snapshot?.habitEntries.orEmpty()
                if (habits.isEmpty()) {
                    Text("No habits synced yet.")
                } else {
                    habits.forEach { habit ->
                        val done = entries.any { it.habitId == habit.id }
                        Text("• ${habit.name}${if (done) " ✓" else ""}")
                        if (!done) {
                            Button(onClick = { viewModel.quickLogHabit(habit.id) }) {
                                Text("Log")
                            }
                        }
                    }
                }
            }
            SectionCard("Nutrition") {
                val diary = snapshot?.foodDiary.orEmpty()
                if (diary.isEmpty()) {
                    Text("No food logged today.")
                } else {
                    diary.forEach { entry ->
                        Text("• ${entry.foodNameSnapshot}")
                    }
                }
                Button(onClick = { viewModel.quickLogFood("Quick snack", 200.0) }) {
                    Text("Add snack (+200 kcal)")
                }
            }
            SectionCard("Fasting") {
                val fasts = snapshot?.fastSessions.orEmpty()
                val active = fasts.firstOrNull { it.endedAt == null }
                if (active != null) {
                    Text("Active fast since ${active.startedAt}")
                } else {
                    Text("No active fast.")
                    Button(onClick = viewModel::quickStartFast) { Text("Start 16:8 fast") }
                }
            }
            SectionCard("Weight") {
                val weights = snapshot?.weightEntries.orEmpty()
                if (weights.isEmpty()) {
                    Text("No weight logged today.")
                } else {
                    weights.forEach { Text("• ${it.weightKg} kg") }
                }
                Button(onClick = { viewModel.quickLogWeight(75.0) }) {
                    Text("Log 75 kg")
                }
            }
            SectionCard("Workouts") {
                val workouts = snapshot?.workouts.orEmpty()
                if (workouts.isEmpty()) {
                    Text("No workouts today.")
                } else {
                    workouts.forEach { Text("• ${it.title ?: "Workout"} (${it.status})") }
                }
                Button(onClick = { viewModel.quickLogWorkout("Quick session") }) {
                    Text("Start workout")
                }
            }
            SectionCard("Daily summary cache") {
                Text(
                    if (snapshot?.summaryJson != null) "Cached summary available"
                    else "No cached summary — sync to fetch",
                )
            }
            Button(onClick = onRequestSync, modifier = Modifier.fillMaxWidth()) {
                Text("Sync now")
            }
            Button(onClick = onNavigateSync, modifier = Modifier.fillMaxWidth()) {
                Text("Sync & diagnostics")
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
