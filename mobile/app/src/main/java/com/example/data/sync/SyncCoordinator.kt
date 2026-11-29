package com.example.data.sync

import com.example.data.firebase.CloudSyncGateway
import com.example.data.local.LocalPatientRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import java.util.concurrent.atomic.AtomicLong

sealed interface SyncOutcome {
    data class Synced(val uploadedCount: Int, val downloadedCount: Int) : SyncOutcome
    data class PartialFailure(val uploadedCount: Int, val remainingPending: Int, val reason: String) : SyncOutcome
    data class Unavailable(val reason: String) : SyncOutcome
    data object Skipped : SyncOutcome
}

/**
 * Revision-aware, concurrency-safe cloud synchronization coordinator.
 * Guarantees:
 * - No concurrent sync loops (Mutex tryLock)
 * - Outbox rows are cleared ONLY after cloud acknowledges the exact revision
 * - Failed cloud writes leave pending rows intact for retry
 * - Stale completions after account switch / sign-out are discarded via scopeGeneration
 */
class SyncCoordinator(
    private val localRepository: LocalPatientRepository,
    private val cloudGateway: CloudSyncGateway,
) {
    private val syncMutex = Mutex()
    private val activeGeneration = AtomicLong(0L)

    fun invalidateActiveScope(): Long = activeGeneration.incrementAndGet()

    suspend fun synchronize(
        uid: String,
        expectedGeneration: Long = activeGeneration.get(),
    ): SyncOutcome {
        if (uid.isBlank() || uid == LocalPatientRepository.GUEST_SCOPE) {
            return SyncOutcome.Skipped
        }
        if (!syncMutex.tryLock()) {
            return SyncOutcome.Skipped
        }
        try {
            if (activeGeneration.get() != expectedGeneration) return SyncOutcome.Skipped

            val pending = localRepository.getPendingOutbox(uid)
            var uploadedCount = 0
            var firstFailureReason: String? = null

            for (record in pending) {
                if (activeGeneration.get() != expectedGeneration) return SyncOutcome.Skipped
                val uploadResult = cloudGateway.uploadRecord(uid, record.patient, record.revision)
                if (activeGeneration.get() != expectedGeneration) return SyncOutcome.Skipped

                if (uploadResult.isSuccess) {
                    localRepository.acknowledgeSynced(uid, record.patient.id, record.revision)
                    uploadedCount++
                } else if (firstFailureReason == null) {
                    firstFailureReason = uploadResult.exceptionOrNull()?.localizedMessage
                        ?: "Cloud write failed"
                }
            }

            if (activeGeneration.get() != expectedGeneration) return SyncOutcome.Skipped

            val downloadResult = cloudGateway.downloadRecords(uid)
            if (activeGeneration.get() != expectedGeneration) return SyncOutcome.Skipped

            val downloadedCount = if (downloadResult.isSuccess) {
                val remote = downloadResult.getOrDefault(emptyList())
                localRepository.applyCloudRecords(uid, remote)
                remote.size
            } else {
                if (firstFailureReason == null) {
                    firstFailureReason = downloadResult.exceptionOrNull()?.localizedMessage
                        ?: "Cloud read failed"
                }
                0
            }

            val remainingPending = localRepository.getPendingOutbox(uid).size
            return if (firstFailureReason != null) {
                if (remainingPending > 0) {
                    SyncOutcome.PartialFailure(
                        uploadedCount = uploadedCount,
                        remainingPending = remainingPending,
                        reason = firstFailureReason,
                    )
                } else {
                    SyncOutcome.Unavailable(firstFailureReason)
                }
            } else {
                SyncOutcome.Synced(uploadedCount = uploadedCount, downloadedCount = downloadedCount)
            }
        } catch (e: CancellationException) {
            throw e
        } finally {
            syncMutex.unlock()
        }
    }
}
