@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SetupUiState(
    val serverUrl: String = "http://10.0.2.2:8000",
    val apiToken: String = "",
    val isLoading: Boolean = false,
    val message: String? = null,
    val saved: Boolean = false,
)

class SetupViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(
        SetupUiState(
            serverUrl = container.tokenStore.getServerUrl() ?: "http://10.0.2.2:8000",
            apiToken = container.tokenStore.getApiToken() ?: "",
        ),
    )
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    fun updateServerUrl(value: String) = _state.update { it.copy(serverUrl = value) }
    fun updateApiToken(value: String) = _state.update { it.copy(apiToken = value) }

    fun testConnection() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }
            val result = container.testConnection(_state.value.serverUrl, _state.value.apiToken)
            _state.update {
                it.copy(
                    isLoading = false,
                    message = result.fold(
                        onSuccess = { name -> "Connected as $name" },
                        onFailure = { err -> "Connection failed: ${err.message}" },
                    ),
                )
            }
        }
    }

    fun save(onSaved: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null) }
            val current = _state.value
            val test = container.testConnection(current.serverUrl, current.apiToken)
            test.fold(
                onSuccess = { name ->
                    container.tokenStore.save(current.serverUrl, current.apiToken)
                    container.resetApi()
                    _state.update {
                        it.copy(isLoading = false, saved = true, message = "Saved profile: $name")
                    }
                    onSaved()
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(isLoading = false, message = "Save failed: ${err.message}")
                    }
                },
            )
        }
    }
}

@Composable
fun SetupScreen(
    viewModel: SetupViewModel,
    onConfigured: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it) }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Connection Setup") }) },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Configure your Aura-Cracker server and API token.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = state.serverUrl,
                onValueChange = viewModel::updateServerUrl,
                label = { Text("Server URL") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )
            OutlinedTextField(
                value = state.apiToken,
                onValueChange = viewModel::updateApiToken,
                label = { Text("API Token") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
            )
            if (state.isLoading) {
                CircularProgressIndicator()
            }
            Button(
                onClick = viewModel::testConnection,
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Test Connection")
            }
            Button(
                onClick = { viewModel.save(onConfigured) },
                enabled = !state.isLoading,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Save")
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Cleartext HTTP is allowed for localhost and emulator (10.0.2.2) only.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
