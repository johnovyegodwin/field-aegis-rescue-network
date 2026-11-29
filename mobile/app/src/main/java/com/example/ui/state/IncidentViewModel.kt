package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AiOrchestrator
import com.example.data.local.LocalPatientRepository
import com.example.data.sync.SyncCoordinator
import com.example.data.sync.SyncOutcome
import com.example.domain.data.ScenarioData
import com.example.domain.engine.ContraindicationEngine
import com.example.domain.engine.PediatricEngine
import com.example.domain.engine.RegionalEngine
import com.example.domain.engine.RegionalSynthesis
import com.example.domain.engine.TriageEngine
import com.example.domain.engine.TriageEvaluation
import com.example.domain.model.AiResult
import com.example.domain.model.FieldTeam
import com.example.domain.model.Injury
import com.example.domain.model.NetworkMode
import com.example.domain.model.OnDeviceAiStatus
import com.example.domain.model.Patient
import com.example.domain.model.Transport
import com.example.domain.model.Triage
import com.example.domain.model.Vitals
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class SyncStateKind {
    LOCAL_ONLY,
    QUEUED,
    SYNCING,
    SYNCED,
    UNAVAILABLE,
}

enum class VitalsFilter(val label: String) {
    ALL("All"),
    STABLE("Stable"),
    UNSTABLE("Unstable"),
}

data class IntakeFormState(
    val team: FieldTeam = FieldTeam.ALPHA,
    val ageText: String = "30",
    val hrText: String = "110",
    val sbpText: String = "110",
    val dbpText: String = "70",
    val spo2Text: String = "96",
    val rrText: String = "22",
    val gcsText: String = "15",
    val ambulatory: Boolean = false,
    val injuries: Set<Injury> = emptySet(),
    val symptoms: String = "",
    val allergiesText: String = "",
    val medsText: String = "",
    val validationErrors: List<String> = emptyList(),
    val storageError: String? = null,
    val saving: Boolean = false,
) {
    fun previewEvaluation(): TriageEvaluation? {
        val age = ageText.trim().toIntOrNull() ?: return null
        val hr = hrText.trim().toIntOrNull() ?: return null
        val sbp = sbpText.trim().toIntOrNull() ?: return null
        val dbp = dbpText.trim().toIntOrNull() ?: return null
        val spo2 = spo2Text.trim().toIntOrNull() ?: return null
        val rr = rrText.trim().toIntOrNull() ?: return null
        val gcs = gcsText.trim().toIntOrNull() ?: return null
        if (age !in 0..130 || hr !in 0..300 || sbp !in 0..300 || dbp !in 0..200 ||
            spo2 !in 0..100 || rr !in 0..120 || gcs !in 3..15
        ) {
            return null
        }
        return TriageEngine.evaluate(
            age = age,
            ambulatory = ambulatory,
            vitals = Vitals(hr = hr, sbp = sbp, dbp = dbp, spo2 = spo2, rr = rr, gcs = gcs),
            injuries = injuries.toList(),
        )
    }

    fun previewWeightKg(): Double {
        val age = ageText.trim().toIntOrNull()?.coerceIn(0, 130) ?: 30
        return PediatricEngine.estimateWeightKg(age)
    }
}

data class BoardFilterState(
    val triageFilter: Triage? = null,
    val transportFilter: Transport? = null,
    val vitalsFilter: VitalsFilter = VitalsFilter.ALL,
)

data class AuthUserInfo(
    val uid: String,
    val email: String?,
)

data class IncidentUiState(
    val patients: List<Patient> = ScenarioData.bundledPatients,
    val selectedPatientId: String = "drill-a-02",
    val networkMode: NetworkMode = NetworkMode.OFFLINE_FIELD,
    val hasDeviceConnectivity: Boolean = false,
    val authUser: AuthUserInfo? = null,
    val localStoredCount: Int = 0,
    val pendingCount: Int = 0,
    val guestRecordCount: Int = 0,
    val syncState: SyncStateKind = SyncStateKind.LOCAL_ONLY,
    val syncDetailMessage: String? = null,
    val onDeviceAiStatus: OnDeviceAiStatus = OnDeviceAiStatus.CHECKING,
    val bedsideAiResults: Map<String, AiResult> = emptyMap(),
    val bedsideAiBusyPatientId: String? = null,
    val regionalSitrepResult: AiResult? = null,
    val regionalSitrepBusy: Boolean = false,
    val intakeForm: IntakeFormState = IntakeFormState(),
    val boardFilter: BoardFilterState = BoardFilterState(),
    val noticeBanner: String? = null,
) {
    val selectedPatient: Patient
        get() = patients.firstOrNull { it.id == selectedPatientId }
            ?: patients.firstOrNull { it.tag == ScenarioData.DEFAULT_SELECTED_TAG }
            ?: patients.first()

    val triageCounts: Map<Triage, Int>
        get() = Triage.entries.associateWith { t -> patients.count { it.triage == t } }

    val regionalSynthesis: RegionalSynthesis
        get() = RegionalEngine.synthesize(patients)

    val canSyncToCloud: Boolean
        get() = authUser != null && networkMode == NetworkMode.ONLINE_UPLINK && hasDeviceConnectivity

    val cloudStatusSummary: String
        get() = when {
            authUser == null -> {
                val count = localStoredCount
                if (count == 0) {
                    "12 drill records ready offline · Sign in to sync"
                } else {
                    "$count field ${if (count == 1) "record" else "records"} saved on this device · Sign in to sync"
                }
            }
            syncState == SyncStateKind.SYNCING -> "Syncing patient records…"
            syncState == SyncStateKind.UNAVAILABLE -> "Cloud unavailable. Records remain on this device."
            pendingCount > 0 -> "$pendingCount ${if (pendingCount == 1) "update" else "updates"} queued · Saved on this device"
            syncState == SyncStateKind.SYNCED -> "Patient records saved to Cloud"
            networkMode == NetworkMode.OFFLINE_FIELD -> "Offline Field Mode · Saved on this device"
            !hasDeviceConnectivity -> "No device connectivity · Saved on this device"
            else -> "Connected · Local cache ready"
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class IncidentViewModel(
    private val localRepository: LocalPatientRepository,
    private val syncCoordinator: SyncCoordinator,
    private val aiOrchestrator: AiOrchestrator,
    deviceConnectivityFlow: StateFlow<Boolean>,
) : ViewModel() {

    private val authUserFlow = MutableStateFlow<AuthUserInfo?>(null)
    private val activeScopeFlow = MutableStateFlow(LocalPatientRepository.GUEST_SCOPE)
    private val networkModeFlow = MutableStateFlow(NetworkMode.OFFLINE_FIELD)
    private val selectedPatientIdFlow = MutableStateFlow("drill-a-02")
    private val syncStateFlow = MutableStateFlow(SyncStateKind.LOCAL_ONLY)
    private val syncDetailFlow = MutableStateFlow<String?>(null)
    private val onDeviceStatusFlow = MutableStateFlow(OnDeviceAiStatus.CHECKING)
    private val bedsideResultsFlow = MutableStateFlow<Map<String, AiResult>>(emptyMap())
    private val bedsideBusyIdFlow = MutableStateFlow<String?>(null)
    private val regionalResultFlow = MutableStateFlow<AiResult?>(null)
    private val regionalBusyFlow = MutableStateFlow(false)
    private val intakeFormFlow = MutableStateFlow(IntakeFormState())
    private val boardFilterFlow = MutableStateFlow(BoardFilterState())
    private val noticeBannerFlow = MutableStateFlow<String?>(null)

    private var activeSyncJob: Job? = null
    private var currentScopeGeneration: Long = 0L

    private val patientsFlow = activeScopeFlow.flatMapLatest { scope ->
        localRepository.observeMergedPatients(scope)
    }

    private val pendingCountFlow = activeScopeFlow.flatMapLatest { scope ->
        localRepository.observePendingCount(scope)
    }

    private val storedCountFlow = activeScopeFlow.flatMapLatest { scope ->
        localRepository.observeStoredRecordCount(scope)
    }

    private val guestCountFlow = localRepository.observeStoredRecordCount(LocalPatientRepository.GUEST_SCOPE)

    private data class CoreSlice(
        val patients: List<Patient>,
        val selectedId: String,
        val networkMode: NetworkMode,
        val hasDeviceConnectivity: Boolean,
        val authUser: AuthUserInfo?,
    )

    private data class StorageSlice(
        val localStoredCount: Int,
        val pendingCount: Int,
        val guestRecordCount: Int,
        val syncState: SyncStateKind,
        val syncDetail: String?,
    )

    private data class AiSlice(
        val onDeviceStatus: OnDeviceAiStatus,
        val bedsideResults: Map<String, AiResult>,
        val bedsideBusyId: String?,
        val regionalResult: AiResult?,
        val regionalBusy: Boolean,
    )

    private val coreSliceFlow = combine(
        patientsFlow,
        selectedPatientIdFlow,
        networkModeFlow,
        deviceConnectivityFlow,
        authUserFlow,
    ) { patients, selectedId, networkMode, hasConnectivity, authUser ->
        CoreSlice(patients, selectedId, networkMode, hasConnectivity, authUser)
    }

    private val storageSliceFlow = combine(
        storedCountFlow,
        pendingCountFlow,
        guestCountFlow,
        syncStateFlow,
        syncDetailFlow,
    ) { stored, pending, guest, syncState, syncDetail ->
        StorageSlice(stored, pending, guest, syncState, syncDetail)
    }

    private val aiSliceFlow = combine(
        onDeviceStatusFlow,
        bedsideResultsFlow,
        bedsideBusyIdFlow,
        regionalResultFlow,
        regionalBusyFlow,
    ) { status, bedsideResults, bedsideBusy, regionalResult, regionalBusy ->
        AiSlice(status, bedsideResults, bedsideBusy, regionalResult, regionalBusy)
    }

    val uiState: StateFlow<IncidentUiState> = combine(
        coreSliceFlow,
        storageSliceFlow,
        aiSliceFlow,
        intakeFormFlow,
        combine(boardFilterFlow, noticeBannerFlow) { filter, notice -> filter to notice },
    ) { core, storage, ai, intake, (boardFilter, notice) ->
        IncidentUiState(
            patients = core.patients,
            selectedPatientId = core.selectedId,
            networkMode = core.networkMode,
            hasDeviceConnectivity = core.hasDeviceConnectivity,
            authUser = core.authUser,
            localStoredCount = storage.localStoredCount,
            pendingCount = storage.pendingCount,
            guestRecordCount = storage.guestRecordCount,
            syncState = storage.syncState,
            syncDetailMessage = storage.syncDetail,
            onDeviceAiStatus = ai.onDeviceStatus,
            bedsideAiResults = ai.bedsideResults,
            bedsideAiBusyPatientId = ai.bedsideBusyId,
            regionalSitrepResult = ai.regionalResult,
            regionalSitrepBusy = ai.regionalBusy,
            intakeForm = intake,
            boardFilter = boardFilter,
            noticeBanner = notice,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = IncidentUiState(),
    )

    init {
        viewModelScope.launch {
            onDeviceStatusFlow.value = aiOrchestrator.probeOnDeviceStatus()
        }
        viewModelScope.launch {
            var previouslyConnected = deviceConnectivityFlow.value
            deviceConnectivityFlow.collect { isConnected ->
                if (!previouslyConnected && isConnected) {
                    triggerSyncIfEligible()
                }
                previouslyConnected = isConnected
            }
        }
    }

    fun setNetworkMode(mode: NetworkMode) {
        networkModeFlow.value = mode
        if (mode == NetworkMode.ONLINE_UPLINK) {
            triggerSyncIfEligible()
        }
    }

    fun onAppResumed() {
        triggerSyncIfEligible()
    }

    /**
     * Updates authenticated identity and switches active Room cache scope cleanly.
     * Guest records are NEVER automatically transferred into the account.
     */
    fun onAuthStateChanged(uid: String?, email: String?) {
        val prevUid = authUserFlow.value?.uid
        if (prevUid == uid && authUserFlow.value?.email == email) return

        activeSyncJob?.cancel()
        currentScopeGeneration = syncCoordinator.invalidateActiveScope()

        if (uid.isNullOrBlank()) {
            authUserFlow.value = null
            activeScopeFlow.value = LocalPatientRepository.GUEST_SCOPE
            syncStateFlow.value = SyncStateKind.LOCAL_ONLY
            syncDetailFlow.value = null
            // Reset account-specific transient AI outputs on sign-out so nothing leaks across accounts
            bedsideResultsFlow.value = emptyMap()
            regionalResultFlow.value = null
            selectedPatientIdFlow.value = "drill-a-02"
        } else {
            authUserFlow.value = AuthUserInfo(uid = uid, email = email)
            activeScopeFlow.value = uid
            syncStateFlow.value = SyncStateKind.QUEUED
            syncDetailFlow.value = null
            bedsideResultsFlow.value = emptyMap()
            regionalResultFlow.value = null
            triggerSyncIfEligible()
        }
    }

    fun importGuestRecordsToAccount() {
        val uid = authUserFlow.value?.uid ?: return
        viewModelScope.launch {
            try {
                val count = localRepository.importGuestRecordsToAccount(uid)
                if (count > 0) {
                    noticeBannerFlow.value = "Saved $count local ${if (count == 1) "record" else "records"} to your account."
                    triggerSyncIfEligible()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                noticeBannerFlow.value = "Unable to import local records. Your guest records remain intact on this device."
            }
        }
    }

    fun triggerManualSync() {
        val user = authUserFlow.value
        if (user == null) {
            noticeBannerFlow.value = "Sign in with Google to sync patient records to Cloud."
            return
        }
        if (networkModeFlow.value != NetworkMode.ONLINE_UPLINK) {
            noticeBannerFlow.value = "Switch to Online Uplink to sync queued records."
            return
        }
        if (!uiState.value.hasDeviceConnectivity) {
            syncStateFlow.value = SyncStateKind.UNAVAILABLE
            syncDetailFlow.value = "No device connectivity."
            return
        }
        triggerSyncIfEligible()
    }

    private fun triggerSyncIfEligible() {
        val user = authUserFlow.value ?: return
        if (networkModeFlow.value != NetworkMode.ONLINE_UPLINK) return
        if (!uiState.value.hasDeviceConnectivity) {
            syncStateFlow.value = SyncStateKind.UNAVAILABLE
            return
        }
        if (activeSyncJob?.isActive == true) return

        val gen = currentScopeGeneration
        activeSyncJob = viewModelScope.launch {
            syncStateFlow.value = SyncStateKind.SYNCING
            syncDetailFlow.value = null
            when (val outcome = syncCoordinator.synchronize(user.uid, gen)) {
                is SyncOutcome.Synced -> {
                    if (gen == currentScopeGeneration) {
                        syncStateFlow.value = SyncStateKind.SYNCED
                        syncDetailFlow.value = null
                    }
                }
                is SyncOutcome.PartialFailure -> {
                    if (gen == currentScopeGeneration) {
                        syncStateFlow.value = SyncStateKind.UNAVAILABLE
                        syncDetailFlow.value = outcome.reason
                    }
                }
                is SyncOutcome.Unavailable -> {
                    if (gen == currentScopeGeneration) {
                        syncStateFlow.value = SyncStateKind.UNAVAILABLE
                        syncDetailFlow.value = outcome.reason
                    }
                }
                SyncOutcome.Skipped -> Unit
            }
        }
    }

    fun selectPatient(patientId: String) {
        selectedPatientIdFlow.value = patientId
    }

    fun clearNoticeBanner() {
        noticeBannerFlow.value = null
    }

    // --- Intake Form Updates ---

    fun updateIntakeTeam(team: FieldTeam) {
        intakeFormFlow.update { it.copy(team = team, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeAge(value: String) {
        intakeFormFlow.update { it.copy(ageText = value, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeHr(value: String) {
        intakeFormFlow.update { it.copy(hrText = value, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeSbp(value: String) {
        intakeFormFlow.update { it.copy(sbpText = value, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeDbp(value: String) {
        intakeFormFlow.update { it.copy(dbpText = value, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeSpo2(value: String) {
        intakeFormFlow.update { it.copy(spo2Text = value, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeRr(value: String) {
        intakeFormFlow.update { it.copy(rrText = value, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeGcs(value: String) {
        intakeFormFlow.update { it.copy(gcsText = value, validationErrors = emptyList(), storageError = null) }
    }

    fun updateIntakeAmbulatory(ambulatory: Boolean) {
        intakeFormFlow.update { it.copy(ambulatory = ambulatory, validationErrors = emptyList(), storageError = null) }
    }

    fun toggleIntakeInjury(injury: Injury) {
        intakeFormFlow.update { form ->
            val updated = if (injury in form.injuries) form.injuries - injury else form.injuries + injury
            form.copy(injuries = updated, storageError = null)
        }
    }

    fun updateIntakeSymptoms(value: String) {
        intakeFormFlow.update { it.copy(symptoms = value, validationErrors = emptyList(), storageError = null) }
    }

    fun appendDictatedSymptoms(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isEmpty()) return
        intakeFormFlow.update { form ->
            val combined = if (form.symptoms.isBlank()) clean else "${form.symptoms.trim()} $clean"
            form.copy(symptoms = combined.take(1000))
        }
    }

    fun updateIntakeAllergies(value: String) {
        intakeFormFlow.update { it.copy(allergiesText = value, storageError = null) }
    }

    fun updateIntakeMeds(value: String) {
        intakeFormFlow.update { it.copy(medsText = value, storageError = null) }
    }

    /**
     * Validates intake, saves locally in a SQLite transaction first, selects the patient,
     * clears clinical text/injuries while preserving team/default vitals, triggers non-blocking
     * bedside assessment, and navigates to Bedside AI Triage.
     */
    fun registerIntakePatient(onNavigateToBedside: () -> Unit) {
        val form = intakeFormFlow.value
        if (form.saving) return

        val age = form.ageText.trim().toIntOrNull()
        val hr = form.hrText.trim().toIntOrNull()
        val sbp = form.sbpText.trim().toIntOrNull()
        val dbp = form.dbpText.trim().toIntOrNull()
        val spo2 = form.spo2Text.trim().toIntOrNull()
        val rr = form.rrText.trim().toIntOrNull()
        val gcs = form.gcsText.trim().toIntOrNull()

        val validation = TriageEngine.validateIntake(age, hr, sbp, dbp, spo2, rr, gcs, form.symptoms)
        if (!validation.valid) {
            intakeFormFlow.update { it.copy(validationErrors = validation.errors, storageError = null) }
            return
        }

        val vitals = Vitals(hr = hr!!, sbp = sbp!!, dbp = dbp!!, spo2 = spo2!!, rr = rr!!, gcs = gcs!!)
        val injuries = form.injuries.toList()
        val evaluation = TriageEngine.evaluate(
            age = age!!,
            ambulatory = form.ambulatory,
            vitals = vitals,
            injuries = injuries,
        )

        val currentPatients = uiState.value.patients
        val nextTag = TriageEngine.nextAvailableTag(form.team.displayName, currentPatients)
        val newPatient = Patient(
            id = "pat-${UUID.randomUUID()}",
            tag = nextTag,
            team = form.team.displayName,
            age = age,
            weightKg = PediatricEngine.estimateWeightKg(age),
            ambulatory = form.ambulatory,
            vitals = vitals,
            injuries = injuries,
            allergies = TriageEngine.parseCommaList(form.allergiesText),
            meds = TriageEngine.parseCommaList(form.medsText),
            symptoms = form.symptoms.trim().take(1000),
            triage = evaluation.triage,
            transport = Transport.AWAITING,
            createdAt = System.currentTimeMillis(),
            rationale = evaluation.rationale,
        )

        intakeFormFlow.update { it.copy(saving = true, validationErrors = emptyList(), storageError = null) }
        val scope = activeScopeFlow.value

        viewModelScope.launch {
            try {
                // Save locally in SQLite transaction BEFORE any cloud request
                localRepository.savePatientLocally(scope, newPatient)
                selectedPatientIdFlow.value = newPatient.id

                // Clear symptoms, allergies, medications, and injuries while retaining team & default vitals
                intakeFormFlow.value = IntakeFormState(
                    team = form.team,
                    ageText = "30",
                    hrText = "110",
                    sbpText = "110",
                    dbpText = "70",
                    spo2Text = "96",
                    rrText = "22",
                    gcsText = "15",
                    ambulatory = false,
                )

                noticeBannerFlow.value = "Registered ${newPatient.tag} (${newPatient.triage.label}) locally."
                onNavigateToBedside()

                // Non-blocking bedside assessment and cloud sync
                runBedsideAssessmentForPatient(newPatient)
                triggerSyncIfEligible()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Preserve entered form values on storage failure
                intakeFormFlow.update {
                    it.copy(
                        saving = false,
                        storageError = "Patient could not be saved on this device. Please retry before clearing the intake.",
                    )
                }
            }
        }
    }

    fun updatePatientTransport(patientId: String, newTransport: Transport) {
        val patient = uiState.value.patients.firstOrNull { it.id == patientId } ?: return
        if (patient.transport == newTransport) return

        val updated = patient.copy(transport = newTransport)
        val scope = activeScopeFlow.value
        viewModelScope.launch {
            try {
                localRepository.savePatientLocally(scope, updated)
                if (authUserFlow.value != null) {
                    syncStateFlow.value = SyncStateKind.QUEUED
                    triggerSyncIfEligible()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                noticeBannerFlow.value = "Could not save transport update locally. Please retry."
            }
        }
    }

    // --- Board Filters ---

    fun setBoardTriageFilter(triage: Triage?) {
        boardFilterFlow.update { it.copy(triageFilter = triage) }
    }

    fun setBoardTransportFilter(transport: Transport?) {
        boardFilterFlow.update { it.copy(transportFilter = transport) }
    }

    fun setBoardVitalsFilter(vitalsFilter: VitalsFilter) {
        boardFilterFlow.update { it.copy(vitalsFilter = vitalsFilter) }
    }

    fun resetBoardFilters() {
        boardFilterFlow.value = BoardFilterState()
    }

    // --- AI Actions ---

    fun runBedsideAssessment(patientId: String) {
        val patient = uiState.value.patients.firstOrNull { it.id == patientId } ?: return
        runBedsideAssessmentForPatient(patient)
    }

    private fun runBedsideAssessmentForPatient(patient: Patient) {
        if (bedsideBusyIdFlow.value == patient.id) return
        bedsideBusyIdFlow.value = patient.id
        val mode = networkModeFlow.value
        val hasConnectivity = uiState.value.hasDeviceConnectivity
        val alerts = ContraindicationEngine.evaluate(patient)

        viewModelScope.launch {
            try {
                val result = aiOrchestrator.runBedsideAssessment(
                    patient = patient,
                    alerts = alerts,
                    networkMode = mode,
                    hasRealConnectivity = hasConnectivity,
                )
                bedsideResultsFlow.update { it + (patient.id to result) }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (bedsideBusyIdFlow.value == patient.id) {
                    bedsideBusyIdFlow.value = null
                }
            }
        }
    }

    fun generateRegionalSitrep() {
        if (regionalBusyFlow.value) return
        regionalBusyFlow.value = true
        val synthesis = uiState.value.regionalSynthesis
        val mode = networkModeFlow.value
        val hasConnectivity = uiState.value.hasDeviceConnectivity

        viewModelScope.launch {
            try {
                val result = aiOrchestrator.runRegionalSitrep(
                    synthesis = synthesis,
                    networkMode = mode,
                    hasRealConnectivity = hasConnectivity,
                )
                regionalResultFlow.value = result
            } catch (e: CancellationException) {
                throw e
            } finally {
                regionalBusyFlow.value = false
            }
        }
    }

    class Factory(
        private val localRepository: LocalPatientRepository,
        private val syncCoordinator: SyncCoordinator,
        private val aiOrchestrator: AiOrchestrator,
        private val deviceConnectivityFlow: StateFlow<Boolean>,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return IncidentViewModel(
                localRepository = localRepository,
                syncCoordinator = syncCoordinator,
                aiOrchestrator = aiOrchestrator,
                deviceConnectivityFlow = deviceConnectivityFlow,
            ) as T
        }
    }
}
