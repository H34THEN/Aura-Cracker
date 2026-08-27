@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.sync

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
import androidx.compose.material3.CircularProgressIndicator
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
import com.h34then.auracracker.data.local.entity.ConflictEntity
import com.h34then.auracracker.data.local.entity.OutboxEntity
import com.h34then.auracracker.data.local.entity.SyncCursorEntity
import com.h34then.auracracker.data.sync.SyncState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SyncDiagnosticsState(
    val isOnline: Boolean = false,
    val syncState: String = SyncState.IDLE,
    val cursor: SyncCursorEntity? = null,
    val pendingCount: Int = 0,
    val outbox: List<OutboxEntity> = emptyList(),
    val conflicts: List<ConflictEntity> = emptyList(),
    val healthConnectStatus: String = "",
    val isSyncing: Boolean = false,
    val lastMessage: String? = null,
)

class SyncViewModel(private val container: AppContainer) : ViewModel() {
    val diagnostics: StateFlow<SyncDiagnosticsState> = combine(
        container.networkMonitor.isOnline,
        container.syncCoordinator.syncState,
        container.database.outboxDao().observePendingCount(),
        container.database.outboxDao().observeAll(),
        container.database.conflictDao().observeUnresolved(),
    ) { online, syncState, pending, outbox, conflicts ->
        SyncDiagnosticsState(
            isOnline = online,
            syncState = syncState,
            pendingCount = pending,
            outbox = outbox,
            conflicts = conflicts,
            healthConnectStatus = container.healthConnect.statusMessage(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SyncDiagnosticsState())

    private val _isSyncing = kotlinx.coroutines.flow.MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing

    private val _lastMessage = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    val lastMessage: StateFlow<String?> = _lastMessage

    init {
        viewModelScope.launch {
            val profile = container.database.profileDao().getProfile()
            if (profile != null) {
                // cursor observed separately in UI via refresh
            }
        }
    }

    fun cursorFlow(profileId: String?) = if (profileId == null) {
        kotlinx.coroutines.flow.flowOf<SyncCursorEntity?>(null)
    } else {
        container.database.syncCursorDao().observe(profileId)
    }

    fun manualSync() {
        viewModelScope.launch {
            _isSyncing.value = true
            _lastMessage.value = null
            val result = container.syncCoordinator.fullSync()
            _isSyncing.value = false
            _lastMessage.value = result.fold(
                onSuccess = { "Sync completed" },
                onFailure = { "Sync failed: ${it.message}" },
            )
        }
    }
}

@Composable
fun SyncScreen(
    viewModel: SyncViewModel,
    profileId: String?,
    onBack: () -> Unit,
    onOpenConflict: (Long) -> Unit = {},
) {
    val diagnostics by viewModel.diagnostics.collectAsState()
    val isSyncing by viewModel.isSyncing.collectAsState()
    val lastMessage by viewModel.lastMessage.collectAsState()
    val cursor by viewModel.cursorFlow(profileId).collectAsState(initial = null)

    Scaffold(
        topBar = { TopAppBar(title = { Text("Sync & Diagnostics") }) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InfoCard("Network") {
                Text("Online: ${if (diagnostics.isOnline) "Yes" else "No"}")
            }
            InfoCard("Sync state") {
                Text("State: ${diagnostics.syncState}")
                Text("Last sync: ${cursor?.lastSyncAt ?: "Never"}")
                Text("Cursor: ${cursor?.cursor ?: 0}")
                Text("Pending mutations: ${diagnostics.pendingCount}")
            }
            InfoCard("Outbox") {
                if (diagnostics.outbox.isEmpty()) {
                    Text("Outbox empty")
                } else {
                    diagnostics.outbox.take(10).forEach { row ->
                        Text("• ${row.entityType}/${row.entityId} [${row.status}]")
                    }
                }
            }
            InfoCard("Conflicts (${diagnostics.conflicts.size})") {
                if (diagnostics.conflicts.isEmpty()) {
                    Text("No unresolved conflicts")
                } else {
                    diagnostics.conflicts.forEach { c ->
                        Button(onClick = { onOpenConflict(c.id) }, modifier = Modifier.fillMaxWidth()) {
                            Text("${c.entityType}/${c.entityId}")
                        }
                    }
                }
            }
            InfoCard("Health Connect") {
                Text(diagnostics.healthConnectStatus)
            }
            if (isSyncing) {
                CircularProgressIndicator()
            }
            lastMessage?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            Button(
                onClick = viewModel::manualSync,
                enabled = !isSyncing && diagnostics.isOnline,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Manual sync")
            }
            Button(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("Back")
            }
        }
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}
