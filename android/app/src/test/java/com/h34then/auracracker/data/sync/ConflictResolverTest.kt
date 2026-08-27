package com.h34then.auracracker.data.sync

import androidx.room.Room
import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.local.entity.ConflictEntity
import com.h34then.auracracker.data.local.entity.HabitEntity
import com.h34then.auracracker.util.JsonCodec
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ConflictResolverTest {
    private lateinit var db: AuraDatabase
    private lateinit var outboxManager: OutboxManager
    private lateinit var changeApplier: ChangeApplier
    private lateinit var resolver: ConflictResolver

    @Before
    fun setUp() {
        val context = RuntimeEnvironment.getApplication()
        db = Room.inMemoryDatabaseBuilder(context, AuraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        outboxManager = OutboxManager(db.outboxDao())
        changeApplier = ChangeApplier(db)
        resolver = ConflictResolver(db, outboxManager, changeApplier)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun keepServer_appliesServerAndResolvesConflict() = runBlocking {
        val habit = sampleHabit(revision = 2, name = "Server name")
        db.habitDao().upsert(habit)
        val conflict = ConflictEntity(
            entityType = "habit",
            entityId = habit.id,
            localPayloadJson = JsonCodec.mapToJson(mapOf("name" to "Local name", "revision" to 3)),
            serverPayloadJson = JsonCodec.mapToJson(mapOf("id" to habit.id, "name" to "Server name", "revision" to 2)),
            detectedAt = "2026-08-27T12:00:00Z",
        )
        db.conflictDao().insert(conflict)
        outboxManager.enqueue("habit", habit.id, "update", 1, mapOf("name" to "Local name"))

        resolver.keepServer(conflict.copy(id = 1))

        assertEquals("Server name", db.habitDao().getById(habit.id)?.name)
        assertTrue(db.outboxDao().getPending().isEmpty())
    }

    @Test
    fun keepLocal_reEnqueuesMutation() = runBlocking {
        val conflict = ConflictEntity(
            entityType = "habit",
            entityId = "h1",
            localPayloadJson = JsonCodec.mapToJson(mapOf("id" to "h1", "name" to "Local", "revision" to 3)),
            serverPayloadJson = JsonCodec.mapToJson(mapOf("id" to "h1", "name" to "Server", "revision" to 2)),
            detectedAt = "2026-08-27T12:00:00Z",
        )
        db.conflictDao().insert(conflict)

        resolver.keepLocal(conflict.copy(id = 1))

        val pending = db.outboxDao().getPending()
        assertEquals(1, pending.size)
        assertEquals("h1", pending.first().entityId)
    }

    private fun sampleHabit(revision: Int, name: String) = HabitEntity(
        id = "h1",
        profileId = "p1",
        name = name,
        description = null,
        measurementType = "boolean",
        targetValue = null,
        unit = null,
        status = "active",
        startDate = "2026-08-27",
        endDate = null,
        scheduleType = "daily",
        scheduleConfigJson = "{}",
        timezone = "UTC",
        revision = revision,
        createdAt = "2026-08-27T00:00:00Z",
        updatedAt = "2026-08-27T00:00:00Z",
        deletedAt = null,
    )
}
