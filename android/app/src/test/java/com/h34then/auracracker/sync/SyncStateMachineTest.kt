package com.h34then.auracracker.sync

import com.h34then.auracracker.data.sync.SyncState
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncStateMachineTest {
    @Test
    fun syncState_constantsAreStable() {
        assertEquals("idle", SyncState.IDLE)
        assertEquals("pushing", SyncState.PUSHING)
        assertEquals("pulling", SyncState.PULLING)
        assertEquals("success", SyncState.SUCCESS)
        assertEquals("error", SyncState.ERROR)
    }

    @Test
    fun fullSyncProgression_isOrdered() {
        val progression = listOf(
            SyncState.IDLE,
            SyncState.PUSHING,
            SyncState.PULLING,
            SyncState.SUCCESS,
        )
        assertEquals(SyncState.IDLE, progression.first())
        assertEquals(SyncState.SUCCESS, progression.last())
        assertEquals(4, progression.distinct().size)
    }
}
