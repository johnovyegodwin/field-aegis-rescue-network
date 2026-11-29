package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.firebase.GoogleAuthHelper
import com.example.domain.model.AiResult
import com.example.domain.model.AiSource
import com.example.domain.model.NetworkMode
import com.example.domain.model.OnDeviceAiStatus
import com.example.domain.model.Patient
import com.example.domain.model.Triage
import com.example.ui.theme.AegisColors
import com.example.ui.theme.JetBrainsMonoFontFamily

fun triageAccentColor(triage: Triage): Color = when (triage) {
    Triage.IMMEDIATE -> AegisColors.TriageImmediate
    Triage.DELAYED -> AegisColors.TriageDelayed
    Triage.MINIMAL -> AegisColors.TriageMinimal
    Triage.EXPECTANT -> AegisColors.TriageExpectant
}

fun triageOnSolidColor(triage: Triage): Color = when (triage) {
    Triage.IMMEDIATE -> AegisColors.TriageImmediateOnSolid
    Triage.DELAYED -> AegisColors.TriageDelayedOnSolid
    Triage.MINIMAL -> AegisColors.TriageMinimalOnSolid
    Triage.EXPECTANT -> AegisColors.TriageExpectantOnSolid
}

@Composable
fun TacticalBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AegisColors.Background)
            .drawBehind {
                // Subtle tactical grid
                val step = 36.dp.toPx()
                val gridColor = Color.White.copy(alpha = 0.032f)
                var x = 0f
                while (x <= size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }

                // Subtle mint top-left glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AegisColors.NeonMint.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.06f),
                        radius = size.width * 0.65f,
                    ),
                    radius = size.width * 0.65f,
                    center = Offset(size.width * 0.12f, size.height * 0.06f),
                )

                // Subtle cloud-blue bottom-right glow
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AegisColors.CloudBlue.copy(alpha = 0.07f), Color.Transparent),
                        center = Offset(size.width * 0.90f, size.height * 0.85f),
                        radius = size.width * 0.70f,
                    ),
                    radius = size.width * 0.70f,
                    center = Offset(size.width * 0.90f, size.height * 0.85f),
                )
            },
    ) {
        content()
    }
}

@Composable
fun TacticalCard(
    modifier: Modifier = Modifier,
    borderColor: Color = AegisColors.Border,
    containerColor: Color = AegisColors.Card,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun TriageBadge(
    triage: Triage,
    modifier: Modifier = Modifier,
) {
    val bg = triageAccentColor(triage)
    val fg = triageOnSolidColor(triage)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = triage.label.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
            ),
            color = fg,
        )
    }
}

@Composable
fun ClinicalNoticeBanner(
    text: String = "Drill & decision-support tool for trained responders. Confirm vitals, allergies, contraindications, and certified local medical protocol before treatment.",
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(AegisColors.Surface)
            .border(1.dp, AegisColors.Border, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Filled.VerifiedUser,
            contentDescription = "Clinical verification notice",
            tint = AegisColors.CloudBlue,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = AegisColors.Muted,
        )
    }
}

@Composable
fun PatientSelectorStrip(
    patients: List<Patient>,
    selectedPatientId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = "ACTIVE CASUALTY SELECTOR",
            style = MaterialTheme.typography.labelSmall,
            color = AegisColors.Muted,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            patients.forEach { patient ->
                val isSelected = patient.id == selectedPatientId
                val accent = triageAccentColor(patient.triage)
                val borderColor = if (isSelected) AegisColors.NeonMint else AegisColors.Border
                val bg = if (isSelected) AegisColors.CardElevated else AegisColors.Surface
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(if (isSelected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { onSelect(patient.id) }
                        .semantics { selected = isSelected }
                        .testTag("patient_chip_${patient.tag}")
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Column {
                        Text(
                            text = patient.tag,
                            style = MaterialTheme.typography.titleSmall,
                            color = AegisColors.Foreground,
                        )
                        Text(
                            text = "${patient.age}y · ${patient.team}",
                            style = MaterialTheme.typography.labelSmall,
                            color = AegisColors.Muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun InferenceTelemetryCard(
    title: String,
    networkMode: NetworkMode,
    onDeviceStatus: OnDeviceAiStatus,
    result: AiResult?,
    isBusy: Boolean,
    actionLabel: String,
    actionTestTag: String,
    onRunAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val intentLine = if (networkMode == NetworkMode.OFFLINE_FIELD) {
        "⚡ On-device inference requested | 0ms Network Latency | Air-Gapped | \$0 Cloud Cost"
    } else {
        "☁️ Cloud Gemini escalation via Firebase AI Logic | Regional Synthesis Active"
    }

    val accent = if (networkMode == NetworkMode.OFFLINE_FIELD) AegisColors.NeonMint else AegisColors.CloudBlue

    TacticalCard(
        modifier = modifier,
        borderColor = accent.copy(alpha = 0.4f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = if (networkMode == NetworkMode.OFFLINE_FIELD) Icons.Filled.Memory else Icons.Filled.Cloud,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = AegisColors.Foreground,
                )
            }
        }

        // Inference Telemetry strip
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
                text = "INFERENCE TELEMETRY",
                style = MaterialTheme.typography.labelSmall,
                color = accent,
            )
            Text(
                text = intentLine,
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.Foreground,
            )
            if (networkMode == NetworkMode.OFFLINE_FIELD) {
                Text(
                    text = "Device probe: ${onDeviceStatus.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AegisColors.Muted,
                )
            }
        }

        Button(
            onClick = onRunAction,
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag(actionTestTag),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent,
                contentColor = AegisColors.Background,
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = AegisColors.Background,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (networkMode == NetworkMode.OFFLINE_FIELD) "Running local inference…" else "Escalating via Firebase AI Logic…",
                    style = MaterialTheme.typography.labelLarge,
                )
            } else {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        if (result != null) {
            val sourceColor = when (result.source) {
                AiSource.CLOUD -> AegisColors.CloudBlue
                AiSource.ANDROID_ON_DEVICE -> AegisColors.NeonMint
                AiSource.RULES -> AegisColors.TriageDelayed
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AegisColors.Surface)
                    .border(1.dp, sourceColor.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "ENGINE: ${result.source.displayName.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = sourceColor,
                    )
                    Text(
                        text = "${result.ms} ms",
                        style = MaterialTheme.typography.labelMedium,
                        color = AegisColors.Muted,
                    )
                }

                Text(
                    text = result.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AegisColors.Foreground,
                )

                if (!result.note.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AegisColors.AlertWarningBg)
                            .padding(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Fallback telemetry note",
                            tint = AegisColors.AlertWarning,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = result.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = AegisColors.Foreground,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Google Sign-In dialog with Continue with Google and Close ONLY.
 * No anonymous account creation or extra login providers.
 */
@Composable
fun GoogleSignInSheetDialog(
    onDismiss: () -> Unit,
    onSignedIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        containerColor = AegisColors.Card,
        titleContentColor = AegisColors.Foreground,
        textContentColor = AegisColors.Foreground,
        icon = {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = "Cloud account security",
                tint = AegisColors.NeonMint,
            )
        },
        title = {
            Text(
                text = "Sign in to Cloud Sync",
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sign in with Google to synchronize private, owner-scoped casualty records to Cloud Firestore. Unsigned field records stay safely on this device and are never imported automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AegisColors.Muted,
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.AlertCritical,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(AegisColors.AlertCriticalBg)
                            .padding(10.dp),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    isLoading = true
                    errorMessage = null
                    GoogleAuthHelper.onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        scope = scope,
                        onAuthSuccess = {
                            isLoading = false
                            onSignedIn()
                        },
                        onAuthError = { msg ->
                            isLoading = false
                            errorMessage = msg
                        },
                        onAuthCancelled = {
                            isLoading = false
                        },
                    )
                },
                enabled = !isLoading,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("continue_with_google_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AegisColors.NeonMint,
                    contentColor = AegisColors.Background,
                ),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        color = AegisColors.Background,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Signing in…")
                } else {
                    Text("Continue with Google")
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !isLoading,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("close_sign_in_button"),
                border = BorderStroke(1.dp, AegisColors.BorderStrong),
            ) {
                Text("Close", color = AegisColors.Foreground)
            }
        },
    )
}
