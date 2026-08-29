package com.h34then.auracracker.ring

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.content.Context
import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.ring.data.RingDeviceCacheEntity
import com.h34then.auracracker.ring.protocol.ParsedRingResponse
import com.h34then.auracracker.ring.protocol.RingAuthCrypto
import com.h34then.auracracker.ring.protocol.RingAuthResults
import com.h34then.auracracker.ring.protocol.RingPacketCodec
import com.h34then.auracracker.ring.protocol.RingProtocolTags
import com.h34then.auracracker.ring.protocol.RingResponseParser
import com.h34then.auracracker.ring.protocol.SafeRingRequests
import com.h34then.auracracker.ring.security.RingCredentialStore
import com.h34then.auracracker.ring.transport.RingAuthState
import com.h34then.auracracker.ring.transport.RingBluetoothPermissions
import com.h34then.auracracker.ring.transport.RingCandidate
import com.h34then.auracracker.ring.transport.RingConnectionSnapshot
import com.h34then.auracracker.ring.transport.RingConnectionState
import com.h34then.auracracker.ring.transport.RingGattSession
import com.h34then.auracracker.ring.transport.RingLog
import com.h34then.auracracker.ring.transport.RingProbeSnapshot
import com.h34then.auracracker.ring.transport.RingScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant

class RingConnectionRepository(
    context: Context,
    database: AuraDatabase,
    private val credentialStore: RingCredentialStore,
) {
    private val appContext = context.applicationContext
    private val permissions = RingBluetoothPermissions(appContext)
    private val cacheDao = database.ringDeviceCacheDao()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _snapshot = MutableStateFlow(RingConnectionSnapshot())
    val snapshot: StateFlow<RingConnectionSnapshot> = _snapshot.asStateFlow()

    private var session: RingGattSession? = null
    private var pendingCandidate: RingCandidate? = null
    private var lastAuthNonce: ByteArray? = null

    init {
        scope.launch { loadCachedMetadata() }
    }

    fun refreshPermissionState() {
        when {
            !permissions.hasAll() -> updateState(RingConnectionState.PERMISSION_REQUIRED)
            permissions.adapter() == null -> updateState(RingConnectionState.BLUETOOTH_UNAVAILABLE)
            !permissions.adapterEnabled() -> updateState(RingConnectionState.BLUETOOTH_DISABLED)
            _snapshot.value.connectionState == RingConnectionState.PERMISSION_REQUIRED ||
                _snapshot.value.connectionState == RingConnectionState.BLUETOOTH_DISABLED ||
                _snapshot.value.connectionState == RingConnectionState.BLUETOOTH_UNAVAILABLE ->
                updateState(RingConnectionState.IDLE)
        }
    }

    fun onPermissionsResult(granted: Boolean) {
        if (granted) {
            refreshPermissionState()
        } else {
            updateState(RingConnectionState.PERMISSION_REQUIRED)
        }
    }

    fun requiredPermissions(): Array<String> = permissions.requiredPermissions()

    @SuppressLint("MissingPermission")
    fun startScan() {
        scope.launch {
            if (!prepareTransport()) return@launch
            updateState(RingConnectionState.SCANNING)
            pendingCandidate = null
            val adapter = permissions.adapter() ?: run {
                updateState(RingConnectionState.BLUETOOTH_UNAVAILABLE)
                return@launch
            }
            val candidate = RingScanner(adapter).scanOnce()
            pendingCandidate = candidate
            if (candidate == null) {
                updateState(RingConnectionState.ERROR, lastError = "scan_no_candidate")
                return@launch
            }
            _snapshot.update {
                it.copy(
                    connectionState = RingConnectionState.CANDIDATE_FOUND,
                    candidate = candidate,
                    debugLines = debugLines(candidate),
                )
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun connectCandidate() {
        scope.launch {
            val candidate = pendingCandidate ?: _snapshot.value.candidate ?: run {
                updateState(RingConnectionState.ERROR, lastError = "no_candidate")
                return@launch
            }
            if (!prepareTransport()) return@launch
            val adapter = permissions.adapter() ?: return@launch
            val device = adapter.getRemoteDevice(candidate.transportAddress)
            updateState(RingConnectionState.CONNECTING)
            RingLog.i("RING_CONNECT_START")
            val newSession = RingGattSession(appContext, scope)
            session = newSession
            val connected = newSession.connect(device)
            if (!connected) {
                updateState(RingConnectionState.ERROR, lastError = "connect_failed")
                newSession.disconnect()
                session = null
                return@launch
            }
            updateState(RingConnectionState.DISCOVERING_SERVICES)
            if (!newSession.discoverServices()) {
                updateState(RingConnectionState.ERROR, lastError = "service_discovery_failed")
                disconnect()
                return@launch
            }
            if (!newSession.hasExpectedService()) {
                RingLog.w("RING_ERROR", "category=service_missing")
                updateState(RingConnectionState.ERROR, lastError = "oura_service_missing")
                disconnect()
                return@launch
            }
            RingLog.i("RING_PROTOCOL_SERVICE_FOUND")
            updateState(RingConnectionState.SUBSCRIBING)
            val mtu = newSession.requestMtu()
            if (!newSession.enableNotifications()) {
                updateState(RingConnectionState.ERROR, lastError = "notify_subscribe_failed")
                disconnect()
                return@launch
            }
            RingLog.i("RING_LINK_READY")
            _snapshot.update {
                it.copy(
                    connectionState = RingConnectionState.LINK_READY,
                    probe = it.probe.copy(
                        mtu = mtu,
                        expectedServicePresent = true,
                        notifySubscribed = true,
                        authState = RingAuthState.NOT_CHECKED,
                        credentialPresent = credentialStore.hasCredential(),
                        cached = false,
                    ),
                )
            }
            runSafeProbes(newSession)
        }
    }

    fun disconnect() {
        scope.launch {
            updateState(RingConnectionState.DISCONNECTING)
            session?.disconnect()
            session = null
            pendingCandidate = null
            lastAuthNonce = null
            updateState(RingConnectionState.DISCONNECTED)
        }
    }

    private suspend fun runSafeProbes(activeSession: RingGattSession) {
        var probe = _snapshot.value.probe
        val credentialPresent = credentialStore.hasCredential()

        probe = requestFirmware(activeSession, probe) ?: run {
            updateState(RingConnectionState.ERROR, lastError = "firmware_probe_failed")
            return
        }
        probe = requestBattery(activeSession, probe)
        probe = requestAuthNonce(activeSession, probe) ?: run {
            updateState(RingConnectionState.ERROR, lastError = "auth_nonce_failed")
            return
        }

        if (!credentialPresent) {
            RingLog.i("RING_AUTH_CREDENTIAL_MISSING")
            _snapshot.update {
                it.copy(
                    connectionState = RingConnectionState.AUTH_REQUIRED,
                    probe = probe.copy(
                        authState = RingAuthState.CREDENTIAL_MISSING,
                        credentialPresent = false,
                    ),
                )
            }
            persistCache(probe, connected = true)
            return
        }

        val key = credentialStore.loadCredential() ?: run {
            RingLog.i("RING_AUTH_CREDENTIAL_MISSING")
            _snapshot.update {
                it.copy(
                    connectionState = RingConnectionState.AUTH_REQUIRED,
                    probe = probe.copy(
                        authState = RingAuthState.CREDENTIAL_MISSING,
                        credentialPresent = false,
                    ),
                )
            }
            persistCache(probe, connected = true)
            return
        }

        val nonce = lastAuthNonce
        if (nonce == null) {
            _snapshot.update {
                it.copy(
                    connectionState = RingConnectionState.ERROR,
                    probe = probe.copy(authState = RingAuthState.PROTOCOL_ERROR),
                )
            }
            return
        }

        updateState(RingConnectionState.AUTHENTICATING)
        _snapshot.update {
            it.copy(probe = probe.copy(authState = RingAuthState.AUTHENTICATING, credentialPresent = true))
        }
        val encrypted = RingAuthCrypto.encryptNonce(key, nonce)
        val authRequest = SafeRingRequests.authenticate(encrypted)
        RingLog.i("RING_REQUEST", "authenticate")
        val authResponse = activeSession.writeAndAwaitResponse(authRequest)
        if (authResponse == null) {
            updateState(RingConnectionState.ERROR, lastError = "auth_response_timeout")
            return
        }
        val parsed = RingResponseParser.parse(authResponse)
        probe = probe.copy(
            lastRequestType = "authenticate",
            lastResponseTag = responseTag(parsed),
        )
        when (parsed) {
            is ParsedRingResponse.AuthResult -> {
                if (parsed.info.state == RingAuthResults.SUCCESS) {
                    RingLog.i("RING_AUTH_OK")
                    _snapshot.update {
                        it.copy(
                            connectionState = RingConnectionState.READY,
                            probe = probe.copy(authState = RingAuthState.AUTHENTICATED),
                        )
                    }
                } else {
                    RingLog.w("RING_ERROR", "category=auth_rejected result=${parsed.info.resultLabel}")
                    _snapshot.update {
                        it.copy(
                            connectionState = RingConnectionState.AUTH_REQUIRED,
                            probe = probe.copy(
                                authState = RingAuthState.REJECTED,
                                lastErrorCategory = parsed.info.resultLabel,
                            ),
                        )
                    }
                }
            }
            else -> {
                _snapshot.update {
                    it.copy(
                        connectionState = RingConnectionState.ERROR,
                        probe = probe.copy(authState = RingAuthState.PROTOCOL_ERROR),
                    )
                }
            }
        }
        persistCache(_snapshot.value.probe, connected = true)
    }

    private suspend fun requestFirmware(
        activeSession: RingGattSession,
        probe: RingProbeSnapshot,
    ): RingProbeSnapshot? {
        RingLog.i("RING_REQUEST", "firmware")
        val response = activeSession.writeAndAwaitResponse(SafeRingRequests.getFirmware()) ?: return null
        return when (val parsed = RingResponseParser.parse(response)) {
            is ParsedRingResponse.Firmware -> {
                RingLog.i("RING_RESPONSE", "firmware status=ok")
                probe.copy(
                    firmware = parsed.info.firmwareVersion,
                    apiVersion = parsed.info.apiVersion,
                    lastRequestType = "firmware",
                    lastResponseTag = "0x09",
                )
            }
            else -> null
        }
    }

    private suspend fun requestBattery(
        activeSession: RingGattSession,
        probe: RingProbeSnapshot,
    ): RingProbeSnapshot {
        RingLog.i("RING_REQUEST", "battery")
        val response = activeSession.writeAndAwaitResponse(SafeRingRequests.getBattery())
        if (response == null) {
            return probe.copy(
                batteryLabel = "Unavailable",
                lastRequestType = "battery",
            )
        }
        return when (val parsed = RingResponseParser.parse(response)) {
            is ParsedRingResponse.Battery -> {
                RingLog.i("RING_RESPONSE", "battery status=ok")
                probe.copy(
                    batteryPercent = parsed.info.levelPercent,
                    batteryLabel = "${parsed.info.levelPercent}%",
                    lastRequestType = "battery",
                    lastResponseTag = "0x0D",
                )
            }
            else -> probe.copy(
                batteryLabel = "Authentication required",
                lastRequestType = "battery",
                lastResponseTag = responseTag(parsed),
            )
        }
    }

    private suspend fun requestAuthNonce(
        activeSession: RingGattSession,
        probe: RingProbeSnapshot,
    ): RingProbeSnapshot? {
        RingLog.i("RING_REQUEST", "auth_nonce")
        val response = activeSession.writeAndAwaitResponse(SafeRingRequests.getAuthNonce()) ?: return null
        val packet = RingPacketCodec.parse(response)
            .firstOrNull { it.tag == RingProtocolTags.EXTENDED }
            ?: return null
        if ((packet.payload.firstOrNull()?.toInt()?.and(0xFF)) != RingProtocolTags.EXT_AUTH_NONCE_RESPONSE) {
            return null
        }
        lastAuthNonce = packet.payload.copyOfRange(1, packet.payload.size)
        RingLog.i("RING_AUTH_NONCE_RECEIVED", "length=${lastAuthNonce?.size ?: 0}")
        return probe.copy(
            lastRequestType = "auth_nonce",
            lastResponseTag = "0x2C",
        )
    }

    private suspend fun prepareTransport(): Boolean = withContext(Dispatchers.Main) {
        refreshPermissionState()
        when (_snapshot.value.connectionState) {
            RingConnectionState.PERMISSION_REQUIRED -> false
            RingConnectionState.BLUETOOTH_UNAVAILABLE -> false
            RingConnectionState.BLUETOOTH_DISABLED -> false
            else -> true
        }
    }

    private suspend fun loadCachedMetadata() {
        val cached = cacheDao.get() ?: return
        _snapshot.update {
            it.copy(
                probe = it.probe.copy(
                    firmware = cached.firmwareVersion,
                    apiVersion = cached.apiVersion,
                    batteryPercent = cached.lastKnownBatteryPercent,
                    batteryLabel = cached.lastKnownBatteryLabel?.let { label -> "$label (last known)" },
                    credentialPresent = cached.credentialPresent,
                    cached = true,
                ),
            )
        }
    }

    private suspend fun persistCache(probe: RingProbeSnapshot, connected: Boolean) {
        val now = Instant.now().toString()
        cacheDao.upsert(
            RingDeviceCacheEntity(
                firmwareVersion = probe.firmware,
                apiVersion = probe.apiVersion,
                lastKnownBatteryPercent = probe.batteryPercent,
                lastKnownBatteryLabel = probe.batteryLabel,
                lastSuccessfulConnectionAt = if (connected) now else null,
                credentialPresent = credentialStore.hasCredential(),
                lastSeenAt = now,
                updatedAt = now,
            ),
        )
    }

    private fun updateState(
        state: String,
        lastError: String? = null,
    ) {
        _snapshot.update {
            it.copy(
                connectionState = state,
                probe = if (lastError == null) {
                    it.probe
                } else {
                    it.probe.copy(lastErrorCategory = lastError)
                },
            )
        }
        if (lastError != null) {
            RingLog.e("RING_ERROR", "category=$lastError")
        }
    }

    private fun debugLines(candidate: RingCandidate): List<String> =
        listOf(
            "scan state=candidate_found",
            "service_match=${candidate.matchServiceUuid}",
            "manufacturer_match=${candidate.matchManufacturer}",
        )

    private fun responseTag(parsed: ParsedRingResponse): String = when (parsed) {
        is ParsedRingResponse.Firmware -> "0x09"
        is ParsedRingResponse.Battery -> "0x0D"
        is ParsedRingResponse.AuthNonce -> "0x2C"
        is ParsedRingResponse.AuthResult -> "0x2E/0x2F"
        is ParsedRingResponse.AuthRequired -> "auth_required"
        is ParsedRingResponse.Unknown -> "0x${parsed.tag.toString(16)}"
    }
}
