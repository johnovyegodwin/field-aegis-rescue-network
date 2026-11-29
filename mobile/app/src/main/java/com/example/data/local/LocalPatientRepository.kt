package com.example.data.local

import androidx.room.withTransaction
import com.example.domain.data.ScenarioData
import com.example.domain.model.Patient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

data class PendingOutboxRecord(
    val scope: String,
    val patient: Patient,
    val revision: String,
    val updatedAt: Long,
)

data class RemotePatientSnapshot(
    val patient: Patient,
    val revision: String,
    val updatedAt: Long,
)

/**
 * Offline-first Room repository managing account-scoped patient caches,
 * bundled drill merging, explicit guest import, and revision-aware outbox acknowledgments.
 */
class LocalPatientRepository(
    private val database: AegisDatabase,
) {
    companion object {
        const val GUEST_SCOPE = "guest"
    }

    private val dao: PatientCacheDao = database.patientCacheDao()

    fun observeMergedPatients(scope: String): Flow<List<Patient>> =
        dao.observeByScope(scope).map { rows -> mergeWithScenario(rows) }

    fun observePendingCount(scope: String): Flow<Int> =
        dao.observePendingCount(scope)

    fun observeStoredRecordCount(scope: String): Flow<Int> =
        dao.observeRecordCount(scope)

    suspend fun getMergedPatients(scope: String): List<Patient> =
        mergeWithScenario(dao.getByScope(scope))

    /**
     * Saves a patient locally inside a SQLite transaction before any cloud operation.
     * Returns the newly generated revision token.
     */
    suspend fun savePatientLocally(
        scope: String,
        patient: Patient,
        nowMs: Long = System.currentTimeMillis(),
    ): String {
        val revision = "rev-${UUID.randomUUID()}"
        val entity = PatientCacheEntity(
            scope = scope,
            patientId = patient.id,
            payloadJson = PatientJsonCodec.encode(patient),
            revision = revision,
            pending = true,
            updatedAt = nowMs,
        )
        database.withTransaction {
            dao.upsert(entity)
        }
        return revision
    }

    suspend fun getPendingOutbox(scope: String): List<PendingOutboxRecord> =
        dao.getPendingByScope(scope).mapNotNull { row ->
            val patient = PatientJsonCodec.decodeOrNull(row.payloadJson) ?: return@mapNotNull null
            PendingOutboxRecord(
                scope = row.scope,
                patient = patient,
                revision = row.revision,
                updatedAt = row.updatedAt,
            )
        }

    /**
     * Marks an outbox row synced ONLY if its current revision matches the confirmed cloud revision.
     */
    suspend fun acknowledgeSynced(scope: String, patientId: String, revision: String): Boolean {
        var updated = 0
        database.withTransaction {
            updated = dao.acknowledgeRevision(scope, patientId, revision)
        }
        return updated > 0
    }

    /**
     * Explicit user-approved migration of local guest records into the signed-in account scope.
     * Never called automatically on sign-in.
     */
    suspend fun importGuestRecordsToAccount(
        accountUid: String,
        nowMs: Long = System.currentTimeMillis(),
    ): Int {
        require(accountUid.isNotBlank() && accountUid != GUEST_SCOPE) {
            "Account UID must be a valid authenticated user ID."
        }
        var importedCount = 0
        database.withTransaction {
            val guestRows = dao.getByScope(GUEST_SCOPE)
            val validEntities = guestRows.mapNotNull { row ->
                val parsed = PatientJsonCodec.decodeOrNull(row.payloadJson) ?: return@mapNotNull null
                PatientCacheEntity(
                    scope = accountUid,
                    patientId = parsed.id,
                    payloadJson = PatientJsonCodec.encode(parsed),
                    revision = "rev-${UUID.randomUUID()}",
                    pending = true,
                    updatedAt = nowMs,
                )
            }
            if (validEntities.isNotEmpty()) {
                dao.upsertAll(validEntities)
            }
            dao.deleteByScope(GUEST_SCOPE)
            importedCount = validEntities.size
        }
        return importedCount
    }

    /**
     * Refreshes local cache from downloaded cloud records without overwriting locally pending edits.
     */
    suspend fun applyCloudRecords(
        accountUid: String,
        remoteRecords: List<RemotePatientSnapshot>,
    ) {
        if (remoteRecords.isEmpty()) return
        database.withTransaction {
            val existingPendingIds = dao.getPendingByScope(accountUid)
                .map { it.patientId }
                .toSet()

            val toStore = remoteRecords
                .filter { it.patient.id !in existingPendingIds }
                .map { remote ->
                    PatientCacheEntity(
                        scope = accountUid,
                        patientId = remote.patient.id,
                        payloadJson = PatientJsonCodec.encode(remote.patient),
                        revision = remote.revision,
                        pending = false,
                        updatedAt = remote.updatedAt,
                    )
                }

            if (toStore.isNotEmpty()) {
                dao.upsertAll(toStore)
            }
        }
    }

    fun mergeWithScenario(rows: List<PatientCacheEntity>): List<Patient> {
        val byId = LinkedHashMap<String, Patient>()
        for (drillPatient in ScenarioData.bundledPatients) {
            byId[drillPatient.id] = drillPatient
        }
        for (row in rows) {
            val decoded = PatientJsonCodec.decodeOrNull(row.payloadJson) ?: continue
            byId[decoded.id] = decoded
        }
        return byId.values.sortedBy { it.createdAt }
    }
}
