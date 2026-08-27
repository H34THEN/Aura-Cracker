@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.sync

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.data.local.entity.ConflictEntity
import com.h34then.auracracker.ui.components.HudPanel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ConflictDetailViewModel(
    private val container: AppContainer,
    private val conflictId: Long,
) : ViewModel() {
    private val _conflict = MutableStateFlow<ConflictEntity?>(null)
    val conflict: StateFlow<ConflictEntity?> = _conflict.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch {
            _conflict.value = container.database.conflictDao().getById(conflictId)
        }
    }

    fun keepServer() {
        viewModelScope.launch {
            val c = _conflict.value ?: return@launch
            container.conflictResolver.keepServer(c)
            _message.value = "Kept server version"
        }
    }

    fun keepLocal() {
        viewModelScope.launch {
            val c = _conflict.value ?: return@launch
            container.conflictResolver.keepLocal(c)
            _message.value = "Re-enqueued local changes"
        }
    }

    fun discardLocal() {
        viewModelScope.launch {
            val c = _conflict.value ?: return@launch
            container.conflictResolver.discardLocal(c)
            _message.value = "Discarded local changes"
        }
    }
}

@Composable
fun ConflictDetailScreen(
    viewModel: ConflictDetailViewModel,
    onBack: () -> Unit,
) {
    val conflict by viewModel.conflict.collectAsState()
    val message by viewModel.message.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Conflict") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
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
            conflict?.let { c ->
                Text("${c.entityType} / ${c.entityId}", style = MaterialTheme.typography.titleMedium)
                HudPanel(title = "Local payload") {
                    Text(
                        c.localPayloadJson,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                HudPanel(title = "Server payload") {
                    Text(
                        c.serverPayloadJson,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                Button(onClick = viewModel::keepServer, modifier = Modifier.fillMaxWidth()) {
                    Text("Keep server")
                }
                Button(onClick = viewModel::keepLocal, modifier = Modifier.fillMaxWidth()) {
                    Text("Keep local (re-enqueue)")
                }
                Button(onClick = viewModel::discardLocal, modifier = Modifier.fillMaxWidth()) {
                    Text("Discard local")
                }
            } ?: Text("Conflict not found")
            message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
        }
    }
}
