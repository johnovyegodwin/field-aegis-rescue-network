package com.example.domain.engine

import java.util.Locale
import kotlin.math.max
import kotlin.math.min

data class PediatricDose(
    val medication: String,
    val ruleLabel: String,
    val maxLabel: String,
    val calculatedAmount: Double,
    val unit: String,
    val formattedDose: String,
    val cappedAtMax: Boolean,
)

/**
 * Pure deterministic APLS / Broselow-style weight estimation and weight-based dose calculator.
 * All calculations occur strictly on-device.
 */
object PediatricEngine {

    /**
     * Standard intake/calculator weight estimation:
     * - Age < 1: 6 kg
     * - Age 1..10: (age + 4) * 2 kg
     * - Age > 10: min(70, 3 * age + 7) kg
     */
    fun estimateWeightKg(age: Int): Double = when {
        age < 1 -> 6.0
        age <= 10 -> ((age + 4) * 2).toDouble()
        else -> min(70.0, (3 * age + 7).toDouble())
    }

    /**
     * Operation Faultline bundled drill weight rule:
     * (age + 4) * 2 under age 12, and 75 kg otherwise.
     */
    fun drillWeightKg(age: Int): Double =
        if (age < 12) ((age + 4) * 2).toDouble() else 75.0

    fun calculateDoses(weightKg: Double): List<PediatricDose> {
        val w = max(1.0, weightKg)

        return listOf(
            computeDose(
                medication = "Epinephrine (1:10,000) IV/IO",
                ruleLabel = "0.01 mg/kg",
                maxLabel = "1 mg",
                raw = w * 0.01,
                maxVal = 1.0,
                unit = "mg",
                decimals = 2,
            ),
            computeDose(
                medication = "Epinephrine IM (anaphylaxis)",
                ruleLabel = "0.01 mg/kg",
                maxLabel = "0.5 mg",
                raw = w * 0.01,
                maxVal = 0.5,
                unit = "mg",
                decimals = 2,
            ),
            computeDose(
                medication = "Fentanyl IN",
                ruleLabel = "1.5 mcg/kg",
                maxLabel = "100 mcg",
                raw = w * 1.5,
                maxVal = 100.0,
                unit = "mcg",
                decimals = 1,
            ),
            computeDose(
                medication = "Ketamine IV (analgesia)",
                ruleLabel = "0.3 mg/kg",
                maxLabel = "25 mg",
                raw = w * 0.3,
                maxVal = 25.0,
                unit = "mg",
                decimals = 1,
            ),
            computeDose(
                medication = "Midazolam IN (seizure)",
                ruleLabel = "0.2 mg/kg",
                maxLabel = "10 mg",
                raw = w * 0.2,
                maxVal = 10.0,
                unit = "mg",
                decimals = 1,
            ),
            computeDose(
                medication = "TXA IV",
                ruleLabel = "15 mg/kg",
                maxLabel = "1,000 mg / 1 g",
                raw = w * 15.0,
                maxVal = 1000.0,
                unit = "mg",
                decimals = 0,
            ),
            computeDose(
                medication = "Normal saline bolus",
                ruleLabel = "20 mL/kg",
                maxLabel = "1,000 mL / 1 L",
                raw = w * 20.0,
                maxVal = 1000.0,
                unit = "mL",
                decimals = 0,
            ),
        )
    }

    private fun computeDose(
        medication: String,
        ruleLabel: String,
        maxLabel: String,
        raw: Double,
        maxVal: Double,
        unit: String,
        decimals: Int,
    ): PediatricDose {
        val capped = raw >= maxVal
        val amount = min(raw, maxVal)
        val formattedNumber = formatSafe(amount, decimals)
        return PediatricDose(
            medication = medication,
            ruleLabel = ruleLabel,
            maxLabel = maxLabel,
            calculatedAmount = amount,
            unit = unit,
            formattedDose = "$formattedNumber $unit",
            cappedAtMax = capped,
        )
    }

    private fun formatSafe(value: Double, decimals: Int): String {
        val pattern = "%.${decimals}f"
        val raw = String.format(Locale.US, pattern, value)
        return if (decimals > 0 && raw.contains(".")) {
            raw.trimEnd('0').trimEnd('.')
        } else {
            raw
        }
    }
}
