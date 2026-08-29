package com.h34then.auracracker.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object AuraMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS ring_device_cache (
                    id TEXT NOT NULL PRIMARY KEY,
                    canonicalIdentity TEXT,
                    firmwareVersion TEXT,
                    apiVersion TEXT,
                    lastKnownBatteryPercent INTEGER,
                    lastKnownBatteryLabel TEXT,
                    lastSuccessfulConnectionAt TEXT,
                    credentialPresent INTEGER NOT NULL,
                    lastSeenAt TEXT,
                    updatedAt TEXT NOT NULL
                )
                """.trimIndent(),
            )
        }
    }
}
