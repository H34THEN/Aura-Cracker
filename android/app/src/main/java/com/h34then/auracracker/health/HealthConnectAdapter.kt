package com.h34then.auracracker.health

import android.content.Context

/**
 * Health Connect adapter stub. Capability detection only — no data ingestion yet.
 */
class HealthConnectAdapter(private val context: Context) {
    fun isAvailable(): Boolean {
        return try {
            Class.forName("androidx.health.connect.client.HealthConnectClient")
            true
        } catch (_: ClassNotFoundException) {
            false
        }
    }

    fun statusMessage(): String =
        if (isAvailable()) {
            "Health Connect SDK present (ingestion not implemented)"
        } else {
            "Health Connect not available on this device"
        }
}
