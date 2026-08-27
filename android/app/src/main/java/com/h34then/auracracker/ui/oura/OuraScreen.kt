@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.oura

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.h34then.auracracker.domain.DailySummaryParser
import com.h34then.auracracker.domain.OuraSummary
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ui.components.MetricTile
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate

class OuraViewModel(container: AppContainer) : ViewModel() {
    private val today = LocalDate.now().toString()

    val ouraSummary: StateFlow<OuraSummary?> = container.database.dailySummaryCacheDao()
        .observeForDate(today)
        .map { cache -> DailySummaryParser.parseOura(cache?.summaryJson) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun OuraScreen(viewModel: OuraViewModel, onBack: () -> Unit) {
    val oura by viewModel.ouraSummary.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Oura") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        androidx.compose.foundation.layout.Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (oura == null) {
                HudPanel(title = "No Oura data") {
                    Text("Sync to fetch daily summary with Oura scores.")
                }
            } else {
                HudPanel(title = "Today's scores") {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "Sleep",
                            value = oura?.sleepScore?.toString() ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Activity",
                            value = oura?.activityScore?.toString() ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth()) {
                        MetricTile(
                            label = "Readiness",
                            value = oura?.readinessScore?.toString() ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                        MetricTile(
                            label = "Steps",
                            value = oura?.steps?.toString() ?: "—",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}
