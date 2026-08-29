package com.h34then.auracracker.data.sync

import android.util.Log
import com.h34then.auracracker.data.local.AuraDatabase
import com.h34then.auracracker.data.local.entity.ProfileEntity
import com.h34then.auracracker.data.local.entity.SyncCursorEntity
import com.h34then.auracracker.data.remote.AuraApiService
import com.h34then.auracracker.data.remote.SyncMutationPush
import com.h34then.auracracker.data.remote.SyncPullRequest
import com.h34then.auracracker.data.remote.SyncPushRequest
import com.h34then.auracracker.util.JsonCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate

class SyncCoordinator(
    private val db: AuraDatabase,
    private val apiProvider: () -> AuraApiService?,
    private val outboxManager: OutboxManager,
    private val changeApplier: ChangeApplier,
    private val conflictResolver: ConflictResolver,
) {
    private val _syncState = MutableStateFlow(SyncState.IDLE)
    val syncState: StateFlow<String> = _syncState.asStateFlow()

    suspend fun fullSync(
        today: LocalDate = LocalDate.now(),
        forcePullFromStart: Boolean = false,
    ): Result<Unit> = runCatching {
        val api = apiProvider() ?: error("API not configured")
        _syncState.value = SyncState.PUSHING
        Log.i(TAG, "fullSync: pushing outbox")
        pushOutbox(api)
        _syncState.value = SyncState.PULLING
        val bootstrap = api.bootstrap()
        db.profileDao().upsert(
            ProfileEntity(
                id = bootstrap.profileId,
                displayName = bootstrap.profileDisplayName,
                serverUrl = "",
                updatedAt = Instant.now().toString(),
            ),
        )
        val stored = db.syncCursorDao().get(bootstrap.profileId)
        val startCursor = if (forcePullFromStart) {
            0L
        } else {
            CursorRules.initialPullCursor(stored?.cursor, bootstrap.cursor)
        }
        val newCursor = pullChanges(bootstrap.profileId, startCursor, api)
        refreshDailySummary(api, bootstrap.profileId, today)
        db.syncCursorDao().upsert(
            SyncCursorEntity(
                profileId = bootstrap.profileId,
                cursor = newCursor,
                lastSyncAt = Instant.now().toString(),
                lastSyncStatus = SyncState.SUCCESS,
            ),
        )
        _syncState.value = SyncState.SUCCESS
    }.onFailure {
        _syncState.value = SyncState.ERROR
    }

    suspend fun pushOutbox(api: AuraApiService = apiProvider() ?: error("API not configured")) {
        val pending = outboxManager.getPending()
        Log.i(TAG, "pushOutbox: pending=${pending.size}")
        if (pending.isEmpty()) return
        val mutations = pending.map { row ->
            SyncMutationPush(
                mutationId = row.mutationId,
                entityType = row.entityType,
                entityId = row.entityId,
                operation = row.operation,
                baseRevision = row.baseRevision,
                payload = JsonCodec.mapFromJson(row.payloadJson),
            )
        }
        Log.i(TAG, "pushOutbox: POST /api/v1/sync/push mutations=${mutations.size}")
        val response = api.push(SyncPushRequest(mutations))
        Log.i(TAG, "pushOutbox: push complete results=${response.results.size}")
        for (result in response.results) {
            when (result.status) {
                "applied", "duplicate" -> outboxManager.markSent(result.mutationId)
                "conflict" -> {
                    val row = pending.first { it.mutationId == result.mutationId }
                    val localPayload = JsonCodec.mapFromJson(row.payloadJson)
                    val profileId = db.profileDao().getProfile()?.id
                    if (profileId != null) {
                        val cursor = db.syncCursorDao().get(profileId)?.cursor ?: 0L
                        pullChanges(profileId, cursor, api)
                    }
                    val serverPayload = conflictResolver.fetchServerPayload(row.entityType, row.entityId)
                    changeApplier.recordConflict(
                        entityType = row.entityType,
                        entityId = row.entityId,
                        localPayload = localPayload,
                        serverPayload = serverPayload,
                    )
                    outboxManager.markConflict(result.mutationId, result.message)
                }
                "invalid" -> outboxManager.markInvalid(result.mutationId, result.message)
                else -> outboxManager.markFailed(result.mutationId, result.message)
            }
        }
    }

    suspend fun pullChanges(
        profileId: String,
        startCursor: Long,
        api: AuraApiService = apiProvider() ?: error("API not configured"),
    ): Long {
        var cursor = startCursor
        var hasMore = true
        val limit = 100
        while (hasMore) {
            val response = api.pull(SyncPullRequest(cursor = cursor, limit = limit))
            for (change in response.changes) {
                changeApplier.apply(change)
            }
            cursor = CursorRules.advanceCursor(cursor, response.cursor)
            hasMore = CursorRules.shouldContinuePull(response.hasMore, response.changes.size, limit)
            if (response.changes.isEmpty()) break
        }
        db.syncCursorDao().upsert(
            SyncCursorEntity(
                profileId = profileId,
                cursor = cursor,
                lastSyncAt = Instant.now().toString(),
                lastSyncStatus = SyncState.SUCCESS,
            ),
        )
        return cursor
    }

    suspend fun refreshDailySummary(
        api: AuraApiService,
        profileId: String,
        day: LocalDate,
    ) {
        val summary = api.dailySummary(day.toString())
        changeApplier.cacheDailySummary(
            date = day.toString(),
            profileId = profileId,
            summaryJson = JsonCodec.toJson(summary),
        )
    }

    companion object {
        private const val TAG = "AuraSync"
    }
}
