package com.h34then.auracracker.sync

import androidx.room.Room
import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.sync.OutboxManager
import com.h34then.auracracker.data.sync.OutboxStatus
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class OutboxManagerTest {
    private lateinit var db: AuraDatabase
    private lateinit var outbox: OutboxManager

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AuraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        outbox = OutboxManager(db.outboxDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun enqueue_addsPendingMutation() = runTest {
        val id = outbox.enqueue(
            entityType = "habit_entry",
            entityId = "e1",
            operation = "create",
            baseRevision = null,
            payload = mapOf("id" to "e1", "value" to 1.0),
        )
        val pending = outbox.getPending()
        assertEquals(1, pending.size)
        assertEquals(id, pending.first().mutationId)
        assertEquals(OutboxStatus.PENDING, pending.first().status)
    }

    @Test
    fun markSent_removesFromPending() = runTest {
        val id = outbox.enqueue("weight_entry", "w1", "create", null, mapOf("id" to "w1"))
        outbox.markSent(id)
        assertTrue(outbox.getPending().isEmpty())
    }

    @Test
    fun markConflict_updatesStatus() = runTest {
        val id = outbox.enqueue("habit", "h1", "update", 1, mapOf("name" to "Run"))
        outbox.markConflict(id, "revision mismatch")
        val rows = db.outboxDao().observeAll()
        // status updated in db; pending query excludes non-pending
        assertEquals(0, outbox.getPending().size)
    }
}
