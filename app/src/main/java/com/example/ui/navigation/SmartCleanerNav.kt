package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.service.AutoCleanCoordinator
import com.example.ui.components.PermissionRequestDialog
import com.example.ui.screens.BatteryMonitorScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceHealthScreen
import com.example.ui.screens.GeniusAiScreen
import com.example.ui.screens.NexrolaSplashScreen
import com.example.ui.screens.PrivacyManagerScreen
import com.example.ui.screens.RamBoostScreen
import com.example.ui.screens.SequentialPermissionScreen
import com.example.ui.screens.SmartCacheScreen
import com.example.ui.screens.StorageCleanerScreen
import com.example.ui.viewmodel.GeniusAiViewModel
import com.example.ui.viewmodel.SmartCleanerViewModel

object Routes {
    const val SPLASH = "splash"
    const val PERMISSION_WIZARD = "permission_wizard"
    const val DASHBOARD = "dashboard"
    const val SMART_CACHE = "smart_cache"
    const val RAM_BOOST = "ram_boost"
    const val BATTERY_MONITOR = "battery_monitor"
    const val STORAGE_CLEANER = "storage_cleaner"
    const val GENIUS_AI = "genius_ai"
    const val PRIVACY_MANAGER = "privacy_manager"
    const val DEVICE_HEALTH = "device_health"
}

@Composable
fun SmartCleanerNavHost(
    mainVm: SmartCleanerViewModel = viewModel(),
    aiVm: GeniusAiViewModel = viewModel()
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val permissions by mainVm.permissions.collectAsStateWithLifecycle()
    val settings by mainVm.settings.collectAsStateWithLifecycle()
    val cacheState by mainVm.cacheState.collectAsStateWithLifecycle()
    val history by mainVm.cleaningHistory.collectAsStateWithLifecycle()
    val ignoredApps by mainVm.ignoredApps.collectAsStateWithLifecycle()
    val autoCleanState by mainVm.autoCleanState.collectAsStateWithLifecycle()
    val ramState by mainVm.ramState.collectAsStateWithLifecycle()
    val batteryState by mainVm.batteryState.collectAsStateWithLifecycle()
    val storageState by mainVm.storageState.collectAsStateWithLifecycle()
    val privacyState by mainVm.privacyState.collectAsStateWithLifecycle()
    val healthInfo by mainVm.healthState.collectAsStateWithLifecycle()
    val isHealthLoading by mainVm.isHealthLoading.collectAsStateWithLifecycle()
    val showFirstLaunchDialog by mainVm.showFirstLaunchDialog.collectAsStateWithLifecycle()
    val aiUiState by aiVm.uiState.collectAsStateWithLifecycle()

    // Re-evaluate all OS permissions, connectivity, and hands-free auto-clean queue on resume
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        mainVm.refreshPermissionsAndScanIfUnlocked()
        aiVm.refreshConnectivity()
        AutoCleanCoordinator.onHostResumed(context)
    }

    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            NexrolaSplashScreen(
                onFinished = {
                    val nextRoute = if (!settings.onboardingCompleted && !permissions.isDashboardUnlocked) {
                        Routes.PERMISSION_WIZARD
                    } else {
                        Routes.DASHBOARD
                    }
                    navController.navigate(nextRoute) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.PERMISSION_WIZARD) {
            SequentialPermissionScreen(
                permissions = permissions,
                ramInfo = ramState.ramInfo,
                storageOverview = storageState.overview,
                batteryInfo = batteryState.batteryInfo,
                onRefreshPermissions = { mainVm.refreshPermissionsAndScanIfUnlocked() },
                onFinishOnboarding = {
                    mainVm.completeOnboarding()
                    mainVm.refreshPermissionsAndScanIfUnlocked()
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.PERMISSION_WIZARD) { inclusive = true }
                    }
                },
                onSkipToLockedDashboard = {
                    mainVm.dismissFirstLaunchDialog()
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.PERMISSION_WIZARD) { inclusive = true }
                    }
                }
            )
        }

        composable(Routes.DASHBOARD) {
            DashboardScreen(
                permissions = permissions,
                cacheState = cacheState,
                ramInfo = ramState.ramInfo,
                batteryInfo = batteryState.batteryInfo,
                storageOverview = storageState.overview,
                healthInfo = healthInfo,
                isAiOnline = aiUiState.isOnlineMode && aiUiState.isNetworkConnected,
                isAiPermissionGranted = settings.aiPermissionGranted,
                onOpenPermissions = { mainVm.openFirstLaunchPermissionDialog() },
                onOpenSequentialSetup = { navController.navigate(Routes.PERMISSION_WIZARD) },
                onScanAndClean = {
                    if (!permissions.isDashboardUnlocked) {
                        navController.navigate(Routes.PERMISSION_WIZARD)
                    } else {
                        mainVm.scanSmartCache()
                        navController.navigate(Routes.SMART_CACHE)
                    }
                },
                onNavigateFeature = { route ->
                    navController.navigate(route)
                }
            )
        }

        composable(Routes.SMART_CACHE) {
            SmartCacheScreen(
                permissions = permissions,
                cacheState = cacheState,
                settings = settings,
                history = history,
                ignoredApps = ignoredApps,
                autoCleanState = autoCleanState,
                onBack = { navController.popBackStack() },
                onScan = { mainVm.scanSmartCache() },
                onToggleSelect = { mainVm.toggleAppSelection(it) },
                onSelectAll = { mainVm.selectAllCacheApps() },
                onDeselectAll = { mainVm.deselectAllCacheApps() },
                onToggleIgnore = { mainVm.toggleIgnoreApp(it) },
                onRemoveIgnored = { mainVm.removeIgnoredPackage(it) },
                onStartClean = { mainVm.startCacheCleaning(it) },
                onStartDeepAutoQueue = { mainVm.startDeepAutoCleanQueue() },
                onOpenManualSettings = { mainVm.openCurrentManualAppSettings() },
                onConfirmManualDone = { mainVm.confirmManualStepDone(it) },
                onSkipStep = { mainVm.skipCurrentCleanStep() },
                onCancelClean = { mainVm.cancelCleanSession() },
                onDismissCleanResult = { mainVm.dismissCleanResult() },
                onSetTurboMode = { mainVm.setTurboMode(it) },
                onSetAutoSkipIgnored = { mainVm.setAutoSkipIgnored(it) },
                onSetShowSystemApps = { mainVm.setShowSystemApps(it) },
                onSetMinCacheThresholdMb = { mainVm.setMinCacheThresholdMb(it) },
                onClearHistory = { mainVm.clearCleaningHistory() }
            )
        }

        composable(Routes.RAM_BOOST) {
            RamBoostScreen(
                permissions = permissions,
                ramState = ramState,
                onBack = { navController.popBackStack() },
                onBoost = { mainVm.boostRam() },
                onRefreshApps = { mainVm.refreshRamBackgroundApps() },
                onPhoneRestart = { mainVm.boostAndTriggerPhoneRestart() },
                onRestartApp = { mainVm.restartAppProcess(context) }
            )
        }

        composable(Routes.BATTERY_MONITOR) {
            BatteryMonitorScreen(
                batteryState = batteryState,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.STORAGE_CLEANER) {
            StorageCleanerScreen(
                permissions = permissions,
                storageState = storageState,
                onBack = { navController.popBackStack() },
                onScanStorage = { mainVm.scanStorage() },
                onToggleCacheFile = { mainVm.toggleCacheFileSelection(it) },
                onToggleLargeFile = { mainVm.toggleLargeFileSelection(it) },
                onToggleUnusedFile = { mainVm.toggleUnusedFileSelection(it) },
                onToggleDuplicateFile = { hash, path -> mainVm.toggleDuplicateFileSelection(hash, path) },
                onClearAllStorageCache = { mainVm.clearAllStorageCache() },
                onDeleteSelected = { mainVm.deleteSelectedStorageFiles() }
            )
        }

        composable(Routes.GENIUS_AI) {
            GeniusAiScreen(
                uiState = aiUiState,
                hasAiPermission = settings.aiPermissionGranted,
                telemetryContext = mainVm.buildTelemetryContext(),
                onGrantAiPermission = { mainVm.setAiPermissionGranted(true) },
                onRevokeAiPermission = { mainVm.setAiPermissionGranted(false) },
                onBack = { navController.popBackStack() },
                onWarmUpAi = { aiVm.warmUpAiEngine() },
                onToggleOnlineMode = { aiVm.setOnlineMode(it) },
                onToggleFastMode = { aiVm.setFastMode(it) },
                onSmartDeviceAnalysis = { aiVm.runSmartDeviceAnalysis(mainVm.buildTelemetryContext()) },
                onCleaningSuggestions = { aiVm.runCleaningSuggestions(mainVm.buildTelemetryContext()) },
                onPerformanceAnalysis = { aiVm.runPerformanceAnalysis(mainVm.buildTelemetryContext()) },
                onSendQuestion = { aiVm.sendPrompt(it, mainVm.buildTelemetryContext()) },
                onRetryOnline = { aiVm.retryLastPrompt(mainVm.buildTelemetryContext()) },
                onClearChat = { aiVm.clearChat() }
            )
        }

        composable(Routes.PRIVACY_MANAGER) {
            PrivacyManagerScreen(
                privacyState = privacyState,
                onBack = { navController.popBackStack() },
                onRefresh = { mainVm.loadPrivacyApps() },
                onSearchChange = { mainVm.updatePrivacySearch(it) },
                onToggleSystemApps = { mainVm.togglePrivacySystemApps() }
            )
        }

        composable(Routes.DEVICE_HEALTH) {
            DeviceHealthScreen(
                health = healthInfo,
                isLoading = isHealthLoading,
                onBack = { navController.popBackStack() },
                onRefresh = { mainVm.refreshDeviceHealth() }
            )
        }
    }

    if (showFirstLaunchDialog) {
        PermissionRequestDialog(
            permissions = permissions,
            onRefreshPermissions = { mainVm.refreshPermissionsAndScanIfUnlocked() },
            onDismiss = { mainVm.dismissFirstLaunchDialog() }
        )
    }
}
