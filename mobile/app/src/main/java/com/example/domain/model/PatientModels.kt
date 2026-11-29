package com.example.domain.model

enum class Triage(val label: String, val shortLabel: String, val severityWeight: Int) {
    IMMEDIATE("Immediate · Red", "Immediate", 3),
    DELAYED("Delayed · Yellow", "Delayed", 2),
    MINIMAL("Minimal · Green", "Minimal", 1),
    EXPECTANT("Expectant · Black", "Expectant", 0);

    companion object {
        fun fromRaw(raw: String?): Triage =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DELAYED
    }
}

enum class Transport(val label: String) {
    AWAITING("Awaiting"),
    GROUND("Ground"),
    AIR("Air"),
    TREATED_ON_SITE("Treated on site");

    companion object {
        fun fromRaw(raw: String?): Transport =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: AWAITING
    }
}

enum class Injury(val code: String, val label: String) {
    BURNS("burns", "Burns"),
    BLUNT("blunt", "Blunt trauma"),
    HEMORRHAGE("hemorrhage", "Hemorrhage"),
    INHALATION("inhalation", "Inhalation"),
    FRACTURE("fracture", "Fracture"),
    PENETRATING("penetrating", "Penetrating");

    companion object {
        fun fromCode(raw: String?): Injury? =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) || it.name.equals(raw, ignoreCase = true) }
    }
}

enum class FieldTeam(val displayName: String, val tagPrefix: String) {
    ALPHA("Alpha", "A"),
    BRAVO("Bravo", "B"),
    CHARLIE("Charlie", "C"),
    DELTA("Delta", "D");

    companion object {
        fun fromName(raw: String?): FieldTeam =
            entries.firstOrNull { it.displayName.equals(raw, ignoreCase = true) } ?: ALPHA
    }
}

data class Vitals(
    val hr: Int,
    val sbp: Int,
    val dbp: Int,
    val spo2: Int,
    val rr: Int,
    val gcs: Int,
) {
    fun isStable(): Boolean =
        sbp >= 90 && spo2 >= 94 && gcs >= 14 && hr <= 120 && rr > 0
}

data class Patient(
    val id: String,
    val tag: String,
    val team: String,
    val age: Int,
    val weightKg: Double,
    val ambulatory: Boolean,
    val vitals: Vitals,
    val injuries: List<Injury>,
    val allergies: List<String>,
    val meds: List<String>,
    val symptoms: String,
    val triage: Triage,
    val transport: Transport,
    val createdAt: Long,
    val rationale: List<String>,
)

enum class NetworkMode {
    OFFLINE_FIELD,
    ONLINE_UPLINK,
}

enum class AiSource(val displayName: String) {
    ANDROID_ON_DEVICE("Android Gemini Nano"),
    CLOUD("Cloud Gemini (Firebase AI Logic)"),
    RULES("Local Protocol Engine"),
}

data class AiResult(
    val text: String,
    val source: AiSource,
    val ms: Long,
    val note: String? = null,
)

enum class OnDeviceAiStatus(val label: String) {
    CHECKING("Checking on-device model availability…"),
    READY("Android Gemini Nano ready"),
    DOWNLOADING("Downloading on-device model…"),
    UNAVAILABLE("On-device Gemini Nano unavailable"),
    UNSUPPORTED("On-device Gemini Nano unsupported on this device"),
    ERROR("On-device model check failed"),
}
