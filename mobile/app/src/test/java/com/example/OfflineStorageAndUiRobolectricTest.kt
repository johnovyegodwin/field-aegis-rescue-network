package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.AiOrchestrator
import com.example.data.ai.CloudAiGateway
import com.example.data.ai.OnDeviceAiGateway
import com.example.data.firebase.CloudSyncGateway
import com.example.data.local.AegisDatabase
import com.example.data.local.LocalPatientRepository
import com.example.data.local.RemotePatientSnapshot
import com.example.data.sync.SyncCoordinator
import com.example.data.sync.SyncOutcome
import com.example.domain.data.ScenarioData
import com.example.domain.model.Injury
import com.example.domain.model.NetworkMode
import com.example.domain.model.OnDeviceAiStatus
import com.example.domain.model.Patient
import com.example.domain.model.Transport
import com.example.domain.model.Triage
import com.example.domain.model.Vitals
import com.example.ui.AegisTriageApp
import com.example.ui.state.IncidentViewModel
import com.example.ui.theme.AegisTriageTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class OfflineStorageAndUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var database: AegisDatabase
    private lateinit var localRepo: LocalPatientRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AegisDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        localRepo = LocalPatientRepository(database)
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun sampleNewPatient(id: String = "pat-new-1", tag: String = "A-04"): Patient = Patient(
        id = id,
        tag = tag,
        team = "Alpha",
        age = 31,
        weightKg = 70.0,
        ambulatory = false,
        vitals = Vitals(hr = 128, sbp = 86, dbp = 54, spo2 = 91, rr = 26, gcs = 14),
        injuries = listOf(Injury.HEMORRHAGE),
        allergies = listOf("penicillin"),
        meds = emptyList(),
        symptoms = "Laceration right thigh",
        triage = Triage.IMMEDIATE,
        transport = Transport.AWAITING,
        createdAt = 1_800_000_000_000L,
        rationale = listOf("Perfusion compromised"),
    )

    // 12. SQLite writes survive repository reload and remain pending until acknowledged by exact revision
    @Test
    fun `sqlite writes survive repository reload and remain pending until exact revision acknowledged`() = runBlocking {
        val patient = sampleNewPatient()
        val rev1 = localRepo.savePatientLocally("uid_alice", patient)

        // Instantiate a fresh repository instance over the same SQLite DB (simulating reload)
        val reloadedRepo = LocalPatientRepository(database)
        val merged = reloadedRepo.getMergedPatients("uid_alice")
        assertEquals(13, merged.size)
        assertTrue(merged.any { it.id == patient.id && it.tag == "A-04" })

        val pending = reloadedRepo.getPendingOutbox("uid_alice")
        assertEquals(1, pending.size)
        assertEquals(rev1, pending.first().revision)

        // Wrong revision acknowledgment must NOT clear pending row
        val wrongAck = reloadedRepo.acknowledgeSynced("uid_alice", patient.id, "rev-wrong")
        assertFalse(wrongAck)
        assertEquals(1, reloadedRepo.getPendingOutbox("uid_alice").size)

        // Exact revision acknowledgment clears pending flag
        val exactAck = reloadedRepo.acknowledgeSynced("uid_alice", patient.id, rev1)
        assertTrue(exactAck)
        assertEquals(0, reloadedRepo.getPendingOutbox("uid_alice").size)
    }

    // 13. Failed cloud writes never remove outbox rows
    @Test
    fun `failed cloud writes never remove outbox rows`() = runBlocking {
        val patient = sampleNewPatient()
        localRepo.savePatientLocally("uid_alice", patient)

        val failingGateway = object : CloudSyncGateway {
            override suspend fun uploadRecord(uid: String, patient: Patient, revision: String): Result<Unit> =
                Result.failure(RuntimeException("Simulated network drop"))

            override suspend fun downloadRecords(uid: String): Result<List<RemotePatientSnapshot>> =
                Result.failure(RuntimeException("Simulated network drop"))
        }

        val coordinator = SyncCoordinator(localRepo, failingGateway)
        val outcome = coordinator.synchronize("uid_alice")

        assertTrue(outcome is SyncOutcome.PartialFailure)
        assertEquals(1, localRepo.getPendingOutbox("uid_alice").size)
    }

    // 14 & 15. Guest records never transfer automatically, and accounts remain strictly isolated
    @Test
    fun `guest records never transfer automatically and account scopes stay isolated`() = runBlocking {
        val guestPatient = sampleNewPatient(id = "pat-guest-1", tag = "A-04")
        localRepo.savePatientLocally(LocalPatientRepository.GUEST_SCOPE, guestPatient)

        // Account Alice starts with only the 12 bundled drill records — guest patient is NOT transferred automatically
        val alicePatientsBefore = localRepo.getMergedPatients("uid_alice")
        assertEquals(12, alicePatientsBefore.size)
        assertFalse(alicePatientsBefore.any { it.id == guestPatient.id })

        // Explicit user-approved import transfers guest record into Alice's scope and clears guest scope
        val imported = localRepo.importGuestRecordsToAccount("uid_alice")
        assertEquals(1, imported)
        assertEquals(13, localRepo.getMergedPatients("uid_alice").size)
        assertEquals(1, localRepo.getPendingOutbox("uid_alice").size)
        assertEquals(12, localRepo.getMergedPatients(LocalPatientRepository.GUEST_SCOPE).size)

        // Account Bob cannot see Alice's local records
        val bobPatients = localRepo.getMergedPatients("uid_bob")
        assertEquals(12, bobPatients.size)
        assertFalse(bobPatients.any { it.id == guestPatient.id })
    }

    // 16. Every screen opens and shared selection & network state survive navigation
    @Test
    fun `every screen opens and shared selection and network mode survive navigation`() {
        val fakeCloudGateway = object : CloudSyncGateway {
            override suspend fun uploadRecord(uid: String, patient: Patient, revision: String) = Result.success(Unit)
            override suspend fun downloadRecords(uid: String) = Result.success(emptyList<RemotePatientSnapshot>())
        }
        val fakeAi = AiOrchestrator(
            cloudGateway = object : CloudAiGateway {
                override suspend fun generateText(prompt: String) = "Test cloud output"
            },
            onDeviceGateway = object : OnDeviceAiGateway {
                override suspend fun checkAvailability() = OnDeviceAiStatus.UNSUPPORTED
                override suspend fun generateText(prompt: String): String? = null
            },
        )
        val viewModel = IncidentViewModel(
            localRepository = localRepo,
            syncCoordinator = SyncCoordinator(localRepo, fakeCloudGateway),
            aiOrchestrator = fakeAi,
            deviceConnectivityFlow = MutableStateFlow(false),
        )

        composeTestRule.setContent {
            AegisTriageTheme {
                AegisTriageApp(
                    viewModel = viewModel,
                    observeFirebaseAuth = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        // Screen 00: Incident Operations
        composeTestRule.onNodeWithText("Incident Operations").assertIsDisplayed()

        // Toggle Online Uplink and confirm state updates
        composeTestRule.onNodeWithTag("network_toggle_online").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NetworkMode.ONLINE_UPLINK, viewModel.uiState.value.networkMode)

        // Select a different patient (C-01) and verify it survives navigation across all screens
        viewModel.selectPatient(ScenarioData.bundledPatients.first { it.tag == "C-01" }.id)

        // Screen 01: Patient Intake
        composeTestRule.onNodeWithTag("nav_intake").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Patient Intake").assertIsDisplayed()

        // Screen 02: Bedside AI Triage — retains C-01 selection and Online Uplink
        composeTestRule.onNodeWithTag("nav_bedside").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Bedside AI Triage").assertIsDisplayed()
        assertEquals("C-01", viewModel.uiState.value.selectedPatient.tag)
        assertEquals(NetworkMode.ONLINE_UPLINK, viewModel.uiState.value.networkMode)

        // Screen 03: Live Incident Board
        composeTestRule.onNodeWithTag("nav_incident_board").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Live Incident Board").assertIsDisplayed()

        // Screen 04: Pediatric Dosage Calculator — retains C-01 selection
        composeTestRule.onNodeWithTag("nav_pediatric").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Pediatric Dosage Calculator").assertIsDisplayed()
        assertEquals("C-01", viewModel.uiState.value.selectedPatient.tag)

        // Screen 05: Regional Command — retains Online Uplink
        composeTestRule.onNodeWithTag("nav_regional").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Regional Command").assertIsDisplayed()
        assertEquals(NetworkMode.ONLINE_UPLINK, viewModel.uiState.value.networkMode)
    }
}
