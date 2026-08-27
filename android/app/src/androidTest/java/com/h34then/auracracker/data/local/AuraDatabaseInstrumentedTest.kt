package com.h34then.auracracker.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.h34then.auracracker.data.local.entity.HabitEntity
import com.h34then.auracracker.data.local.entity.OutboxEntity
import com.h34then.auracracker.data.local.entity.SyncCursorEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AuraDatabaseInstrumentedTest {
    private lateinit var db: AuraDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AuraDatabase::class.java).build()
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun habitAndOutbox_roundTrip() = runBlocking {
        db.habitDao().upsert(
            HabitEntity(
                id = "h1",
                profileId = "p1",
                name = "Meditate",
                description = null,
                measurementType = "boolean",
                targetValue = 1.0,
                unit = null,
                status = "active",
                startDate = "2024-01-01",
                endDate = null,
                scheduleType = "daily",
                scheduleConfigJson = "{}",
                timezone = "UTC",
                revision = 1,
                createdAt = "2024-01-01T00:00:00Z",
                updatedAt = "2024-01-01T00:00:00Z",
                deletedAt = null,
            ),
        )
        db.outboxDao().insert(
            OutboxEntity(
                mutationId = "m1",
                entityType = "habit_entry",
                entityId = "e1",
                operation = "create",
                baseRevision = null,
                payloadJson = "{}",
                createdAt = "2024-01-01T00:00:00Z",
                status = "pending",
                lastError = null,
            ),
        )
        db.syncCursorDao().upsert(
            SyncCursorEntity(profileId = "p1", cursor = 0, lastSyncAt = null, lastSyncStatus = null),
        )

        val habits = db.habitDao().observeActiveHabits().first()
        val pending = db.outboxDao().observePendingCount().first()
        val cursor = db.syncCursorDao().observe("p1").first()

        assertEquals(1, habits.size)
        assertEquals("Meditate", habits.first().name)
        assertEquals(1, pending)
        assertEquals(0L, cursor?.cursor)
    }
}
