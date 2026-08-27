@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.ConnectionSetupException
import com.h34then.auracracker.util.ConnectionDefaults
import com.h34then.auracracker.util.ConnectionFailureKind
import com.h34then.auracracker.util.DevAuthConfig
import com.h34then.auracracker.util.SetupTokenDefaults
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SetupMode {
    FirstRun,
    Edit,
}

data class SetupUiState(
    val serverUrl: String = ConnectionDefaults.suggestedDevUrl(),
    val apiToken: String = "",
    val isLoading: Boolean = false,
    val message: String? = null,
    val messageKind: ConnectionFailureKind? = null,
    val lastTestSucceeded: Boolean = false,
    val saved: Boolean = false,
    val devHint: String = ConnectionDefaults.devHint(),
)

class SetupViewModel(
    private val container: AppContainer,
    private val mode: SetupMode = SetupMode.FirstRun,
) : ViewModel() {
    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<SetupUiState> = _state.asStateFlow()

    private fun buildInitialState(): SetupUiState {
        val savedUrl = container.tokenStore.getServerUrl()
        val savedToken = container.tokenStore.getApiToken()
        val initialToken = SetupTokenDefaults.resolveInitialApiToken(
            savedToken = savedToken,
            debugDevToken = DevAuthConfig.debugApiTokenOrNull(),
            isDebugBuild = com.h34then.auracracker.BuildConfig.DEBUG,
        )
        return SetupUiState(
            serverUrl = ConnectionDefaults.resolveSetupUrl(savedUrl),
            apiToken = initialToken,
            devHint = ConnectionDefaults.devHint(),
        )
    }

    fun updateServerUrl(value: String) = _state.update {
        it.copy(serverUrl = value, lastTestSucceeded = false, message = null, messageKind = null)
    }

    fun updateApiToken(value: String) = _state.update {
        it.copy(apiToken = value, lastTestSucceeded = false, message = null, messageKind = null)
    }

    fun testConnection() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, messageKind = null) }
            val current = _state.value
            if (current.apiToken.isBlank()) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        message = "API token is required.",
                        messageKind = ConnectionFailureKind.AUTHENTICATION,
                        lastTestSucceeded = false,
                    )
                }
                return@launch
            }
            val result = container.testConnection(current.serverUrl, current.apiToken)
            _state.update {
                result.fold(
                    onSuccess = { success ->
                        it.copy(
                            isLoading = false,
                            message = "Connected as ${success.profileDisplayName}",
                            messageKind = null,
                            lastTestSucceeded = true,
                        )
                    },
                    onFailure = { err ->
                        val failure = (err as? ConnectionSetupException)?.failure
                        it.copy(
                            isLoading = false,
                            message = failure?.userMessage ?: err.message ?: "Connection failed.",
                            messageKind = failure?.kind,
                            lastTestSucceeded = false,
                        )
                    },
                )
            }
        }
    }

    fun save(onSaved: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, message = null, messageKind = null) }
            val current = _state.value
            if (current.serverUrl.isBlank() || current.apiToken.isBlank()) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        message = "Server URL and API token are required.",
                        messageKind = ConnectionFailureKind.MALFORMED_URL,
                    )
                }
                return@launch
            }

            val test = container.testConnection(current.serverUrl, current.apiToken)
            test.fold(
                onSuccess = { success ->
                    container.tokenStore.save(current.serverUrl, current.apiToken)
                    container.resetApi()
                    val syncResult = container.syncCoordinator.fullSync(forcePullFromStart = true)
                    syncResult.fold(
                        onSuccess = {
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    saved = true,
                                    message = "Paired with ${success.profileDisplayName}. Initial sync complete.",
                                    messageKind = null,
                                    lastTestSucceeded = true,
                                )
                            }
                            onSaved()
                        },
                        onFailure = { syncError ->
                            // Keep saved credentials; user can sync manually from Sync tab.
                            _state.update {
                                it.copy(
                                    isLoading = false,
                                    saved = true,
                                    message = "Paired with ${success.profileDisplayName}. Initial sync failed; use Sync to retry.",
                                    messageKind = ConnectionFailureKind.BOOTSTRAP_FAILED,
                                    lastTestSucceeded = true,
                                )
                            }
                            onSaved()
                        },
                    )
                },
                onFailure = { err ->
                    val failure = (err as? ConnectionSetupException)?.failure
                    _state.update {
                        it.copy(
                            isLoading = false,
                            message = failure?.userMessage ?: err.message ?: "Save failed.",
                            messageKind = failure?.kind,
                            lastTestSucceeded = false,
                        )
                    }
                },
            )
        }
    }
}

@Composable
fun SetupScreen(
    viewModel: SetupViewModel,
    mode: SetupMode = SetupMode.FirstRun,
    onConfigured: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.state.collectAsState()
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (mode == SetupMode.FirstRun) "Connection Setup" else "Edit Connection") },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
            )
        },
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
                "Enter the full server URL (scheme + host + port) and your Aura-Cracker API token.",
                style = MaterialTheme.typography.bodyMedium,
            )
            OutlinedTextField(
                value = state.serverUrl,
                onValueChange = viewModel::updateServerUrl,
                label = { Text("Server URL") },
                supportingText = { Text("Example: http://127.0.0.1:8000") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !state.isLoading,
            )
            OutlinedTextField(
                value = state.apiToken,
                onValueChange = viewModel::updateApiToken,
                label = { Text("API key") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                enabled = !state.isLoading,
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
                Text(if (mode == SetupMode.FirstRun) "Save & Continue" else "Save Connection")
            }
            state.messageKind?.let { kind ->
                Text(
                    statusLabel(kind),
                    style = MaterialTheme.typography.labelMedium,
                    color = when (kind) {
                        ConnectionFailureKind.AUTHENTICATION,
                        ConnectionFailureKind.BOOTSTRAP_FAILED,
                        -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                state.devHint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "Cleartext HTTP is allowed only for localhost, 127.0.0.1, and the Android emulator host alias.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun statusLabel(kind: ConnectionFailureKind): String = when (kind) {
    ConnectionFailureKind.MALFORMED_URL -> "Status: invalid URL"
    ConnectionFailureKind.HOST_UNREACHABLE -> "Status: host unreachable"
    ConnectionFailureKind.AUTHENTICATION -> "Status: authentication failed"
    ConnectionFailureKind.BOOTSTRAP_FAILED -> "Status: bootstrap/sync issue"
    ConnectionFailureKind.TIMEOUT -> "Status: timed out"
    ConnectionFailureKind.UNKNOWN -> "Status: connection error"
}
