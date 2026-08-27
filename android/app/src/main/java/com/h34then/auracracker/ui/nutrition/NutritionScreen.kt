@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.nutrition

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
import com.h34then.auracracker.data.local.entity.FoodDiaryEntryEntity
import com.h34then.auracracker.data.local.entity.FoodEntity
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.components.MetricTile
import com.h34then.auracracker.util.JsonCodec
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class NutritionUiState(
    val foods: List<FoodEntity> = emptyList(),
    val diary: List<FoodDiaryEntryEntity> = emptyList(),
    val totalKcal: Double = 0.0,
)

class NutritionViewModel(private val container: AppContainer) : ViewModel() {
    private val today = LocalDate.now().toString()

    val state: StateFlow<NutritionUiState> = combine(
        container.database.foodDao().observeAll(),
        container.database.foodDiaryDao().observeForDate(today),
    ) { foods, diary ->
        val totalKcal = diary.sumOf { entry ->
            val nutrients = JsonCodec.mapFromJson(entry.nutrientSnapshotJson)
            (nutrients["energy_kcal"] as? Number)?.toDouble() ?: 0.0
        }
        NutritionUiState(foods = foods, diary = diary, totalKcal = totalKcal)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NutritionUiState())

    fun createFood(name: String, kcal: Double) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.createFood(profile, name, kcal)
        }
    }

    fun logFromFood(food: FoodEntity) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logFoodDiaryFromFood(profile, LocalDate.now(), food)
        }
    }

    fun logQuick(name: String, kcal: Double) {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()?.id ?: return@launch
            container.localWriteRepository.logFoodDiary(profile, LocalDate.now(), name, kcal)
        }
    }

    fun deleteEntry(entry: FoodDiaryEntryEntity) {
        viewModelScope.launch {
            container.localWriteRepository.deleteFoodDiaryEntry(entry)
        }
    }
}

@Composable
fun NutritionScreen(viewModel: NutritionViewModel, onBack: () -> Unit) {
    val state by viewModel.state.collectAsState()
    var showAddFood by remember { mutableStateOf(false) }
    var foodName by remember { mutableStateOf("") }
    var foodKcal by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nutrition") },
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
                HudPanel(title = "Daily totals") {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricTile("Kcal", "%.0f".format(state.totalKcal), modifier = Modifier.weight(1f))
                        MetricTile("Entries", state.diary.size.toString(), modifier = Modifier.weight(1f))
                    }
                }
            }
            item {
                Button(onClick = { showAddFood = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Add food to library")
                }
            }
            if (showAddFood) {
                item {
                    HudPanel(title = "New food") {
                        OutlinedTextField(
                            value = foodName,
                            onValueChange = { foodName = it },
                            label = { Text("Name") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = foodKcal,
                            onValueChange = { foodKcal = it },
                            label = { Text("Kcal per serving") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                val kcal = foodKcal.toDoubleOrNull() ?: return@Button
                                if (foodName.isNotBlank()) {
                                    viewModel.createFood(foodName.trim(), kcal)
                                    foodName = ""
                                    foodKcal = ""
                                    showAddFood = false
                                }
                            }) { Text("Save") }
                            TextButton(onClick = { showAddFood = false }) { Text("Cancel") }
                        }
                    }
                }
            }
            if (state.foods.isNotEmpty()) {
                item { Text("Food library") }
                items(state.foods, key = { it.id }) { food ->
                    HudPanel(title = food.name) {
                        Text("${food.energyKcal?.toInt() ?: "?"} kcal")
                        Button(onClick = { viewModel.logFromFood(food) }) { Text("Log serving") }
                    }
                }
            }
            item { Text("Today's diary") }
            if (state.diary.isEmpty()) {
                item { Text("No entries yet.") }
            } else {
                items(state.diary, key = { it.id }) { entry ->
                    val kcal = JsonCodec.mapFromJson(entry.nutrientSnapshotJson)["energy_kcal"]
                    HudPanel(title = entry.foodNameSnapshot) {
                        Column {
                            Text("${entry.mealCategory} · ${kcal ?: "?"} kcal")
                            TextButton(onClick = { viewModel.deleteEntry(entry) }) { Text("Remove") }
                        }
                    }
                }
            }
        }
    }
}
