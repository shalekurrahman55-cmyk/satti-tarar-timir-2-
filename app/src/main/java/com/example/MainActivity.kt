package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.*
import com.example.localization.AppLanguage
import com.example.localization.stringsFor
import com.example.model.*
import com.example.ui.components.FloralSkyBackdrop
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.BuildingViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private enum class AdminSection(val icon: ImageVector) {
    DASHBOARD(Icons.Filled.Dashboard),
    FLOORS(Icons.Filled.Apartment),
    RESIDENTS(Icons.Filled.People),
    BILLING(Icons.AutoMirrored.Filled.ReceiptLong),
    OPERATIONS(Icons.Filled.Build),
    STAFF(Icons.Filled.Badge),
    COMPLAINTS(Icons.Filled.ReportProblem),
    CALENDAR(Icons.Filled.CalendarMonth),
    REPORTS(Icons.Filled.Assessment),
    SETTINGS(Icons.Filled.Settings)
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefs = remember { UserPreferences(context.applicationContext) }
            val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.BN)
            val isDarkTheme by prefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)
            val scope = rememberCoroutineScope()

            SattiTararTimirTheme(darkTheme = isDarkTheme) {
                var showSplash by remember { mutableStateOf(true) }
                val strings = remember(language) { stringsFor(language) }

                if (showSplash) {
                    NativeSplashScreen(
                        strings = strings,
                        onFinished = { showSplash = false }
                    )
                } else {
                    AppRoot(
                        language = language,
                        isDarkTheme = isDarkTheme,
                        onToggleLanguage = {
                            val next = if (language == AppLanguage.BN) AppLanguage.EN else AppLanguage.BN
                            scope.launch { prefs.setLanguage(next) }
                        },
                        onToggleDarkTheme = { enabled ->
                            scope.launch { prefs.setDarkMode(enabled) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    language: AppLanguage,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = remember(language) { stringsFor(language) }

    val firebaseReady = remember(context) { isFirebaseConfigured(context) }
    var currentUser by remember(firebaseReady) {
        mutableStateOf(if (firebaseReady) Firebase.auth.currentUser else null)
    }

    if (firebaseReady) {
        DisposableEffect(Unit) {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(firebaseReady) {
        if (firebaseReady && Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    authError = null
                    currentUser = Firebase.auth.currentUser
                },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val user = currentUser
    if (user == null) {
        // Unauthenticated Visitor: Strictly Public Portal only (zero Firestore queries!)
        PublicPortalScreen(
            strings = strings,
            language = language,
            settings = SampleBuildingDefaults.defaultSettings(),
            floors = SampleBuildingDefaults.defaultSampleFloors(),
            publicNotices = SampleBuildingDefaults.defaultPublicNotices(),
            isSignedIn = false,
            isSigningIn = isSigningIn,
            authError = authError,
            onDismissAuthError = { authError = null },
            onToggleLanguage = onToggleLanguage,
            onGoogleSignInClick = {
                isSigningIn = true
                authError = null
                onGoogleSignInClicked(
                    context = context,
                    credentialManager = credentialManager,
                    onAuthSuccess = {
                        isSigningIn = false
                        authError = null
                        currentUser = Firebase.auth.currentUser
                    },
                    onAuthError = { msg ->
                        isSigningIn = false
                        authError = msg
                    },
                    scope = scope,
                    onAuthCancelled = { isSigningIn = false }
                )
            },
            onEnterPortalClick = {}
        )
    } else {
        val uid = user.uid
        val email = user.email ?: ""
        key(uid) {
            val viewModel: BuildingViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        BuildingViewModel(BuildingRepository(db), uid, email)
                    }
                }
            )
            AuthenticatedAppShell(
                viewModel = viewModel,
                currentUserEmail = email,
                language = language,
                isDarkTheme = isDarkTheme,
                onToggleLanguage = onToggleLanguage,
                onToggleDarkTheme = onToggleDarkTheme,
                onSignOut = {
                    signOutUser(credentialManager, scope)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAppShell(
    viewModel: BuildingViewModel,
    currentUserEmail: String,
    language: AppLanguage,
    isDarkTheme: Boolean,
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSignOut: () -> Unit
) {
    val strings = remember(language) { stringsFor(language) }
    val activeRole by viewModel.activeRole.collectAsStateWithLifecycle()
    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val floorsState by viewModel.floorsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()

    val isAdminOrManager = activeRole == UserRole.SUPER_ADMIN || activeRole == UserRole.MANAGER
    var activePortal by remember(activeRole) {
        mutableStateOf(if (isAdminOrManager) PortalMode.ADMIN else PortalMode.RESIDENT)
    }
    var adminSection by remember { mutableStateOf(AdminSection.DASHBOARD) }
    var selectedFloorId by remember { mutableStateOf<String?>(null) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearFeedback()
        }
    }

    // Back handling for sub-screens / non-default portals
    BackHandler(enabled = selectedFloorId != null || adminSection != AdminSection.DASHBOARD || activePortal == PortalMode.PUBLIC) {
        when {
            selectedFloorId != null -> selectedFloorId = null
            activePortal == PortalMode.PUBLIC -> activePortal = if (isAdminOrManager) PortalMode.ADMIN else PortalMode.RESIDENT
            adminSection != AdminSection.DASHBOARD -> adminSection = AdminSection.DASHBOARD
        }
    }

    if (activePortal == PortalMode.PUBLIC) {
        val floors = ((floorsState as? UiState.Success)?.data ?: emptyList())
            .ifEmpty { SampleBuildingDefaults.defaultSampleFloors() }
        val publicNotices = ((announcementsState as? UiState.Success)?.data ?: emptyList())
            .filter { it.audience == NoticeAudience.PUBLIC.name }
            .ifEmpty { SampleBuildingDefaults.defaultPublicNotices() }
        PublicPortalScreen(
            strings = strings,
            language = language,
            settings = settings,
            floors = floors,
            publicNotices = publicNotices,
            isSignedIn = true,
            isSigningIn = false,
            authError = null,
            onToggleLanguage = onToggleLanguage,
            onGoogleSignInClick = {},
            onEnterPortalClick = {
                activePortal = if (isAdminOrManager) PortalMode.ADMIN else PortalMode.RESIDENT
            },
            enterPortalLabel = if (isAdminOrManager) strings.adminPanel else strings.residentPortal
        )
        return
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(modifier = Modifier.widthIn(max = 310.dp)) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.appTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        color = DeepTealBrand,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${userProfile?.displayName ?: ""} (${
                            when (activeRole) {
                                UserRole.SUPER_ADMIN -> strings.roleSuperAdmin
                                UserRole.MANAGER -> strings.roleManager
                                UserRole.RESIDENT -> strings.roleResident
                            }
                        })",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldPrimary
                    )
                }
                HorizontalDivider()

                // Portal Switcher (RBAC enforced: Residents cannot switch to Admin!)
                Text(
                    text = "Portals",
                    style = MaterialTheme.typography.labelMedium,
                    color = MutedText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                if (isAdminOrManager) {
                    NavigationDrawerItem(
                        icon = { Icon(Icons.Filled.AdminPanelSettings, contentDescription = null) },
                        label = { Text(strings.adminPanel) },
                        selected = activePortal == PortalMode.ADMIN,
                        onClick = {
                            activePortal = PortalMode.ADMIN
                            scope.launch { drawerState.close() }
                        }
                    )
                }
                NavigationDrawerItem(
                    icon = { Icon(Icons.Filled.Home, contentDescription = null) },
                    label = { Text(strings.residentPortal) },
                    selected = activePortal == PortalMode.RESIDENT,
                    onClick = {
                        activePortal = PortalMode.RESIDENT
                        scope.launch { drawerState.close() }
                    }
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.Filled.Public, contentDescription = null) },
                    label = { Text(strings.publicPortal) },
                    selected = false,
                    onClick = {
                        activePortal = PortalMode.PUBLIC
                        scope.launch { drawerState.close() }
                    }
                )

                if (activePortal == PortalMode.ADMIN && isAdminOrManager) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    AdminSection.entries.forEach { sec ->
                        NavigationDrawerItem(
                            icon = { Icon(sec.icon, contentDescription = null) },
                            label = { Text(adminSectionTitle(sec, strings)) },
                            selected = adminSection == sec,
                            onClick = {
                                adminSection = sec
                                selectedFloorId = null
                                scope.launch { drawerState.close() }
                            }
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                NavigationDrawerItem(
                    icon = { Icon(Icons.Filled.Translate, contentDescription = null) },
                    label = { Text("${strings.languageLabel}: ${language.label}") },
                    selected = false,
                    onClick = onToggleLanguage
                )
                NavigationDrawerItem(
                    icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = RoseDanger) },
                    label = { Text(strings.signOut, color = RoseDanger) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        onSignOut()
                    },
                    modifier = Modifier.testTag("sign_out_btn")
                )
            }
        }
    ) {
        FloralSkyBackdrop {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWide = maxWidth >= 600.dp

                Scaffold(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = CrispWhite.copy(alpha = 0.92f)
                            ),
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("drawer_menu_btn")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Menu")
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = if (activePortal == PortalMode.ADMIN) {
                                            adminSectionTitle(adminSection, strings)
                                        } else {
                                            strings.residentPortal
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = DeepTealBrand
                                    )
                                    Text(
                                        text = strings.appTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EmeraldPrimary
                                    )
                                }
                            },
                            actions = {
                                if (busy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp).padding(end = 4.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                                if (activePortal == PortalMode.ADMIN && isAdminOrManager) {
                                    IconButton(
                                        onClick = { adminSection = AdminSection.SETTINGS; selectedFloorId = null },
                                        modifier = Modifier.testTag("topbar_settings_btn")
                                    ) {
                                        Icon(Icons.Filled.Settings, contentDescription = strings.settings, tint = DeepTealBrand)
                                    }
                                }
                                TextButton(onClick = onToggleLanguage) {
                                    Text(if (language == AppLanguage.BN) "EN" else "বাংলা")
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!isWide && activePortal == PortalMode.ADMIN && isAdminOrManager) {
                            NavigationBar(containerColor = CrispWhite.copy(alpha = 0.96f)) {
                                listOf(
                                    AdminSection.DASHBOARD,
                                    AdminSection.FLOORS,
                                    AdminSection.BILLING,
                                    AdminSection.OPERATIONS,
                                    AdminSection.COMPLAINTS
                                ).forEach { sec ->
                                    NavigationBarItem(
                                        selected = adminSection == sec,
                                        onClick = { adminSection = sec; selectedFloorId = null },
                                        icon = { Icon(sec.icon, contentDescription = adminSectionTitle(sec, strings)) },
                                        label = { Text(adminSectionTitle(sec, strings), maxLines = 1) }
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
                        if (isWide && activePortal == PortalMode.ADMIN && isAdminOrManager) {
                            NavigationRail(containerColor = CrispWhite.copy(alpha = 0.92f)) {
                                listOf(
                                    AdminSection.DASHBOARD,
                                    AdminSection.FLOORS,
                                    AdminSection.RESIDENTS,
                                    AdminSection.BILLING,
                                    AdminSection.OPERATIONS,
                                    AdminSection.STAFF,
                                    AdminSection.COMPLAINTS,
                                    AdminSection.CALENDAR,
                                    AdminSection.REPORTS,
                                    AdminSection.SETTINGS
                                ).forEach { sec ->
                                    NavigationRailItem(
                                        selected = adminSection == sec,
                                        onClick = { adminSection = sec; selectedFloorId = null },
                                        icon = { Icon(sec.icon, contentDescription = adminSectionTitle(sec, strings)) },
                                        label = { Text(adminSectionTitle(sec, strings), maxLines = 1) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (activePortal == PortalMode.RESIDENT || !isAdminOrManager) {
                                ResidentPortalScreen(
                                    viewModel = viewModel,
                                    strings = strings,
                                    language = language,
                                    userProfile = userProfile,
                                    onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            } else {
                                val showMsg: (String) -> Unit = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                                when (adminSection) {
                                    AdminSection.DASHBOARD -> AdminDashboardScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        language = language,
                                        onFloorClick = { floor ->
                                            selectedFloorId = floor.id
                                            adminSection = AdminSection.FLOORS
                                        },
                                        onOpenSettings = {
                                            adminSection = AdminSection.SETTINGS
                                            selectedFloorId = null
                                        }
                                    )
                                    AdminSection.FLOORS -> FloorsManagementScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        language = language,
                                        selectedFloorId = selectedFloorId,
                                        onSelectFloor = { selectedFloorId = it },
                                        onShowMessage = showMsg
                                    )
                                    AdminSection.RESIDENTS -> ResidentsManagementScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        onShowMessage = showMsg
                                    )
                                    AdminSection.BILLING -> BillingManagementScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        onShowMessage = showMsg
                                    )
                                    AdminSection.OPERATIONS -> OperationsManagementScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        language = language,
                                        onShowMessage = showMsg
                                    )
                                    AdminSection.STAFF -> StaffAndSalaryScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        onShowMessage = showMsg
                                    )
                                    AdminSection.COMPLAINTS -> AdminComplaintsScreen(
                                        viewModel = viewModel,
                                        strings = strings
                                    )
                                    AdminSection.CALENDAR -> CalendarAndClockScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        language = language
                                    )
                                    AdminSection.REPORTS -> ReportsAndExportsScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        onShowMessage = showMsg
                                    )
                                    AdminSection.SETTINGS -> SettingsAndSecurityScreen(
                                        viewModel = viewModel,
                                        strings = strings,
                                        language = language,
                                        isDarkTheme = isDarkTheme,
                                        activeRole = activeRole,
                                        currentUserEmail = currentUserEmail,
                                        onToggleLanguage = onToggleLanguage,
                                        onToggleDarkTheme = onToggleDarkTheme,
                                        onOpenAdminDashboard = {
                                            adminSection = AdminSection.DASHBOARD
                                            selectedFloorId = null
                                        },
                                        onSwitchAdminAccount = onSignOut,
                                        onShowMessage = showMsg
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun adminSectionTitle(sec: AdminSection, strings: com.example.localization.AppStrings): String =
    when (sec) {
        AdminSection.DASHBOARD -> strings.dashboard
        AdminSection.FLOORS -> strings.floors
        AdminSection.RESIDENTS -> strings.residents
        AdminSection.BILLING -> strings.billing
        AdminSection.OPERATIONS -> strings.operations
        AdminSection.STAFF -> strings.staff
        AdminSection.COMPLAINTS -> strings.complaints
        AdminSection.CALENDAR -> strings.calendar
        AdminSection.REPORTS -> strings.reports
        AdminSection.SETTINGS -> strings.settings
    }
