package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.ListAlt
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.ui.graphics.vector.ImageVector

enum class AegisDestination(
    val route: String,
    val code: String,
    val navLabel: String,
    val title: String,
    val purpose: String,
    val icon: ImageVector,
) {
    OPERATIONS(
        route = "operations",
        code = "00",
        navLabel = "00 · Command",
        title = "Incident Operations",
        purpose = "Command overview, live registry telemetry, and module launchpad.",
        icon = Icons.Filled.Dashboard,
    ),
    INTAKE(
        route = "intake",
        code = "01",
        navLabel = "01 · Capture",
        title = "Patient Intake",
        purpose = "Rapid point-of-injury registration with live deterministic START preview.",
        icon = Icons.Filled.PersonAdd,
    ),
    BEDSIDE(
        route = "bedside",
        code = "02",
        navLabel = "02 · Assess",
        title = "Bedside AI Triage",
        purpose = "Vitals, START rationale, deterministic alerts, transport, and bedside AI.",
        icon = Icons.Filled.MedicalServices,
    ),
    INCIDENT_BOARD(
        route = "incident_board",
        code = "03",
        navLabel = "03 · Track",
        title = "Live Incident Board",
        purpose = "Filterable casualty registry by triage, transport, and hemodynamic stability.",
        icon = Icons.Filled.ListAlt,
    ),
    PEDIATRIC(
        route = "pediatric",
        code = "04",
        navLabel = "04 · Calculate",
        title = "Pediatric Dosage Calculator",
        purpose = "On-device APLS weight estimation and capped weight-based emergency doses.",
        icon = Icons.Filled.Calculate,
    ),
    REGIONAL(
        route = "regional",
        code = "05",
        navLabel = "05 · Coordinate",
        title = "Regional Command",
        purpose = "Hospital allocation, priority evacuation queue, and incident SITREP.",
        icon = Icons.Filled.Hub,
    );

    companion object {
        val fieldModules: List<AegisDestination> = listOf(
            INTAKE,
            BEDSIDE,
            INCIDENT_BOARD,
            PEDIATRIC,
            REGIONAL,
        )

        fun fromRoute(route: String?): AegisDestination =
            entries.firstOrNull { it.route == route } ?: OPERATIONS
    }
}
