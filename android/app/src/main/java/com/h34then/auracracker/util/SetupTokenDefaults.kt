package com.h34then.auracracker.util

/**
 * Resolves the API token shown on Setup before the user saves configuration.
 * Saved secure-store tokens always win; debug prefill is optional and never persisted automatically.
 */
object SetupTokenDefaults {
    fun resolveInitialApiToken(
        savedToken: String?,
        debugDevToken: String?,
        isDebugBuild: Boolean,
    ): String {
        if (!savedToken.isNullOrBlank()) return savedToken
        if (isDebugBuild && !debugDevToken.isNullOrBlank()) return debugDevToken
        return ""
    }
}
