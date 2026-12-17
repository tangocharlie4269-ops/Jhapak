package com.example.ui

import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.model.AutoAcceptSettings
import com.example.data.model.DriverProfile
import com.example.data.repository.DriverRepository
import com.example.service.RideNotificationBus
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.dashboard.DashboardScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.reports.ReportsScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.EmeraldPrimary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale
import kotlin.math.roundToInt

private sealed class NavDestinationItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    data object Dashboard : NavDestinationItem(
        route = "dashboard",
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    )

    data object Settings : NavDestinationItem(
        route = "settings",
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune
    )

    data object Reports : NavDestinationItem(
        route = "reports",
        labelRes = R.string.nav_reports,
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart
    )

    data object Profile : NavDestinationItem(
        route = "profile",
        labelRes = R.string.nav_profile,
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person
    )
}

private val NAV_ITEMS = listOf(
    NavDestinationItem.Dashboard,
    NavDestinationItem.Settings,
    NavDestinationItem.Reports,
    NavDestinationItem.Profile
)

@Composable
fun JhapakApp(auth: FirebaseAuth = Firebase.auth) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedDriverShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName ?: "Auto Driver",
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedDriverShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: JhapakViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JhapakViewModel(
                    repository = DriverRepository(db),
                    currentUserId = currentUserId,
                    defaultDisplayName = userDisplayName
                )
            }
        }
    )

    val profileUi by viewModel.profileState.collectAsStateWithLifecycle()
    val settingsUi by viewModel.settingsState.collectAsStateWithLifecycle()
    val ridesUi by viewModel.ridesState.collectAsStateWithLifecycle()
    val currentRide by viewModel.currentRideRequest.collectAsStateWithLifecycle()
    val currentEvaluation by viewModel.currentEvaluation.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    // Optional on-device TextToSpeech for hands-free voice alerts
    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.getDefault()
                ttsReady = true
            }
        }
        engine
    }
    DisposableEffect(Unit) {
        onDispose { tts.shutdown() }
    }

    LaunchedEffect(currentRide?.requestId) {
        val ride = currentRide ?: return@LaunchedEffect
        val eval = currentEvaluation ?: return@LaunchedEffect
        val settings = (settingsUi as? UiState.Success)?.data
        if (ttsReady && settings?.voiceAlertsEnabled == true) {
            val farePart = ride.estimatedFare?.let { "Fare ${it.roundToInt()} rupees." } ?: ""
            val recPart = if (eval.recommended) "Accept recommended." else "Skip recommended."
            tts.speak(
                "${ride.platform.displayName} ride. $farePart $recPart",
                TextToSpeech.QUEUE_FLUSH,
                null,
                ride.requestId
            )
        }
    }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearActionMessage()
    }

    val navigateToRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        NAV_ITEMS.forEach { item ->
                            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = stringResource(item.labelRes)
                                    )
                                },
                                label = { Text(stringResource(item.labelRes)) }
                            )
                        }
                    }
                }

                val profile = (profileUi as? UiState.Success)?.data ?: DriverProfile(userId = currentUserId)
                val settings = (settingsUi as? UiState.Success)?.data ?: AutoAcceptSettings(userId = currentUserId)
                val rides = (ridesUi as? UiState.Success)?.data ?: emptyList()

                val isLoadingAny = profileUi is UiState.Loading && settingsUi is UiState.Loading
                val errorMessage = (profileUi as? UiState.Error)?.message
                    ?: (settingsUi as? UiState.Error)?.message
                    ?: (ridesUi as? UiState.Error)?.message

                if (isLoadingAny) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = EmeraldPrimary)
                    }
                } else if (errorMessage != null && profileUi is UiState.Error) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                } else {
                    NavHost(
                        navController = navController,
                        startDestination = NavDestinationItem.Dashboard.route,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        composable(NavDestinationItem.Dashboard.route) {
                            val metrics = remember(rides) { viewModel.computeDashboardMetrics(rides) }
                            DashboardScreen(
                                profile = profile,
                                settings = settings,
                                metrics = metrics,
                                currentRide = currentRide,
                                currentEvaluation = currentEvaluation,
                                isSaving = isSaving,
                                onToggleAssistant = viewModel::toggleAssistant,
                                onToggleOnline = viewModel::toggleOnlineStatus,
                                onAcceptRide = { platform ->
                                    viewModel.acceptCurrentRide { targetPlatform ->
                                        RideNotificationBus.launchRideApp(context, targetPlatform)
                                    }
                                },
                                onRejectRide = viewModel::rejectCurrentRide,
                                onDismissRide = viewModel::dismissCurrentRide,
                                onSubmitRideOffer = viewModel::submitRideOfferForEvaluation
                            )
                        }

                        composable(NavDestinationItem.Settings.route) {
                            SettingsScreen(
                                settings = settings,
                                isSaving = isSaving,
                                onSaveSettings = viewModel::saveSettings
                            )
                        }

                        composable(NavDestinationItem.Reports.route) {
                            ReportsScreen(
                                rides = rides,
                                filterRidesForPeriod = viewModel::filterRidesForPeriod,
                                buildChartBuckets = viewModel::buildChartBuckets
                            )
                        }

                        composable(NavDestinationItem.Profile.route) {
                            ProfileScreen(
                                profile = profile,
                                userEmail = userEmail,
                                isSaving = isSaving,
                                onSaveProfile = viewModel::saveProfile,
                                onSignOut = {
                                    RideNotificationBus.setMonitoringEnabled(false)
                                    RideNotificationBus.clearCurrentRideRequest()
                                    signOutUser(credentialManager, scope)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
