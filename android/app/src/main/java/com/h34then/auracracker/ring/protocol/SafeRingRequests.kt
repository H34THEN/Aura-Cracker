package com.h34then.auracracker.ring.protocol

/**
 * W7B allowlisted outbound requests only. Destructive or provisioning builders
 * intentionally do not exist in production code for this milestone.
 */
object SafeRingRequests {
    fun getFirmware(): ByteArray =
        RingPacketCodec.encode(RingProtocolTags.GET_FIRMWARE)

    fun getBattery(): ByteArray =
        RingPacketCodec.encode(RingProtocolTags.GET_BATTERY)

    fun getAuthNonce(): ByteArray =
        RingPacketCodec.encode(
            RingProtocolTags.EXTENDED,
            byteArrayOf(RingProtocolTags.EXT_GET_AUTH_NONCE.toByte()),
        )

    fun authenticate(encryptedChallenge: ByteArray): ByteArray {
        require(encryptedChallenge.isNotEmpty()) { "encrypted challenge must not be empty" }
        return RingPacketCodec.encode(
            RingProtocolTags.EXTENDED,
            byteArrayOf(RingProtocolTags.EXT_AUTHENTICATE.toByte()) + encryptedChallenge,
        )
    }
}
