package com.example.domain.engine

import com.example.domain.model.FieldTeam
import com.example.domain.model.Injury
import com.example.domain.model.Patient
import com.example.domain.model.Triage
import com.example.domain.model.Vitals

data class TriageEvaluation(
    val triage: Triage,
    val rationale: List<String>,
)

data class IntakeValidationResult(
    val valid: Boolean,
    val errors: List<String> = emptyList(),
)

/**
 * Pure deterministic drill-oriented START/JumpSTART-style triage engine.
 * Requires zero connectivity and never calls AI or network services.
 */
object TriageEngine {

    fun evaluate(
        age: Int,
        ambulatory: Boolean,
        vitals: Vitals,
        injuries: List<Injury>,
    ): TriageEvaluation {
        val isChild = age < 8

        // Step 2: Ambulatory with RR > 0 and GCS >= 14 -> MINIMAL
        if (ambulatory && vitals.rr > 0 && vitals.gcs >= 14) {
            return TriageEvaluation(
                triage = Triage.MINIMAL,
                rationale = listOf("Ambulatory, follows commands"),
            )
        }

        // Step 3: Apneic -> EXPECTANT
        if (vitals.rr == 0) {
            return TriageEvaluation(
                triage = Triage.EXPECTANT,
                rationale = listOf("Apneic after airway repositioning"),
            )
        }

        // Step 4: GCS <= 3 and HR == 0 -> EXPECTANT
        if (vitals.gcs <= 3 && vitals.hr == 0) {
            return TriageEvaluation(
                triage = Triage.EXPECTANT,
                rationale = listOf("No pulse, unresponsive"),
            )
        }

        val reasons = mutableListOf<String>()

        // Step 5: Respiration abnormal
        if (isChild) {
            if (vitals.rr > 45) {
                reasons.add("Child abnormal respiration (RR ${vitals.rr} > 45)")
            } else if (vitals.rr < 15) {
                reasons.add("Child abnormal respiration (RR ${vitals.rr} < 15)")
            }
        } else {
            if (vitals.rr > 30) {
                reasons.add("Adult tachypnea (RR ${vitals.rr} > 30)")
            }
        }

        // Step 6: Perfusion compromised
        if (vitals.hr > 120) {
            reasons.add("Perfusion compromised (HR ${vitals.hr} > 120 bpm)")
        }
        if (vitals.sbp < 90) {
            reasons.add("Hypotension (SBP ${vitals.sbp} < 90 mmHg)")
        }
        if (vitals.spo2 < 90) {
            reasons.add("Severe hypoxia (SpO₂ ${vitals.spo2}% < 90%)")
        }

        // Step 7: Mental status altered
        if (vitals.gcs < 13) {
            reasons.add("Altered mental status (GCS ${vitals.gcs} < 13)")
        }

        // Step 8: Hemorrhage with SBP < 100
        if (Injury.HEMORRHAGE in injuries && vitals.sbp < 100) {
            reasons.add("Hemorrhage with SBP ${vitals.sbp} < 100 mmHg")
        }

        // Step 9: Inhalation injury with SpO2 < 94
        if (Injury.INHALATION in injuries && vitals.spo2 < 94) {
            reasons.add("Inhalation injury with SpO₂ ${vitals.spo2}% < 94%")
        }

        // Step 10: Any Immediate criterion applies
        if (reasons.isNotEmpty()) {
            return TriageEvaluation(
                triage = Triage.IMMEDIATE,
                rationale = reasons,
            )
        }

        // Step 11: Delayed
        return TriageEvaluation(
            triage = Triage.DELAYED,
            rationale = listOf("Breathing, perfusing, follows commands, non-ambulatory"),
        )
    }

    fun nextAvailableTag(teamName: String, existingPatients: List<Patient>): String {
        val prefix = FieldTeam.fromName(teamName).tagPrefix
        val usedNumbers = existingPatients
            .map { it.tag.uppercase() }
            .filter { it.startsWith("$prefix-") }
            .mapNotNull { it.removePrefix("$prefix-").toIntOrNull() }
            .toSet()

        var candidate = 1
        while (candidate in usedNumbers) {
            candidate++
        }
        return "$prefix-${candidate.toString().padStart(2, '0')}"
    }

    fun validateIntake(
        age: Int?,
        hr: Int?,
        sbp: Int?,
        dbp: Int?,
        spo2: Int?,
        rr: Int?,
        gcs: Int?,
        symptoms: String,
    ): IntakeValidationResult {
        val errors = mutableListOf<String>()
        if (age == null || age !in 0..130) errors.add("Age must be between 0 and 130.")
        if (hr == null || hr !in 0..300) errors.add("HR must be between 0 and 300 bpm.")
        if (sbp == null || sbp !in 0..300) errors.add("SBP must be between 0 and 300 mmHg.")
        if (dbp == null || dbp !in 0..200) errors.add("DBP must be between 0 and 200 mmHg.")
        if (spo2 == null || spo2 !in 0..100) errors.add("SpO₂ must be between 0 and 100%.")
        if (rr == null || rr !in 0..120) errors.add("RR must be between 0 and 120 /min.")
        if (gcs == null || gcs !in 3..15) errors.add("GCS must be between 3 and 15.")
        if (symptoms.length > 1000) errors.add("Symptoms note must be 1000 characters or fewer.")
        return IntakeValidationResult(errors.isEmpty(), errors)
    }

    fun parseCommaList(raw: String, maxItems: Int = 20): List<String> =
        raw.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(maxItems)
}
