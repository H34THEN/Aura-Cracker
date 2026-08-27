package com.h34then.auracracker.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile LIMIT 1")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile LIMIT 1")
    suspend fun getProfile(): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE deletedAt IS NULL ORDER BY name")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE deletedAt IS NULL ORDER BY name")
    fun observeAllActive(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun getById(id: String): HabitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HabitEntity>)
}

@Dao
interface HabitEntryDao {
    @Query("SELECT * FROM habit_entries WHERE logDate = :date AND deletedAt IS NULL")
    fun observeForDate(date: String): Flow<List<HabitEntryEntity>>

    @Query("SELECT * FROM habit_entries WHERE id = :id")
    suspend fun getById(id: String): HabitEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: HabitEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<HabitEntryEntity>)
}

@Dao
interface FoodDao {
    @Query("SELECT * FROM foods WHERE deletedAt IS NULL ORDER BY name")
    fun observeAll(): Flow<List<FoodEntity>>

    @Query("SELECT * FROM foods WHERE id = :id")
    suspend fun getById(id: String): FoodEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FoodEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FoodEntity>)
}

@Dao
interface FoodDiaryDao {
    @Query("SELECT * FROM food_diary_entries WHERE logDate = :date AND deletedAt IS NULL ORDER BY loggedAt")
    fun observeForDate(date: String): Flow<List<FoodDiaryEntryEntity>>

    @Query("SELECT * FROM food_diary_entries WHERE id = :id")
    suspend fun getById(id: String): FoodDiaryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FoodDiaryEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FoodDiaryEntryEntity>)
}

@Dao
interface FastSessionDao {
    @Query("SELECT * FROM fast_sessions WHERE logDate = :date AND deletedAt IS NULL ORDER BY startedAt DESC")
    fun observeForDate(date: String): Flow<List<FastSessionEntity>>

    @Query("SELECT * FROM fast_sessions WHERE deletedAt IS NULL ORDER BY startedAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<FastSessionEntity>>

    @Query("SELECT * FROM fast_sessions WHERE endedAt IS NULL AND deletedAt IS NULL LIMIT 1")
    fun observeActive(): Flow<FastSessionEntity?>

    @Query("SELECT * FROM fast_sessions WHERE endedAt IS NULL AND deletedAt IS NULL LIMIT 1")
    suspend fun getActive(): FastSessionEntity?

    @Query("SELECT * FROM fast_sessions WHERE id = :id")
    suspend fun getById(id: String): FastSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FastSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FastSessionEntity>)
}

@Dao
interface WeightEntryDao {
    @Query("SELECT * FROM weight_entries WHERE logDate = :date AND deletedAt IS NULL ORDER BY measuredAt DESC")
    fun observeForDate(date: String): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries WHERE deletedAt IS NULL ORDER BY measuredAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<WeightEntryEntity>>

    @Query("SELECT * FROM weight_entries WHERE deletedAt IS NULL ORDER BY measuredAt DESC LIMIT 1")
    fun observeLatest(): Flow<WeightEntryEntity?>

    @Query("SELECT * FROM weight_entries WHERE id = :id")
    suspend fun getById(id: String): WeightEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WeightEntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<WeightEntryEntity>)
}

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises WHERE deletedAt IS NULL AND status = 'active' ORDER BY name")
    fun observeActive(): Flow<List<ExerciseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ExerciseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ExerciseEntity>)
}

@Dao
interface WorkoutSessionDao {
    @Query("SELECT * FROM workout_sessions WHERE logDate = :date AND deletedAt IS NULL ORDER BY startedAt DESC")
    fun observeForDate(date: String): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE deletedAt IS NULL ORDER BY startedAt DESC LIMIT 30")
    fun observeRecent(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    suspend fun getById(id: String): WorkoutSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<WorkoutSessionEntity>)
}

@Dao
interface DailySummaryCacheDao {
    @Query("SELECT * FROM daily_summary_cache WHERE date = :date LIMIT 1")
    fun observeForDate(date: String): Flow<DailySummaryCacheEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: DailySummaryCacheEntity)
}

@Dao
interface SyncCursorDao {
    @Query("SELECT * FROM sync_cursor WHERE profileId = :profileId LIMIT 1")
    fun observe(profileId: String): Flow<SyncCursorEntity?>

    @Query("SELECT * FROM sync_cursor WHERE profileId = :profileId LIMIT 1")
    suspend fun get(profileId: String): SyncCursorEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SyncCursorEntity)
}

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox WHERE status = 'pending' ORDER BY createdAt")
    suspend fun getPending(): List<OutboxEntity>

    @Query("SELECT COUNT(*) FROM outbox WHERE status = 'pending'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM outbox ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<OutboxEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: OutboxEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<OutboxEntity>)

    @Query("UPDATE outbox SET status = :status, lastError = :error WHERE mutationId = :mutationId")
    suspend fun updateStatus(mutationId: String, status: String, error: String? = null)

    @Query("DELETE FROM outbox WHERE mutationId = :mutationId")
    suspend fun delete(mutationId: String)

    @Query("DELETE FROM outbox WHERE entityType = :entityType AND entityId = :entityId")
    suspend fun deleteByEntity(entityType: String, entityId: String)
}

@Dao
interface ConflictDao {
    @Query("SELECT * FROM conflicts WHERE resolved = 0 ORDER BY detectedAt DESC")
    fun observeUnresolved(): Flow<List<ConflictEntity>>

    @Query("SELECT * FROM conflicts WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ConflictEntity?

    @Query("SELECT COUNT(*) FROM conflicts WHERE resolved = 0")
    fun observeUnresolvedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ConflictEntity)

    @Query("UPDATE conflicts SET resolved = 1 WHERE id = :id")
    suspend fun markResolved(id: Long)
}
