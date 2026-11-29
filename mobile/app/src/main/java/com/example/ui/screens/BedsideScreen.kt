package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.AlertSeverity
import com.example.domain.engine.ClinicalAlert
import com.example.domain.engine.ContraindicationEngine
import com.example.domain.model.Transport
import com.example.ui.components.ClinicalNoticeBanner
import com.example.ui.components.InferenceTelemetryCard
import com.example.ui.components.PatientSelectorStrip
import com.example.ui.components.TacticalCard
import com.example.ui.components.TriageBadge
import com.example.ui.components.triageAccentColor
import com.example.ui.state.IncidentUiState
import com.example.ui.state.IncidentViewModel
import com.example.ui.theme.AegisColors
import com.example.ui.theme.JetBrainsMonoFontFamily

fun LazyListScope.bedsideScreenContent(
    uiState: IncidentUiState,
    viewModel: IncidentViewModel,
) {
    item(key = "bedside_main") {
        BedsideBody(uiState = uiState, viewModel = viewModel)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BedsideBody(
    uiState: IncidentUiState,
    viewModel: IncidentViewModel,
) {
    val patient = uiState.selectedPatient
    val alerts = remember(patient) { ContraindicationEngine.evaluate(patient) }
    val aiResult = uiState.bedsideAiResults[patient.id]
    val isBusy = uiState.bedsideAiBusyPatientId == patient.id
    val triageColor = triageAccentColor(patient.triage)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "02 · ASSESS",
            style = MaterialTheme.typography.labelMedium,
            color = AegisColors.NeonMint,
        )
        Text(
            text = "Bedside AI Triage",
            style = MaterialTheme.typography.headlineMedium,
            color = AegisColors.Foreground,
        )

        PatientSelectorStrip(
            patients = uiState.patients,
            selectedPatientId = patient.id,
            onSelect = viewModel::selectPatient,
        )

        // Primary Patient Header Card
        TacticalCard(borderColor = triageColor.copy(alpha = 0.65f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = patient.tag,
                    style = MaterialTheme.typography.displaySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = AegisColors.Foreground,
                    modifier = Modifier.testTag("bedside_patient_tag"),
                )
                TriageBadge(
                    triage = patient.triage,
                    modifier = Modifier.testTag("bedside_triage_badge"),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                MetaChip("AGE", "${patient.age} yrs")
                MetaChip("WEIGHT", "${patient.weightKg.toInt()} kg")
                MetaChip("TEAM", patient.team)
                MetaChip("STATUS", if (patient.vitals.isStable()) "STABLE" else "UNSTABLE")
            }

            Text(
                text = patient.symptoms.ifBlank { "No presenting notes recorded." },
                style = MaterialTheme.typography.bodyMedium,
                color = AegisColors.Foreground,
            )

            // 3-column Vital Tiles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VitalTile("HR", "${patient.vitals.hr}", "bpm", patient.vitals.hr > 120 || patient.vitals.hr == 0, Modifier.weight(1f))
                    VitalTile("SBP", "${patient.vitals.sbp}", "mmHg", patient.vitals.sbp < 90 || patient.vitals.sbp > 180, Modifier.weight(1f))
                    VitalTile("DBP", "${patient.vitals.dbp}", "mmHg", false, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VitalTile("SpO₂", "${patient.vitals.spo2}%", "sat", patient.vitals.spo2 < 94, Modifier.weight(1f))
                    VitalTile("RR", "${patient.vitals.rr}", "/min", patient.vitals.rr == 0 || patient.vitals.rr > 30, Modifier.weight(1f))
                    VitalTile("GCS", "${patient.vitals.gcs}", "/15", patient.vitals.gcs < 14, Modifier.weight(1f))
                }
            }

            // Full START rationale
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(AegisColors.Surface)
                    .border(1.dp, AegisColors.Border, RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "DETERMINISTIC START / JUMPSTART RATIONALE",
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisColors.CloudBlue,
                )
                patient.rationale.forEach { line ->
                    Text(
                        text = "• $line",
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.Foreground,
                    )
                }
            }
        }

        // Injuries, Allergies & Medications Card
        TacticalCard {
            Text(
                text = "CLINICAL PROFILE",
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.CloudBlue,
            )
            TagListRow(
                label = "Injuries",
                values = patient.injuries.map { it.label },
                emptyText = "None logged",
                accent = AegisColors.TriageImmediate,
            )
            TagListRow(
                label = "Allergies",
                values = patient.allergies,
                emptyText = "NKDA / none reported",
                accent = AegisColors.AlertWarning,
            )
            TagListRow(
                label = "Medications",
                values = patient.meds,
                emptyText = "None reported",
                accent = AegisColors.CloudBlue,
            )
        }

        // Transport Selector Card
        TacticalCard {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalHospital,
                    contentDescription = "Transport disposition",
                    tint = AegisColors.NeonMint,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "TRANSPORT DISPOSITION",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.NeonMint,
                )
            }
            Text(
                text = "Changes save immediately to on-device SQLite and queue for Cloud Sync when signed in & online.",
                style = MaterialTheme.typography.bodySmall,
                color = AegisColors.Muted,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Transport.entries.forEach { transport ->
                    val isSelected = patient.transport == transport
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) AegisColors.NeonMintSoft else AegisColors.Surface)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) AegisColors.NeonMint else AegisColors.BorderStrong,
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { viewModel.updatePatientTransport(patient.id, transport) }
                            .semantics { selected = isSelected }
                            .testTag("transport_${transport.name.lowercase()}")
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = transport.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) AegisColors.NeonMint else AegisColors.Foreground,
                        )
                    }
                }
            }
        }

        // Deterministic Allergy & Contraindication Alerts
        TacticalCard(
            borderColor = if (alerts.any { it.severity == AlertSeverity.CRITICAL }) {
                AegisColors.AlertCritical.copy(alpha = 0.65f)
            } else {
                AegisColors.Border
            },
        ) {
            Text(
                text = "ALLERGY & CONTRAINDICATION ALERTS (${alerts.size})",
                style = MaterialTheme.typography.labelMedium,
                color = if (alerts.isNotEmpty()) AegisColors.AlertWarning else AegisColors.NeonMint,
            )
            if (alerts.isEmpty()) {
                Text(
                    text = "No deterministic allergy or medication contraindications triggered for current vitals and history.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AegisColors.Muted,
                )
            } else {
                alerts.forEach { alert ->
                    AlertRow(alert)
                }
            }
        }

        // Bedside AI Card with Honest Inference Telemetry
        InferenceTelemetryCard(
            title = "AI Bedside Assessment",
            networkMode = uiState.networkMode,
            onDeviceStatus = uiState.onDeviceAiStatus,
            result = aiResult,
            isBusy = isBusy,
            actionLabel = "Run AI bedside assessment",
            actionTestTag = "run_bedside_ai_button",
            onRunAction = { viewModel.runBedsideAssessment(patient.id) },
        )

        ClinicalNoticeBanner()
        Box(modifier = Modifier.padding(bottom = 12.dp))
    }
}

@Composable
private fun MetaChip(label: String, value: String) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = AegisColors.Foreground,
        )
    }
}

@Composable
private fun VitalTile(
    label: String,
    value: String,
    unit: String,
    abnormal: Boolean,
    modifier: Modifier = Modifier,
) {
    val border = if (abnormal) AegisColors.TriageImmediate.copy(alpha = 0.7f) else AegisColors.Border
    val bg = if (abnormal) AegisColors.TriageImmediateBg else AegisColors.Surface
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = if (abnormal) AegisColors.TriageImmediate else AegisColors.Foreground,
        )
        Text(text = unit, style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagListRow(
    label: String,
    values: List<String>,
    emptyText: String,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label.uppercase(), style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
        if (values.isEmpty()) {
            Text(text = emptyText, style = MaterialTheme.typography.bodySmall, color = AegisColors.Muted)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                values.forEach { item ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = item,
                            style = MaterialTheme.typography.labelMedium,
                            color = AegisColors.Foreground,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AlertRow(alert: ClinicalAlert) {
    val isCritical = alert.severity == AlertSeverity.CRITICAL
    val color = if (isCritical) AegisColors.AlertCritical else AegisColors.AlertWarning
    val bg = if (isCritical) AegisColors.AlertCriticalBg else AegisColors.AlertWarningBg
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = if (isCritical) Icons.Filled.Error else Icons.Filled.Warning,
            contentDescription = alert.severity.name,
            tint = color,
            modifier = Modifier.size(18.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "${alert.severity.name} · ${alert.title}",
                style = MaterialTheme.typography.labelLarge,
                color = color,
            )
            Text(
                text = alert.message,
                style = MaterialTheme.typography.bodySmall,
                color = AegisColors.Foreground,
            )
        }
    }
}
