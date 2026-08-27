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

    /**
     * Pull starts from the last stored cursor, or 0 on first sync.
     * [bootstrapCursor] is the server head; if stored is ahead of head the server was reset.
     */
    fun initialPullCursor(storedCursor: Long?, bootstrapCursor: Long): Long = when {
        storedCursor == null -> 0L
        storedCursor > bootstrapCursor -> 0L
        else -> storedCursor
    }

    /** Whether another pull page is needed. */
    fun shouldContinuePull(hasMore: Boolean, changeCount: Int, limit: Int): Boolean =
        hasMore && changeCount >= limit
}
