@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.workouts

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
import com.h34then.auracracker.data.local.entity.ExerciseEntity
import com.h34then.auracracker.data.local.entity.WorkoutSessionEntity
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.components.StatusChip
import com.h34then.auracracker.ui.components.StatusChipTone
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class WorkoutsUiState(
    val exercises: List<ExerciseEntity> = emptyList(),
    val sessions: List<WorkoutSessionEntity> = emptyList(),
    val activeSession: WorkoutSessionEntity? = null,
)

class WorkoutsViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<WorkoutsUiState> = combine(
        container.database.exerciseDao().observeActive(),
        container.database.workoutSessionDao().observeRecent(),
    ) { exercises, sessions ->
        WorkoutsUiState(
            exercises = exercises,
            sessions = sessions,
            activeSession = sessions.firstOrNull { it.status == "in_progress" },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), WorkoutsUiState())

    fun startSession(title: String) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logWorkout(profile, LocalDate.now(), title)
        }
    }

    fun completeSession(session: WorkoutSessionEntity) {
        viewModelScope.launch {
            container.localWriteRepository.completeWorkout(session)
        }
    }
}

@Composable
fun WorkoutsScreen(viewModel: WorkoutsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var title by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Workouts") },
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
                HudPanel(title = "Session") {
                    if (state.activeSession != null) {
                        StatusChip("In progress", StatusChipTone.Warning)
                        Text(state.activeSession?.title ?: "Workout")
                        Button(onClick = { state.activeSession?.let(viewModel::completeSession) }) {
                            Text("Complete session")
                        }
                    } else {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Session title") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Button(
                            onClick = {
                                if (title.isNotBlank()) {
                                    viewModel.startSession(title.trim())
                                    title = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Start workout") }
                    }
                }
            }
            if (state.exercises.isNotEmpty()) {
                item { Text("Exercises") }
                items(state.exercises.take(10), key = { it.id }) { exercise ->
                    HudPanel(title = exercise.name) {
                        Text(exercise.exerciseType)
                    }
                }
            }
            item { Text("Recent sessions") }
            if (state.sessions.isEmpty()) {
                item { Text("No sessions yet.") }
            } else {
                items(state.sessions, key = { it.id }) { session ->
                    HudPanel(title = session.title ?: "Workout") {
                        Column {
                            Text("Status: ${session.status}")
                            Text("Started: ${session.startedAt}")
                        }
                    }
                }
            }
        }
    }
}
