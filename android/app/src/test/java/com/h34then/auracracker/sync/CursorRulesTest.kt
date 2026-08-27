package com.h34then.auracracker.sync

import com.h34then.auracracker.data.sync.CursorRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorRulesTest {
    @Test
    fun advanceCursor_neverMovesBackwards() {
        assertEquals(50L, CursorRules.advanceCursor(50L, 40L))
        assertEquals(60L, CursorRules.advanceCursor(50L, 60L))
    }

    @Test
    fun initialPullCursor_startsAtZeroWhenNeverSynced() {
        assertEquals(0L, CursorRules.initialPullCursor(null, 100L))
    }

    @Test
    fun initialPullCursor_usesStoredWhenBehindServerHead() {
        assertEquals(42L, CursorRules.initialPullCursor(42L, 100L))
    }

    @Test
    fun initialPullCursor_resetsWhenStoredAheadOfServerHead() {
        assertEquals(0L, CursorRules.initialPullCursor(100L, 42L))
    }

    @Test
    fun shouldContinuePull_respectsHasMoreAndBatchSize() {
        assertTrue(CursorRules.shouldContinuePull(hasMore = true, changeCount = 100, limit = 100))
        assertFalse(CursorRules.shouldContinuePull(hasMore = false, changeCount = 100, limit = 100))
        assertFalse(CursorRules.shouldContinuePull(hasMore = true, changeCount = 10, limit = 100))
    }
}
