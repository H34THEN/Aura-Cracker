package com.h34then.auracracker.data.sync

import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.local.entity.ConflictEntity
import com.h34then.auracracker.data.local.entity.FastSessionEntity
import com.h34then.auracracker.data.local.entity.FoodDiaryEntryEntity
import com.h34then.auracracker.data.local.entity.HabitEntity
import com.h34then.auracracker.data.local.entity.HabitEntryEntity
import com.h34then.auracracker.data.local.entity.WeightEntryEntity
import com.h34then.auracracker.data.local.entity.WorkoutSessionEntity
import com.h34then.auracracker.util.JsonCodec

class ConflictResolver(
    private val db: AuraDatabase,
    private val outboxManager: OutboxManager,
    private val changeApplier: ChangeApplier,
) {
    suspend fun keepServer(conflict: ConflictEntity) {
        val serverPayload = JsonCodec.mapFromJson(conflict.serverPayloadJson)
        changeApplier.applyFromPayload(conflict.entityType, serverPayload)
        db.outboxDao().deleteByEntity(conflict.entityType, conflict.entityId)
        db.conflictDao().markResolved(conflict.id)
    }

    suspend fun keepLocal(conflict: ConflictEntity) {
        val localPayload = JsonCodec.mapFromJson(conflict.localPayloadJson)
        val baseRevision = (JsonCodec.mapFromJson(conflict.serverPayloadJson)["revision"] as? Number)?.toInt()
        outboxManager.enqueue(
            entityType = conflict.entityType,
            entityId = conflict.entityId,
            operation = inferOperation(localPayload),
            baseRevision = baseRevision,
            payload = localPayload,
        )
        db.conflictDao().markResolved(conflict.id)
    }

    suspend fun discardLocal(conflict: ConflictEntity) {
        val serverPayload = JsonCodec.mapFromJson(conflict.serverPayloadJson)
        changeApplier.applyFromPayload(conflict.entityType, serverPayload)
        db.outboxDao().deleteByEntity(conflict.entityType, conflict.entityId)
        db.conflictDao().markResolved(conflict.id)
    }

    suspend fun fetchServerPayload(entityType: String, entityId: String): Map<String, Any?> =
        when (entityType) {
            "habit" -> db.habitDao().getById(entityId)?.toPayload()
            "habit_entry" -> db.habitEntryDao().getById(entityId)?.toPayload()
            "food_diary_entry" -> db.foodDiaryDao().getById(entityId)?.toPayload()
            "fast_session" -> db.fastSessionDao().getById(entityId)?.toPayload()
            "weight_entry" -> db.weightEntryDao().getById(entityId)?.toPayload()
            "workout_session" -> db.workoutSessionDao().getById(entityId)?.toPayload()
            else -> emptyMap()
        } ?: emptyMap()

    private fun inferOperation(payload: Map<String, Any?>): String {
        val deletedAt = payload["deleted_at"]
        return if (deletedAt != null) "delete" else "update"
    }

    private fun HabitEntity.toPayload(): Map<String, Any?> = mapOf(
        "id" to id,
        "profile_id" to profileId,
        "name" to name,
        "description" to description,
        "measurement_type" to measurementType,
        "target_value" to targetValue,
        "unit" to unit,
        "status" to status,
        "revision" to revision,
        "updated_at" to updatedAt,
        "deleted_at" to deletedAt,
    )

    private fun HabitEntryEntity.toPayload(): Map<String, Any?> = mapOf(
        "id" to id,
        "profile_id" to profileId,
        "habit_id" to habitId,
        "log_date" to logDate,
        "value" to value,
        "revision" to revision,
        "updated_at" to updatedAt,
        "deleted_at" to deletedAt,
    )

    private fun FoodDiaryEntryEntity.toPayload(): Map<String, Any?> = mapOf(
        "id" to id,
        "profile_id" to profileId,
        "log_date" to logDate,
        "food_name_snapshot" to foodNameSnapshot,
        "nutrient_snapshot" to JsonCodec.mapFromJson(nutrientSnapshotJson),
        "revision" to revision,
        "updated_at" to updatedAt,
        "deleted_at" to deletedAt,
    )

    private fun FastSessionEntity.toPayload(): Map<String, Any?> = mapOf(
        "id" to id,
        "profile_id" to profileId,
        "started_at" to startedAt,
        "ended_at" to endedAt,
        "revision" to revision,
        "updated_at" to updatedAt,
        "deleted_at" to deletedAt,
    )

    private fun WeightEntryEntity.toPayload(): Map<String, Any?> = mapOf(
        "id" to id,
        "profile_id" to profileId,
        "weight_kg" to weightKg,
        "log_date" to logDate,
        "revision" to revision,
        "updated_at" to updatedAt,
        "deleted_at" to deletedAt,
    )

    private fun WorkoutSessionEntity.toPayload(): Map<String, Any?> = mapOf(
        "id" to id,
        "profile_id" to profileId,
        "title" to title,
        "status" to status,
        "revision" to revision,
        "updated_at" to updatedAt,
        "deleted_at" to deletedAt,
    )
}
