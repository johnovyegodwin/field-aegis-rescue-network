package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.NetworkMode
import com.example.domain.model.Triage
import com.example.ui.navigation.AegisDestination
import com.example.ui.state.IncidentUiState
import com.example.ui.theme.AegisColors
import com.example.ui.theme.ChakraPetchFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun AegisAppShellHeader(
    uiState: IncidentUiState,
    currentDestination: AegisDestination,
    onSelectNetworkMode: (NetworkMode) -> Unit,
    onNavigate: (AegisDestination) -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onManualSync: () -> Unit,
    onImportGuestRecords: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isOffline = uiState.networkMode == NetworkMode.OFFLINE_FIELD
    val modeAccent = if (isOffline) AegisColors.NeonMint else AegisColors.CloudBlue

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Brand row: Æ rounded emblem + AEGIS//TRIAGE gradient wordmark + subtitle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(AegisColors.CardElevated, AegisColors.Surface)
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(AegisColors.NeonMint, AegisColors.CloudBlue)
                        ),
                        shape = RoundedCornerShape(12.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Æ",
                    style = TextStyle(
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        brush = Brush.linearGradient(
                            colors = listOf(AegisColors.NeonMint, AegisColors.CloudBlue)
                        ),
                    ),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AEGIS//TRIAGE",
                    style = TextStyle(
                        fontFamily = ChakraPetchFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        letterSpacing = 1.2.sp,
                        brush = Brush.horizontalGradient(
                            colors = listOf(AegisColors.NeonMint, AegisColors.CloudBlue)
                        ),
                    ),
                )
                Text(
                    text = "MCI DRILL · OPERATION FAULTLINE · M6.9 EARTHQUAKE · SECTOR 4",
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisColors.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Simulate Network State segmented control
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SIMULATE NETWORK STATE",
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisColors.Muted,
                )
                Text(
                    text = if (uiState.hasDeviceConnectivity) "OS NET: ONLINE" else "OS NET: OFFLINE",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (uiState.hasDeviceConnectivity) AegisColors.CloudBlue else AegisColors.Muted,
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AegisColors.Surface)
                    .border(1.dp, AegisColors.Border, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NetworkToggleSegment(
                    label = "⚡ Offline Field",
                    selected = isOffline,
                    activeColor = AegisColors.NeonMint,
                    icon = Icons.Filled.Bolt,
                    testTag = "network_toggle_offline",
                    onClick = { onSelectNetworkMode(NetworkMode.OFFLINE_FIELD) },
                    modifier = Modifier.weight(1f),
                )
                NetworkToggleSegment(
                    label = "☁️ Online Uplink",
                    selected = !isOffline,
                    activeColor = AegisColors.CloudBlue,
                    icon = Icons.Filled.Cloud,
                    testTag = "network_toggle_online",
                    onClick = { onSelectNetworkMode(NetworkMode.ONLINE_UPLINK) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Truthful network status strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(modeAccent.copy(alpha = 0.10f))
                .border(1.dp, modeAccent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (isOffline) {
                    "NO CONNECTIVITY — all inference running on-device, air-gapped"
                } else {
                    "UPLINK ESTABLISHED — escalating to regional command via Firebase AI Logic"
                },
                style = MaterialTheme.typography.labelMedium,
                color = modeAccent,
                modifier = Modifier.testTag("network_status_strip"),
            )
        }

        // Cloud & Account controls bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AegisColors.Card)
                .border(1.dp, AegisColors.Border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.cloudStatusSummary,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = AegisColors.Foreground,
                        modifier = Modifier.testTag("cloud_status_text"),
                    )
                    if (uiState.authUser != null) {
                        Text(
                            text = uiState.authUser.email ?: "Signed in (${uiState.authUser.uid.take(8)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = AegisColors.CloudBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                if (uiState.authUser == null) {
                    OutlinedButton(
                        onClick = onOpenSignIn,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sign_in_cloud_button"),
                        border = BorderStroke(1.dp, AegisColors.CloudBlue.copy(alpha = 0.7f)),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = "Sign in to save to Cloud",
                            style = MaterialTheme.typography.labelMedium,
                            color = AegisColors.CloudBlue,
                        )
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onManualSync,
                            modifier = Modifier.testTag("manual_sync_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Sync,
                                contentDescription = "Sync patient records now",
                                tint = AegisColors.NeonMint,
                            )
                        }
                        IconButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Sign out of Google account",
                                tint = AegisColors.Muted,
                            )
                        }
                    }
                }
            }

            // Explicit guest-to-account import action (never automatic!)
            if (uiState.authUser != null && uiState.guestRecordCount > 0) {
                Button(
                    onClick = onImportGuestRecords,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("import_guest_records_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AegisColors.NeonMint,
                        contentColor = AegisColors.Background,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudUpload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Save ${uiState.guestRecordCount} local ${if (uiState.guestRecordCount == 1) "record" else "records"} to my account",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Horizontally scrollable module navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AegisDestination.entries.forEach { dest ->
                val isActive = dest == currentDestination
                val bg = if (isActive) AegisColors.NeonMintSoft else AegisColors.Surface
                val border = if (isActive) AegisColors.NeonMint else AegisColors.Border
                val textColor = if (isActive) AegisColors.NeonMint else AegisColors.Muted

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(if (isActive) 1.5.dp else 1.dp, border, RoundedCornerShape(12.dp))
                        .clickable { onNavigate(dest) }
                        .semantics { selected = isActive }
                        .testTag("nav_${dest.route}")
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = null,
                        tint = textColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = dest.navLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        ),
                        color = textColor,
                    )
                }
            }
        }

        // Global live triage counts: 3-column phone grid with Total occupying remaining 2 columns
        val counts = uiState.triageCounts
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlobalCountTile(
                    label = "IMMEDIATE",
                    count = counts[Triage.IMMEDIATE] ?: 0,
                    accent = AegisColors.TriageImmediate,
                    testTag = "global_count_immediate",
                    modifier = Modifier.weight(1f),
                )
                GlobalCountTile(
                    label = "DELAYED",
                    count = counts[Triage.DELAYED] ?: 0,
                    accent = AegisColors.TriageDelayed,
                    testTag = "global_count_delayed",
                    modifier = Modifier.weight(1f),
                )
                GlobalCountTile(
                    label = "MINIMAL",
                    count = counts[Triage.MINIMAL] ?: 0,
                    accent = AegisColors.TriageMinimal,
                    testTag = "global_count_minimal",
                    modifier = Modifier.weight(1f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                GlobalCountTile(
                    label = "EXPECTANT",
                    count = counts[Triage.EXPECTANT] ?: 0,
                    accent = AegisColors.Muted,
                    testTag = "global_count_expectant",
                    modifier = Modifier.weight(1f),
                )
                GlobalCountTile(
                    label = "TOTAL CASUALTIES",
                    count = uiState.patients.size,
                    accent = AegisColors.CloudBlue,
                    testTag = "global_count_total",
                    modifier = Modifier.weight(2f),
                )
            }
        }
    }
}

@Composable
private fun NetworkToggleSegment(
    label: String,
    selected: Boolean,
    activeColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) activeColor.copy(alpha = 0.20f) else Color.Transparent)
            .border(
                width = if (selected) 1.dp else 0.dp,
                color = if (selected) activeColor else Color.Transparent,
                shape = RoundedCornerShape(9.dp),
            )
            .clickable(onClick = onClick)
            .semantics { this.selected = selected }
            .testTag(testTag)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) activeColor else AegisColors.Muted,
            modifier = Modifier.size(15.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (selected) activeColor else AegisColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun GlobalCountTile(
    label: String,
    count: Int,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(AegisColors.Card)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag(testTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AegisColors.Muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = accent,
        )
    }
}
