package com.h34then.auracracker.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class FastingElapsedTimeTest {
    @Test
    fun elapsedSeconds_fromStartedAtToNow() {
        val start = "2026-08-27T10:00:00Z"
        val now = Instant.parse("2026-08-27T12:30:00Z")
        assertEquals(9000L, FastingElapsedTime.elapsedSeconds(start, now))
    }

    @Test
    fun elapsedSeconds_withEndedAt() {
        val start = "2026-08-27T10:00:00Z"
        val end = "2026-08-27T18:00:00Z"
        assertEquals(28800L, FastingElapsedTime.elapsedSeconds(start, endedAt = end))
    }

    @Test
    fun formatElapsed_hoursMinutesSeconds() {
        assertEquals("2:30:15", FastingElapsedTime.formatElapsed(9015))
    }

    @Test
    fun formatElapsed_minutesOnly() {
        assertEquals("45:00", FastingElapsedTime.formatElapsed(2700))
    }
}
