package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.monitor.PermissionHelper
import com.example.ui.components.LegacyFilePickerDialog
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.ScriptsScreen
import com.example.ui.theme.EmeraldShield
import com.example.ui.theme.NetShieldTheme
import com.example.ui.theme.ObsidianDeep
import com.example.ui.theme.ObsidianSurface
import com.example.viewmodel.NetShieldViewModel
import com.example.viewmodel.UiEvent

private const val ROUTE_DASHBOARD = "dashboard"
private const val ROUTE_GAMES = "games"
private const val ROUTE_SCRIPTS = "scripts"
private const val ROUTE_LOGS = "logs"
private const val ROUTE_ABOUT = "about"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopDestinations = listOf(
    NavDestination(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        testTag = "nav_dashboard"
    ),
    NavDestination(
        route = ROUTE_GAMES,
        labelRes = R.string.nav_games,
        selectedIcon = Icons.Filled.SportsEsports,
        unselectedIcon = Icons.Outlined.SportsEsports,
        testTag = "nav_games"
    ),
    NavDestination(
        route = ROUTE_SCRIPTS,
        labelRes = R.string.nav_scripts,
        selectedIcon = Icons.Filled.Code,
        unselectedIcon = Icons.Outlined.Code,
        testTag = "nav_scripts"
    ),
    NavDestination(
        route = ROUTE_LOGS,
        labelRes = R.string.nav_logs,
        selectedIcon = Icons.Filled.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_logs"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianDeep.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianSurface.toArgb())
        )
        setContent {
            NetShieldTheme {
                NetShieldApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NetShieldApp(
    viewModel: NetShieldViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    // Legacy File Browser Dialog State (NO SAF)
    var legacyPickerForActivate by remember { mutableStateOf<Boolean?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val legacyReadStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshPermissions()
    }

    val requestLegacyStorage: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.startActivity(PermissionHelper.createManageAllFilesIntent(context))
        } else {
            legacyReadStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                UiEvent.OpenUsageSettings -> {
                    context.startActivity(PermissionHelper.createUsageAccessSettingsIntent(context))
                }
                UiEvent.RequestLegacyStoragePermission -> requestLegacyStorage()
                UiEvent.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        viewModel.refreshPermissions()
                    }
                }
            }
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_DASHBOARD

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isAboutScreen = currentRoute == ROUTE_ABOUT
    val topTitle = when (currentRoute) {
        ROUTE_GAMES -> stringResource(R.string.games_title)
        ROUTE_SCRIPTS -> stringResource(R.string.scripts_title)
        ROUTE_LOGS -> stringResource(R.string.logs_title)
        ROUTE_ABOUT -> stringResource(R.string.about_title)
        else -> stringResource(R.string.app_name)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = topTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    navigationIcon = {
                        if (isAboutScreen) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("about_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.about_back_desc),
                                    tint = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    },
                    actions = {
                        if (!isAboutScreen) {
                            IconButton(
                                onClick = {
                                    navController.navigate(ROUTE_ABOUT) {
                                        launchSingleTop = true
                                    }
                                },
                                modifier = Modifier.testTag("open_about_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = stringResource(R.string.about_action_desc),
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail && !isAboutScreen) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        tonalElevation = 0.dp
                    ) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = EmeraldShield,
                                    selectedTextColor = EmeraldShield,
                                    indicatorColor = EmeraldShield.copy(alpha = 0.14f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                if (useNavigationRail && !isAboutScreen) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        TopDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_DASHBOARD,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 840.dp)
                    ) {
                        composable(ROUTE_DASHBOARD) {
                            DashboardScreen(
                                uiState = uiState,
                                onToggleMasterService = viewModel::toggleMasterService,
                                onStopMasterService = viewModel::stopMasterService,
                                onToggleAutoActivate = viewModel::setAutoActivateEnabled,
                                onToggleAutoDeactivate = viewModel::setAutoDeactivateEnabled,
                                onToggleStartOnBoot = viewModel::setStartOnBoot,
                                onRunActivateNow = viewModel::runActivateScriptNow,
                                onRunDeactivateNow = viewModel::runDeactivateScriptNow,
                                onOpenLegacyPicker = { isActivate -> legacyPickerForActivate = isActivate },
                                onTestRootShell = { viewModel.testRootShell(silent = false) },
                                onOpenUsageSettings = {
                                    context.startActivity(PermissionHelper.createUsageAccessSettingsIntent(context))
                                },
                                onRequestStoragePermission = requestLegacyStorage,
                                onRequestNotificationPermission = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        viewModel.refreshPermissions()
                                    }
                                },
                                onRequestBatteryOptimization = {
                                    runCatching {
                                        context.startActivity(
                                            PermissionHelper.createBatteryOptimizationIntent(context)
                                        )
                                    }
                                },
                                onNavigateToGames = { navigateTo(ROUTE_GAMES) },
                                onLaunchGame = viewModel::launchGame
                            )
                        }

                        composable(ROUTE_GAMES) {
                            GamesScreen(
                                uiState = uiState,
                                loadIcon = viewModel::getAppIcon,
                                onSearchQueryChanged = viewModel::onSearchQueryChanged,
                                onFilterChanged = viewModel::onGameFilterChanged,
                                onToggleShowSystemApps = viewModel::onToggleShowSystemApps,
                                onRefreshApps = viewModel::refreshInstalledApps,
                                onToggleGameSelected = viewModel::toggleGameSelected,
                                onToggleCompanionAllowed = viewModel::toggleCompanionAllowed,
                                onToggleVpnApp = viewModel::toggleVpnApp,
                                onAddCustomPackage = viewModel::addCustomGamePackage,
                                onApplyCodPubgPresets = viewModel::applyCodAndPubgPresets
                            )
                        }

                        composable(ROUTE_SCRIPTS) {
                            ScriptsScreen(
                                uiState = uiState,
                                onSaveScripts = viewModel::saveScripts,
                                onOpenLegacyPicker = { isActivate -> legacyPickerForActivate = isActivate },
                                onClearSelectedScriptPath = viewModel::clearSelectedScriptPath,
                                onUpdateOptions = viewModel::updateScriptOptions
                            )
                        }

                        composable(ROUTE_LOGS) {
                            LogsScreen(
                                uiState = uiState,
                                onClearLogs = viewModel::clearLogs
                            )
                        }

                        composable(ROUTE_ABOUT) {
                            AboutScreen()
                        }
                    }
                }
            }
        }
    }

    // Legacy File Explorer Modal (NO SAF)
    legacyPickerForActivate?.let { isActivate ->
        LegacyFilePickerDialog(
            title = if (isActivate) {
                stringResource(R.string.label_activate_file)
            } else {
                stringResource(R.string.label_deactivate_file)
            },
            initialPath = if (isActivate) {
                uiState.config.activateScriptPath
            } else {
                uiState.config.deactivateScriptPath
            },
            storagePermissionGranted = uiState.permissions.storageGranted,
            useRootFallback = uiState.config.useRootShell,
            onRequestStoragePermission = requestLegacyStorage,
            onFileSelected = { selectedPath ->
                viewModel.selectLegacyScriptFile(selectedPath, isActivate)
                legacyPickerForActivate = null
            },
            onDismiss = { legacyPickerForActivate = null }
        )
    }
}
