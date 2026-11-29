package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterListOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Patient
import com.example.domain.model.Transport
import com.example.domain.model.Triage
import com.example.ui.components.ClinicalNoticeBanner
import com.example.ui.components.TacticalCard
import com.example.ui.components.TriageBadge
import com.example.ui.components.triageAccentColor
import com.example.ui.state.IncidentUiState
import com.example.ui.state.IncidentViewModel
import com.example.ui.state.VitalsFilter
import com.example.ui.theme.AegisColors
import com.example.ui.theme.JetBrainsMonoFontFamily

fun LazyListScope.incidentBoardScreenContent(
    uiState: IncidentUiState,
    viewModel: IncidentViewModel,
    onRegisterCasualty: () -> Unit,
    onSelectAndOpenBedside: (String) -> Unit,
) {
    val filter = uiState.boardFilter
    val filteredPatients = uiState.patients.filter { patient ->
        val matchesTriage = filter.triageFilter == null || patient.triage == filter.triageFilter
        val matchesTransport = filter.transportFilter == null || patient.transport == filter.transportFilter
        val matchesVitals = when (filter.vitalsFilter) {
            VitalsFilter.ALL -> true
            VitalsFilter.STABLE -> patient.vitals.isStable()
            VitalsFilter.UNSTABLE -> !patient.vitals.isStable()
        }
        matchesTriage && matchesTransport && matchesVitals
    }

    item(key = "board_controls") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "03 · TRACK",
                        style = MaterialTheme.typography.labelMedium,
                        color = AegisColors.NeonMint,
                    )
                    Text(
                        text = "Live Incident Board",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AegisColors.Foreground,
                    )
                }
                Text(
                    text = "${filteredPatients.size}/${uiState.patients.size}",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = AegisColors.CloudBlue,
                    modifier = Modifier.testTag("board_shown_total"),
                )
            }

            Button(
                onClick = onRegisterCasualty,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("board_register_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AegisColors.NeonMint,
                    contentColor = AegisColors.Background,
                ),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Register casualty", style = MaterialTheme.typography.labelLarge)
            }

            // Filter controls card
            TacticalCard {
                Text("TRIAGE FILTER", style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BoardFilterChip("All", filter.triageFilter == null, "filter_triage_all") {
                        viewModel.setBoardTriageFilter(null)
                    }
                    Triage.entries.forEach { triage ->
                        BoardFilterChip(
                            label = triage.shortLabel,
                            selected = filter.triageFilter == triage,
                            testTag = "filter_triage_${triage.name.lowercase()}",
                        ) {
                            viewModel.setBoardTriageFilter(triage)
                        }
                    }
                }

                Text("TRANSPORT FILTER", style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    BoardFilterChip("All", filter.transportFilter == null, "filter_transport_all") {
                        viewModel.setBoardTransportFilter(null)
                    }
                    Transport.entries.forEach { transport ->
                        BoardFilterChip(
                            label = transport.label,
                            selected = filter.transportFilter == transport,
                            testTag = "filter_transport_${transport.name.lowercase()}",
                        ) {
                            viewModel.setBoardTransportFilter(transport)
                        }
                    }
                }

                Text("VITALS STABILITY FILTER", style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VitalsFilter.entries.forEach { vf ->
                        BoardFilterChip(
                            label = vf.label,
                            selected = filter.vitalsFilter == vf,
                            testTag = "filter_vitals_${vf.name.lowercase()}",
                        ) {
                            viewModel.setBoardVitalsFilter(vf)
                        }
                    }
                }
            }
        }
    }

    if (filteredPatients.isEmpty()) {
        item(key = "board_empty") {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                TacticalCard(modifier = Modifier.testTag("board_empty_state")) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FilterListOff,
                            contentDescription = "No matching casualties",
                            tint = AegisColors.Muted,
                            modifier = Modifier.size(32.dp),
                        )
                        Text(
                            text = "No casualties match the active filters",
                            style = MaterialTheme.typography.titleMedium,
                            color = AegisColors.Foreground,
                        )
                        Text(
                            text = "Adjust triage, transport, or stability filters to view records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AegisColors.Muted,
                        )
                        OutlinedButton(
                            onClick = viewModel::resetBoardFilters,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("board_reset_filters_button"),
                            border = BorderStroke(1.dp, AegisColors.NeonMint),
                        ) {
                            Text("Reset filters", color = AegisColors.NeonMint)
                        }
                    }
                }
            }
        }
    } else {
        items(filteredPatients, key = { it.id }) { patient ->
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
                IncidentPatientCard(
                    patient = patient,
                    isSelected = patient.id == uiState.selectedPatientId,
                    onClick = { onSelectAndOpenBedside(patient.id) },
                )
            }
        }
    }

    item(key = "board_notice") {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            ClinicalNoticeBanner()
        }
    }
}

@Composable
private fun BoardFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = AegisColors.CloudBlueSoft,
            selectedLabelColor = AegisColors.CloudBlue,
            containerColor = AegisColors.Surface,
            labelColor = AegisColors.Muted,
        ),
    )
}

@Composable
private fun IncidentPatientCard(
    patient: Patient,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val accent = triageAccentColor(patient.triage)
    val stable = patient.vitals.isStable()
    val borderColor = if (isSelected) AegisColors.NeonMint else AegisColors.Border

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(14.dp))
            .background(AegisColors.Card)
            .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("board_patient_card_${patient.tag}"),
    ) {
        // Triage-colored leading accent bar
        Box(
            modifier = Modifier
                .width(6.dp)
                .fillMaxHeight()
                .background(accent),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = patient.tag,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = AegisColors.Foreground,
                    )
                    Text(
                        text = "${patient.age}y · ${patient.team}",
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.Muted,
                    )
                }
                TriageBadge(triage = patient.triage)
            }

            // Vitals mono strip: HR, BP, SpO2, GCS
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(AegisColors.Surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "HR ${patient.vitals.hr}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.Foreground,
                )
                Text(
                    text = "BP ${patient.vitals.sbp}/${patient.vitals.dbp}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.Foreground,
                )
                Text(
                    text = "SpO₂ ${patient.vitals.spo2}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.Foreground,
                )
                Text(
                    text = "GCS ${patient.vitals.gcs}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.Foreground,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (stable) "VITALS: STABLE" else "VITALS: UNSTABLE",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (stable) AegisColors.NeonMint else AegisColors.TriageImmediate,
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(AegisColors.Surface)
                        .border(1.dp, AegisColors.Border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "TRANSPORT: ${patient.transport.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisColors.CloudBlue,
                    )
                }
            }
        }
    }
}
