package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.PediatricDose
import com.example.domain.engine.PediatricEngine
import com.example.ui.components.ClinicalNoticeBanner
import com.example.ui.components.PatientSelectorStrip
import com.example.ui.components.TacticalCard
import com.example.ui.components.TriageBadge
import com.example.ui.state.IncidentUiState
import com.example.ui.state.IncidentViewModel
import com.example.ui.theme.AegisColors
import com.example.ui.theme.JetBrainsMonoFontFamily

fun LazyListScope.pediatricScreenContent(
    uiState: IncidentUiState,
    viewModel: IncidentViewModel,
) {
    val patient = uiState.selectedPatient
    val doses = PediatricEngine.calculateDoses(patient.weightKg)

    item(key = "pediatric_header") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "04 · CALCULATE",
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.NeonMint,
            )
            Text(
                text = "Pediatric Dosage Calculator",
                style = MaterialTheme.typography.headlineMedium,
                color = AegisColors.Foreground,
            )

            PatientSelectorStrip(
                patients = uiState.patients,
                selectedPatientId = patient.id,
                onSelect = viewModel::selectPatient,
            )

            // Active Patient Weight & Formula Summary
            TacticalCard(borderColor = AegisColors.NeonMint.copy(alpha = 0.45f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "${patient.tag} · Team ${patient.team}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = AegisColors.Foreground,
                            modifier = Modifier.testTag("pediatric_patient_header"),
                        )
                        Text(
                            text = "Age ${patient.age} yrs · Weight ${patient.weightKg.toInt()} kg",
                            style = MaterialTheme.typography.bodyMedium,
                            color = AegisColors.NeonMint,
                            modifier = Modifier.testTag("pediatric_patient_weight"),
                        )
                    }
                    TriageBadge(triage = patient.triage)
                }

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
                        text = "APLS / BROSELOW-STYLE WEIGHT ESTIMATION",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisColors.CloudBlue,
                    )
                    Text(
                        text = "Age < 1 yr: 6 kg  ·  Age 1–10 yrs: (age + 4) × 2 kg  ·  Age > 10 yrs: min(70, 3 × age + 7) kg. Doses use max(1, weightKg) and are strictly capped at protocol maximums.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.Muted,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(AegisColors.NeonMintSoft)
                        .border(1.dp, AegisColors.NeonMint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "On-device calculation guarantee",
                        tint = AegisColors.NeonMint,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "All calculations occur on-device. No patient or medication request leaves this device for this screen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.Foreground,
                    )
                }
            }
        }
    }

    items(doses, key = { it.medication }) { dose ->
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
            PediatricDoseCard(dose)
        }
    }

    item(key = "pediatric_notice") {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            ClinicalNoticeBanner(
                text = "For trained responders. Confirm actual weight, allergies, contraindications, and local medical protocol before administration.",
            )
        }
    }
}

@Composable
private fun PediatricDoseCard(dose: PediatricDose) {
    TacticalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = dose.medication,
                    style = MaterialTheme.typography.titleMedium,
                    color = AegisColors.Foreground,
                )
                Text(
                    text = "Rule: ${dose.ruleLabel}  ·  Max: ${dose.maxLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.Muted,
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(AegisColors.Surface)
                        .border(1.dp, AegisColors.NeonMint.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = dose.formattedDose,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = AegisColors.NeonMint,
                    )
                }
                if (dose.cappedAtMax) {
                    Text(
                        text = "AT MAX CAP",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisColors.AlertWarning,
                    )
                }
            }
        }
    }
}
