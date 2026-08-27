package com.h34then.auracracker.data.sync

import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.local.entity.ConflictEntity
import com.h34then.auracracker.data.local.entity.DailySummaryCacheEntity
import com.h34then.auracracker.data.local.entity.ExerciseEntity
import com.h34then.auracracker.data.local.entity.FastSessionEntity
import com.h34then.auracracker.data.local.entity.FoodDiaryEntryEntity
import com.h34then.auracracker.data.local.entity.FoodEntity
import com.h34then.auracracker.data.local.entity.HabitEntity
import com.h34then.auracracker.data.local.entity.HabitEntryEntity
import com.h34then.auracracker.data.local.entity.WeightEntryEntity
import com.h34then.auracracker.data.local.entity.WorkoutSessionEntity
import com.h34then.auracracker.data.remote.SyncChangeItem
import com.h34then.auracracker.util.JsonCodec
import java.time.Instant

class ChangeApplier(
    private val db: AuraDatabase,
) {
    suspend fun apply(change: SyncChangeItem) {
        applyFromPayload(change.entityType, change.payload)
    }

    suspend fun applyFromPayload(entityType: String, payload: Map<String, Any?>) {
        when (entityType) {
            "habit" -> db.habitDao().upsert(mapHabit(payload))
            "habit_entry" -> db.habitEntryDao().upsert(mapHabitEntry(payload))
            "food" -> db.foodDao().upsert(mapFood(payload))
            "food_diary_entry" -> db.foodDiaryDao().upsert(mapFoodDiary(payload))
            "fast_session" -> db.fastSessionDao().upsert(mapFast(payload))
            "weight_entry" -> db.weightEntryDao().upsert(mapWeight(payload))
            "exercise" -> db.exerciseDao().upsert(mapExercise(payload))
            "workout_session" -> db.workoutSessionDao().upsert(mapWorkout(payload))
        }
    }

    suspend fun recordConflict(
        entityType: String,
        entityId: String,
        localPayload: Map<String, Any?>,
        serverPayload: Map<String, Any?>,
    ) {
        db.conflictDao().insert(
            ConflictEntity(
                entityType = entityType,
                entityId = entityId,
                localPayloadJson = JsonCodec.mapToJson(localPayload),
                serverPayloadJson = JsonCodec.mapToJson(serverPayload),
                detectedAt = Instant.now().toString(),
            ),
        )
    }

    suspend fun cacheDailySummary(date: String, profileId: String, summaryJson: String) {
        db.dailySummaryCacheDao().upsert(
            DailySummaryCacheEntity(
                date = date,
                profileId = profileId,
                summaryJson = summaryJson,
                fetchedAt = Instant.now().toString(),
            ),
        )
    }

    private fun str(payload: Map<String, Any?>, key: String): String =
        payload[key]?.toString() ?: ""

    private fun strOrNull(payload: Map<String, Any?>, key: String): String? =
        payload[key]?.toString()

    private fun intVal(payload: Map<String, Any?>, key: String): Int =
        (payload[key] as? Number)?.toInt() ?: 0

    private fun doubleOrNull(payload: Map<String, Any?>, key: String): Double? =
        (payload[key] as? Number)?.toDouble()

    private fun boolVal(payload: Map<String, Any?>, key: String): Boolean =
        payload[key] as? Boolean ?: false

    private fun mapHabit(p: Map<String, Any?>): HabitEntity = HabitEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        name = str(p, "name"),
        description = strOrNull(p, "description"),
        measurementType = str(p, "measurement_type"),
        targetValue = doubleOrNull(p, "target_value"),
        unit = strOrNull(p, "unit"),
        status = str(p, "status"),
        startDate = strOrNull(p, "start_date"),
        endDate = strOrNull(p, "end_date"),
        scheduleType = str(p, "schedule_type"),
        scheduleConfigJson = JsonCodec.mapToJson(p["schedule_config"] as? Map<String, Any?> ?: emptyMap()),
        timezone = str(p, "timezone"),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )

    private fun mapHabitEntry(p: Map<String, Any?>): HabitEntryEntity = HabitEntryEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        habitId = str(p, "habit_id"),
        logDate = str(p, "log_date"),
        eventAt = strOrNull(p, "event_at"),
        value = doubleOrNull(p, "value"),
        notes = strOrNull(p, "notes"),
        timezone = str(p, "timezone"),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )

    private fun mapFood(p: Map<String, Any?>): FoodEntity = FoodEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        name = str(p, "name"),
        brand = strOrNull(p, "brand"),
        barcode = strOrNull(p, "barcode"),
        energyKcal = doubleOrNull(p, "energy_kcal"),
        proteinG = doubleOrNull(p, "protein_g"),
        carbohydrateG = doubleOrNull(p, "carbohydrate_g"),
        fatG = doubleOrNull(p, "fat_g"),
        servingsJson = JsonCodec.toJson(p["servings"] ?: emptyList<Any>()),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )

    private fun mapFoodDiary(p: Map<String, Any?>): FoodDiaryEntryEntity = FoodDiaryEntryEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        loggedAt = str(p, "logged_at"),
        logDate = str(p, "log_date"),
        timezone = str(p, "timezone"),
        mealCategory = str(p, "meal_category"),
        servingAmount = doubleOrNull(p, "serving_amount") ?: 1.0,
        servingUnit = strOrNull(p, "serving_unit"),
        foodId = strOrNull(p, "food_id"),
        foodNameSnapshot = str(p, "food_name_snapshot"),
        nutrientSnapshotJson = JsonCodec.mapToJson(p["nutrient_snapshot"] as? Map<String, Any?> ?: emptyMap()),
        notes = strOrNull(p, "notes"),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )

    private fun mapFast(p: Map<String, Any?>): FastSessionEntity = FastSessionEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        startedAt = str(p, "started_at"),
        endedAt = strOrNull(p, "ended_at"),
        targetDurationSeconds = (p["target_duration_seconds"] as? Number)?.toInt(),
        presetLabel = strOrNull(p, "preset_label"),
        logDate = str(p, "log_date"),
        timezone = str(p, "timezone"),
        notes = strOrNull(p, "notes"),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )

    private fun mapWeight(p: Map<String, Any?>): WeightEntryEntity = WeightEntryEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        measuredAt = str(p, "measured_at"),
        logDate = str(p, "log_date"),
        timezone = str(p, "timezone"),
        weightKg = doubleOrNull(p, "weight_kg") ?: 0.0,
        inputUnit = str(p, "input_unit"),
        source = strOrNull(p, "source"),
        notes = strOrNull(p, "notes"),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )

    private fun mapExercise(p: Map<String, Any?>): ExerciseEntity = ExerciseEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        name = str(p, "name"),
        exerciseType = str(p, "exercise_type"),
        movementPattern = strOrNull(p, "movement_pattern"),
        equipment = strOrNull(p, "equipment"),
        muscleGroupsJson = JsonCodec.toJson(p["muscle_groups"] ?: emptyList<Any>()),
        instructions = strOrNull(p, "instructions"),
        isBodyweight = boolVal(p, "is_bodyweight"),
        status = str(p, "status"),
        videosJson = JsonCodec.toJson(p["videos"] ?: emptyList<Any>()),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )

    private fun mapWorkout(p: Map<String, Any?>): WorkoutSessionEntity = WorkoutSessionEntity(
        id = str(p, "id"),
        profileId = str(p, "profile_id"),
        startedAt = str(p, "started_at"),
        endedAt = strOrNull(p, "ended_at"),
        logDate = str(p, "log_date"),
        timezone = str(p, "timezone"),
        title = strOrNull(p, "title"),
        sessionType = strOrNull(p, "session_type"),
        notes = strOrNull(p, "notes"),
        rpe = (p["rpe"] as? Number)?.toInt(),
        status = str(p, "status"),
        exercisesJson = JsonCodec.toJson(p["exercises"] ?: emptyList<Any>()),
        revision = intVal(p, "revision"),
        createdAt = str(p, "created_at"),
        updatedAt = str(p, "updated_at"),
        deletedAt = strOrNull(p, "deleted_at"),
    )
}
