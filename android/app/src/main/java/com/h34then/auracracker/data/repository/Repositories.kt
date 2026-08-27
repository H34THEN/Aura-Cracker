package com.h34then.auracracker.data.repository

import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.local.entity.FastSessionEntity
import com.h34then.auracracker.data.local.entity.FoodDiaryEntryEntity
import com.h34then.auracracker.data.local.entity.HabitEntryEntity
import com.h34then.auracracker.data.local.entity.WeightEntryEntity
import com.h34then.auracracker.data.local.entity.WorkoutSessionEntity
import com.h34then.auracracker.data.sync.OutboxManager
import com.h34then.auracracker.util.JsonCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

data class TodaySnapshot(
    val habits: List<com.h34then.auracracker.data.local.entity.HabitEntity>,
    val habitEntries: List<HabitEntryEntity>,
    val foodDiary: List<FoodDiaryEntryEntity>,
    val fastSessions: List<FastSessionEntity>,
    val weightEntries: List<WeightEntryEntity>,
    val workouts: List<WorkoutSessionEntity>,
    val summaryJson: String?,
)

class TodayRepository(private val db: AuraDatabase) {
    fun observeToday(date: LocalDate): Flow<TodaySnapshot> {
        val dateStr = date.toString()
        val core = combine(
            db.habitDao().observeActiveHabits(),
            db.habitEntryDao().observeForDate(dateStr),
            db.foodDiaryDao().observeForDate(dateStr),
            db.fastSessionDao().observeForDate(dateStr),
        ) { habits, entries, diary, fasts ->
            PartialToday(habits, entries, diary, fasts)
        }
        return combine(
            core,
            db.weightEntryDao().observeForDate(dateStr),
            db.workoutSessionDao().observeForDate(dateStr),
            db.dailySummaryCacheDao().observeForDate(dateStr),
        ) { partial, weights, workouts, cache ->
            TodaySnapshot(
                habits = partial.habits,
                habitEntries = partial.entries,
                foodDiary = partial.diary,
                fastSessions = partial.fasts,
                weightEntries = weights,
                workouts = workouts,
                summaryJson = cache?.summaryJson,
            )
        }
    }

    private data class PartialToday(
        val habits: List<com.h34then.auracracker.data.local.entity.HabitEntity>,
        val entries: List<HabitEntryEntity>,
        val diary: List<FoodDiaryEntryEntity>,
        val fasts: List<FastSessionEntity>,
    )
}

class LocalWriteRepository(
    private val db: AuraDatabase,
    private val outboxManager: OutboxManager,
) {
    private val timezone = "UTC"

    suspend fun logHabitEntry(habitId: String, profileId: String, date: LocalDate, value: Double?) {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "habit_id" to habitId,
            "log_date" to date.toString(),
            "event_at" to now,
            "value" to value,
            "notes" to null,
            "timezone" to timezone,
            "revision" to 1,
            "created_at" to now,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.habitEntryDao().upsert(
            HabitEntryEntity(
                id = id,
                profileId = profileId,
                habitId = habitId,
                logDate = date.toString(),
                eventAt = now,
                value = value,
                notes = null,
                timezone = timezone,
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        outboxManager.enqueue("habit_entry", id, "create", null, payload)
    }

    suspend fun logFoodDiary(profileId: String, date: LocalDate, foodName: String, kcal: Double) {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val nutrients = mapOf("energy_kcal" to kcal)
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "logged_at" to now,
            "log_date" to date.toString(),
            "timezone" to timezone,
            "meal_category" to "snack",
            "serving_amount" to 1.0,
            "serving_unit" to "serving",
            "food_id" to null,
            "food_name_snapshot" to foodName,
            "nutrient_snapshot" to nutrients,
            "notes" to null,
            "revision" to 1,
            "created_at" to now,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.foodDiaryDao().upsert(
            FoodDiaryEntryEntity(
                id = id,
                profileId = profileId,
                loggedAt = now,
                logDate = date.toString(),
                timezone = timezone,
                mealCategory = "snack",
                servingAmount = 1.0,
                servingUnit = "serving",
                foodId = null,
                foodNameSnapshot = foodName,
                nutrientSnapshotJson = JsonCodec.mapToJson(nutrients),
                notes = null,
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        outboxManager.enqueue("food_diary_entry", id, "create", null, payload)
    }

    suspend fun startFast(profileId: String, date: LocalDate) {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "started_at" to now,
            "ended_at" to null,
            "target_duration_seconds" to 16 * 3600,
            "preset_label" to "16:8",
            "log_date" to date.toString(),
            "timezone" to timezone,
            "notes" to null,
            "revision" to 1,
            "created_at" to now,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.fastSessionDao().upsert(
            FastSessionEntity(
                id = id,
                profileId = profileId,
                startedAt = now,
                endedAt = null,
                targetDurationSeconds = 16 * 3600,
                presetLabel = "16:8",
                logDate = date.toString(),
                timezone = timezone,
                notes = null,
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        outboxManager.enqueue("fast_session", id, "create", null, payload)
    }

    suspend fun logWeight(profileId: String, date: LocalDate, weightKg: Double) {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "measured_at" to now,
            "log_date" to date.toString(),
            "timezone" to timezone,
            "weight_kg" to weightKg,
            "input_unit" to "kg",
            "source" to "manual",
            "notes" to null,
            "revision" to 1,
            "created_at" to now,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.weightEntryDao().upsert(
            WeightEntryEntity(
                id = id,
                profileId = profileId,
                measuredAt = now,
                logDate = date.toString(),
                timezone = timezone,
                weightKg = weightKg,
                inputUnit = "kg",
                source = "manual",
                notes = null,
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        outboxManager.enqueue("weight_entry", id, "create", null, payload)
    }

    suspend fun logWorkout(profileId: String, date: LocalDate, title: String) {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "started_at" to now,
            "ended_at" to null,
            "log_date" to date.toString(),
            "timezone" to timezone,
            "title" to title,
            "session_type" to "strength",
            "notes" to null,
            "rpe" to null,
            "status" to "in_progress",
            "exercises" to emptyList<Any>(),
            "revision" to 1,
            "created_at" to now,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.workoutSessionDao().upsert(
            WorkoutSessionEntity(
                id = id,
                profileId = profileId,
                startedAt = now,
                endedAt = null,
                logDate = date.toString(),
                timezone = timezone,
                title = title,
                sessionType = "strength",
                notes = null,
                rpe = null,
                status = "in_progress",
                exercisesJson = "[]",
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        outboxManager.enqueue("workout_session", id, "create", null, payload)
    }
}
