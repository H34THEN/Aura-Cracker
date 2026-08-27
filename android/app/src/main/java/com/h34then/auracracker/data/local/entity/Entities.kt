package com.h34then.auracracker.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val serverUrl: String,
    val updatedAt: String,
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val name: String,
    val description: String?,
    val measurementType: String,
    val targetValue: Double?,
    val unit: String?,
    val status: String,
    val startDate: String?,
    val endDate: String?,
    val scheduleType: String,
    val scheduleConfigJson: String,
    val timezone: String,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "habit_entries")
data class HabitEntryEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val habitId: String,
    val logDate: String,
    val eventAt: String?,
    val value: Double?,
    val notes: String?,
    val timezone: String,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "foods")
data class FoodEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val name: String,
    val brand: String?,
    val barcode: String?,
    val energyKcal: Double?,
    val proteinG: Double?,
    val carbohydrateG: Double?,
    val fatG: Double?,
    val servingsJson: String,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "food_diary_entries")
data class FoodDiaryEntryEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val loggedAt: String,
    val logDate: String,
    val timezone: String,
    val mealCategory: String,
    val servingAmount: Double,
    val servingUnit: String?,
    val foodId: String?,
    val foodNameSnapshot: String,
    val nutrientSnapshotJson: String,
    val notes: String?,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "fast_sessions")
data class FastSessionEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val startedAt: String,
    val endedAt: String?,
    val targetDurationSeconds: Int?,
    val presetLabel: String?,
    val logDate: String,
    val timezone: String,
    val notes: String?,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "weight_entries")
data class WeightEntryEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val measuredAt: String,
    val logDate: String,
    val timezone: String,
    val weightKg: Double,
    val inputUnit: String,
    val source: String?,
    val notes: String?,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val name: String,
    val exerciseType: String,
    val movementPattern: String?,
    val equipment: String?,
    val muscleGroupsJson: String,
    val instructions: String?,
    val isBodyweight: Boolean,
    val status: String,
    val videosJson: String,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val profileId: String,
    val startedAt: String,
    val endedAt: String?,
    val logDate: String,
    val timezone: String,
    val title: String?,
    val sessionType: String?,
    val notes: String?,
    val rpe: Int?,
    val status: String,
    val exercisesJson: String,
    val revision: Int,
    val createdAt: String,
    val updatedAt: String,
    val deletedAt: String?,
)

@Entity(tableName = "daily_summary_cache")
data class DailySummaryCacheEntity(
    @PrimaryKey val date: String,
    val profileId: String,
    val summaryJson: String,
    val fetchedAt: String,
)

@Entity(tableName = "sync_cursor")
data class SyncCursorEntity(
    @PrimaryKey val profileId: String,
    val cursor: Long,
    val lastSyncAt: String?,
    val lastSyncStatus: String?,
)

@Entity(tableName = "outbox")
data class OutboxEntity(
    @PrimaryKey val mutationId: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val baseRevision: Int?,
    val payloadJson: String,
    val createdAt: String,
    val status: String,
    val lastError: String?,
)

@Entity(tableName = "conflicts")
data class ConflictEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entityType: String,
    val entityId: String,
    val localPayloadJson: String,
    val serverPayloadJson: String,
    val detectedAt: String,
    val resolved: Boolean = false,
)
