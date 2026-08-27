package com.h34then.auracracker.data.sync

object SyncState {
    const val IDLE = "idle"
    const val PUSHING = "pushing"
    const val PULLING = "pulling"
    const val SUCCESS = "success"
    const val ERROR = "error"
}

object CursorRules {
    /** Client must never move cursor backwards after a successful pull batch. */
    fun advanceCursor(current: Long, pulledCursor: Long): Long = maxOf(current, pulledCursor)

    /** Pull should start from stored cursor, not ahead of server bootstrap cursor on first sync. */
    fun initialPullCursor(storedCursor: Long?, bootstrapCursor: Long): Long =
        storedCursor ?: bootstrapCursor

    /** Whether another pull page is needed. */
    fun shouldContinuePull(hasMore: Boolean, changeCount: Int, limit: Int): Boolean =
        hasMore && changeCount >= limit
}
