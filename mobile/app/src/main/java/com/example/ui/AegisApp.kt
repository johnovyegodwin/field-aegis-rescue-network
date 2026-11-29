package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.firebase.GoogleAuthHelper
import com.example.ui.components.AegisAppShellHeader
import com.example.ui.components.GoogleSignInSheetDialog
import com.example.ui.components.TacticalBackground
import com.example.ui.navigation.AegisDestination
import com.example.ui.screens.bedsideScreenContent
import com.example.ui.screens.incidentBoardScreenContent
import com.example.ui.screens.intakeScreenContent
import com.example.ui.screens.operationsScreenContent
import com.example.ui.screens.pediatricScreenContent
import com.example.ui.screens.regionalScreenContent
import com.example.ui.state.IncidentUiState
import com.example.ui.state.IncidentViewModel
import com.example.ui.theme.AegisColors
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

@Composable
fun AegisTriageApp(
    viewModel: IncidentViewModel,
    observeFirebaseAuth: Boolean = true,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = AegisDestination.fromRoute(backStackEntry?.destination?.route)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var showSignInDialog by remember { mutableStateOf(false) }

    // Bind FirebaseAuth state changes cleanly to shared IncidentViewModel
    if (observeFirebaseAuth) {
        DisposableEffect(Unit) {
            val authInstance = try {
                Firebase.auth
            } catch (_: Exception) {
                null
            }
            if (authInstance == null) {
                onDispose {}
            } else {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    val user = auth.currentUser
                    viewModel.onAuthStateChanged(user?.uid, user?.email)
                }
                authInstance.addAuthStateListener(listener)
                val initial = authInstance.currentUser
                viewModel.onAuthStateChanged(initial?.uid, initial?.email)
                onDispose {
                    authInstance.removeAuthStateListener(listener)
                }
            }
        }
    }

    // Retry pending cloud sync when returning to foreground
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun navigateTo(destination: AegisDestination) {
        if (currentDestination == destination) return
        navController.navigate(destination.route) {
            popUpTo(AegisDestination.OPERATIONS.route) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    TacticalBackground {
        NavHost(
            navController = navController,
            startDestination = AegisDestination.OPERATIONS.route,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            composable(AegisDestination.OPERATIONS.route) {
                AegisScreenScaffold(
                    uiState = uiState,
                    destination = AegisDestination.OPERATIONS,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    onOpenSignIn = { showSignInDialog = true },
                    onSignOut = {
                        GoogleAuthHelper.signOut(credentialManager, scope) {
                            viewModel.onAuthStateChanged(null, null)
                        }
                    },
                ) {
                    operationsScreenContent(
                        uiState = uiState,
                        onNavigate = ::navigateTo,
                    )
                }
            }

            composable(AegisDestination.INTAKE.route) {
                AegisScreenScaffold(
                    uiState = uiState,
                    destination = AegisDestination.INTAKE,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    onOpenSignIn = { showSignInDialog = true },
                    onSignOut = {
                        GoogleAuthHelper.signOut(credentialManager, scope) {
                            viewModel.onAuthStateChanged(null, null)
                        }
                    },
                ) {
                    intakeScreenContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onNavigateToBedside = { navigateTo(AegisDestination.BEDSIDE) },
                    )
                }
            }

            composable(AegisDestination.BEDSIDE.route) {
                AegisScreenScaffold(
                    uiState = uiState,
                    destination = AegisDestination.BEDSIDE,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    onOpenSignIn = { showSignInDialog = true },
                    onSignOut = {
                        GoogleAuthHelper.signOut(credentialManager, scope) {
                            viewModel.onAuthStateChanged(null, null)
                        }
                    },
                ) {
                    bedsideScreenContent(
                        uiState = uiState,
                        viewModel = viewModel,
                    )
                }
            }

            composable(AegisDestination.INCIDENT_BOARD.route) {
                AegisScreenScaffold(
                    uiState = uiState,
                    destination = AegisDestination.INCIDENT_BOARD,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    onOpenSignIn = { showSignInDialog = true },
                    onSignOut = {
                        GoogleAuthHelper.signOut(credentialManager, scope) {
                            viewModel.onAuthStateChanged(null, null)
                        }
                    },
                ) {
                    incidentBoardScreenContent(
                        uiState = uiState,
                        viewModel = viewModel,
                        onRegisterCasualty = { navigateTo(AegisDestination.INTAKE) },
                        onSelectAndOpenBedside = { patientId ->
                            viewModel.selectPatient(patientId)
                            navigateTo(AegisDestination.BEDSIDE)
                        },
                    )
                }
            }

            composable(AegisDestination.PEDIATRIC.route) {
                AegisScreenScaffold(
                    uiState = uiState,
                    destination = AegisDestination.PEDIATRIC,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    onOpenSignIn = { showSignInDialog = true },
                    onSignOut = {
                        GoogleAuthHelper.signOut(credentialManager, scope) {
                            viewModel.onAuthStateChanged(null, null)
                        }
                    },
                ) {
                    pediatricScreenContent(
                        uiState = uiState,
                        viewModel = viewModel,
                    )
                }
            }

            composable(AegisDestination.REGIONAL.route) {
                AegisScreenScaffold(
                    uiState = uiState,
                    destination = AegisDestination.REGIONAL,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    onOpenSignIn = { showSignInDialog = true },
                    onSignOut = {
                        GoogleAuthHelper.signOut(credentialManager, scope) {
                            viewModel.onAuthStateChanged(null, null)
                        }
                    },
                ) {
                    regionalScreenContent(
                        uiState = uiState,
                        viewModel = viewModel,
                    )
                }
            }
        }
    }

    if (showSignInDialog) {
        GoogleSignInSheetDialog(
            onDismiss = { showSignInDialog = false },
            onSignedIn = {
                showSignInDialog = false
                val user = try { Firebase.auth.currentUser } catch (_: Exception) { null }
                viewModel.onAuthStateChanged(user?.uid, user?.email)
            },
        )
    }
}

@Composable
private fun AegisScreenScaffold(
    uiState: IncidentUiState,
    destination: AegisDestination,
    viewModel: IncidentViewModel,
    onNavigate: (AegisDestination) -> Unit,
    onOpenSignIn: () -> Unit,
    onSignOut: () -> Unit,
    content: LazyListScope.() -> Unit,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(bottom = 24.dp),
        ) {
            item(key = "shared_app_shell_header") {
                AegisAppShellHeader(
                    uiState = uiState,
                    currentDestination = destination,
                    onSelectNetworkMode = viewModel::setNetworkMode,
                    onNavigate = onNavigate,
                    onOpenSignIn = onOpenSignIn,
                    onSignOut = onSignOut,
                    onManualSync = viewModel::triggerManualSync,
                    onImportGuestRecords = viewModel::importGuestRecordsToAccount,
                )
            }

            if (!uiState.noticeBanner.isNullOrBlank()) {
                item(key = "notice_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(AegisColors.NeonMintSoft)
                            .border(1.dp, AegisColors.NeonMint.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = uiState.noticeBanner,
                            style = MaterialTheme.typography.bodySmall,
                            color = AegisColors.Foreground,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = viewModel::clearNoticeBanner) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss notification",
                                tint = AegisColors.NeonMint,
                            )
                        }
                    }
                }
            }

            content()
        }
    }
}
