package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.ai.AiOrchestrator
import com.example.data.firebase.FirestoreSyncRepository
import com.example.data.firebase.configureAppCheck
import com.example.data.local.AegisDatabase
import com.example.data.local.LocalPatientRepository
import com.example.data.network.ConnectivityMonitor
import com.example.data.sync.SyncCoordinator
import com.example.ui.AegisTriageApp
import com.example.ui.state.IncidentViewModel
import com.example.ui.theme.AegisTriageTheme

class MainActivity : ComponentActivity() {

    private lateinit var connectivityMonitor: ConnectivityMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        connectivityMonitor = ConnectivityMonitor(applicationContext).apply { start() }
        val localRepository = LocalPatientRepository(AegisDatabase.getInstance(applicationContext))
        val firestoreRepository = FirestoreSyncRepository(applicationContext)
        val syncCoordinator = SyncCoordinator(localRepository, firestoreRepository)
        val aiOrchestrator = AiOrchestrator()

        val viewModelFactory = IncidentViewModel.Factory(
            localRepository = localRepository,
            syncCoordinator = syncCoordinator,
            aiOrchestrator = aiOrchestrator,
            deviceConnectivityFlow = connectivityMonitor.isConnected,
        )
        val incidentViewModel = ViewModelProvider(this, viewModelFactory)[IncidentViewModel::class.java]

        setContent {
            AegisTriageTheme {
                AegisTriageApp(viewModel = incidentViewModel)
            }
        }
    }

    override fun onDestroy() {
        if (::connectivityMonitor.isInitialized) {
            connectivityMonitor.stop()
        }
        super.onDestroy()
    }
}
