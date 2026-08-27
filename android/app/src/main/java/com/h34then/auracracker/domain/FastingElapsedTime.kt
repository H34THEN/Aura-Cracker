package com.h34then.auracracker.domain

import java.time.Duration
import java.time.Instant

object FastingElapsedTime {
    fun elapsedSeconds(startedAt: String, now: Instant = Instant.now(), endedAt: String? = null): Long {
        val start = Instant.parse(startedAt)
        val end = endedAt?.let { Instant.parse(it) } ?: now
        return Duration.between(start, end).seconds.coerceAtLeast(0)
    }

    fun formatElapsed(seconds: Long): String {
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return when {
            hours > 0 -> "%d:%02d:%02d".format(hours, minutes, secs)
            else -> "%d:%02d".format(minutes, secs)
        }
    }
}
