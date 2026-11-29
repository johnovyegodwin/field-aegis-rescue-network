package com.example

import com.example.data.ai.AiOrchestrator
import com.example.data.ai.CloudAiGateway
import com.example.data.ai.OnDeviceAiGateway
import com.example.domain.data.ScenarioData
import com.example.domain.engine.AlertSeverity
import com.example.domain.engine.ContraindicationEngine
import com.example.domain.engine.PediatricEngine
import com.example.domain.engine.RegionalEngine
import com.example.domain.engine.TriageEngine
import com.example.domain.model.AiSource
import com.example.domain.model.Injury
import com.example.domain.model.NetworkMode
import com.example.domain.model.OnDeviceAiStatus
import com.example.domain.model.Patient
import com.example.domain.model.Transport
import com.example.domain.model.Triage
import com.example.domain.model.Vitals
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClinicalEnginesUnitTest {

    // 1. Ambulatory with RR > 0 and GCS >= 14 becomes Minimal
    @Test
    fun `ambulatory patient with RR gt 0 and GCS ge 14 is Minimal`() {
        val eval = TriageEngine.evaluate(
            age = 35,
            ambulatory = true,
            vitals = Vitals(hr = 98, sbp = 122, dbp = 78, spo2 = 97, rr = 18, gcs = 14),
            injuries = listOf(Injury.FRACTURE),
        )
        assertEquals(Triage.MINIMAL, eval.triage)
        assertTrue(eval.rationale.any { it.contains("Ambulatory", ignoreCase = true) })
    }

    // 2. Apneic patient becomes Expectant
    @Test
    fun `apneic patient becomes Expectant`() {
        val eval = TriageEngine.evaluate(
            age = 55,
            ambulatory = false,
            vitals = Vitals(hr = 40, sbp = 70, dbp = 40, spo2 = 60, rr = 0, gcs = 3),
            injuries = listOf(Injury.BLUNT),
        )
        assertEquals(Triage.EXPECTANT, eval.triage)
        assertTrue(eval.rationale.any { it.contains("Apneic", ignoreCase = true) })
    }

    // 3. Adult RR > 30 becomes Immediate
    @Test
    fun `adult with RR greater than 30 is Immediate`() {
        val eval = TriageEngine.evaluate(
            age = 30,
            ambulatory = false,
            vitals = Vitals(hr = 100, sbp = 115, dbp = 72, spo2 = 96, rr = 32, gcs = 15),
            injuries = emptyList(),
        )
        assertEquals(Triage.IMMEDIATE, eval.triage)
    }

    // 4. Child RR > 45 or < 15 becomes Immediate
    @Test
    fun `child with RR above 45 or below 15 is Immediate`() {
        val highRr = TriageEngine.evaluate(
            age = 6,
            ambulatory = false,
            vitals = Vitals(hr = 110, sbp = 100, dbp = 62, spo2 = 96, rr = 46, gcs = 15),
            injuries = emptyList(),
        )
        val lowRr = TriageEngine.evaluate(
            age = 5,
            ambulatory = false,
            vitals = Vitals(hr = 100, sbp = 100, dbp = 62, spo2 = 96, rr = 14, gcs = 15),
            injuries = emptyList(),
        )
        assertEquals(Triage.IMMEDIATE, highRr.triage)
        assertEquals(Triage.IMMEDIATE, lowRr.triage)
    }

    // 5. Hemorrhage with SBP < 100 becomes Immediate
    @Test
    fun `hemorrhage with SBP below 100 is Immediate`() {
        val eval = TriageEngine.evaluate(
            age = 28,
            ambulatory = false,
            vitals = Vitals(hr = 110, sbp = 95, dbp = 60, spo2 = 96, rr = 20, gcs = 15),
            injuries = listOf(Injury.HEMORRHAGE),
        )
        assertEquals(Triage.IMMEDIATE, eval.triage)
        assertTrue(eval.rationale.any { it.contains("Hemorrhage", ignoreCase = true) })
    }

    // 6. Inhalation with SpO2 < 94 becomes Immediate
    @Test
    fun `inhalation injury with SpO2 below 94 is Immediate`() {
        val eval = TriageEngine.evaluate(
            age = 40,
            ambulatory = false,
            vitals = Vitals(hr = 104, sbp = 118, dbp = 76, spo2 = 92, rr = 22, gcs = 15),
            injuries = listOf(Injury.INHALATION),
        )
        assertEquals(Triage.IMMEDIATE, eval.triage)
        assertTrue(eval.rationale.any { it.contains("Inhalation", ignoreCase = true) })
    }

    // 7. Non-ambulatory stable patient without Immediate criteria becomes Delayed
    @Test
    fun `non ambulatory stable patient without Immediate criteria is Delayed`() {
        val vitals = Vitals(hr = 104, sbp = 118, dbp = 76, spo2 = 96, rr = 20, gcs = 15)
        assertTrue(vitals.isStable())
        val eval = TriageEngine.evaluate(
            age = 45,
            ambulatory = false,
            vitals = vitals,
            injuries = listOf(Injury.FRACTURE),
        )
        assertEquals(Triage.DELAYED, eval.triage)
    }

    // 8. Allergy, anticoagulant, and medication contraindication rules fire correctly
    @Test
    fun `contraindication rules fire for allergies anticoagulants vitals and injuries`() {
        val patient = Patient(
            id = "test-1",
            tag = "A-99",
            team = "Alpha",
            age = 42,
            weightKg = 75.0,
            ambulatory = false,
            vitals = Vitals(hr = 128, sbp = 85, dbp = 52, spo2 = 91, rr = 28, gcs = 13),
            injuries = listOf(Injury.BURNS, Injury.HEMORRHAGE),
            allergies = listOf("penicillin", "morphine", "latex", "sulfa", "peanuts"),
            meds = listOf("warfarin", "oral contraceptive"),
            symptoms = "Test",
            triage = Triage.IMMEDIATE,
            transport = Transport.AWAITING,
            createdAt = 1_000L,
            rationale = emptyList(),
        )
        val alerts = ContraindicationEngine.evaluate(patient)
        assertTrue(alerts.any { it.severity == AlertSeverity.CRITICAL && it.title.contains("Penicillin") })
        assertTrue(alerts.any { it.severity == AlertSeverity.CRITICAL && it.title.contains("Morphine / Opioid") })
        assertTrue(alerts.any { it.severity == AlertSeverity.WARNING && it.title.contains("Latex") })
        assertTrue(alerts.any { it.severity == AlertSeverity.WARNING && it.title.contains("Sulfa") })
        assertTrue(alerts.any { it.severity == AlertSeverity.WARNING && it.title.contains("peanuts", ignoreCase = true) })
        assertTrue(alerts.any { it.severity == AlertSeverity.CRITICAL && it.title.contains("Anticoagulated") })
        assertTrue(alerts.any { it.severity == AlertSeverity.WARNING && it.title.contains("Hypotension") })
        assertTrue(alerts.any { it.severity == AlertSeverity.WARNING && it.title.contains("TXA") })
        assertTrue(alerts.any { it.severity == AlertSeverity.WARNING && it.title.contains("NSAIDs") })
        assertTrue(alerts.any { it.severity == AlertSeverity.WARNING && it.title.contains("Succinylcholine") })

        val hypertensive = patient.copy(
            vitals = Vitals(hr = 90, sbp = 192, dbp = 110, spo2 = 96, rr = 10, gcs = 14),
            injuries = emptyList(),
            allergies = emptyList(),
            meds = emptyList(),
        )
        val hyperAlerts = ContraindicationEngine.evaluate(hypertensive)
        assertTrue(hyperAlerts.any { it.title.contains("Ketamine") })
        assertTrue(hyperAlerts.any { it.title.contains("Respiratory") })
    }

    // 9. Pediatric weight formulas and every maximum dose cap are exact
    @Test
    fun `pediatric weight formulas and all seven maximum dose caps are exact`() {
        assertEquals(6.0, PediatricEngine.estimateWeightKg(0), 0.001)
        assertEquals(22.0, PediatricEngine.estimateWeightKg(7), 0.001)
        assertEquals(28.0, PediatricEngine.estimateWeightKg(10), 0.001)
        assertEquals(43.0, PediatricEngine.estimateWeightKg(12), 0.001)
        assertEquals(70.0, PediatricEngine.estimateWeightKg(30), 0.001)

        // Heavy adult weight triggers every single protocol maximum cap
        val capped = PediatricEngine.calculateDoses(120.0).associateBy { it.medication }
        assertEquals(1.0, capped["Epinephrine (1:10,000) IV/IO"]!!.calculatedAmount, 0.0001)
        assertEquals(0.5, capped["Epinephrine IM (anaphylaxis)"]!!.calculatedAmount, 0.0001)
        assertEquals(100.0, capped["Fentanyl IN"]!!.calculatedAmount, 0.0001)
        assertEquals(25.0, capped["Ketamine IV (analgesia)"]!!.calculatedAmount, 0.0001)
        assertEquals(10.0, capped["Midazolam IN (seizure)"]!!.calculatedAmount, 0.0001)
        assertEquals(1000.0, capped["TXA IV"]!!.calculatedAmount, 0.0001)
        assertEquals(1000.0, capped["Normal saline bolus"]!!.calculatedAmount, 0.0001)

        // 22 kg child (7yo A-02) uncapped exact weights
        val child22 = PediatricEngine.calculateDoses(22.0).associateBy { it.medication }
        assertEquals(0.22, child22["Epinephrine (1:10,000) IV/IO"]!!.calculatedAmount, 0.0001)
        assertEquals(33.0, child22["Fentanyl IN"]!!.calculatedAmount, 0.0001)
        assertEquals(6.6, child22["Ketamine IV (analgesia)"]!!.calculatedAmount, 0.0001)
        assertEquals(4.4, child22["Midazolam IN (seizure)"]!!.calculatedAmount, 0.0001)
        assertEquals(330.0, child22["TXA IV"]!!.calculatedAmount, 0.0001)
        assertEquals(440.0, child22["Normal saline bolus"]!!.calculatedAmount, 0.0001)
    }

    // 10. Drill totals are 6 Immediate, 2 Delayed, 3 Minimal, 1 Expectant (12 total)
    @Test
    fun `operation faultline bundled drill totals are exact`() {
        val patients = ScenarioData.bundledPatients
        assertEquals(12, patients.size)

        val immediate = patients.filter { it.triage == Triage.IMMEDIATE }.map { it.tag }.toSet()
        val delayed = patients.filter { it.triage == Triage.DELAYED }.map { it.tag }.toSet()
        val minimal = patients.filter { it.triage == Triage.MINIMAL }.map { it.tag }.toSet()
        val expectant = patients.filter { it.triage == Triage.EXPECTANT }.map { it.tag }.toSet()

        assertEquals(setOf("A-01", "A-02", "B-03", "C-01", "C-04", "D-01"), immediate)
        assertEquals(setOf("B-02", "C-02"), delayed)
        assertEquals(setOf("A-03", "B-04", "C-03"), minimal)
        assertEquals(setOf("B-01"), expectant)
    }

    // 11. Deterministic hospital allocation never exceeds capacity
    @Test
    fun `hospital allocation never exceeds available bed capacity even under surge`() {
        val surgePatients = (1..80).map { i ->
            Patient(
                id = "surge-$i",
                tag = "A-${i.toString().padStart(2, '0')}",
                team = "Alpha",
                age = if (i % 4 == 0) 8 else 35,
                weightKg = if (i % 4 == 0) 24.0 else 75.0,
                ambulatory = false,
                vitals = Vitals(hr = 140, sbp = 82, dbp = 50, spo2 = 88, rr = 34, gcs = 11),
                injuries = if (i % 3 == 0) listOf(Injury.BURNS) else listOf(Injury.BLUNT),
                allergies = emptyList(),
                meds = emptyList(),
                symptoms = "Surge trauma",
                triage = Triage.IMMEDIATE,
                transport = Transport.AWAITING,
                createdAt = i * 1000L,
                rationale = listOf("Surge"),
            )
        }

        val synthesis = RegionalEngine.synthesize(surgePatients)
        for (allocation in synthesis.allocations) {
            assertTrue(
                "${allocation.hospital.name} exceeded capacity (${allocation.assignedCount}/${allocation.hospital.bedsFree})",
                allocation.assignedCount <= allocation.hospital.bedsFree,
            )
        }
        val totalBeds = RegionalEngine.referenceHospitals.sumOf { it.bedsFree }
        assertEquals(totalBeds, synthesis.allocations.sumOf { it.assignedCount })
        assertTrue(synthesis.transportQueue.any { it.destinationName.contains("HOLDING") })
    }

    // 17 & 18. AI fallback reports RULES rather than an AI source, and on-device unavailability never blocks deterministic triage
    @Test
    fun `ai fallback reports rules engine and unavailable on device never blocks triage`() = runTest {
        val failingCloud = object : CloudAiGateway {
            override suspend fun generateText(prompt: String): String {
                throw RuntimeException("Simulated cloud outage")
            }
        }
        val unavailableOnDevice = object : OnDeviceAiGateway {
            override suspend fun checkAvailability(): OnDeviceAiStatus = OnDeviceAiStatus.UNSUPPORTED
            override suspend fun generateText(prompt: String): String? = null
        }
        val orchestrator = AiOrchestrator(
            cloudGateway = failingCloud,
            onDeviceGateway = unavailableOnDevice,
        )

        val sample = ScenarioData.bundledPatients.first { it.tag == "A-02" }
        val alerts = ContraindicationEngine.evaluate(sample)

        // Offline fallback
        val offlineRes = orchestrator.runBedsideAssessment(
            patient = sample,
            alerts = alerts,
            networkMode = NetworkMode.OFFLINE_FIELD,
            hasRealConnectivity = false,
        )
        assertEquals(AiSource.RULES, offlineRes.source)
        assertTrue(offlineRes.text.contains("A-02"))
        assertFalse(offlineRes.note.isNullOrBlank())

        // Online failure fallback must still report RULES, never CLOUD
        val cloudFailRes = orchestrator.runBedsideAssessment(
            patient = sample,
            alerts = alerts,
            networkMode = NetworkMode.ONLINE_UPLINK,
            hasRealConnectivity = true,
        )
        assertEquals(AiSource.RULES, cloudFailRes.source)
        assertTrue(cloudFailRes.note!!.contains("local protocol engine", ignoreCase = true))

        // Regional SITREP fallback
        val sitrepRes = orchestrator.runRegionalSitrep(
            synthesis = RegionalEngine.synthesize(ScenarioData.bundledPatients),
            networkMode = NetworkMode.ONLINE_UPLINK,
            hasRealConnectivity = true,
        )
        assertEquals(AiSource.RULES, sitrepRes.source)
        assertTrue(sitrepRes.text.contains("1. Situation:"))
        assertTrue(sitrepRes.text.contains("5. Requests:"))
    }
}
