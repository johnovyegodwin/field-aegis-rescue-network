package com.example.data.local

import com.example.domain.model.FieldTeam
import com.example.domain.model.Injury
import com.example.domain.model.Patient
import com.example.domain.model.Transport
import com.example.domain.model.Triage
import com.example.domain.model.Vitals
import org.json.JSONArray
import org.json.JSONObject

/**
 * Validating JSON codec for local SQLite storage.
 * Rejects malformed or out-of-bounds payloads safely without crashing the workspace.
 */
object PatientJsonCodec {

    fun encode(patient: Patient): String {
        val vitalsJson = JSONObject().apply {
            put("hr", patient.vitals.hr)
            put("sbp", patient.vitals.sbp)
            put("dbp", patient.vitals.dbp)
            put("spo2", patient.vitals.spo2)
            put("rr", patient.vitals.rr)
            put("gcs", patient.vitals.gcs)
        }
        return JSONObject().apply {
            put("id", patient.id)
            put("tag", patient.tag)
            put("team", patient.team)
            put("age", patient.age)
            put("weightKg", patient.weightKg)
            put("ambulatory", patient.ambulatory)
            put("vitals", vitalsJson)
            put("injuries", JSONArray(patient.injuries.map { it.code }))
            put("allergies", JSONArray(patient.allergies))
            put("meds", JSONArray(patient.meds))
            put("symptoms", patient.symptoms)
            put("triage", patient.triage.name)
            put("transport", patient.transport.name)
            put("createdAt", patient.createdAt)
            put("rationale", JSONArray(patient.rationale))
        }.toString()
    }

    fun decodeOrNull(rawJson: String): Patient? = try {
        val obj = JSONObject(rawJson)
        val id = obj.optString("id", "").trim()
        val tag = obj.optString("tag", "").trim()
        val teamRaw = obj.optString("team", "").trim()
        if (id.isEmpty() || tag.isEmpty()) return null

        val age = obj.getInt("age")
        val weightKg = obj.getDouble("weightKg")
        if (age !in 0..130 || weightKg.isNaN() || weightKg < 1.0 || weightKg > 300.0) return null

        val ambulatory = obj.getBoolean("ambulatory")
        val vObj = obj.getJSONObject("vitals")
        val vitals = Vitals(
            hr = vObj.getInt("hr"),
            sbp = vObj.getInt("sbp"),
            dbp = vObj.getInt("dbp"),
            spo2 = vObj.getInt("spo2"),
            rr = vObj.getInt("rr"),
            gcs = vObj.getInt("gcs"),
        )
        if (vitals.hr !in 0..300 || vitals.sbp !in 0..300 || vitals.dbp !in 0..200 ||
            vitals.spo2 !in 0..100 || vitals.rr !in 0..120 || vitals.gcs !in 3..15
        ) {
            return null
        }

        val injuries = obj.optJSONArray("injuries").toStringList().mapNotNull { Injury.fromCode(it) }
        val allergies = obj.optJSONArray("allergies").toStringList()
        val meds = obj.optJSONArray("meds").toStringList()
        val symptoms = obj.optString("symptoms", "").take(1000)
        val triage = Triage.fromRaw(obj.optString("triage"))
        val transport = Transport.fromRaw(obj.optString("transport"))
        val createdAt = obj.optLong("createdAt", 0L).coerceAtLeast(0L)
        val rationale = obj.optJSONArray("rationale").toStringList()

        Patient(
            id = id,
            tag = tag,
            team = FieldTeam.fromName(teamRaw).displayName,
            age = age,
            weightKg = weightKg,
            ambulatory = ambulatory,
            vitals = vitals,
            injuries = injuries,
            allergies = allergies,
            meds = meds,
            symptoms = symptoms,
            triage = triage,
            transport = transport,
            createdAt = createdAt,
            rationale = rationale,
        )
    } catch (_: Exception) {
        null
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        val result = mutableListOf<String>()
        for (i in 0 until length()) {
            val item = optString(i, "").trim()
            if (item.isNotEmpty()) result.add(item)
        }
        return result
    }
}
