package com.example.data.model

import android.graphics.drawable.Drawable

data class PermissionStatus(
    val hasStorageAccess: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasNotificationAccess: Boolean = true
) {
    /** Dashboard unlocks when Core Storage Access is granted (Usage Access is optional). */
    val isDashboardUnlocked: Boolean
        get() = hasStorageAccess

    /** Smart Cache Cleaner works in Guided Mode with Storage Access, or Full Mode with Usage Access. */
    val isSmartCacheUnlocked: Boolean
        get() = hasStorageAccess || hasUsageAccess

    /** Exact per-app cache MB/GB measurement requires Usage Access. */
    val hasExactCacheStats: Boolean
        get() = hasUsageAccess

    /** Guided Automatic Cache Cleaning works alongside Smart Cache. */
    val isAutoCleanUnlocked: Boolean
        get() = hasStorageAccess || hasUsageAccess
}

data class CleaningSettings(
    val turboModeEnabled: Boolean = true,
    val autoSkipIgnored: Boolean = true,
    val showSystemApps: Boolean = false,
    val minCacheThresholdMb: Int = 1,
    val firstLaunchShown: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val batteryMonitorGranted: Boolean = false,
    val aiPermissionGranted: Boolean = false
)

data class AppCacheInfo(
    val packageName: String,
    val appName: String,
    val cacheBytes: Long,
    val dataBytes: Long,
    val appBytes: Long,
    val isSystemApp: Boolean,
    val isIgnored: Boolean = false,
    val isSelected: Boolean = false,
    val icon: Drawable? = null
) {
    val isLargeCache: Boolean
        get() = cacheBytes >= 20L * 1024L * 1024L
}

enum class CleaningMode {
    AUTOMATIC,
    MANUAL
}

enum class AutoCleanStepStatus {
    IDLE,
    RUNNING,
    NEEDS_MANUAL_TAP,
    COMPLETED,
    CANCELLED
}

data class CleanQueueItem(
    val packageName: String,
    val appName: String,
    val cacheBytes: Long,
    val cleaned: Boolean = false,
    val failedAuto: Boolean = false
)

data class AutoCleanState(
    val status: AutoCleanStepStatus = AutoCleanStepStatus.IDLE,
    val mode: CleaningMode = CleaningMode.AUTOMATIC,
    val turboMode: Boolean = true,
    val queue: List<CleanQueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val cleanedBytes: Long = 0L,
    val autoStorageFreedBytes: Long = 0L,
    val autoRamFreedBytes: Long = 0L,
    val isDeepQueueReady: Boolean = false,
    val statusMessage: String = ""
) {
    val currentItem: CleanQueueItem?
        get() = queue.getOrNull(currentIndex)

    val progressFraction: Float
        get() = if (queue.isEmpty()) 0f else (currentIndex.toFloat() / queue.size.toFloat()).coerceIn(0f, 1f)
}

data class RamInfo(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val usagePercent: Int = 0,
    val isLowMemory: Boolean = false,
    val thresholdBytes: Long = 0L,
    val historySamples: List<Int> = emptyList()
)

data class BackgroundAppInfo(
    val packageName: String,
    val appName: String,
    val lastUsedTimeMs: Long,
    val foregroundTimeMs: Long,
    val estimatedRamMb: Int,
    val isSystemApp: Boolean,
    val icon: Drawable? = null
)

data class BatteryInfo(
    val percentage: Int = 0,
    val healthLabel: String = "Good",
    val isHealthy: Boolean = true,
    val temperatureCelsius: Float = 0f,
    val voltageMv: Int = 0,
    val technology: String = "Li-ion",
    val chargingStatus: String = "Discharging",
    val pluggedSource: String = "Battery",
    val isCharging: Boolean = false
) {
    val voltageVolts: Float
        get() = voltageMv / 1000f
}

data class AppBatteryUsageInfo(
    val packageName: String,
    val appName: String,
    val foregroundMinutes: Long,
    val estimatedPercent: Float,
    val icon: Drawable? = null
)

data class StorageOverview(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val usagePercent: Int = 0,
    val imagesBytes: Long = 0L,
    val videosBytes: Long = 0L,
    val audioBytes: Long = 0L,
    val documentsBytes: Long = 0L,
    val apksBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val otherBytes: Long = 0L
)

enum class FileCategory {
    CACHE,
    LARGE,
    DUPLICATE,
    UNUSED
}

data class ScannedFileItem(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val category: FileCategory,
    val reason: String,
    val isSelected: Boolean = false
)

data class DuplicateGroup(
    val hash: String,
    val sizeBytes: Long,
    val files: List<ScannedFileItem>
)

data class AppPrivacyInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val targetSdk: Int,
    val installTimeMs: Long,
    val isSystemApp: Boolean,
    val foregroundMinutes7d: Long,
    val grantedSensitivePermissions: List<String>,
    val totalDeclaredPermissions: Int,
    val riskScore: Int,
    val icon: Drawable? = null
)

data class DeviceHealthInfo(
    val overallScore: Int = 85,
    val cpuCores: Int = 8,
    val cpuUsagePercent: Int = 0,
    val cpuFreqMhz: Int = 0,
    val hardwareArch: String = "",
    val ramUsagePercent: Int = 0,
    val storageUsagePercent: Int = 0,
    val batteryTempCelsius: Float = 0f,
    val cpuThermalCelsius: Float? = null,
    val batteryHealth: String = "Good",
    val reportSummary: String = ""
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val isOfflineResponse: Boolean = false,
    val isFastMode: Boolean = true,
    val responseTimeMs: Long? = null,
    val timestampMs: Long = System.currentTimeMillis()
)

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format(java.util.Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(java.util.Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(java.util.Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}
