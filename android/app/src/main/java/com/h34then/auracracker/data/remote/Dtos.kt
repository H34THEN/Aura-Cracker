package com.h34then.auracracker.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class HealthResponse(
    val status: String,
    val mode: String? = null,
    @Json(name = "auth_required") val authRequired: Boolean? = null,
)

@JsonClass(generateAdapter = true)
data class SyncBootstrapResponse(
    @Json(name = "profile_id") val profileId: String,
    @Json(name = "profile_display_name") val profileDisplayName: String,
    val cursor: Long,
    @Json(name = "entity_types") val entityTypes: List<String>,
    @Json(name = "aggregate_entity_types") val aggregateEntityTypes: List<String>,
)

@JsonClass(generateAdapter = true)
data class SyncChangeItem(
    val sequence: Long,
    @Json(name = "entity_type") val entityType: String,
    @Json(name = "entity_id") val entityId: String,
    val operation: String,
    val revision: Int,
    @Json(name = "changed_at") val changedAt: String,
    val payload: Map<String, Any?>,
)

@JsonClass(generateAdapter = true)
data class SyncPullRequest(
    val cursor: Long = 0,
    val limit: Int = 100,
)

@JsonClass(generateAdapter = true)
data class SyncPullResponse(
    val changes: List<SyncChangeItem>,
    val cursor: Long,
    @Json(name = "has_more") val hasMore: Boolean,
)

@JsonClass(generateAdapter = true)
data class SyncMutationPush(
    @Json(name = "mutation_id") val mutationId: String,
    @Json(name = "entity_type") val entityType: String,
    @Json(name = "entity_id") val entityId: String,
    val operation: String,
    @Json(name = "base_revision") val baseRevision: Int? = null,
    val payload: Map<String, Any?> = emptyMap(),
)

@JsonClass(generateAdapter = true)
data class SyncPushRequest(
    val mutations: List<SyncMutationPush>,
)

@JsonClass(generateAdapter = true)
data class SyncMutationResult(
    @Json(name = "mutation_id") val mutationId: String,
    val status: String,
    @Json(name = "server_revision") val serverRevision: Int? = null,
    @Json(name = "sync_sequence") val syncSequence: Long? = null,
    val message: String? = null,
)

@JsonClass(generateAdapter = true)
data class SyncPushResponse(
    val results: List<SyncMutationResult>,
    val cursor: Long,
)

@JsonClass(generateAdapter = true)
data class SyncStatusResponse(
    val cursor: Long,
    @Json(name = "pending_changes_estimate") val pendingChangesEstimate: Int,
)

@JsonClass(generateAdapter = true)
data class DailySummaryResponse(
    val date: String,
    @Json(name = "profile_id") val profileId: String,
    val oura: Map<String, Any?>? = null,
    val habits: List<Map<String, Any?>> = emptyList(),
    val nutrition: Map<String, Any?> = emptyMap(),
    val fasting: Map<String, Any?>? = null,
    val weight: Map<String, Any?>? = null,
    val workouts: List<Map<String, Any?>> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ProfileResponse(
    val id: String,
    @Json(name = "display_name") val displayName: String,
)
