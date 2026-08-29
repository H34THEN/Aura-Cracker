package com.h34then.auracracker.ring.protocol

class RingProtocolException(message: String) : IllegalArgumentException(message)

data class RingPacket(
    val tag: Int,
    val payload: ByteArray,
) {
    fun encode(): ByteArray = RingPacketCodec.encode(tag, payload)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RingPacket) return false
        return tag == other.tag && payload.contentEquals(other.payload)
    }

    override fun hashCode(): Int = 31 * tag + payload.contentHashCode()
}

object RingPacketCodec {
    fun encode(tag: Int, payload: ByteArray = byteArrayOf()): ByteArray {
        require(tag in 0..0xFF) { "packet tag out of range: $tag" }
        require(payload.size <= 0xFF) { "payload too long: ${payload.size}" }
        return byteArrayOf(tag.toByte(), payload.size.toByte()) + payload
    }

    fun parse(data: ByteArray): List<RingPacket> {
        val packets = mutableListOf<RingPacket>()
        var offset = 0
        while (offset < data.size) {
            if (offset + 2 > data.size) {
                throw RingProtocolException("truncated packet header at offset $offset")
            }
            val tag = data[offset].toInt() and 0xFF
            val length = data[offset + 1].toInt() and 0xFF
            offset += 2
            val end = offset + length
            if (end > data.size) {
                throw RingProtocolException(
                    "truncated payload for tag 0x${tag.toString(16)}: wanted $length, have ${data.size - offset}",
                )
            }
            packets.add(RingPacket(tag, data.copyOfRange(offset, end)))
            offset = end
        }
        return packets
    }

    fun parseSingle(data: ByteArray): RingPacket {
        val packets = parse(data)
        require(packets.size == 1) { "expected one packet, found ${packets.size}" }
        return packets.first()
    }
}
