package com.h34then.auracracker.ring.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "ring_device_cache")
data class RingDeviceCacheEntity(
    @PrimaryKey val id: String = "primary",
    val canonicalIdentity: String? = null,
    val firmwareVersion: String? = null,
    val apiVersion: String? = null,
    val lastKnownBatteryPercent: Int? = null,
    val lastKnownBatteryLabel: String? = null,
    val lastSuccessfulConnectionAt: String? = null,
    val credentialPresent: Boolean = false,
    val lastSeenAt: String? = null,
    val updatedAt: String,
)

@Dao
interface RingDeviceCacheDao {
    @Query("SELECT * FROM ring_device_cache WHERE id = :id LIMIT 1")
    suspend fun get(id: String = "primary"): RingDeviceCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RingDeviceCacheEntity)
}
