package com.h34then.auracracker.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.h34then.auracracker.data.local.dao.ConflictDao
import com.h34then.auracracker.data.local.dao.DailySummaryCacheDao
import com.h34then.auracracker.data.local.dao.ExerciseDao
import com.h34then.auracracker.data.local.dao.FastSessionDao
import com.h34then.auracracker.data.local.dao.FoodDao
import com.h34then.auracracker.data.local.dao.FoodDiaryDao
import com.h34then.auracracker.data.local.dao.HabitDao
import com.h34then.auracracker.data.local.dao.HabitEntryDao
import com.h34then.auracracker.data.local.dao.OutboxDao
import com.h34then.auracracker.data.local.dao.ProfileDao
import com.h34then.auracracker.data.local.dao.SyncCursorDao
import com.h34then.auracracker.data.local.dao.WeightEntryDao
import com.h34then.auracracker.data.local.dao.WorkoutSessionDao
import com.h34then.auracracker.ring.data.RingDeviceCacheDao
import com.h34then.auracracker.data.local.entity.ConflictEntity
import com.h34then.auracracker.data.local.entity.DailySummaryCacheEntity
import com.h34then.auracracker.data.local.entity.ExerciseEntity
import com.h34then.auracracker.data.local.entity.FastSessionEntity
import com.h34then.auracracker.data.local.entity.FoodDiaryEntryEntity
import com.h34then.auracracker.data.local.entity.FoodEntity
import com.h34then.auracracker.data.local.entity.HabitEntity
import com.h34then.auracracker.data.local.entity.HabitEntryEntity
import com.h34then.auracracker.data.local.entity.OutboxEntity
import com.h34then.auracracker.data.local.entity.ProfileEntity
import com.h34then.auracracker.data.local.entity.SyncCursorEntity
import com.h34then.auracracker.data.local.entity.WeightEntryEntity
import com.h34then.auracracker.data.local.entity.WorkoutSessionEntity
import com.h34then.auracracker.ring.data.RingDeviceCacheEntity

@Database(
    entities = [
        ProfileEntity::class,
        HabitEntity::class,
        HabitEntryEntity::class,
        FoodEntity::class,
        FoodDiaryEntryEntity::class,
        FastSessionEntity::class,
        WeightEntryEntity::class,
        ExerciseEntity::class,
        WorkoutSessionEntity::class,
        DailySummaryCacheEntity::class,
        SyncCursorEntity::class,
        OutboxEntity::class,
        ConflictEntity::class,
        RingDeviceCacheEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AuraDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun habitDao(): HabitDao
    abstract fun habitEntryDao(): HabitEntryDao
    abstract fun foodDao(): FoodDao
    abstract fun foodDiaryDao(): FoodDiaryDao
    abstract fun fastSessionDao(): FastSessionDao
    abstract fun weightEntryDao(): WeightEntryDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun workoutSessionDao(): WorkoutSessionDao
    abstract fun dailySummaryCacheDao(): DailySummaryCacheDao
    abstract fun syncCursorDao(): SyncCursorDao
    abstract fun outboxDao(): OutboxDao
    abstract fun conflictDao(): ConflictDao
    abstract fun ringDeviceCacheDao(): RingDeviceCacheDao
}
