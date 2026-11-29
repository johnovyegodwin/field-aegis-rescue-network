package com.example.domain.engine

import com.example.domain.model.FieldTeam
import com.example.domain.model.Injury
import com.example.domain.model.Patient
import com.example.domain.model.Triage
import kotlin.math.max

data class Hospital(
    val id: String,
    val name: String,
    val traumaLevel: Int,
    val bedsFree: Int,
    val icuFree: Int,
    val burnUnit: Boolean,
    val groundMinutes: Int,
    val airMinutes: Int,
    val pediatricSpecialist: Boolean = false,
)

enum class EvacModality(val label: String) {
    AIR("AIR"),
    GROUND("GROUND"),
}

data class TransportQueueEntry(
    val patientId: String,
    val tag: String,
    val age: Int,
    val triage: Triage,
    val score: Int,
    val destinationName: String,
    val modality: EvacModality,
    val etaMinutes: Int?,
)

data class HospitalAllocation(
    val hospital: Hospital,
    val assignedCount: Int,
    val assignedTags: List<String>,
)

data class RegionalSynthesis(
    val triageCounts: Map<Triage, Int>,
    val teamCounts: Map<String, Int>,
    val allocations: List<HospitalAllocation>,
    val transportQueue: List<TransportQueueEntry>,
    val totalCasualties: Int,
)

/**
 * Pure deterministic regional command hospital allocator, priority queue, and local SITREP engine.
 */
object RegionalEngine {

    val referenceHospitals: List<Hospital> = listOf(
        Hospital(
            id = "st_mercy",
            name = "St. Mercy Level I Trauma",
            traumaLevel = 1,
            bedsFree = 6,
            icuFree = 2,
            burnUnit = true,
            groundMinutes = 42,
            airMinutes = 14,
            pediatricSpecialist = false,
        ),
        Hospital(
            id = "ridgeview",
            name = "Ridgeview Regional",
            traumaLevel = 2,
            bedsFree = 14,
            icuFree = 4,
            burnUnit = false,
            groundMinutes = 25,
            airMinutes = 10,
            pediatricSpecialist = false,
        ),
        Hospital(
            id = "valley_community",
            name = "Valley Community",
            traumaLevel = 3,
            bedsFree = 22,
            icuFree = 1,
            burnUnit = false,
            groundMinutes = 12,
            airMinutes = 6,
            pediatricSpecialist = false,
        ),
        Hospital(
            id = "northgate_childrens",
            name = "Northgate Children's",
            traumaLevel = 1,
            bedsFree = 5,
            icuFree = 3,
            burnUnit = true,
            groundMinutes = 55,
            airMinutes = 18,
            pediatricSpecialist = true,
        ),
    )

    fun priorityScore(patient: Patient): Int {
        val v = patient.vitals
        return patient.triage.severityWeight * 100 +
            (15 - v.gcs) * 4 +
            max(0, 95 - v.spo2) * 2 +
            max(0, 100 - v.sbp)
    }

    fun synthesize(
        patients: List<Patient>,
        hospitals: List<Hospital> = referenceHospitals,
    ): RegionalSynthesis {
        val triageCounts = Triage.entries.associateWith { category ->
            patients.count { it.triage == category }
        }
        val teamCounts = FieldTeam.entries.associate { team ->
            team.displayName to patients.count { it.team.equals(team.displayName, ignoreCase = true) }
        }

        val queued = patients
            .filter { it.triage == Triage.IMMEDIATE || it.triage == Triage.DELAYED }
            .sortedWith(
                compareByDescending<Patient> { priorityScore(it) }
                    .thenBy { it.tag }
            )

        val assignedByHospital = hospitals.associate { it.id to mutableListOf<String>() }
        val transportQueue = mutableListOf<TransportQueueEntry>()

        for (patient in queued) {
            val score = priorityScore(patient)
            val available = hospitals.filter { h ->
                (assignedByHospital[h.id]?.size ?: 0) < h.bedsFree
            }

            if (available.isEmpty()) {
                transportQueue.add(
                    TransportQueueEntry(
                        patientId = patient.id,
                        tag = patient.tag,
                        age = patient.age,
                        triage = patient.triage,
                        score = score,
                        destinationName = "HOLDING — CAPACITY FULL",
                        modality = if (patient.triage == Triage.IMMEDIATE && score > 340) EvacModality.AIR else EvacModality.GROUND,
                        etaMinutes = null,
                    )
                )
                continue
            }

            val requiresBurn = patient.triage == Triage.IMMEDIATE && Injury.BURNS in patient.injuries
            val burnCandidates = if (requiresBurn) {
                available.filter { it.burnUnit }.ifEmpty { available }
            } else {
                available
            }

            val isPediatric = patient.age < 16
            val chosen = burnCandidates.minWith(
                compareBy<Hospital>(
                    // Lower trauma level first for Immediate casualties
                    { h -> if (patient.triage == Triage.IMMEDIATE) h.traumaLevel else 0 },
                    // Prefer Northgate Children's for under-16; avoid crowding pediatric beds with adults when adult equivalent exists
                    { h ->
                        if (isPediatric) {
                            if (h.pediatricSpecialist) 0 else 1
                        } else {
                            if (h.pediatricSpecialist) 1 else 0
                        }
                    },
                    // Final tie-breaker: ground transport minutes
                    { h -> h.groundMinutes },
                )
            )

            assignedByHospital[chosen.id]?.add(patient.tag)

            val modality = if (
                patient.triage == Triage.IMMEDIATE &&
                chosen.groundMinutes > 20 &&
                score > 340
            ) {
                EvacModality.AIR
            } else {
                EvacModality.GROUND
            }

            transportQueue.add(
                TransportQueueEntry(
                    patientId = patient.id,
                    tag = patient.tag,
                    age = patient.age,
                    triage = patient.triage,
                    score = score,
                    destinationName = chosen.name,
                    modality = modality,
                    etaMinutes = if (modality == EvacModality.AIR) chosen.airMinutes else chosen.groundMinutes,
                )
            )
        }

        val allocations = hospitals.map { h ->
            val tags = assignedByHospital[h.id]?.toList().orEmpty()
            HospitalAllocation(
                hospital = h,
                assignedCount = tags.size,
                assignedTags = tags,
            )
        }

        return RegionalSynthesis(
            triageCounts = triageCounts,
            teamCounts = teamCounts,
            allocations = allocations,
            transportQueue = transportQueue,
            totalCasualties = patients.size,
        )
    }

    fun generateLocalSitrep(synthesis: RegionalSynthesis): String {
        val activeTeams = synthesis.teamCounts.count { it.value > 0 }
        val red = synthesis.triageCounts[Triage.IMMEDIATE] ?: 0
        val yellow = synthesis.triageCounts[Triage.DELAYED] ?: 0
        val green = synthesis.triageCounts[Triage.MINIMAL] ?: 0
        val black = synthesis.triageCounts[Triage.EXPECTANT] ?: 0

        val airCount = synthesis.transportQueue.count { it.modality == EvacModality.AIR }
        val groundCount = synthesis.transportQueue.count { it.modality == EvacModality.GROUND }

        val hospitalLoadSummary = synthesis.allocations.joinToString("; ") { alloc ->
            "${alloc.hospital.name}: ${alloc.assignedCount}/${alloc.hospital.bedsFree} beds"
        }

        return buildString {
            appendLine("1. Situation: ${synthesis.totalCasualties} total casualties logged across $activeTeams active field teams (Operation Faultline · Sector 4).")
            appendLine("2. Triage: Red (Immediate) $red · Yellow (Delayed) $yellow · Green (Minimal) $green · Black (Expectant) $black.")
            appendLine("3. Transport: ${synthesis.transportQueue.size} queued for evacuation ($airCount AIR, $groundCount GROUND).")
            appendLine("4. Hospital load: $hospitalLoadSummary.")
            append("5. Requests: Dispatch additional ALS transport units for $red Red casualty backlog and expedite burn resuscitation supplies to St. Mercy Level I Trauma.")
        }
    }

    fun generateLocalBedsideFallback(patient: Patient, alerts: List<ClinicalAlert>): String {
        val topRationale = patient.rationale.joinToString("; ")
        val alertLine = if (alerts.isEmpty()) {
            "No deterministic allergy or medication contraindications triggered; re-verify allergies and local protocol."
        } else {
            alerts.take(2).joinToString(" | ") { "${it.severity.name}: ${it.title} — ${it.message}" }
        }
        return buildString {
            appendLine("• Triage ${patient.triage.label} (${patient.tag}, ${patient.age}y, ${patient.weightKg.toInt()} kg): $topRationale.")
            appendLine("• Immediate action: Reassess ABCs, oxygen/hemorrhage control per ${patient.vitals.spo2}% SpO₂ and ${patient.vitals.sbp}/${patient.vitals.dbp} BP; prepare ${patient.transport.label} disposition.")
            append("• Safety & protocol: $alertLine Follow local medical protocol and confirm contraindications before administration.")
        }
    }
}
