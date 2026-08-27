package com.h34then.auracracker.data.repository

import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.local.entity.FastSessionEntity
import com.h34then.auracracker.data.local.entity.FoodDiaryEntryEntity
import com.h34then.auracracker.data.local.entity.FoodEntity
import com.h34then.auracracker.data.local.entity.HabitEntity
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
        logFoodDiaryInternal(
            profileId,
            date,
            foodName,
            null,
            1.0,
            "snack",
            mapOf("energy_kcal" to kcal),
        )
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

    suspend fun createHabit(
        profileId: String,
        name: String,
        measurementType: String = "boolean",
        targetValue: Double? = null,
        unit: String? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "name" to name,
            "description" to null,
            "measurement_type" to measurementType,
            "target_value" to targetValue,
            "unit" to unit,
            "status" to "active",
            "start_date" to LocalDate.now().toString(),
            "end_date" to null,
            "schedule_type" to "daily",
            "schedule_config" to emptyMap<String, Any?>(),
            "timezone" to timezone,
            "revision" to 1,
            "created_at" to now,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.habitDao().upsert(
            HabitEntity(
                id = id,
                profileId = profileId,
                name = name,
                description = null,
                measurementType = measurementType,
                targetValue = targetValue,
                unit = unit,
                status = "active",
                startDate = LocalDate.now().toString(),
                endDate = null,
                scheduleType = "daily",
                scheduleConfigJson = JsonCodec.mapToJson(emptyMap()),
                timezone = timezone,
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        outboxManager.enqueue("habit", id, "create", null, payload)
        return id
    }

    suspend fun updateHabit(habit: HabitEntity, name: String, description: String?) {
        val now = Instant.now().toString()
        val revision = habit.revision + 1
        val payload = mapOf(
            "id" to habit.id,
            "profile_id" to habit.profileId,
            "name" to name,
            "description" to description,
            "measurement_type" to habit.measurementType,
            "target_value" to habit.targetValue,
            "unit" to habit.unit,
            "status" to habit.status,
            "start_date" to habit.startDate,
            "end_date" to habit.endDate,
            "schedule_type" to habit.scheduleType,
            "schedule_config" to JsonCodec.mapFromJson(habit.scheduleConfigJson),
            "timezone" to habit.timezone,
            "revision" to revision,
            "created_at" to habit.createdAt,
            "updated_at" to now,
            "deleted_at" to habit.deletedAt,
        )
        db.habitDao().upsert(
            habit.copy(
                name = name,
                description = description,
                revision = revision,
                updatedAt = now,
            ),
        )
        outboxManager.enqueue("habit", habit.id, "update", habit.revision, payload)
    }

    suspend fun archiveHabit(habit: HabitEntity) {
        val now = Instant.now().toString()
        val revision = habit.revision + 1
        val payload = mapOf(
            "id" to habit.id,
            "profile_id" to habit.profileId,
            "name" to habit.name,
            "description" to habit.description,
            "measurement_type" to habit.measurementType,
            "target_value" to habit.targetValue,
            "unit" to habit.unit,
            "status" to "archived",
            "start_date" to habit.startDate,
            "end_date" to now,
            "schedule_type" to habit.scheduleType,
            "schedule_config" to JsonCodec.mapFromJson(habit.scheduleConfigJson),
            "timezone" to habit.timezone,
            "revision" to revision,
            "created_at" to habit.createdAt,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.habitDao().upsert(
            habit.copy(
                status = "archived",
                endDate = now,
                revision = revision,
                updatedAt = now,
            ),
        )
        outboxManager.enqueue("habit", habit.id, "update", habit.revision, payload)
    }

    suspend fun createFood(
        profileId: String,
        name: String,
        energyKcal: Double?,
        proteinG: Double? = null,
        carbohydrateG: Double? = null,
        fatG: Double? = null,
    ): String {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "name" to name,
            "brand" to null,
            "barcode" to null,
            "energy_kcal" to energyKcal,
            "protein_g" to proteinG,
            "carbohydrate_g" to carbohydrateG,
            "fat_g" to fatG,
            "servings" to emptyList<Any>(),
            "revision" to 1,
            "created_at" to now,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.foodDao().upsert(
            FoodEntity(
                id = id,
                profileId = profileId,
                name = name,
                brand = null,
                barcode = null,
                energyKcal = energyKcal,
                proteinG = proteinG,
                carbohydrateG = carbohydrateG,
                fatG = fatG,
                servingsJson = "[]",
                revision = 1,
                createdAt = now,
                updatedAt = now,
                deletedAt = null,
            ),
        )
        outboxManager.enqueue("food", id, "create", null, payload)
        return id
    }

    suspend fun logFoodDiaryFromFood(
        profileId: String,
        date: LocalDate,
        food: FoodEntity,
        servingAmount: Double = 1.0,
        mealCategory: String = "snack",
    ) {
        val nutrients = buildMap<String, Any?> {
            food.energyKcal?.let { put("energy_kcal", it * servingAmount) }
            food.proteinG?.let { put("protein_g", it * servingAmount) }
            food.carbohydrateG?.let { put("carbohydrate_g", it * servingAmount) }
            food.fatG?.let { put("fat_g", it * servingAmount) }
        }
        logFoodDiaryInternal(profileId, date, food.name, food.id, servingAmount, mealCategory, nutrients)
    }

    suspend fun deleteFoodDiaryEntry(entry: FoodDiaryEntryEntity) {
        val now = Instant.now().toString()
        val revision = entry.revision + 1
        val payload = mapOf(
            "id" to entry.id,
            "profile_id" to entry.profileId,
            "logged_at" to entry.loggedAt,
            "log_date" to entry.logDate,
            "timezone" to entry.timezone,
            "meal_category" to entry.mealCategory,
            "serving_amount" to entry.servingAmount,
            "serving_unit" to entry.servingUnit,
            "food_id" to entry.foodId,
            "food_name_snapshot" to entry.foodNameSnapshot,
            "nutrient_snapshot" to JsonCodec.mapFromJson(entry.nutrientSnapshotJson),
            "notes" to entry.notes,
            "revision" to revision,
            "created_at" to entry.createdAt,
            "updated_at" to now,
            "deleted_at" to now,
        )
        db.foodDiaryDao().upsert(
            entry.copy(revision = revision, updatedAt = now, deletedAt = now),
        )
        outboxManager.enqueue("food_diary_entry", entry.id, "delete", entry.revision, payload)
    }

    suspend fun endFast(session: FastSessionEntity) {
        val now = Instant.now().toString()
        val revision = session.revision + 1
        val payload = mapOf(
            "id" to session.id,
            "profile_id" to session.profileId,
            "started_at" to session.startedAt,
            "ended_at" to now,
            "target_duration_seconds" to session.targetDurationSeconds,
            "preset_label" to session.presetLabel,
            "log_date" to session.logDate,
            "timezone" to session.timezone,
            "notes" to session.notes,
            "revision" to revision,
            "created_at" to session.createdAt,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.fastSessionDao().upsert(
            session.copy(endedAt = now, revision = revision, updatedAt = now),
        )
        outboxManager.enqueue("fast_session", session.id, "update", session.revision, payload)
    }

    suspend fun deleteWeightEntry(entry: WeightEntryEntity) {
        val now = Instant.now().toString()
        val revision = entry.revision + 1
        val payload = mapOf(
            "id" to entry.id,
            "profile_id" to entry.profileId,
            "measured_at" to entry.measuredAt,
            "log_date" to entry.logDate,
            "timezone" to entry.timezone,
            "weight_kg" to entry.weightKg,
            "input_unit" to entry.inputUnit,
            "source" to entry.source,
            "notes" to entry.notes,
            "revision" to revision,
            "created_at" to entry.createdAt,
            "updated_at" to now,
            "deleted_at" to now,
        )
        db.weightEntryDao().upsert(
            entry.copy(revision = revision, updatedAt = now, deletedAt = now),
        )
        outboxManager.enqueue("weight_entry", entry.id, "delete", entry.revision, payload)
    }

    suspend fun completeWorkout(session: WorkoutSessionEntity) {
        val now = Instant.now().toString()
        val revision = session.revision + 1
        val payload = mapOf(
            "id" to session.id,
            "profile_id" to session.profileId,
            "started_at" to session.startedAt,
            "ended_at" to now,
            "log_date" to session.logDate,
            "timezone" to session.timezone,
            "title" to session.title,
            "session_type" to session.sessionType,
            "notes" to session.notes,
            "rpe" to session.rpe,
            "status" to "completed",
            "exercises" to JsonCodec.fromJson<List<Any>>(session.exercisesJson).orEmpty(),
            "revision" to revision,
            "created_at" to session.createdAt,
            "updated_at" to now,
            "deleted_at" to null,
        )
        db.workoutSessionDao().upsert(
            session.copy(endedAt = now, status = "completed", revision = revision, updatedAt = now),
        )
        outboxManager.enqueue("workout_session", session.id, "update", session.revision, payload)
    }

    private suspend fun logFoodDiaryInternal(
        profileId: String,
        date: LocalDate,
        foodName: String,
        foodId: String?,
        servingAmount: Double,
        mealCategory: String,
        nutrients: Map<String, Any?>,
    ) {
        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        val kcal = (nutrients["energy_kcal"] as? Number)?.toDouble() ?: 0.0
        val payload = mapOf(
            "id" to id,
            "profile_id" to profileId,
            "logged_at" to now,
            "log_date" to date.toString(),
            "timezone" to timezone,
            "meal_category" to mealCategory,
            "serving_amount" to servingAmount,
            "serving_unit" to "serving",
            "food_id" to foodId,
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
                mealCategory = mealCategory,
                servingAmount = servingAmount,
                servingUnit = "serving",
                foodId = foodId,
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
}
