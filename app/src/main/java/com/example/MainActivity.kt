package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EventSeat
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.attemptAutoSignIn
import com.example.core.configureAppCheck
import com.example.core.signOutUser
import com.example.data.ai.CampusAssistantService
import com.example.data.model.UserRole
import com.example.data.repository.RaahiRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CampusMapsScreen
import com.example.ui.screens.ExamsScreen
import com.example.ui.screens.ExploreHomeScreen
import com.example.ui.theme.RaahiTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.DataLoadState
import com.example.ui.viewmodel.MapMode
import com.example.ui.viewmodel.RaahiViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            RaahiTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RaahiAppRoot()
                }
            }
        }
    }
}

@Composable
fun RaahiAppRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var checkingAutoAuth by remember { mutableStateOf(currentUser == null) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                checkingAutoAuth = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    checkingAutoAuth = false
                },
                onUnauthenticated = {
                    checkingAutoAuth = false
                },
                scope = scope
            )
        }
    }

    when {
        checkingAutoAuth -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        currentUser == null -> {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
        else -> {
            val user = currentUser!!
            key(user.uid) {
                RaahiAuthenticatedShell(
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Campus Explorer",
                    userEmail = user.email.orEmpty(),
                    onSignOut = {
                        signOutUser(credentialManager, scope) {
                            currentUser = null
                        }
                    }
                )
            }
        }
    }
}

@Composable
fun RaahiAuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    onSignOut: () -> Unit
) {
    val viewModel: RaahiViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RaahiViewModel(
                    repository = RaahiRepository(db),
                    assistantService = CampusAssistantService(),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail
                )
            }
        }
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val collegesState by viewModel.collegesState.collectAsStateWithLifecycle()
    val activeCollege by viewModel.activeCollege.collectAsStateWithLifecycle()
    val buildings by viewModel.buildings.collectAsStateWithLifecycle()
    val places by viewModel.places.collectAsStateWithLifecycle()
    val navEdges by viewModel.navEdges.collectAsStateWithLifecycle()
    val exams by viewModel.exams.collectAsStateWithLifecycle()
    val seatAllocations by viewModel.seatAllocations.collectAsStateWithLifecycle()

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val mapMode by viewModel.mapMode.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedPlaceType by viewModel.selectedPlaceType.collectAsStateWithLifecycle()
    val startPlaceId by viewModel.startPlaceId.collectAsStateWithLifecycle()
    val destinationPlaceId by viewModel.destinationPlaceId.collectAsStateWithLifecycle()
    val accessibleOnly by viewModel.accessibleOnly.collectAsStateWithLifecycle()
    val selectedBuildingId by viewModel.selectedBuildingId.collectAsStateWithLifecycle()
    val selectedFloor by viewModel.selectedFloor.collectAsStateWithLifecycle()
    val activeRoute by viewModel.activeRoute.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val aiStreamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // BackHandler returns secondary tabs to Explore home screen
    BackHandler(enabled = selectedTab != AppTab.EXPLORE) {
        viewModel.selectTab(AppTab.EXPLORE)
    }

    val profile = (profileState as? DataLoadState.Success)?.data
    val colleges = (collegesState as? DataLoadState.Success)?.data.orEmpty()
    val activeRole = profile?.roleEnum ?: UserRole.STUDENT

    val navItems = listOf(
        Triple(AppTab.EXPLORE, "Explore", Icons.Rounded.Explore to Icons.Outlined.Explore),
        Triple(AppTab.MAPS, "Maps", Icons.Rounded.Map to Icons.Outlined.Map),
        Triple(AppTab.EXAMS, "Exams", Icons.Rounded.EventSeat to Icons.Outlined.EventSeat),
        Triple(AppTab.ADMIN, "Admin", Icons.Rounded.AdminPanelSettings to Icons.Outlined.AdminPanelSettings),
        Triple(AppTab.ASSISTANT, "Raahi AI", Icons.Rounded.AutoAwesome to Icons.Outlined.AutoAwesome)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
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
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.EXPLORE -> {
                            ExploreHomeScreen(
                                profile = profile,
                                colleges = colleges,
                                activeCollege = activeCollege,
                                buildings = buildings,
                                places = places,
                                exams = exams,
                                seatAllocations = seatAllocations,
                                searchQuery = searchQuery,
                                selectedPlaceType = selectedPlaceType,
                                onSearchChange = viewModel::setSearchQuery,
                                onSelectTypeFilter = viewModel::setPlaceTypeFilter,
                                onSwitchCollege = viewModel::switchCollege,
                                onSwitchRole = viewModel::switchRole,
                                onCreateCollege = viewModel::createNewCollege,
                                onNavigateToPlace = viewModel::navigateToPlace,
                                onApplyQrDeepLink = viewModel::applyQrDeepLink,
                                onOpenTab = viewModel::selectTab,
                                onSignOut = onSignOut
                            )
                        }
                        AppTab.MAPS -> {
                            CampusMapsScreen(
                                mapMode = mapMode,
                                buildings = buildings,
                                places = places,
                                navEdges = navEdges,
                                startPlaceId = startPlaceId,
                                destinationPlaceId = destinationPlaceId,
                                selectedBuildingId = selectedBuildingId,
                                selectedFloor = selectedFloor,
                                accessibleOnly = accessibleOnly,
                                activeRoute = activeRoute,
                                onMapModeChange = viewModel::setMapMode,
                                onSelectStart = viewModel::setStartPlace,
                                onSelectDestination = viewModel::setDestinationPlace,
                                onSelectBuilding = viewModel::selectBuilding,
                                onSelectFloor = viewModel::selectFloor,
                                onToggleAccessible = viewModel::toggleAccessibleOnly,
                                onApplyQrDeepLink = viewModel::applyQrDeepLink
                            )
                        }
                        AppTab.EXAMS -> {
                            ExamsScreen(
                                role = activeRole,
                                savedRollNumber = profile?.rollNumber.orEmpty(),
                                exams = exams,
                                seatAllocations = seatAllocations,
                                places = places,
                                onSaveRollNumber = viewModel::updateRollNumber,
                                onNavigateToPlace = { p -> viewModel.navigateToPlace(p, MapMode.INDOOR) },
                                onCreateExamWithAllocations = viewModel::createExamWithAutoAllocation,
                                onPublishExam = viewModel::publishExam,
                                onUpdateSeatLabel = viewModel::updateSeatLabel
                            )
                        }
                        AppTab.ADMIN -> {
                            AdminDashboardScreen(
                                activeCollege = activeCollege,
                                buildings = buildings,
                                places = places,
                                onCreateCollege = viewModel::createNewCollege,
                                onAddBuilding = viewModel::addBuilding,
                                onAddPlace = viewModel::addPlace,
                                onBulkImportCsv = viewModel::bulkImportRoomsCsv,
                                onImportOsm = viewModel::importOsmFootprint,
                                onUpdateFloorPlan = viewModel::updateBuildingFloorPlan,
                                onTogglePlaceVerified = viewModel::togglePlaceVerified,
                                onDeleteBuilding = viewModel::deleteBuilding
                            )
                        }
                        AppTab.ASSISTANT -> {
                            AssistantScreen(
                                activeCollege = activeCollege,
                                places = places,
                                messages = aiMessages,
                                streamingText = aiStreamingText,
                                onSendQuestion = viewModel::askAssistant,
                                onNavigateToPlace = { p -> viewModel.navigateToPlace(p, MapMode.MAP_2D) }
                            )
                        }
                    }
                }
            }
        }
    }
}
