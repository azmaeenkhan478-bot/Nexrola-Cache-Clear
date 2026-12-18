package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MainActivity
import com.example.data.local.CleaningHistoryEntity
import com.example.data.local.IgnoredAppEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.SmartCleanerDatabase
import com.example.data.model.AppBatteryUsageInfo
import com.example.data.model.AppCacheInfo
import com.example.data.model.AppPrivacyInfo
import com.example.data.model.AutoCleanState
import com.example.data.model.AutoCleanStepStatus
import com.example.data.model.BackgroundAppInfo
import com.example.data.model.BatteryInfo
import com.example.data.model.CleaningMode
import com.example.data.model.CleaningSettings
import com.example.data.model.DeviceHealthInfo
import com.example.data.model.DuplicateGroup
import com.example.data.model.PermissionStatus
import com.example.data.model.RamInfo
import com.example.data.model.ScannedFileItem
import com.example.data.model.StorageOverview
import com.example.data.model.formatBytes
import com.example.data.repository.DeviceTelemetryContext
import com.example.data.repository.SystemTelemetryRepository
import com.example.service.AutoCleanCoordinator
import com.example.service.SystemPermissionChecker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CacheCleanerState(
    val isScanning: Boolean = false,
    val hasScannedOnce: Boolean = false,
    val allApps: List<AppCacheInfo> = emptyList(),
    val largeCacheApps: List<AppCacheInfo> = emptyList(),
    val totalCacheBytes: Long = 0L,
    val selectedCacheBytes: Long = 0L,
    val selectedCount: Int = 0,
    val statusBanner: String? = null
)

data class RamBoostState(
    val ramInfo: RamInfo = RamInfo(),
    val backgroundApps: List<BackgroundAppInfo> = emptyList(),
    val isBoosting: Boolean = false,
    val lastFreedBytes: Long? = null,
    val isLoadingApps: Boolean = false
)

data class BatteryMonitorState(
    val batteryInfo: BatteryInfo = BatteryInfo(),
    val appUsageList: List<AppBatteryUsageInfo> = emptyList(),
    val isLoadingUsage: Boolean = false
)

data class StorageCleanerState(
    val isScanning: Boolean = false,
    val hasScannedOnce: Boolean = false,
    val overview: StorageOverview = StorageOverview(),
    val cacheFiles: List<ScannedFileItem> = emptyList(),
    val largeFiles: List<ScannedFileItem> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val unusedFiles: List<ScannedFileItem> = emptyList(),
    val lastDeletedBytes: Long? = null
)

data class PrivacyManagerState(
    val isLoading: Boolean = false,
    val apps: List<AppPrivacyInfo> = emptyList(),
    val searchQuery: String = "",
    val showSystemApps: Boolean = false
)

class SmartCleanerViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext
    private val telemetryRepo = SystemTelemetryRepository(context)
    private val db = SmartCleanerDatabase.getInstance(context)
    private val historyDao = db.cleaningHistoryDao()
    private val ignoredDao = db.ignoredAppDao()
    private val settingsStore = SettingsDataStore(context)

    private val _permissions = MutableStateFlow(SystemPermissionChecker.checkAllPermissions(context))
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    val settings: StateFlow<CleaningSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CleaningSettings())

    val cleaningHistory: StateFlow<List<CleaningHistoryEntity>> = historyDao.observeHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val ignoredApps: StateFlow<List<IgnoredAppEntity>> = ignoredDao.observeIgnoredApps()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val autoCleanState: StateFlow<AutoCleanState> = AutoCleanCoordinator.state

    private val _cacheState = MutableStateFlow(CacheCleanerState())
    val cacheState: StateFlow<CacheCleanerState> = _cacheState.asStateFlow()

    private val _ramState = MutableStateFlow(RamBoostState(ramInfo = telemetryRepo.getRamInfoSnapshot()))
    val ramState: StateFlow<RamBoostState> = _ramState.asStateFlow()

    private val _batteryState = MutableStateFlow(BatteryMonitorState())
    val batteryState: StateFlow<BatteryMonitorState> = _batteryState.asStateFlow()

    private val _storageState = MutableStateFlow(
        StorageCleanerState(overview = telemetryRepo.getStorageOverviewFast())
    )
    val storageState: StateFlow<StorageCleanerState> = _storageState.asStateFlow()

    private val _privacyState = MutableStateFlow(PrivacyManagerState())
    val privacyState: StateFlow<PrivacyManagerState> = _privacyState.asStateFlow()

    private val _healthState = MutableStateFlow(DeviceHealthInfo())
    val healthState: StateFlow<DeviceHealthInfo> = _healthState.asStateFlow()

    private val _isHealthLoading = MutableStateFlow(false)
    val isHealthLoading: StateFlow<Boolean> = _isHealthLoading.asStateFlow()

    private val _showFirstLaunchDialog = MutableStateFlow(false)
    val showFirstLaunchDialog: StateFlow<Boolean> = _showFirstLaunchDialog.asStateFlow()

    init {
        viewModelScope.launch {
            telemetryRepo.observeRamMonitor().collect { ram ->
                _ramState.update { it.copy(ramInfo = ram) }
            }
        }
        viewModelScope.launch {
            telemetryRepo.observeBatteryInfo().collect { bat ->
                _batteryState.update { it.copy(batteryInfo = bat) }
            }
        }
        refreshPermissionsAndScanIfUnlocked()
    }

    fun dismissFirstLaunchDialog() {
        _showFirstLaunchDialog.value = false
        viewModelScope.launch {
            settingsStore.markFirstLaunchShown()
        }
    }

    fun openFirstLaunchPermissionDialog() {
        _showFirstLaunchDialog.value = true
    }

    fun setBatteryMonitorGranted(granted: Boolean) {
        viewModelScope.launch { settingsStore.setBatteryMonitorGranted(granted) }
    }

    fun setAiPermissionGranted(granted: Boolean) {
        viewModelScope.launch { settingsStore.setAiPermissionGranted(granted) }
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsStore.setBatteryMonitorGranted(true)
            settingsStore.setOnboardingCompleted(true)
            settingsStore.markFirstLaunchShown()
        }
    }

    fun refreshPermissionsAndScanIfUnlocked() {
        val prev = _permissions.value
        val updated = SystemPermissionChecker.checkAllPermissions(context)
        _permissions.value = updated

        if (updated.isDashboardUnlocked) {
            if (!prev.isDashboardUnlocked || !_cacheState.value.hasScannedOnce || prev.hasUsageAccess != updated.hasUsageAccess) {
                scanSmartCache()
                refreshRamBackgroundApps()
                refreshBatteryUsage()
                refreshDeviceHealth()
                if (!_storageState.value.hasScannedOnce) {
                    scanStorage()
                } else {
                    _storageState.update { it.copy(overview = telemetryRepo.getStorageOverviewFast()) }
                }
            }
        } else {
            if (!updated.isSmartCacheUnlocked) {
                _cacheState.value = CacheCleanerState()
            }
        }
    }

    fun scanSmartCache() {
        val perms = _permissions.value
        if (!perms.isSmartCacheUnlocked) return
        viewModelScope.launch {
            _cacheState.update { it.copy(isScanning = true, statusBanner = null) }
            val currentSettings = settings.value
            val ignored = ignoredDao.getIgnoredPackageNames().toSet()
            val apps = telemetryRepo.scanAppCaches(
                includeSystemApps = currentSettings.showSystemApps,
                ignoredPackages = ignored,
                hasUsageAccess = perms.hasUsageAccess
            )
            val thresholdBytes = currentSettings.minCacheThresholdMb * 1024L * 1024L
            var guidedAutoCount = 0
            val filtered = apps.map { app ->
                val selected = if (perms.hasUsageAccess) {
                    !app.isIgnored && app.cacheBytes >= thresholdBytes && app.cacheBytes > 0L
                } else {
                    val pick = !app.isIgnored && !app.isSystemApp && guidedAutoCount < 6
                    if (pick) guidedAutoCount++
                    pick
                }
                app.copy(isSelected = selected)
            }
            recomputeCacheTotals(filtered, hasScannedOnce = true, isScanning = false)
        }
    }

    fun toggleAppSelection(packageName: String) {
        val updated = _cacheState.value.allApps.map { app ->
            if (app.packageName == packageName && !app.isIgnored) {
                app.copy(isSelected = !app.isSelected)
            } else {
                app
            }
        }
        recomputeCacheTotals(updated, hasScannedOnce = true, isScanning = false)
    }

    fun selectAllCacheApps() {
        val hasUsage = _permissions.value.hasUsageAccess
        val updated = _cacheState.value.allApps.map { app ->
            app.copy(isSelected = !app.isIgnored && (app.cacheBytes > 0L || !hasUsage))
        }
        recomputeCacheTotals(updated, hasScannedOnce = true, isScanning = false)
    }

    fun deselectAllCacheApps() {
        val updated = _cacheState.value.allApps.map { app ->
            app.copy(isSelected = false)
        }
        recomputeCacheTotals(updated, hasScannedOnce = true, isScanning = false)
    }

    fun toggleIgnoreApp(app: AppCacheInfo) {
        viewModelScope.launch {
            if (app.isIgnored) {
                ignoredDao.removeIgnoredApp(app.packageName)
            } else {
                ignoredDao.addIgnoredApp(IgnoredAppEntity(app.packageName, app.appName))
            }
            scanSmartCache()
        }
    }

    fun removeIgnoredPackage(packageName: String) {
        viewModelScope.launch {
            ignoredDao.removeIgnoredApp(packageName)
            scanSmartCache()
        }
    }

    fun setTurboMode(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setTurboMode(enabled) }
    }

    fun setAutoSkipIgnored(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAutoSkipIgnored(enabled) }
    }

    fun setShowSystemApps(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setShowSystemApps(enabled)
            scanSmartCache()
        }
    }

    fun setMinCacheThresholdMb(mb: Int) {
        viewModelScope.launch {
            settingsStore.setMinCacheThresholdMb(mb)
            scanSmartCache()
        }
    }

    fun clearCleaningHistory() {
        viewModelScope.launch { historyDao.clearHistory() }
    }

    fun startCacheCleaning(mode: CleaningMode) {
        val perms = SystemPermissionChecker.checkAllPermissions(context)
        _permissions.value = perms
        if (!perms.isSmartCacheUnlocked) return
        if (mode == CleaningMode.AUTOMATIC && !perms.isAutoCleanUnlocked) return

        val selected = _cacheState.value.allApps.filter { it.isSelected && !it.isIgnored }
        if (selected.isEmpty()) return

        viewModelScope.launch {
            val turbo = settings.value.turboModeEnabled
            val targets = if (turbo) {
                selected.sortedByDescending { it.cacheBytes }
            } else {
                selected
            }

            if (mode == CleaningMode.AUTOMATIC) {
                AutoCleanCoordinator.beginInstantTurboClean(targets, turbo)
                val turboResult = telemetryRepo.performTurboAutoClean(targets.map { it.packageName })
                val newRam = telemetryRepo.getRamInfoSnapshot(_ramState.value.ramInfo.historySamples)
                _ramState.update { it.copy(ramInfo = newRam, lastFreedBytes = turboResult.freedRamBytes) }
                _storageState.update { it.copy(overview = telemetryRepo.getStorageOverviewFast()) }

                if (turboResult.freedStorageBytes > 0L || turboResult.freedRamBytes > 0L) {
                    historyDao.insertHistory(
                        CleaningHistoryEntity(
                            mode = "Turbo Auto",
                            appsCleanedCount = maxOf(turboResult.cleanedExternalAppsCount, 1),
                            bytesFreed = turboResult.freedStorageBytes,
                            turboModeUsed = turbo,
                            summary = "⚡ Turbo Auto: ${formatBytes(turboResult.freedStorageBytes)} ক্যাশ + ${formatBytes(turboResult.freedRamBytes)} RAM পরিষ্কার"
                        )
                    )
                }

                AutoCleanCoordinator.finishInstantTurboClean(
                    storageFreedBytes = turboResult.freedStorageBytes,
                    ramFreedBytes = turboResult.freedRamBytes,
                    hasRemainingApps = targets.isNotEmpty()
                )
                scanSmartCache()
                refreshRamBackgroundApps()
            } else {
                val ownFreed = telemetryRepo.clearOwnAppCache()
                AutoCleanCoordinator.startSession(
                    context = context,
                    apps = targets,
                    mode = mode,
                    turboMode = turbo
                ) { finalState ->
                    logDeepCleanHistory(finalState, ownFreed)
                }
            }
        }
    }

    fun startDeepAutoCleanQueue() {
        val turbo = settings.value.turboModeEnabled
        AutoCleanCoordinator.launchDeepQueueFromCurrent(
            context = context,
            turboMode = turbo
        ) { finalState ->
            logDeepCleanHistory(finalState, 0L)
        }
    }

    private fun logDeepCleanHistory(finalState: AutoCleanState, extraBytes: Long) {
        viewModelScope.launch {
            val cleanedCount = finalState.queue.count { it.cleaned }
            val totalFreed = finalState.cleanedBytes + extraBytes
            if (cleanedCount > 0 || totalFreed > 0L) {
                historyDao.insertHistory(
                    CleaningHistoryEntity(
                        mode = if (finalState.mode == CleaningMode.AUTOMATIC) "Turbo Deep" else "Manual",
                        appsCleanedCount = cleanedCount,
                        bytesFreed = totalFreed,
                        turboModeUsed = finalState.turboMode,
                        summary = "${cleanedCount}টি অ্যাপ (${formatBytes(totalFreed)}) পরিষ্কার হয়েছে"
                    )
                )
            }
            scanSmartCache()
        }
    }

    fun openCurrentManualAppSettings() = AutoCleanCoordinator.openCurrentAppInManualMode(context)
    fun confirmManualStepDone(cleaned: Boolean) = AutoCleanCoordinator.confirmManualStepDone(context, cleaned)
    fun skipCurrentCleanStep() = AutoCleanCoordinator.skipCurrentApp(context)
    fun cancelCleanSession() = AutoCleanCoordinator.cancelSession()
    fun dismissCleanResult() {
        if (autoCleanState.value.status == AutoCleanStepStatus.COMPLETED ||
            autoCleanState.value.status == AutoCleanStepStatus.CANCELLED
        ) {
            AutoCleanCoordinator.resetToIdle()
            scanSmartCache()
        }
    }

    fun refreshRamBackgroundApps() {
        viewModelScope.launch {
            _ramState.update { it.copy(isLoadingApps = true) }
            val apps = telemetryRepo.getBackgroundApps(_permissions.value.hasUsageAccess)
            _ramState.update { it.copy(backgroundApps = apps, isLoadingApps = false) }
        }
    }

    fun boostRam() {
        viewModelScope.launch {
            _ramState.update { it.copy(isBoosting = true, lastFreedBytes = null) }
            val packages = _ramState.value.backgroundApps
                .filter { !it.isSystemApp }
                .map { it.packageName }
            val freed = telemetryRepo.boostRam(packages)
            val newRam = telemetryRepo.getRamInfoSnapshot(_ramState.value.ramInfo.historySamples)
            _ramState.update {
                it.copy(
                    ramInfo = newRam,
                    isBoosting = false,
                    lastFreedBytes = freed
                )
            }
            refreshRamBackgroundApps()
        }
    }

    fun boostAndTriggerPhoneRestart(): Boolean {
        boostRam()
        return true
    }

    fun restartAppProcess(activityContext: Context) {
        val intent = Intent(activityContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        activityContext.startActivity(intent)
    }

    fun refreshBatteryUsage() {
        viewModelScope.launch {
            _batteryState.update { it.copy(isLoadingUsage = true) }
            val usage = telemetryRepo.getAppBatteryUsage(_permissions.value.hasUsageAccess)
            _batteryState.update { it.copy(appUsageList = usage, isLoadingUsage = false) }
        }
    }

    fun scanStorage() {
        if (!_permissions.value.hasStorageAccess) return
        viewModelScope.launch {
            _storageState.update { it.copy(isScanning = true, lastDeletedBytes = null) }
            val res = telemetryRepo.scanDeviceStorage()
            _storageState.update {
                it.copy(
                    isScanning = false,
                    hasScannedOnce = true,
                    overview = res.overview,
                    cacheFiles = res.cacheFiles,
                    largeFiles = res.largeFiles,
                    duplicateGroups = res.duplicateGroups,
                    unusedFiles = res.unusedFiles
                )
            }
        }
    }

    fun toggleCacheFileSelection(path: String) {
        _storageState.update { state ->
            state.copy(
                cacheFiles = state.cacheFiles.map {
                    if (it.path == path) it.copy(isSelected = !it.isSelected) else it
                }
            )
        }
    }

    fun toggleLargeFileSelection(path: String) {
        _storageState.update { state ->
            state.copy(
                largeFiles = state.largeFiles.map {
                    if (it.path == path) it.copy(isSelected = !it.isSelected) else it
                }
            )
        }
    }

    fun toggleUnusedFileSelection(path: String) {
        _storageState.update { state ->
            state.copy(
                unusedFiles = state.unusedFiles.map {
                    if (it.path == path) it.copy(isSelected = !it.isSelected) else it
                }
            )
        }
    }

    fun toggleDuplicateFileSelection(groupHash: String, path: String) {
        _storageState.update { state ->
            state.copy(
                duplicateGroups = state.duplicateGroups.map { grp ->
                    if (grp.hash == groupHash) {
                        grp.copy(
                            files = grp.files.map { f ->
                                if (f.path == path) f.copy(isSelected = !f.isSelected) else f
                            }
                        )
                    } else grp
                }
            )
        }
    }

    fun clearAllStorageCache() {
        if (!_permissions.value.hasStorageAccess) return
        viewModelScope.launch {
            _storageState.update { it.copy(isScanning = true, lastDeletedBytes = null) }
            val ownFreed = telemetryRepo.clearOwnAppCache()
            val cachePaths = _storageState.value.cacheFiles.map { it.path }.distinct()
            val filesFreed = if (cachePaths.isNotEmpty()) telemetryRepo.deleteFiles(cachePaths) else 0L
            val totalFreed = ownFreed + filesFreed
            val res = telemetryRepo.scanDeviceStorage()
            _storageState.update {
                it.copy(
                    isScanning = false,
                    hasScannedOnce = true,
                    overview = res.overview,
                    cacheFiles = res.cacheFiles,
                    largeFiles = res.largeFiles,
                    duplicateGroups = res.duplicateGroups,
                    unusedFiles = res.unusedFiles,
                    lastDeletedBytes = totalFreed
                )
            }
            if (_permissions.value.isSmartCacheUnlocked) {
                scanSmartCache()
            }
        }
    }

    fun deleteSelectedStorageFiles() {
        viewModelScope.launch {
            val state = _storageState.value
            val selectedPaths = buildList {
                state.cacheFiles.filter { it.isSelected }.forEach { add(it.path) }
                state.largeFiles.filter { it.isSelected }.forEach { add(it.path) }
                state.unusedFiles.filter { it.isSelected }.forEach { add(it.path) }
                state.duplicateGroups.forEach { grp ->
                    grp.files.filter { it.isSelected }.forEach { add(it.path) }
                }
            }.distinct()
            if (selectedPaths.isEmpty()) return@launch
            val freed = telemetryRepo.deleteFiles(selectedPaths)
            _storageState.update { it.copy(lastDeletedBytes = freed) }
            scanStorage()
        }
    }

    fun loadPrivacyApps() {
        viewModelScope.launch {
            _privacyState.update { it.copy(isLoading = true) }
            val apps = telemetryRepo.scanPrivacyAndApps(_permissions.value.hasUsageAccess)
            _privacyState.update { it.copy(isLoading = false, apps = apps) }
        }
    }

    fun updatePrivacySearch(query: String) {
        _privacyState.update { it.copy(searchQuery = query) }
    }

    fun togglePrivacySystemApps() {
        _privacyState.update { it.copy(showSystemApps = !it.showSystemApps) }
    }

    fun refreshDeviceHealth() {
        viewModelScope.launch {
            _isHealthLoading.value = true
            val info = telemetryRepo.readDeviceHealth(_batteryState.value.batteryInfo)
            _healthState.value = info
            _isHealthLoading.value = false
        }
    }

    fun buildTelemetryContext(): DeviceTelemetryContext {
        val topApps = _cacheState.value.largeCacheApps
            .take(5)
            .map { "${it.appName} (${formatBytes(it.cacheBytes)})" }
        return DeviceTelemetryContext(
            totalCacheBytes = _cacheState.value.totalCacheBytes,
            topCachedApps = topApps,
            ramInfo = _ramState.value.ramInfo,
            batteryInfo = _batteryState.value.batteryInfo,
            storageOverview = _storageState.value.overview,
            healthInfo = _healthState.value
        )
    }

    private fun recomputeCacheTotals(
        apps: List<AppCacheInfo>,
        hasScannedOnce: Boolean,
        isScanning: Boolean
    ) {
        val activeApps = apps.filter { !it.isIgnored }
        val total = activeApps.sumOf { it.cacheBytes }
        val selectedApps = activeApps.filter { it.isSelected }
        val selectedBytes = selectedApps.sumOf { it.cacheBytes }
        val large = activeApps.filter { it.isLargeCache }
        _cacheState.value = CacheCleanerState(
            isScanning = isScanning,
            hasScannedOnce = hasScannedOnce,
            allApps = apps,
            largeCacheApps = large,
            totalCacheBytes = total,
            selectedCacheBytes = selectedBytes,
            selectedCount = selectedApps.size
        )
    }
}
