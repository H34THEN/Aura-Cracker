package com.h34then.auracracker.ring.transport

object RingConnectionState {
    const val IDLE = "idle"
    const val PERMISSION_REQUIRED = "permission_required"
    const val BLUETOOTH_UNAVAILABLE = "bluetooth_unavailable"
    const val BLUETOOTH_DISABLED = "bluetooth_disabled"
    const val SCANNING = "scanning"
    const val CANDIDATE_FOUND = "candidate_found"
    const val CONNECTING = "connecting"
    const val DISCOVERING_SERVICES = "discovering_services"
    const val SUBSCRIBING = "subscribing"
    const val LINK_READY = "link_ready"
    const val AUTH_UNKNOWN = "auth_unknown"
    const val AUTH_REQUIRED = "auth_required"
    const val AUTHENTICATING = "authenticating"
    const val READY = "ready"
    const val DISCONNECTING = "disconnecting"
    const val DISCONNECTED = "disconnected"
    const val ERROR = "error"
}

object RingAuthState {
    const val NOT_CHECKED = "not_checked"
    const val NOT_REQUIRED = "not_required"
    const val CREDENTIAL_AVAILABLE = "credential_available"
    const val CREDENTIAL_MISSING = "credential_missing"
    const val AUTHENTICATING = "authenticating"
    const val AUTHENTICATED = "authenticated"
    const val REJECTED = "rejected"
    const val PROTOCOL_ERROR = "protocol_error"
}

data class RingCandidate(
    val transportAddress: String,
    val matchServiceUuid: Boolean,
    val matchManufacturer: Boolean,
    val displayHint: String,
)

data class RingProbeSnapshot(
    val firmware: String? = null,
    val apiVersion: String? = null,
    val batteryPercent: Int? = null,
    val batteryLabel: String? = null,
    val authState: String = RingAuthState.NOT_CHECKED,
    val credentialPresent: Boolean = false,
    val mtu: Int? = null,
    val expectedServicePresent: Boolean = false,
    val notifySubscribed: Boolean = false,
    val lastErrorCategory: String? = null,
    val lastRequestType: String? = null,
    val lastResponseTag: String? = null,
    val cached: Boolean = false,
)

data class RingConnectionSnapshot(
    val connectionState: String = RingConnectionState.IDLE,
    val candidate: RingCandidate? = null,
    val probe: RingProbeSnapshot = RingProbeSnapshot(),
    val debugLines: List<String> = emptyList(),
)
