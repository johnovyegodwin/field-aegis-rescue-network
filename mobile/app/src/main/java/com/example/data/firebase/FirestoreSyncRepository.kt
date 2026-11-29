package com.example.data.firebase

import android.content.Context
import com.example.R
import com.example.data.local.RemotePatientSnapshot
import com.example.domain.model.FieldTeam
import com.example.domain.model.Injury
import com.example.domain.model.Patient
import com.example.domain.model.Transport
import com.example.domain.model.Triage
import com.example.domain.model.Vitals
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

interface CloudSyncGateway {
    suspend fun uploadRecord(uid: String, patient: Patient, revision: String): Result<Unit>
    suspend fun downloadRecords(uid: String): Result<List<RemotePatientSnapshot>>
}

/**
 * Private owner-scoped Firestore repository using the provisioned named database ID.
 * Never self-authenticates; enforces authenticated ownership via requireUserId().
 */
class FirestoreSyncRepository(
    private val db: FirebaseFirestore,
) : CloudSyncGateway {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val COLLECTION_PATIENT_RECORDS = "patient_records"
        private const val PAGE_SIZE = 50L
    }

    private fun requireUserId(expectedUid: String): String {
        val currentUid = Firebase.auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || currentUid != expectedUid) {
            throw IllegalStateException("Authenticated Google session mismatch for Firestore sync.")
        }
        return currentUid
    }

    private fun recordDocId(uid: String, patientId: String): String {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(56)
        val safePatient = patientId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
        return "${safeUid}_$safePatient"
    }

    override suspend fun uploadRecord(
        uid: String,
        patient: Patient,
        revision: String,
    ): Result<Unit> {
        val docId = recordDocId(uid, patient.id)
        val path = "$COLLECTION_PATIENT_RECORDS/$docId"
        return try {
            val verifiedUid = requireUserId(uid)
            val docRef = db.collection(COLLECTION_PATIENT_RECORDS).document(docId)
            val existing = docRef.get().await()

            val vitalsMap = mapOf(
                "hr" to patient.vitals.hr.coerceIn(0, 300),
                "sbp" to patient.vitals.sbp.coerceIn(0, 300),
                "dbp" to patient.vitals.dbp.coerceIn(0, 200),
                "spo2" to patient.vitals.spo2.coerceIn(0, 100),
                "rr" to patient.vitals.rr.coerceIn(0, 120),
                "gcs" to patient.vitals.gcs.coerceIn(3, 15),
            )

            val mutableFields = mapOf<String, Any>(
                "tag" to patient.tag.take(16),
                "team" to FieldTeam.fromName(patient.team).displayName,
                "age" to patient.age.coerceIn(0, 130),
                "weightKg" to patient.weightKg.coerceIn(1.0, 300.0),
                "ambulatory" to patient.ambulatory,
                "vitals" to vitalsMap,
                "injuries" to patient.injuries.map { it.code }.take(6),
                "allergies" to patient.allergies.take(20),
                "meds" to patient.meds.take(20),
                "symptoms" to patient.symptoms.take(1000),
                "triage" to patient.triage.name,
                "transport" to patient.transport.name,
                "rationale" to patient.rationale.take(15),
                "patientCreatedAt" to patient.createdAt.coerceAtLeast(0L),
                "revision" to revision.take(64),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            if (existing.exists()) {
                docRef.update(mutableFields).await()
            } else {
                val createPayload = mutableMapOf<String, Any>(
                    "ownerId" to verifiedUid,
                    "patientId" to patient.id.take(64),
                    "createdAt" to FieldValue.serverTimestamp(),
                ).apply {
                    putAll(mutableFields)
                }
                docRef.set(createPayload).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun downloadRecords(uid: String): Result<List<RemotePatientSnapshot>> {
        val path = COLLECTION_PATIENT_RECORDS
        return try {
            val verifiedUid = requireUserId(uid)
            val results = mutableListOf<RemotePatientSnapshot>()
            var lastDoc: DocumentSnapshot? = null

            while (true) {
                var query = db.collection(COLLECTION_PATIENT_RECORDS)
                    .whereEqualTo("ownerId", verifiedUid)
                    .limit(PAGE_SIZE)
                if (lastDoc != null) {
                    query = query.startAfter(lastDoc)
                }
                val snapshot = query.get().await()
                if (snapshot.isEmpty) break

                for (doc in snapshot.documents) {
                    parseRemoteSnapshot(doc, verifiedUid)?.let { results.add(it) }
                }

                if (snapshot.size() < PAGE_SIZE) break
                lastDoc = snapshot.documents.last()
            }

            Result.success(results)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseRemoteSnapshot(
        doc: DocumentSnapshot,
        expectedUid: String,
    ): RemotePatientSnapshot? {
        val data = doc.getData(DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: return null
        val ownerId = data["ownerId"] as? String ?: return null
        if (ownerId != expectedUid) return null

        val patientId = (data["patientId"] as? String)?.trim().orEmpty()
        val tag = (data["tag"] as? String)?.trim().orEmpty()
        if (patientId.isEmpty() || tag.isEmpty()) return null

        val vitalsMap = data["vitals"] as? Map<String, Any?> ?: return null
        val vitals = Vitals(
            hr = (vitalsMap["hr"] as? Number)?.toInt() ?: return null,
            sbp = (vitalsMap["sbp"] as? Number)?.toInt() ?: return null,
            dbp = (vitalsMap["dbp"] as? Number)?.toInt() ?: return null,
            spo2 = (vitalsMap["spo2"] as? Number)?.toInt() ?: return null,
            rr = (vitalsMap["rr"] as? Number)?.toInt() ?: return null,
            gcs = (vitalsMap["gcs"] as? Number)?.toInt() ?: return null,
        )

        val age = (data["age"] as? Number)?.toInt() ?: return null
        val weightKg = (data["weightKg"] as? Number)?.toDouble() ?: return null
        val ambulatory = data["ambulatory"] as? Boolean ?: false
        val team = FieldTeam.fromName(data["team"] as? String).displayName

        val injuries = (data["injuries"] as? List<*>)
            ?.mapNotNull { Injury.fromCode(it as? String) }
            .orEmpty()
        val allergies = (data["allergies"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
            .orEmpty()
        val meds = (data["meds"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
            .orEmpty()
        val rationale = (data["rationale"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotEmpty) }
            .orEmpty()

        val symptoms = (data["symptoms"] as? String).orEmpty().take(1000)
        val triage = Triage.fromRaw(data["triage"] as? String)
        val transport = Transport.fromRaw(data["transport"] as? String)
        val patientCreatedAt = (data["patientCreatedAt"] as? Number)?.toLong() ?: 0L
        val revision = (data["revision"] as? String)?.takeIf { it.isNotBlank() } ?: "cloud-synced"
        val updatedTs = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updatedAt = updatedTs?.toDate()?.time ?: System.currentTimeMillis()

        val patient = Patient(
            id = patientId,
            tag = tag,
            team = team,
            age = age.coerceIn(0, 130),
            weightKg = weightKg.coerceIn(1.0, 300.0),
            ambulatory = ambulatory,
            vitals = vitals,
            injuries = injuries,
            allergies = allergies,
            meds = meds,
            symptoms = symptoms,
            triage = triage,
            transport = transport,
            createdAt = patientCreatedAt,
            rationale = rationale,
        )
        return RemotePatientSnapshot(patient = patient, revision = revision, updatedAt = updatedAt)
    }
}
