package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.engine.EvacModality
import com.example.domain.engine.HospitalAllocation
import com.example.domain.engine.TransportQueueEntry
import com.example.domain.model.NetworkMode
import com.example.domain.model.Triage
import com.example.ui.components.ClinicalNoticeBanner
import com.example.ui.components.InferenceTelemetryCard
import com.example.ui.components.TacticalCard
import com.example.ui.components.TriageBadge
import com.example.ui.components.triageAccentColor
import com.example.ui.state.IncidentUiState
import com.example.ui.state.IncidentViewModel
import com.example.ui.theme.AegisColors
import com.example.ui.theme.JetBrainsMonoFontFamily

fun LazyListScope.regionalScreenContent(
    uiState: IncidentUiState,
    viewModel: IncidentViewModel,
) {
    val synthesis = uiState.regionalSynthesis
    val isOffline = uiState.networkMode == NetworkMode.OFFLINE_FIELD

    item(key = "regional_header") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "05 · COORDINATE",
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.NeonMint,
            )
            Text(
                text = "Regional Command",
                style = MaterialTheme.typography.headlineMedium,
                color = AegisColors.Foreground,
            )

            // Offline Uplink Unavailable Panel (no cloud calls in Offline Field Mode)
            if (isOffline) {
                TacticalCard(
                    borderColor = AegisColors.AlertWarning.copy(alpha = 0.65f),
                    containerColor = AegisColors.Card,
                    modifier = Modifier.testTag("regional_offline_panel"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CloudOff,
                            contentDescription = "Uplink unavailable",
                            tint = AegisColors.AlertWarning,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = "Regional Cloud Uplink Unavailable",
                            style = MaterialTheme.typography.titleLarge,
                            color = AegisColors.Foreground,
                        )
                    }
                    Text(
                        text = "Operating in air-gapped Offline Field Mode. Zero cloud calls will be issued. ${uiState.pendingCount} local ${if (uiState.pendingCount == 1) "update" else "updates"} queued on this device. Deterministic hospital allocation, priority queue, and local protocol SITREP remain fully available below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.Muted,
                    )
                    Button(
                        onClick = { viewModel.setNetworkMode(NetworkMode.ONLINE_UPLINK) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("regional_restore_uplink_button"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AegisColors.CloudBlue,
                            contentColor = AegisColors.Background,
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Filled.CloudQueue, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restore uplink", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Team & Triage Aggregates
            TacticalCard {
                Text(
                    text = "CASUALTIES BY FIELD TEAM",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.CloudBlue,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    synthesis.teamCounts.forEach { (team, count) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AegisColors.Surface)
                                .border(1.dp, AegisColors.Border, RoundedCornerShape(10.dp))
                                .padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(team, style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = AegisColors.Foreground,
                            )
                        }
                    }
                }

                Text(
                    text = "CASUALTIES BY TRIAGE",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.CloudBlue,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Triage.entries.forEach { triage ->
                        val count = synthesis.triageCounts[triage] ?: 0
                        val color = triageAccentColor(triage)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AegisColors.Surface)
                                .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(triage.shortLabel.take(5), style = MaterialTheme.typography.labelSmall, color = AegisColors.Muted)
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = color,
                            )
                        }
                    }
                }
            }

            // Hospital Load & Capacity Bars
            TacticalCard {
                Text(
                    text = "HOSPITAL CAPACITY & DETERMINISTIC ALLOCATION",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.CloudBlue,
                )
                synthesis.allocations.forEach { alloc ->
                    HospitalAllocationRow(alloc)
                }
            }
        }
    }

    item(key = "regional_queue_title") {
        Text(
            text = "ORDERED TRANSPORT QUEUE (${synthesis.transportQueue.size})",
            style = MaterialTheme.typography.labelMedium,
            color = AegisColors.Muted,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        )
    }

    if (synthesis.transportQueue.isEmpty()) {
        item(key = "regional_queue_empty") {
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                TacticalCard {
                    Text(
                        text = "No Immediate or Delayed casualties currently queued for hospital transport.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.Muted,
                    )
                }
            }
        }
    } else {
        itemsIndexed(synthesis.transportQueue, key = { _, item -> item.patientId }) { idx, entry ->
            Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)) {
                TransportQueueCard(rank = idx + 1, entry = entry)
            }
        }
    }

    item(key = "regional_sitrep") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            InferenceTelemetryCard(
                title = "Incident Command SITREP",
                networkMode = uiState.networkMode,
                onDeviceStatus = uiState.onDeviceAiStatus,
                result = uiState.regionalSitrepResult,
                isBusy = uiState.regionalSitrepBusy,
                actionLabel = if (isOffline) "Generate Local Protocol SITREP" else "Generate SITREP",
                actionTestTag = "generate_sitrep_button",
                onRunAction = viewModel::generateRegionalSitrep,
            )

            ClinicalNoticeBanner()
            Box(modifier = Modifier.padding(bottom = 12.dp))
        }
    }
}

@Composable
private fun HospitalAllocationRow(alloc: HospitalAllocation) {
    val h = alloc.hospital
    val fraction = if (h.bedsFree > 0) (alloc.assignedCount.toFloat() / h.bedsFree.toFloat()).coerceIn(0f, 1f) else 1f
    val barColor = when {
        fraction >= 0.85f -> AegisColors.TriageImmediate
        fraction >= 0.55f -> AegisColors.TriageDelayed
        else -> AegisColors.NeonMint
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(AegisColors.Surface)
            .border(1.dp, AegisColors.Border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = h.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = AegisColors.Foreground,
                )
                if (h.burnUnit) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = "Burn unit available",
                        tint = AegisColors.TriageDelayed,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = "${alloc.assignedCount}/${h.bedsFree} beds",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                ),
                color = barColor,
            )
        }

        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = AegisColors.CardElevated,
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Lvl ${h.traumaLevel} · ICU ${h.icuFree} free${if (h.burnUnit) " · Burn" else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = AegisColors.Muted,
            )
            Text(
                text = "Gnd ${h.groundMinutes}m · Air ${h.airMinutes}m",
                style = MaterialTheme.typography.labelSmall,
                color = AegisColors.Muted,
            )
        }

        if (alloc.assignedTags.isNotEmpty()) {
            Text(
                text = "Assigned: ${alloc.assignedTags.joinToString(", ")}",
                style = MaterialTheme.typography.labelSmall,
                color = AegisColors.CloudBlue,
            )
        }
    }
}

@Composable
private fun TransportQueueCard(
    rank: Int,
    entry: TransportQueueEntry,
) {
    val isAir = entry.modality == EvacModality.AIR
    val modeColor = if (isAir) AegisColors.TriageImmediate else AegisColors.CloudBlue

    TacticalCard {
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
                    text = "#$rank",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.Muted,
                )
                Text(
                    text = entry.tag,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = AegisColors.Foreground,
                )
                TriageBadge(triage = entry.triage)
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(modeColor.copy(alpha = 0.2f))
                    .border(1.dp, modeColor, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = entry.modality.label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = modeColor,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Dest: ${entry.destinationName}",
                style = MaterialTheme.typography.bodySmall,
                color = AegisColors.Foreground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Score ${entry.score}${entry.etaMinutes?.let { " · ${it}m" }.orEmpty()}",
                style = MaterialTheme.typography.labelSmall,
                color = AegisColors.Muted,
            )
        }
    }
}
