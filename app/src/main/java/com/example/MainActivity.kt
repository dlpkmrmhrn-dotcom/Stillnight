package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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
import com.example.tracking.PermissionHelper
import com.example.ui.SleepViewModel
import com.example.ui.screens.AlarmScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.NightSimulatorSheet
import com.example.ui.screens.RulesScreen
import com.example.ui.screens.TonightScreen
import com.example.ui.theme.StillnightTheme

object StillnightRoutes {
    const val TONIGHT = "tonight"
    const val HISTORY = "history"
    const val ALARM = "alarm"
    const val RULES = "rules"
}

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val destinations = listOf(
    NavDestination(
        route = StillnightRoutes.TONIGHT,
        label = "Tonight",
        selectedIcon = Icons.Rounded.Bedtime,
        unselectedIcon = Icons.Outlined.Bedtime,
        testTag = "nav_tonight",
    ),
    NavDestination(
        route = StillnightRoutes.HISTORY,
        label = "History",
        selectedIcon = Icons.Rounded.Insights,
        unselectedIcon = Icons.Outlined.Insights,
        testTag = "nav_history",
    ),
    NavDestination(
        route = StillnightRoutes.ALARM,
        label = "Alarm",
        selectedIcon = Icons.Rounded.Alarm,
        unselectedIcon = Icons.Outlined.Alarm,
        testTag = "nav_alarm",
    ),
    NavDestination(
        route = StillnightRoutes.RULES,
        label = "Rules",
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_rules",
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StillnightTheme(darkTheme = true) {
                StillnightRoot()
            }
        }
    }
}

@Composable
fun StillnightRoot(viewModel: SleepViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: StillnightRoutes.TONIGHT
    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh special & runtime permissions whenever returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissions()
                viewModel.evaluateCheckNow()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val phonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { viewModel.refreshPermissions() }

    val requestUsageAccess = {
        runCatching { context.startActivity(PermissionHelper.createUsageAccessIntent(context)) }
        Unit
    }
    val requestExactAlarm = {
        runCatching { context.startActivity(PermissionHelper.createExactAlarmIntent(context)) }
        Unit
    }
    val requestPhonePermission = {
        phonePermissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
    }
    val requestNotificationPermission = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        destinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = StillnightRoutes.TONIGHT,
                    ) {
                        composable(StillnightRoutes.TONIGHT) {
                            TonightScreen(
                                uiState = uiState,
                                onStartSleepCheck = viewModel::startManualSleepCheck,
                                onLogWake = viewModel::logManualWake,
                                onCancelCheck = viewModel::cancelSleepCheck,
                                onEvaluateNow = viewModel::evaluateCheckNow,
                                onScanLastNight = viewModel::scanLastNightFromUsageStats,
                                onRequestUsageAccess = requestUsageAccess,
                                onOpenSimulator = viewModel::openSimulator,
                                onOpenAlarmTab = { navigateTo(StillnightRoutes.ALARM) },
                                onOpenRulesTab = { navigateTo(StillnightRoutes.RULES) },
                            )
                        }
                        composable(StillnightRoutes.HISTORY) {
                            HistoryScreen(
                                uiState = uiState,
                                onSelectSession = viewModel::selectSession,
                                onDeleteSession = viewModel::deleteSession,
                                onClearSimulated = viewModel::clearSimulatedSessions,
                                onOpenSimulator = viewModel::openSimulator,
                            )
                        }
                        composable(StillnightRoutes.ALARM) {
                            AlarmScreen(
                                uiState = uiState,
                                onUpdateRules = viewModel::updateRules,
                                onOpenTimePicker = { viewModel.setShowTimePicker(true) },
                                onDismissTimePicker = { viewModel.setShowTimePicker(false) },
                                onSetAlarmTime = viewModel::setAlarmTime,
                                onPreviewAlarm = viewModel::previewAlarmScreen,
                                onRequestExactAlarm = requestExactAlarm,
                            )
                        }
                        composable(StillnightRoutes.RULES) {
                            RulesScreen(
                                uiState = uiState,
                                onUpdateRules = viewModel::updateRules,
                                onRequestUsageAccess = requestUsageAccess,
                                onRequestPhonePermission = requestPhonePermission,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onRequestExactAlarm = requestExactAlarm,
                                onOpenSimulator = viewModel::openSimulator,
                            )
                        }
                    }
                }
            }
        }
    }

    if (uiState.showSimulatorSheet) {
        NightSimulatorSheet(
            config = uiState.simulatorConfig,
            result = uiState.simulatorResult,
            rules = uiState.rules,
            onUpdateConfig = viewModel::updateSimulatorConfig,
            onSave = viewModel::saveSimulatedSession,
            onDismiss = viewModel::closeSimulator,
        )
    }
}
