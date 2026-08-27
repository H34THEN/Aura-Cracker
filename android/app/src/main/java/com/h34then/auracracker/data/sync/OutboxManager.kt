package com.h34then.auracracker.data.sync

import com.h34then.auracracker.data.local.dao.OutboxDao
import com.h34then.auracracker.data.local.entity.OutboxEntity
import com.h34then.auracracker.util.JsonCodec
import java.time.Instant
import java.util.UUID

object OutboxStatus {
    const val PENDING = "pending"
    const val SENT = "sent"
    const val CONFLICT = "conflict"
    const val INVALID = "invalid"
    const val FAILED = "failed"
}

class OutboxManager(
    private val outboxDao: OutboxDao,
) {
    suspend fun enqueue(
        entityType: String,
        entityId: String,
        operation: String,
        baseRevision: Int?,
        payload: Map<String, Any?>,
    ): String {
        val mutationId = UUID.randomUUID().toString()
        outboxDao.insert(
            OutboxEntity(
                mutationId = mutationId,
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                baseRevision = baseRevision,
                payloadJson = JsonCodec.mapToJson(payload),
                createdAt = Instant.now().toString(),
                status = OutboxStatus.PENDING,
                lastError = null,
            ),
        )
        return mutationId
    }

    suspend fun getPending(): List<OutboxEntity> = outboxDao.getPending()

    suspend fun markSent(mutationId: String) {
        outboxDao.updateStatus(mutationId, OutboxStatus.SENT)
        outboxDao.delete(mutationId)
    }

    suspend fun markConflict(mutationId: String, message: String?) {
        outboxDao.updateStatus(mutationId, OutboxStatus.CONFLICT, message)
    }

    suspend fun markInvalid(mutationId: String, message: String?) {
        outboxDao.updateStatus(mutationId, OutboxStatus.INVALID, message)
    }

    suspend fun markFailed(mutationId: String, message: String?) {
        outboxDao.updateStatus(mutationId, OutboxStatus.FAILED, message)
    }
}
