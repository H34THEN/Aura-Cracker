package com.h34then.auracracker.ring.protocol

import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

object RingAuthCrypto {
    fun encryptNonce(key: ByteArray, nonce: ByteArray): ByteArray {
        require(key.size == 16) { "auth key must be exactly 16 bytes" }
        require(nonce.isNotEmpty()) { "nonce must not be empty" }
        val padLen = 16 - (nonce.size % 16)
        val padded = nonce + ByteArray(padLen) { padLen.toByte() }
        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        return cipher.doFinal(padded)
    }
}
