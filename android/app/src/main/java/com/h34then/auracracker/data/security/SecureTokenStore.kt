package com.h34then.auracracker.data.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class SecureTokenStore(context: Context) {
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

    fun getServerUrl(): String? = prefs.getString(KEY_SERVER_URL, null)

    fun getApiToken(): String? = prefs.getString(KEY_API_TOKEN, null)

    fun isConfigured(): Boolean =
        !getServerUrl().isNullOrBlank() && !getApiToken().isNullOrBlank()

    fun save(serverUrl: String, apiToken: String) {
        prefs.edit()
            .putString(KEY_SERVER_URL, serverUrl.trim().removeSuffix("/"))
            .putString(KEY_API_TOKEN, apiToken.trim())
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "aura_secure_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_API_TOKEN = "api_token"
    }
}
