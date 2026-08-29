package com.h34then.auracracker.ring.security

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class RingCredentialStore(context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        PREFS_NAME,
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    fun hasCredential(ringIdentity: String = PRIMARY_IDENTITY): Boolean =
        !prefs.getString(credentialKey(ringIdentity), null).isNullOrBlank()

    fun loadCredential(ringIdentity: String = PRIMARY_IDENTITY): ByteArray? {
        val encoded = prefs.getString(credentialKey(ringIdentity), null) ?: return null
        return runCatching { Base64.decode(encoded, Base64.NO_WRAP) }
            .getOrNull()
            ?.takeIf { it.size == 16 }
    }

    fun storeCredential(ringIdentity: String, key: ByteArray) {
        require(key.size == 16) { "ring auth key must be 16 bytes" }
        prefs.edit()
            .putString(credentialKey(ringIdentity), Base64.encodeToString(key, Base64.NO_WRAP))
            .apply()
    }

    fun removeCredential(ringIdentity: String = PRIMARY_IDENTITY) {
        prefs.edit().remove(credentialKey(ringIdentity)).apply()
    }

    private fun credentialKey(ringIdentity: String): String = "ring_auth_$ringIdentity"

    companion object {
        const val PRIMARY_IDENTITY = "primary"
        private const val PREFS_NAME = "aura_ring_secure_prefs"
    }
}
