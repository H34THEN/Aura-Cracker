@file:OptIn(ExperimentalMaterial3Api::class)

package com.h34then.auracracker.ui.ring

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import androidx.lifecycle.ViewModel
import com.h34then.auracracker.AppContainer
import com.h34then.auracracker.ui.components.HudPanel
import com.h34then.auracracker.ring.transport.RingAuthState
import com.h34then.auracracker.ring.transport.RingConnectionSnapshot
import com.h34then.auracracker.ring.transport.RingConnectionState

class RingViewModel(private val container: AppContainer) : ViewModel() {
    val snapshot = container.ringConnectionRepository.snapshot

    fun refreshPermissions() = container.ringConnectionRepository.refreshPermissionState()

    fun requiredPermissions(): Array<String> = container.ringConnectionRepository.requiredPermissions()

    fun onPermissionsResult(granted: Boolean) =
        container.ringConnectionRepository.onPermissionsResult(granted)

    fun scan() = container.ringConnectionRepository.startScan()

    fun connect() = container.ringConnectionRepository.connectCandidate()

    fun disconnect() = container.ringConnectionRepository.disconnect()
}

@Composable
fun RingScreen(viewModel: RingViewModel, onBack: () -> Unit) {
    val snapshot by viewModel.snapshot.collectAsState()
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.onPermissionsResult(results.values.all { it })
    }

    DisposableEffect(Unit) {
        viewModel.refreshPermissions()
        onDispose { viewModel.disconnect() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ring") },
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
            HudPanel(title = "Ring") {
                StatusRow("Status", formatConnectionStatus(snapshot))
                StatusRow("Protocol", if (snapshot.probe.expectedServicePresent) "Oura BLE" else "—")
                StatusRow("Authentication", formatAuthStatus(snapshot))
                snapshot.probe.firmware?.let { StatusRow("Firmware", formatCached(it, snapshot.probe.cached)) }
                snapshot.probe.apiVersion?.let { StatusRow("API", it) }
                StatusRow("Battery", formatBattery(snapshot))
                snapshot.probe.mtu?.let { StatusRow("MTU", it.toString()) }

                when {
                    snapshot.connectionState == RingConnectionState.PERMISSION_REQUIRED -> {
                        Text(
                            "Bluetooth permission required.",
                            color = MaterialTheme.colorScheme.error,
                        )
                        Button(
                            onClick = { permissionLauncher.launch(viewModel.requiredPermissions()) },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Grant Bluetooth access") }
                    }
                    snapshot.connectionState == RingConnectionState.BLUETOOTH_DISABLED -> {
                        Text("Bluetooth is disabled. Enable it in system settings.")
                    }
                    snapshot.connectionState == RingConnectionState.IDLE ||
                        snapshot.connectionState == RingConnectionState.DISCONNECTED ||
                        snapshot.connectionState == RingConnectionState.ERROR -> {
                        Button(onClick = {
                            val needsPermission = viewModel.requiredPermissions().any { perm ->
                                ContextCompat.checkSelfPermission(context, perm) !=
                                    PackageManager.PERMISSION_GRANTED
                            }
                            if (needsPermission) {
                                permissionLauncher.launch(viewModel.requiredPermissions())
                            } else {
                                viewModel.scan()
                            }
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text("Scan for Ring")
                        }
                    }
                    snapshot.connectionState == RingConnectionState.CANDIDATE_FOUND -> {
                        Text("Ring found (${snapshot.candidate?.displayHint ?: "candidate"})")
                        Button(onClick = viewModel::connect, modifier = Modifier.fillMaxWidth()) {
                            Text("Connect")
                        }
                    }
                    isLiveConnected(snapshot.connectionState) -> {
                        Button(onClick = viewModel::disconnect, modifier = Modifier.fillMaxWidth()) {
                            Text("Disconnect")
                        }
                    }
                }
            }

            if (snapshot.debugLines.isNotEmpty()) {
                HudPanel(title = "Debug") {
                    snapshot.debugLines.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodySmall)
                    }
                    snapshot.probe.lastRequestType?.let {
                        Text("last request: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    snapshot.probe.lastResponseTag?.let {
                        Text("last response tag: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    snapshot.probe.lastErrorCategory?.let {
                        Text("last error: $it", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Text("$label: $value", modifier = Modifier.padding(vertical = 2.dp))
}

private fun formatConnectionStatus(snapshot: RingConnectionSnapshot): String = when (snapshot.connectionState) {
    RingConnectionState.IDLE -> "Disconnected"
    RingConnectionState.PERMISSION_REQUIRED -> "Permission required"
    RingConnectionState.BLUETOOTH_DISABLED -> "Bluetooth disabled"
    RingConnectionState.BLUETOOTH_UNAVAILABLE -> "Bluetooth unavailable"
    RingConnectionState.SCANNING -> "Scanning"
    RingConnectionState.CANDIDATE_FOUND -> "Ring found"
    RingConnectionState.CONNECTING -> "Connecting"
    RingConnectionState.DISCOVERING_SERVICES -> "Discovering services"
    RingConnectionState.SUBSCRIBING -> "Subscribing"
    RingConnectionState.LINK_READY -> "Connected"
    RingConnectionState.AUTH_REQUIRED -> "Connected (auth required)"
    RingConnectionState.AUTHENTICATING -> "Authenticating"
    RingConnectionState.READY -> "Connected (authenticated)"
    RingConnectionState.DISCONNECTING -> "Disconnecting"
    RingConnectionState.DISCONNECTED -> "Disconnected"
    RingConnectionState.ERROR -> "Error"
    else -> snapshot.connectionState
}

private fun formatAuthStatus(snapshot: RingConnectionSnapshot): String = when (snapshot.probe.authState) {
    RingAuthState.NOT_CHECKED -> "Not checked"
    RingAuthState.CREDENTIAL_MISSING -> "Credential required"
    RingAuthState.AUTHENTICATING -> "Authenticating"
    RingAuthState.AUTHENTICATED -> "Authenticated"
    RingAuthState.REJECTED -> "Rejected"
    RingAuthState.PROTOCOL_ERROR -> "Protocol error"
    else -> snapshot.probe.authState
}

private fun formatBattery(snapshot: RingConnectionSnapshot): String {
    val label = snapshot.probe.batteryLabel
    if (label != null) {
        return if (snapshot.probe.cached && !isLiveConnected(snapshot.connectionState)) {
            "$label (last known)"
        } else {
            label
        }
    }
    return if (isLiveConnected(snapshot.connectionState)) "Unavailable" else "—"
}

private fun formatCached(value: String, cached: Boolean): String =
    if (cached && value.isNotBlank()) "$value (last known)" else value

private fun isLiveConnected(state: String): Boolean = state in setOf(
    RingConnectionState.LINK_READY,
    RingConnectionState.AUTH_REQUIRED,
    RingConnectionState.AUTHENTICATING,
    RingConnectionState.READY,
    RingConnectionState.DISCOVERING_SERVICES,
    RingConnectionState.SUBSCRIBING,
    RingConnectionState.CONNECTING,
)
