package com.h34then.auracracker.data.remote

import com.h34then.auracracker.util.JsonCodec
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncPushSerializationTest {
    @Test
    fun syncPushRequest_serializesHabitEntryPayload() {
        val payload = mapOf(
            "id" to "entry-1",
            "profile_id" to "profile-1",
            "habit_id" to "habit-1",
            "log_date" to "2026-08-28",
            "event_at" to "2026-08-28T12:00:00Z",
            "value" to 1.0,
            "notes" to null,
            "timezone" to "UTC",
            "revision" to 1,
            "created_at" to "2026-08-28T12:00:00Z",
            "updated_at" to "2026-08-28T12:00:00Z",
            "deleted_at" to null,
        )
        val request = SyncPushRequest(
            mutations = listOf(
                SyncMutationPush(
                    mutationId = "mut-1",
                    entityType = "habit_entry",
                    entityId = "entry-1",
                    operation = "create",
                    baseRevision = null,
                    payload = payload,
                ),
            ),
        )
        val json = JsonCodec.toJson(request)
        assertTrue(json.contains("\"mutation_id\":\"mut-1\""))
        assertTrue(json.contains("\"entity_type\":\"habit_entry\""))
        assertTrue(json.contains("\"habit_id\":\"habit-1\""))
    }
}
