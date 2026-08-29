package com.h34then.auracracker.ring.protocol

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingPacketCodecTest {
    @Test
    fun encode_emptyPayload() {
        assertArrayEquals(
            byteArrayOf(0x0C, 0x00),
            RingPacketCodec.encode(RingProtocolTags.GET_BATTERY),
        )
    }

    @Test
    fun roundTrip_singlePacket() {
        val encoded = RingPacketCodec.encode(0x0C)
        val packets = RingPacketCodec.parse(encoded)
        assertEquals(1, packets.size)
        assertEquals(0x0C, packets[0].tag)
        assertEquals(0, packets[0].payload.size)
    }

    @Test
    fun safeRequests_matchReferenceVectors() {
        assertArrayEquals(byteArrayOf(0x08, 0x00), SafeRingRequests.getFirmware())
        assertArrayEquals(byteArrayOf(0x0C, 0x00), SafeRingRequests.getBattery())
        assertArrayEquals(
            byteArrayOf(0x2F, 0x01, 0x2B),
            SafeRingRequests.getAuthNonce(),
        )
    }

    @Test(expected = RingProtocolException::class)
    fun parse_rejectsTruncatedPacket() {
        RingPacketCodec.parse(byteArrayOf(0x0D, 0x06, 0x64))
    }
}

class RingResponseParserTest {
    @Test
    fun parseFirmwareResponse() {
        val raw = hex("0912 0112 0102 0002 0100 0305 0004 1111 2222 3333")
        val parsed = RingResponseParser.parse(raw) as ParsedRingResponse.Firmware
        assertEquals("1.18.1", parsed.info.apiVersion)
        assertEquals("2.0.2", parsed.info.firmwareVersion)
        assertEquals("1.0.3", parsed.info.bootloaderVersion)
        assertEquals("5.0.4", parsed.info.bluetoothStackVersion)
    }

    @Test
    fun parseBatteryResponse() {
        val raw = hex("0D06 6400 00FF FFFF")
        val parsed = RingResponseParser.parse(raw) as ParsedRingResponse.Battery
        assertEquals(100, parsed.info.levelPercent)
        assertEquals(0, parsed.info.chargingProgress)
        assertEquals(false, parsed.info.chargingRecommended)
        assertEquals(null, parsed.info.voltageMv)
    }

    @Test
    fun parseBatteryWithVoltage() {
        val raw = hex("0D06 6464 0000 730F")
        val parsed = RingResponseParser.parse(raw) as ParsedRingResponse.Battery
        assertEquals(100, parsed.info.levelPercent)
        assertEquals(3955, parsed.info.voltageMv)
    }

    @Test
    fun parseAuthNonceResponse() {
        val raw = hex("2F10 2C11 1122 2233 3344 4455 5566 6677 7788")
        val parsed = RingResponseParser.parse(raw) as ParsedRingResponse.AuthNonce
        assertEquals(15, parsed.info.nonceLength)
    }

    @Test
    fun parseAuthStatusRejected() {
        val raw = hex("2F02 2F01")
        val parsed = RingResponseParser.parse(raw) as ParsedRingResponse.AuthResult
        assertEquals(1, parsed.info.state)
        assertEquals("authentication_error", parsed.info.resultLabel)
    }

    @Test
    fun parseUnknownTagSafely() {
        val raw = byteArrayOf(0x1B, 0x01, 0x00)
        val parsed = RingResponseParser.parse(raw) as ParsedRingResponse.Unknown
        assertEquals(0x1B, parsed.tag)
    }

    private fun hex(value: String): ByteArray {
        val compact = value.replace("\\s".toRegex(), "")
        return ByteArray(compact.length / 2) { index ->
            compact.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}

class RingAuthCryptoTest {
    @Test
    fun encryptNonce_pkcs7Padding() {
        val key = hex("00112233445566778899aabbccddeeff")
        val nonce = hex("111122223333444455556666777788")
        val encrypted = RingAuthCrypto.encryptNonce(key, nonce)
        assertEquals(16, encrypted.size)
        val packet = RingPacketCodec.parseSingle(SafeRingRequests.authenticate(encrypted))
        assertEquals(RingProtocolTags.EXTENDED, packet.tag)
        assertEquals(RingProtocolTags.EXT_AUTHENTICATE.toByte(), packet.payload[0])
    }

    private fun hex(value: String): ByteArray =
        ByteArray(value.length / 2) { index ->
            value.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
}
