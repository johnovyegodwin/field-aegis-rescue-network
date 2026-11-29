package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.engine.TriageEngine
import com.example.domain.model.FieldTeam
import com.example.domain.model.Injury
import com.example.ui.components.ClinicalNoticeBanner
import com.example.ui.components.TacticalCard
import com.example.ui.components.TriageBadge
import com.example.ui.components.triageAccentColor
import com.example.ui.state.IncidentUiState
import com.example.ui.state.IncidentViewModel
import com.example.ui.theme.AegisColors
import com.example.ui.theme.JetBrainsMonoFontFamily

fun LazyListScope.intakeScreenContent(
    uiState: IncidentUiState,
    viewModel: IncidentViewModel,
    onNavigateToBedside: () -> Unit,
) {
    item(key = "intake_main") {
        IntakeFormBody(
            uiState = uiState,
            viewModel = viewModel,
            onNavigateToBedside = onNavigateToBedside,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IntakeFormBody(
    uiState: IncidentUiState,
    viewModel: IncidentViewModel,
    onNavigateToBedside: () -> Unit,
) {
    val form = uiState.intakeForm
    val previewEval = form.previewEvaluation()
    val previewWeight = form.previewWeightKg()
    val nextTag = TriageEngine.nextAvailableTag(form.team.displayName, uiState.patients)

    val context = LocalContext.current
    val speechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    var isListening by remember { mutableStateOf(false) }
    var dictationNotice by remember { mutableStateOf<String?>(null) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                speechRecognizer?.destroy()
            } catch (_: Exception) {
                // Ignore cleanup failure
            }
            speechRecognizer = null
        }
    }

    fun startDictation() {
        if (!speechAvailable) {
            dictationNotice = "Voice dictation is unavailable on this device. Enter symptoms manually."
            return
        }
        try {
            speechRecognizer?.destroy()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(
                object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        dictationNotice = "Listening for clinical notes…"
                    }

                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        isListening = false
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        dictationNotice = "Voice dictation unavailable right now (code $error). Type symptoms directly."
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull().orEmpty()
                        if (spoken.isNotBlank()) {
                            viewModel.appendDictatedSymptoms(spoken)
                            dictationNotice = "Appended voice note."
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                }
            )
            speechRecognizer = recognizer
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            recognizer.startListening(intent)
        } catch (_: Exception) {
            isListening = false
            dictationNotice = "Could not start speech recognizer on this device. Type symptoms manually."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            startDictation()
        } else {
            dictationNotice = "Microphone permission denied. You can continue entering symptoms via keyboard."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header + Live Deterministic START Preview
        TacticalCard(
            borderColor = previewEval?.let { triageAccentColor(it.triage).copy(alpha = 0.6f) } ?: AegisColors.Border,
        ) {
            Text(
                text = "01 · CAPTURE",
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.NeonMint,
            )
            Text(
                text = "Patient Intake",
                style = MaterialTheme.typography.headlineMedium,
                color = AegisColors.Foreground,
            )
            Text(
                text = "Rapid point-of-injury registration with live deterministic START/JumpSTART-style preview. Saves to on-device SQLite before any cloud sync.",
                style = MaterialTheme.typography.bodySmall,
                color = AegisColors.Muted,
            )

            // Live Preview Panel
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AegisColors.Surface)
                    .border(1.dp, AegisColors.Border, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .testTag("intake_live_preview"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "LIVE TRIAGE PREVIEW",
                        style = MaterialTheme.typography.labelSmall,
                        color = AegisColors.CloudBlue,
                    )
                    if (previewEval != null) {
                        TriageBadge(triage = previewEval.triage)
                    } else {
                        Text(
                            text = "ENTER VALID VITALS",
                            style = MaterialTheme.typography.labelSmall,
                            color = AegisColors.AlertWarning,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    PreviewMetaItem("NEXT TAG", nextTag)
                    PreviewMetaItem("TEAM", form.team.displayName)
                    PreviewMetaItem("EST. WEIGHT", "${previewWeight.toInt()} kg")
                }

                if (previewEval != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "RATIONALE",
                            style = MaterialTheme.typography.labelSmall,
                            color = AegisColors.Muted,
                        )
                        previewEval.rationale.forEach { reason ->
                            Text(
                                text = "• $reason",
                                style = MaterialTheme.typography.bodySmall,
                                color = AegisColors.Foreground,
                            )
                        }
                    }
                }
            }
        }

        // Team Selector & Demographics
        TacticalCard {
            Text(
                text = "FIELD TEAM & DEMOGRAPHICS",
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.CloudBlue,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FieldTeam.entries.forEach { team ->
                    val selected = form.team == team
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.updateIntakeTeam(team) },
                        label = { Text(team.displayName) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("intake_team_${team.displayName.lowercase()}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AegisColors.NeonMintSoft,
                            selectedLabelColor = AegisColors.NeonMint,
                            selectedLeadingIconColor = AegisColors.NeonMint,
                            containerColor = AegisColors.Surface,
                            labelColor = AegisColors.Muted,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumericInputField(
                    label = "Age (yrs)",
                    value = form.ageText,
                    onValueChange = viewModel::updateIntakeAge,
                    testTag = "intake_age_input",
                    modifier = Modifier.weight(1f),
                )
                Row(
                    modifier = Modifier
                        .weight(1.3f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(AegisColors.Surface)
                        .border(1.dp, AegisColors.Border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Walking Wounded",
                            style = MaterialTheme.typography.labelLarge,
                            color = AegisColors.Foreground,
                        )
                        Text(
                            text = "Ambulatory",
                            style = MaterialTheme.typography.labelSmall,
                            color = AegisColors.Muted,
                        )
                    }
                    Switch(
                        checked = form.ambulatory,
                        onCheckedChange = viewModel::updateIntakeAmbulatory,
                        modifier = Modifier.testTag("intake_ambulatory_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = AegisColors.Background,
                            checkedTrackColor = AegisColors.NeonMint,
                        ),
                    )
                }
            }
        }

        // Vitals 2-column grid
        TacticalCard {
            Text(
                text = "PHYSIOLOGICAL VITALS",
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.CloudBlue,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NumericInputField("HR (bpm)", form.hrText, viewModel::updateIntakeHr, "intake_hr_input", Modifier.weight(1f))
                NumericInputField("SpO₂ (%)", form.spo2Text, viewModel::updateIntakeSpo2, "intake_spo2_input", Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NumericInputField("SBP (mmHg)", form.sbpText, viewModel::updateIntakeSbp, "intake_sbp_input", Modifier.weight(1f))
                NumericInputField("DBP (mmHg)", form.dbpText, viewModel::updateIntakeDbp, "intake_dbp_input", Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NumericInputField("RR (/min)", form.rrText, viewModel::updateIntakeRr, "intake_rr_input", Modifier.weight(1f))
                NumericInputField("GCS (3-15)", form.gcsText, viewModel::updateIntakeGcs, "intake_gcs_input", Modifier.weight(1f))
            }
        }

        // Injuries & Clinical History
        TacticalCard {
            Text(
                text = "INJURY MECHANISMS",
                style = MaterialTheme.typography.labelMedium,
                color = AegisColors.CloudBlue,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Injury.entries.forEach { injury ->
                    val selected = injury in form.injuries
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.toggleIntakeInjury(injury) },
                        label = { Text(injury.label) },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("intake_injury_${injury.code}"),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AegisColors.TriageImmediateBg,
                            selectedLabelColor = AegisColors.TriageImmediate,
                            selectedLeadingIconColor = AegisColors.TriageImmediate,
                            containerColor = AegisColors.Surface,
                            labelColor = AegisColors.Muted,
                        ),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "SYMPTOMS & FIELD NOTES",
                    style = MaterialTheme.typography.labelMedium,
                    color = AegisColors.CloudBlue,
                )
                OutlinedButton(
                    onClick = {
                        if (isListening) {
                            speechRecognizer?.stopListening()
                            isListening = false
                        } else if (!speechAvailable) {
                            dictationNotice = "Voice dictation is not supported on this device. Type symptoms below."
                        } else {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                startDictation()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("intake_dictate_button"),
                    border = BorderStroke(
                        1.dp,
                        if (isListening) AegisColors.TriageImmediate else AegisColors.BorderStrong,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Icon(
                        imageVector = if (speechAvailable) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = "Voice dictation",
                        tint = if (isListening) AegisColors.TriageImmediate else AegisColors.NeonMint,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isListening) "Stop" else "Dictate",
                        style = MaterialTheme.typography.labelMedium,
                        color = AegisColors.Foreground,
                    )
                }
            }

            if (!dictationNotice.isNullOrBlank()) {
                Text(
                    text = dictationNotice!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = AegisColors.Muted,
                )
            }

            TacticalTextField(
                label = "Presenting symptoms & scene observations",
                value = form.symptoms,
                onValueChange = viewModel::updateIntakeSymptoms,
                minLines = 3,
                testTag = "intake_symptoms_input",
            )
            TacticalTextField(
                label = "Allergies (comma-separated, e.g., penicillin, latex)",
                value = form.allergiesText,
                onValueChange = viewModel::updateIntakeAllergies,
                minLines = 1,
                testTag = "intake_allergies_input",
            )
            TacticalTextField(
                label = "Current medications (comma-separated, e.g., warfarin)",
                value = form.medsText,
                onValueChange = viewModel::updateIntakeMeds,
                minLines = 1,
                testTag = "intake_meds_input",
            )
        }

        // Validation / Storage errors
        if (form.validationErrors.isNotEmpty() || !form.storageError.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AegisColors.AlertCriticalBg)
                    .border(1.dp, AegisColors.AlertCritical, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .testTag("intake_error_box"),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                form.storageError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AegisColors.Foreground,
                    )
                }
                form.validationErrors.forEach { err ->
                    Text(
                        text = "• $err",
                        style = MaterialTheme.typography.bodySmall,
                        color = AegisColors.Foreground,
                    )
                }
            }
        }

        Button(
            onClick = { viewModel.registerIntakePatient(onNavigateToBedside) },
            enabled = !form.saving,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("intake_register_button"),
            colors = ButtonDefaults.buttonColors(
                containerColor = AegisColors.NeonMint,
                contentColor = AegisColors.Background,
            ),
            shape = RoundedCornerShape(12.dp),
        ) {
            if (form.saving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = AegisColors.Background,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                Text("Saving locally…")
            } else {
                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Triage & register patient",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        ClinicalNoticeBanner()
        Box(modifier = Modifier.padding(bottom = 12.dp))
    }
}

@Composable
private fun PreviewMetaItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = AegisColors.Muted,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
            color = AegisColors.Foreground,
        )
    }
}

@Composable
private fun NumericInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { raw ->
            // Accept digits (and allow empty during editing) while validating pasted strings cleanly
            val cleaned = raw.filter { it.isDigit() }.take(4)
            onValueChange(cleaned)
        },
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = MaterialTheme.typography.titleSmall.copy(
            fontFamily = JetBrainsMonoFontFamily,
            color = AegisColors.Foreground,
        ),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AegisColors.NeonMint,
            unfocusedBorderColor = AegisColors.BorderStrong,
            focusedContainerColor = AegisColors.Surface,
            unfocusedContainerColor = AegisColors.Surface,
            focusedLabelColor = AegisColors.NeonMint,
            unfocusedLabelColor = AegisColors.Muted,
            cursorColor = AegisColors.NeonMint,
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.testTag(testTag),
    )
}

@Composable
private fun TacticalTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    minLines: Int,
    testTag: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        minLines = minLines,
        maxLines = if (minLines > 1) 5 else 2,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = AegisColors.Foreground),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = AegisColors.NeonMint,
            unfocusedBorderColor = AegisColors.BorderStrong,
            focusedContainerColor = AegisColors.Surface,
            unfocusedContainerColor = AegisColors.Surface,
            focusedLabelColor = AegisColors.NeonMint,
            unfocusedLabelColor = AegisColors.Muted,
            cursorColor = AegisColors.NeonMint,
        ),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    )
}
