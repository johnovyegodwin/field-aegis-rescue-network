package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.domain.model.NetworkMode
import com.example.ui.components.ClinicalNoticeBanner
import com.example.ui.components.TacticalCard
import com.example.ui.components.TriageBadge
import com.example.ui.navigation.AegisDestination
import com.example.ui.state.IncidentUiState
import com.example.ui.theme.AegisColors
import com.example.ui.theme.JetBrainsMonoFontFamily

fun LazyListScope.operationsScreenContent(
    uiState: IncidentUiState,
    onNavigate: (AegisDestination) -> Unit,
) {
    item(key = "ops_hero") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            TacticalCard(borderColor = AegisColors.NeonMint.copy(alpha = 0.35f)) {
                Text(
                    text = "00 · COMMAND",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.NeonMint,
                )
                Text(
                    text = "Incident Operations",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AegisColors.Foreground,
                )
                Text(
                    text = "Five focused field modules share one live casualty registry. Move from admission to regional coordination without losing patient selection, queued updates, or network state.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AegisColors.Muted,
                )

                Button(
                    onClick = { onNavigate(AegisDestination.INTAKE) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("ops_register_casualty_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AegisColors.NeonMint,
                        contentColor = AegisColors.Background,
                    ),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Register casualty",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }

                // Workflow pipeline strip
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
                        text = "FIELD WORKFLOW PIPELINE",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisColors.CloudBlue,
                    )
                    Text(
                        text = "Intake → Bedside → Incident Board → Pediatric Dosing → Regional Command",
                        style = MaterialTheme.typography.labelMedium,
                        color = AegisColors.Foreground,
                    )
                }
            }

            // Current field status telemetry
            val selected = uiState.selectedPatient
            TacticalCard {
                Text(
                    text = "CURRENT FIELD STATUS",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.CloudBlue,
                )
                StatusRow(
                    label = "Operating State",
                    value = if (uiState.networkMode == NetworkMode.OFFLINE_FIELD) {
                        "Offline Field (Air-Gapped)"
                    } else {
                        "Online Uplink (Firebase AI Logic)"
                    },
                )
                StatusRow(
                    label = "Active Registry",
                    value = "${uiState.patients.size} casualties (${uiState.pendingCount} pending cloud writes)",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "Selected Casualty",
                            style = MaterialTheme.typography.bodySmall,
                            color = AegisColors.Muted,
                        )
                        Text(
                            text = "${selected.tag} · ${selected.age}y · Team ${selected.team}",
                            style = MaterialTheme.typography.titleSmall,
                            color = AegisColors.Foreground,
                        )
                    }
                    TriageBadge(triage = selected.triage)
                }
                StatusRow(
                    label = "Persistence",
                    value = uiState.cloudStatusSummary,
                )
            }
        }
    }

    item(key = "ops_modules_header") {
        Text(
            text = "FIELD MODULES",
            style = MaterialTheme.typography.labelMedium,
            color = AegisColors.Muted,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
        )
    }

    items(AegisDestination.fieldModules, key = { it.route }) { module ->
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)) {
            ModuleLaunchCard(
                module = module,
                onOpen = { onNavigate(module) },
            )
        }
    }

    item(key = "ops_notice") {
        Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
            ClinicalNoticeBanner()
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = AegisColors.Muted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = AegisColors.Foreground,
        )
    }
}

@Composable
private fun ModuleLaunchCard(
    module: AegisDestination,
    onOpen: () -> Unit,
) {
    TacticalCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(AegisColors.NeonMintSoft)
                    .border(1.dp, AegisColors.NeonMint.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = module.icon,
                    contentDescription = module.title,
                    tint = AegisColors.NeonMint,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = module.navLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = AegisColors.CloudBlue,
                )
                Text(
                    text = module.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AegisColors.Foreground,
                )
                Text(
                    text = module.purpose,
                    style = MaterialTheme.typography.bodySmall,
                    color = AegisColors.Muted,
                )
            }
        }

        OutlinedButton(
            onClick = onOpen,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("open_module_${module.route}"),
            border = BorderStroke(1.dp, AegisColors.BorderStrong),
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                text = "Open module",
                style = MaterialTheme.typography.labelLarge,
                color = AegisColors.Foreground,
            )
            Spacer(Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = AegisColors.NeonMint,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
