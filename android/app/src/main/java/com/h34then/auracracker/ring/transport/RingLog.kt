package com.h34then.auracracker.ring.transport

import android.util.Log

object RingLog {
    private const val TAG = "AuraRing"

    fun i(event: String, detail: String? = null) {
        if (detail.isNullOrBlank()) {
            Log.i(TAG, event)
        } else {
            Log.i(TAG, "$event $detail")
        }
    }

    fun w(event: String, detail: String? = null) {
        if (detail.isNullOrBlank()) {
            Log.w(TAG, event)
        } else {
            Log.w(TAG, "$event $detail")
        }
    }

    fun e(event: String, detail: String? = null) {
        if (detail.isNullOrBlank()) {
            Log.e(TAG, event)
        } else {
            Log.e(TAG, "$event $detail")
        }
    }
}
