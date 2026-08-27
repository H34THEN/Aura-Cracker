package com.h34then.auracracker.util

import com.h34then.auracracker.BuildConfig

/**
 * Debug-only development authentication seam.
 * Release builds always expose an empty token here.
 */
object DevAuthConfig {
    fun debugApiTokenOrNull(): String? {
        if (!BuildConfig.DEBUG) return null
        return BuildConfig.AURA_DEV_API_TOKEN.takeIf { it.isNotBlank() }
    }
}
