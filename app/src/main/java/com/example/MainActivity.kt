package com.example

import android.Manifest
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import com.example.service.StepCounterService
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.stats.StatsScreen
import com.example.ui.stats.StatsViewModel
import com.example.ui.theme.ShagomerTheme
import com.example.ui.today.TodayScreen
import com.example.ui.today.TodayViewModel

const val ROUTE_TODAY = "today"
const val ROUTE_STATS = "stats"
const val ROUTE_SETTINGS = "settings"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val TopLevelDestinations = listOf(
    NavDestination(
        route = ROUTE_TODAY,
        labelRes = R.string.nav_today,
        selectedIcon = Icons.AutoMirrored.Rounded.DirectionsWalk,
        unselectedIcon = Icons.AutoMirrored.Outlined.DirectionsWalk,
        testTag = "nav_tab_today"
    ),
    NavDestination(
        route = ROUTE_STATS,
        labelRes = R.string.nav_stats,
        selectedIcon = Icons.Rounded.BarChart,
        unselectedIcon = Icons.Outlined.BarChart,
        testTag = "nav_tab_stats"
    ),
    NavDestination(
        route = ROUTE_SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings"
    )
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        setContent {
            ShagomerTheme {
                ShagomerRoot(app = application as ShagomerApp)
            }
        }
    }
}

@Composable
private fun ShagomerRoot(app: ShagomerApp) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val todayViewModel: TodayViewModel = viewModel(
        factory = TodayViewModel.Factory(app.statsRepository, app.preferencesRepository)
    )
    val statsViewModel: StatsViewModel = viewModel(
        factory = StatsViewModel.Factory(app.statsRepository, app.preferencesRepository)
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(app.preferencesRepository, app.statsRepository)
    )

    val todayUiState by todayViewModel.uiState.collectAsStateWithLifecycle()
    val statsUiState by statsViewModel.uiState.collectAsStateWithLifecycle()
    val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

    val activeSource = settingsUiState.preferences.countingSource
    val isPrefsLoaded = settingsUiState.isLoaded

    val syncDeviceAndService = {
        val hasSensor = StepCounterService.hasSensorForSource(context, activeSource)
        val hasPermission = StepCounterService.hasRequiredRuntimePermission(context, activeSource)
        val hasNotif = StepCounterService.hasNotificationPermission(context)
        todayViewModel.refreshDeviceStatus(hasSensor, hasPermission, hasNotif)
        if (isPrefsLoaded && hasSensor && hasPermission && settingsUiState.preferences.isTrackingEnabled) {
            StepCounterService.start(context, activeSource)
        }
    }

    val activityPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val hasSensor = StepCounterService.hasSensorForSource(context, activeSource)
        val hasNotif = StepCounterService.hasNotificationPermission(context)
        val ok = granted || StepCounterService.hasRequiredRuntimePermission(context, activeSource)
        todayViewModel.refreshDeviceStatus(hasSensor, ok, hasNotif)
        if (ok && hasSensor) {
            todayViewModel.setTrackingEnabled(true)
            StepCounterService.start(context, activeSource)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val hasSensor = StepCounterService.hasSensorForSource(context, activeSource)
        val hasPermission = StepCounterService.hasRequiredRuntimePermission(context, activeSource)
        todayViewModel.refreshDeviceStatus(
            hasHardwareSensor = hasSensor,
            hasActivityPermission = hasPermission,
            hasNotificationPermission = granted
        )
        if (isPrefsLoaded && granted && hasPermission && settingsUiState.preferences.isTrackingEnabled) {
            StepCounterService.start(context, activeSource)
        }
    }

    // Re-check permissions & sensor whenever app resumes or preferences finish loading / change source
    DisposableEffect(lifecycleOwner, isPrefsLoaded, settingsUiState.preferences.isTrackingEnabled, activeSource) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncDeviceAndService()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(isPrefsLoaded, activeSource) {
        if (isPrefsLoaded) {
            syncDeviceAndService()
        }
    }

    val historyClearedMessage = stringResource(R.string.history_cleared_snackbar)
    LaunchedEffect(settingsUiState.historyClearedEvent) {
        if (settingsUiState.historyClearedEvent) {
            snackbarHostState.showSnackbar(historyClearedMessage)
            settingsViewModel.consumeHistoryClearedEvent()
        }
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ROUTE_TODAY

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val toggleTracking: (Boolean) -> Unit = { enabled ->
        if (enabled) {
            todayViewModel.setTrackingEnabled(true)
            if (StepCounterService.hasSensorForSource(context, activeSource) &&
                StepCounterService.hasRequiredRuntimePermission(context, activeSource)
            ) {
                StepCounterService.start(context, activeSource)
            }
        } else {
            todayViewModel.setTrackingEnabled(false)
            StepCounterService.pause(context)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    ColumnWrapperWithDivider {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            TopLevelDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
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
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        TopLevelDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_TODAY,
                    enterTransition = { fadeIn(animationSpec = tween(180)) },
                    exitTransition = { fadeOut(animationSpec = tween(140)) },
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_TODAY) {
                        TodayScreen(
                            uiState = todayUiState,
                            onToggleTracking = { toggleTracking(!todayUiState.isTrackingEnabled) },
                            onRequestActivityPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                    activityPermissionLauncher.launch(
                                        Manifest.permission.ACTIVITY_RECOGNITION
                                    )
                                }
                            },
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS
                                    )
                                }
                            },
                            onOpenStrideSettings = { navigateTo(ROUTE_SETTINGS) }
                        )
                    }

                    composable(ROUTE_STATS) {
                        StatsScreen(
                            uiState = statsUiState,
                            onSelectPeriod = statsViewModel::selectPeriod,
                            onSelectDay = statsViewModel::selectDay
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        SettingsScreen(
                            uiState = settingsUiState,
                            onHeightChange = settingsViewModel::setHeightCm,
                            onUseManualModeChange = settingsViewModel::setUseManualStepLength,
                            onManualStepLengthChange = settingsViewModel::setManualStepLengthCm,
                            onDailyGoalChange = settingsViewModel::setDailyGoalSteps,
                            onDailyGoalEnabledChange = settingsViewModel::setDailyGoalEnabled,
                            onTrackingEnabledChange = { enabled ->
                                toggleTracking(enabled)
                            },
                            onCountingSourceChange = { source ->
                                settingsViewModel.setCountingSource(source)
                            },
                            onStepSensitivityChange = settingsViewModel::setStepSensitivity,
                            onClearHistoryConfirm = settingsViewModel::clearHistory
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnWrapperWithDivider(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        content()
    }
}
