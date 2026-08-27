@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.habits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import com.h34then.auracracker.data.local.entity.HabitEntity
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.components.StatusChip
import com.h34then.auracracker.ui.components.StatusChipTone
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class HabitsUiState(
    val habits: List<HabitEntity> = emptyList(),
    val loggedHabitIds: Set<String> = emptySet(),
)

class HabitsViewModel(private val container: AppContainer) : ViewModel() {
    private val today = LocalDate.now().toString()

    val state: StateFlow<HabitsUiState> = combine(
        container.database.habitDao().observeActiveHabits(),
        container.database.habitEntryDao().observeForDate(today),
    ) { habits, entries ->
        HabitsUiState(
            habits = habits,
            loggedHabitIds = entries.map { it.habitId }.toSet(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HabitsUiState())

    fun createHabit(name: String) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.createHabit(profile, name)
        }
    }

    fun logEntry(habitId: String) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logHabitEntry(habitId, profile, LocalDate.now(), 1.0)
        }
    }

    fun archiveHabit(habit: HabitEntity) {
        viewModelScope.launch {
            container.localWriteRepository.archiveHabit(habit)
        }
    }

    fun updateHabit(habit: HabitEntity, name: String) {
        viewModelScope.launch {
            container.localWriteRepository.updateHabit(habit, name, habit.description)
        }
    }
}

@Composable
fun HabitsScreen(viewModel: HabitsViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var editingHabit by remember { mutableStateOf<HabitEntity?>(null) }
    var editName by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Habits") },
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
                Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("New habit")
                }
            }
            if (showCreate) {
                item {
                    HudPanel(title = "Create habit") {
                        OutlinedTextField(
                            value = newName,
                            onValueChange = { newName = it },
                            label = { Text("Name") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (newName.isNotBlank()) {
                                        viewModel.createHabit(newName.trim())
                                        newName = ""
                                        showCreate = false
                                    }
                                },
                            ) { Text("Save") }
                            TextButton(onClick = { showCreate = false }) { Text("Cancel") }
                        }
                    }
                }
            }
            items(state.habits, key = { it.id }) { habit ->
                HudPanel(title = habit.name) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.loggedHabitIds.contains(habit.id)) {
                            StatusChip("Logged", StatusChipTone.Success)
                        } else {
                            Button(onClick = { viewModel.logEntry(habit.id) }) { Text("Log today") }
                        }
                        TextButton(onClick = {
                            editingHabit = habit
                            editName = habit.name
                        }) { Text("Edit") }
                        TextButton(onClick = { viewModel.archiveHabit(habit) }) { Text("Archive") }
                    }
                }
            }
            editingHabit?.let { habit ->
                item {
                    HudPanel(title = "Edit habit") {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Name") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                viewModel.updateHabit(habit, editName.trim())
                                editingHabit = null
                            }) { Text("Save") }
                            TextButton(onClick = { editingHabit = null }) { Text("Cancel") }
                        }
                    }
                }
            }
        }
    }
}
