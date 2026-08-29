package com.h34then.auracracker.ring.protocol

data class FirmwareInfo(
    val apiVersion: String,
    val firmwareVersion: String,
    val bootloaderVersion: String,
    val bluetoothStackVersion: String,
)

data class BatteryInfo(
    val levelPercent: Int,
    val chargingProgress: Int,
    val chargingRecommended: Boolean,
    val authRequired: Boolean = false,
    val voltageMv: Int? = null,
)

data class AuthNonceInfo(
    val nonceLength: Int,
)

data class AuthResultInfo(
    val state: Int,
    val resultLabel: String,
)

sealed class ParsedRingResponse {
    data class Firmware(val info: FirmwareInfo) : ParsedRingResponse()
    data class Battery(val info: BatteryInfo) : ParsedRingResponse()
    data class AuthNonce(val info: AuthNonceInfo) : ParsedRingResponse()
    data class AuthResult(val info: AuthResultInfo) : ParsedRingResponse()
    data class AuthRequired(val message: String) : ParsedRingResponse()
    data class Unknown(val tag: Int, val payloadLength: Int) : ParsedRingResponse()
}

object RingResponseParser {
    fun parse(data: ByteArray): ParsedRingResponse {
        val packet = RingPacketCodec.parseSingle(data)
        return parsePacket(packet)
    }

    fun parsePackets(data: ByteArray): List<ParsedRingResponse> =
        RingPacketCodec.parse(data).map(::parsePacket)

    fun parsePacket(packet: RingPacket): ParsedRingResponse = when (packet.tag) {
        RingProtocolTags.FIRMWARE_RESPONSE -> ParsedRingResponse.Firmware(parseFirmware(packet.payload))
        RingProtocolTags.BATTERY_RESPONSE -> ParsedRingResponse.Battery(parseBattery(packet.payload))
        RingProtocolTags.EXTENDED -> parseExtended(packet.payload)
        else -> ParsedRingResponse.Unknown(packet.tag, packet.payload.size)
    }

    private fun parseFirmware(payload: ByteArray): FirmwareInfo {
        require(payload.size >= 12) { "firmware payload too short: ${payload.size}" }
        return FirmwareInfo(
            apiVersion = semver(payload, 0),
            firmwareVersion = semver(payload, 3),
            bootloaderVersion = semver(payload, 6),
            bluetoothStackVersion = semver(payload, 9),
        )
    }

    private fun parseBattery(payload: ByteArray): BatteryInfo {
        require(payload.size >= 3) { "battery payload too short: ${payload.size}" }
        var voltageMv: Int? = null
        if (payload.size > 3) {
            val extra = payload.copyOfRange(3, payload.size)
            if (extra.size >= 3) {
                val raw = (extra[1].toInt() and 0xFF) or ((extra[2].toInt() and 0xFF) shl 8)
                if (raw != 0xFFFF) voltageMv = raw
            }
        }
        return BatteryInfo(
            levelPercent = payload[0].toInt() and 0xFF,
            chargingProgress = payload[1].toInt() and 0xFF,
            chargingRecommended = payload[2] != 0.toByte(),
            voltageMv = voltageMv,
        )
    }

    private fun parseExtended(payload: ByteArray): ParsedRingResponse {
        if (payload.isEmpty()) throw RingProtocolException("empty extended response")
        return when (payload[0].toInt() and 0xFF) {
            RingProtocolTags.EXT_AUTH_NONCE_RESPONSE -> {
                val nonce = payload.copyOfRange(1, payload.size)
                ParsedRingResponse.AuthNonce(AuthNonceInfo(nonceLength = nonce.size))
            }
            RingProtocolTags.EXT_AUTHENTICATE_RESPONSE,
            RingProtocolTags.EXT_AUTH_STATUS_RESPONSE,
            -> {
                require(payload.size >= 2) { "authenticate response missing state byte" }
                val state = payload[1].toInt() and 0xFF
                ParsedRingResponse.AuthResult(
                    AuthResultInfo(state = state, resultLabel = RingAuthResults.label(state)),
                )
            }
            else -> ParsedRingResponse.Unknown(RingProtocolTags.EXTENDED, payload.size)
        }
    }

    private fun semver(payload: ByteArray, offset: Int): String {
        require(offset + 3 <= payload.size) { "semver out of bounds at $offset" }
        return "${payload[offset].toInt() and 0xFF}.${payload[offset + 1].toInt() and 0xFF}.${payload[offset + 2].toInt() and 0xFF}"
    }
}
