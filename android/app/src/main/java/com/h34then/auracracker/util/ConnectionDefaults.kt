package com.h34then.auracracker.util

import android.os.Build

object ConnectionDefaults {
    const val DEV_PORT = 8000

    fun isEmulator(): Boolean {
        return Build.FINGERPRINT.startsWith("generic")
            || Build.FINGERPRINT.startsWith("unknown")
            || Build.MODEL.contains("google_sdk", ignoreCase = true)
            || Build.MODEL.contains("Emulator", ignoreCase = true)
            || Build.MODEL.contains("Android SDK built for x86", ignoreCase = true)
            || Build.MANUFACTURER.contains("Genymotion", ignoreCase = true)
            || (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
            || Build.PRODUCT.contains("sdk", ignoreCase = true)
    }

    fun emulatorUrl(port: Int = DEV_PORT): String = "http://10.0.2.2:$port"

    fun physicalLoopbackUrl(port: Int = DEV_PORT): String = "http://127.0.0.1:$port"

    fun suggestedDevUrl(isEmulator: Boolean = isEmulator(), port: Int = DEV_PORT): String =
        if (isEmulator) emulatorUrl(port) else physicalLoopbackUrl(port)

    /**
     * Returns a usable setup URL: saved value when appropriate, otherwise an environment default.
     * Rewrites emulator-only host (10.0.2.2) to loopback on physical hardware.
     */
    fun resolveSetupUrl(savedUrl: String?, isEmulator: Boolean = isEmulator(), port: Int = DEV_PORT): String {
        val fallback = suggestedDevUrl(isEmulator, port)
        if (savedUrl.isNullOrBlank()) return fallback
        if (!isEmulator && savedUrl.contains("10.0.2.2")) {
            return savedUrl.replace("10.0.2.2", "127.0.0.1")
        }
        return savedUrl
    }

    fun devHint(isEmulator: Boolean = isEmulator(), port: Int = DEV_PORT): String =
        if (isEmulator) {
            "Emulator development: use ${emulatorUrl(port)} to reach the host."
        } else {
            "USB/ADB reverse: run adb reverse tcp:$port tcp:$port, then use ${physicalLoopbackUrl(port)}."
        }
}
