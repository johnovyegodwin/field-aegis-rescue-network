package com.example.domain.engine

import com.example.domain.model.Injury
import com.example.domain.model.Patient

enum class AlertSeverity {
    CRITICAL,
    WARNING,
}

data class ClinicalAlert(
    val severity: AlertSeverity,
    val title: String,
    val message: String,
)

/**
 * Pure deterministic allergy, anticoagulant, and medication contraindication engine.
 */
object ContraindicationEngine {

    fun evaluate(patient: Patient): List<ClinicalAlert> {
        val alerts = mutableListOf<ClinicalAlert>()

        // Allergy rules
        for (rawAllergy in patient.allergies) {
            val trimmed = rawAllergy.trim()
            if (trimmed.isEmpty()) continue
            val lower = trimmed.lowercase()

            when {
                lower.contains("penicillin") || lower.contains("amoxicillin") -> {
                    alerts.add(
                        ClinicalAlert(
                            severity = AlertSeverity.CRITICAL,
                            title = "Penicillin / Amoxicillin Allergy",
                            message = "Avoid amoxicillin/ampicillin; caution cephalosporins.",
                        )
                    )
                }
                lower.contains("morphine") || lower.contains("opioid") || lower.contains("codeine") -> {
                    alerts.add(
                        ClinicalAlert(
                            severity = AlertSeverity.CRITICAL,
                            title = "Morphine / Opioid Allergy",
                            message = "Use ketamine or fentanyl with monitoring.",
                        )
                    )
                }
                lower.contains("latex") -> {
                    alerts.add(
                        ClinicalAlert(
                            severity = AlertSeverity.WARNING,
                            title = "Latex Allergy",
                            message = "Use nitrile gloves / latex-free kit.",
                        )
                    )
                }
                lower.contains("sulfa") -> {
                    alerts.add(
                        ClinicalAlert(
                            severity = AlertSeverity.WARNING,
                            title = "Sulfa Allergy",
                            message = "Avoid sulfonamide antibiotics.",
                        )
                    )
                }
                else -> {
                    alerts.add(
                        ClinicalAlert(
                            severity = AlertSeverity.WARNING,
                            title = "Reported Allergy: $trimmed",
                            message = "Confirm reaction history and verify medications against $trimmed.",
                        )
                    )
                }
            }
        }

        val medsLower = patient.meds.map { it.trim().lowercase() }.filter { it.isNotEmpty() }

        // Anticoagulant rule: warfarin / apixaban / rivaroxaban
        val hasAnticoagulant = medsLower.any {
            it.contains("warfarin") || it.contains("apixaban") || it.contains("rivaroxaban")
        }
        if (hasAnticoagulant) {
            alerts.add(
                ClinicalAlert(
                    severity = AlertSeverity.CRITICAL,
                    title = "Anticoagulated Patient",
                    message = "Expect severe bleeding; prioritize TXA and direct pressure.",
                )
            )
        }

        // Morphine vitals guard: SBP < 90 else RR < 12
        if (patient.vitals.sbp < 90) {
            alerts.add(
                ClinicalAlert(
                    severity = AlertSeverity.WARNING,
                    title = "Morphine Contraindication (Hypotension)",
                    message = "SBP ${patient.vitals.sbp} < 90 mmHg — avoid morphine due to hypotension risk.",
                )
            )
        } else if (patient.vitals.rr < 12) {
            alerts.add(
                ClinicalAlert(
                    severity = AlertSeverity.WARNING,
                    title = "Morphine Contraindication (Respiratory)",
                    message = "RR ${patient.vitals.rr} < 12 /min — avoid morphine due to respiratory depression risk.",
                )
            )
        }

        // Ketamine guard: SBP > 180
        if (patient.vitals.sbp > 180) {
            alerts.add(
                ClinicalAlert(
                    severity = AlertSeverity.WARNING,
                    title = "Ketamine Caution (Hypertension)",
                    message = "SBP ${patient.vitals.sbp} > 180 mmHg — caution ketamine due to severe hypertension.",
                )
            )
        }

        // TXA + estrogen / contraceptive
        val hasEstrogenOrContraceptive = medsLower.any {
            it.contains("estrogen") || it.contains("contraceptive")
        }
        if (hasEstrogenOrContraceptive) {
            alerts.add(
                ClinicalAlert(
                    severity = AlertSeverity.WARNING,
                    title = "TXA Thrombosis Caution",
                    message = "Patient takes estrogen/contraceptive medication — evaluate thrombosis risk before TXA.",
                )
            )
        }

        // Ibuprofen / NSAIDs with hemorrhage or warfarin / apixaban / clopidogrel
        val hasNsaidBleedingRisk = Injury.HEMORRHAGE in patient.injuries || medsLower.any {
            it.contains("warfarin") || it.contains("apixaban") || it.contains("clopidogrel")
        }
        if (hasNsaidBleedingRisk) {
            alerts.add(
                ClinicalAlert(
                    severity = AlertSeverity.WARNING,
                    title = "Avoid Ibuprofen / NSAIDs",
                    message = "Active hemorrhage or antithrombotic therapy increases severe bleeding risk.",
                )
            )
        }

        // Succinylcholine with burns
        if (Injury.BURNS in patient.injuries) {
            alerts.add(
                ClinicalAlert(
                    severity = AlertSeverity.WARNING,
                    title = "Avoid Succinylcholine (Burns)",
                    message = "Burn injury carries hyperkalemia risk after 24 hours; prefer rocuronium if RSI indicated.",
                )
            )
        }

        return alerts
    }
}
