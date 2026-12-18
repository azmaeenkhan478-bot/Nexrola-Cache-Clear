package com.example.data.repository

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.os.storage.StorageManager
import com.example.data.model.AppBatteryUsageInfo
import com.example.data.model.AppCacheInfo
import com.example.data.model.AppPrivacyInfo
import com.example.data.model.BackgroundAppInfo
import com.example.data.model.BatteryInfo
import com.example.data.model.DeviceHealthInfo
import com.example.data.model.DuplicateGroup
import com.example.data.model.FileCategory
import com.example.data.model.RamInfo
import com.example.data.model.ScannedFileItem
import com.example.data.model.StorageOverview
import com.example.data.model.formatBytes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.roundToInt

class SystemTelemetryRepository(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val activityManager: ActivityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager

    suspend fun scanAppCaches(
        includeSystemApps: Boolean,
        ignoredPackages: Set<String>,
        hasUsageAccess: Boolean
    ): List<AppCacheInfo> = withContext(Dispatchers.IO) {
        val apps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
        }

        val storageStatsManager = if (hasUsageAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
        } else {
            null
        }

        val results = mutableListOf<AppCacheInfo>()
        for (appInfo in apps) {
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystemApps && isSystem) continue

            val appName = packageManager.getApplicationLabel(appInfo).toString()
            val icon = runCatching { packageManager.getApplicationIcon(appInfo) }.getOrNull()

            var cacheBytes = 0L
            var dataBytes = 0L
            var appBytes = 0L

            if (hasUsageAccess && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && storageStatsManager != null) {
                runCatching {
                    val stats = storageStatsManager.queryStatsForPackage(
                        StorageManager.UUID_DEFAULT,
                        appInfo.packageName,
                        Process.myUserHandle()
                    )
                    cacheBytes = stats.cacheBytes
                    dataBytes = stats.dataBytes
                    appBytes = stats.appBytes
                }
            }

            if (appInfo.packageName == context.packageName) {
                cacheBytes = maxOf(cacheBytes, folderSize(context.cacheDir) + folderSize(context.externalCacheDir))
            }

            val isIgnored = appInfo.packageName in ignoredPackages
            results.add(
                AppCacheInfo(
                    packageName = appInfo.packageName,
                    appName = appName,
                    cacheBytes = cacheBytes,
                    dataBytes = dataBytes,
                    appBytes = appBytes,
                    isSystemApp = isSystem,
                    isIgnored = isIgnored,
                    isSelected = !isIgnored && (cacheBytes > 0L || !hasUsageAccess),
                    icon = icon
                )
            )
        }

        if (hasUsageAccess) {
            results.sortedByDescending { it.cacheBytes }
        } else {
            results.sortedWith(compareBy<AppCacheInfo> { it.isSystemApp }.thenBy { it.appName.lowercase(Locale.US) })
        }
    }

    suspend fun clearOwnAppCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        context.cacheDir?.let { dir ->
            freed += deleteDirContents(dir)
        }
        context.externalCacheDir?.let { dir ->
            freed += deleteDirContents(dir)
        }
        freed
    }

    data class TurboCleanResult(
        val freedStorageBytes: Long,
        val freedRamBytes: Long,
        val cleanedExternalAppsCount: Int
    )

    suspend fun performTurboAutoClean(targetPackages: List<String>): TurboCleanResult =
        withContext(Dispatchers.IO) {
            var freedStorage = clearOwnAppCache()
            var cleanedApps = 0

            val extRoot = Environment.getExternalStorageDirectory()
            if (extRoot != null && extRoot.exists() && extRoot.canRead()) {
                // 1. Clean accessible Android/data/<pkg>/cache & Android/media/<pkg>/.cache
                val androidData = File(extRoot, "Android/data")
                val androidMedia = File(extRoot, "Android/media")
                for (pkg in targetPackages) {
                    var pkgFreed = 0L
                    listOf(
                        File(androidData, "$pkg/cache"),
                        File(androidData, "$pkg/files/cache"),
                        File(androidMedia, "$pkg/.cache")
                    ).forEach { dir ->
                        if (dir.exists() && dir.isDirectory && dir.canWrite()) {
                            pkgFreed += deleteDirContents(dir)
                        }
                    }
                    if (pkgFreed > 0L) {
                        freedStorage += pkgFreed
                        cleanedApps++
                    }
                }

                // 2. Clean shared storage cache folders & temporary cache artifacts quickly
                val cacheFolderNames = setOf(
                    "cache", ".cache", "thumbnails", ".thumbnails", "temp", "tmp",
                    "exo", "glide_cache", "image_manager_disk_cache", "webview"
                )
                val cacheExtensions = setOf("cache", "tmp", "exo", "log", "bak")
                val stack = ArrayDeque<Pair<File, Boolean>>()
                stack.add(extRoot to false)
                var visited = 0
                while (stack.isNotEmpty() && visited < 10000) {
                    val (dir, inCacheDir) = stack.removeFirst()
                    val children = dir.listFiles() ?: continue
                    for (child in children) {
                        val lower = child.name.lowercase(Locale.US)
                        val isCacheDir = lower in cacheFolderNames || lower.contains("thumbdata")
                        if (child.name.startsWith(".") && !isCacheDir) continue
                        if (child.isDirectory) {
                            if (child.name != "Android" || dir != extRoot) {
                                stack.add(child to (inCacheDir || isCacheDir))
                            }
                        } else {
                            visited++
                            val ext = child.extension.lowercase(Locale.US)
                            if (inCacheDir || isCacheDir || ext in cacheExtensions) {
                                val len = child.length()
                                if (runCatching { child.delete() }.getOrDefault(false)) {
                                    freedStorage += len
                                }
                            }
                        }
                    }
                }
            }

            // 3. Boost RAM for target background apps
            val freedRam = boostRam(targetPackages)

            TurboCleanResult(
                freedStorageBytes = freedStorage,
                freedRamBytes = freedRam,
                cleanedExternalAppsCount = cleanedApps
            )
        }

    fun getRamInfoSnapshot(previousHistory: List<Int> = emptyList()): RamInfo {
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val total = memInfo.totalMem.coerceAtLeast(1L)
        val avail = memInfo.availMem.coerceIn(0L, total)
        val used = (total - avail).coerceAtLeast(0L)
        val percent = ((used.toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
        val updatedHistory = (previousHistory + percent).takeLast(24)
        return RamInfo(
            totalBytes = total,
            availableBytes = avail,
            usedBytes = used,
            usagePercent = percent,
            isLowMemory = memInfo.lowMemory,
            thresholdBytes = memInfo.threshold,
            historySamples = updatedHistory
        )
    }

    fun observeRamMonitor(): Flow<RamInfo> = flow {
        val history = mutableListOf<Int>()
        while (true) {
            val info = getRamInfoSnapshot(history)
            history.clear()
            history.addAll(info.historySamples)
            emit(info)
            delay(2000L)
        }
    }.flowOn(Dispatchers.Default)

    suspend fun getBackgroundApps(hasUsageAccess: Boolean): List<BackgroundAppInfo> =
        withContext(Dispatchers.IO) {
            val list = mutableListOf<BackgroundAppInfo>()
            val seen = mutableSetOf<String>()

            if (hasUsageAccess) {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                if (usm != null) {
                    val now = System.currentTimeMillis()
                    val stats = usm.queryUsageStats(
                        UsageStatsManager.INTERVAL_DAILY,
                        now - 12L * 60L * 60L * 1000L,
                        now
                    )
                    stats?.filter { it.lastTimeUsed > 0L && it.packageName != context.packageName }
                        ?.sortedByDescending { it.lastTimeUsed }
                        ?.take(25)
                        ?.forEach { stat ->
                            if (seen.add(stat.packageName)) {
                                val appInfo = runCatching {
                                    packageManager.getApplicationInfo(stat.packageName, 0)
                                }.getOrNull()
                                if (appInfo != null) {
                                    val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                                    val name = packageManager.getApplicationLabel(appInfo).toString()
                                    val icon = runCatching { packageManager.getApplicationIcon(appInfo) }.getOrNull()
                                    val estMb = (45 + (stat.totalTimeInForeground / 60000L).toInt().coerceAtMost(240))
                                    list.add(
                                        BackgroundAppInfo(
                                            packageName = stat.packageName,
                                            appName = name,
                                            lastUsedTimeMs = stat.lastTimeUsed,
                                            foregroundTimeMs = stat.totalTimeInForeground,
                                            estimatedRamMb = estMb,
                                            isSystemApp = isSystem,
                                            icon = icon
                                        )
                                    )
                                }
                            }
                        }
                }
            }

            // Also include any running app processes visible to ActivityManager
            @Suppress("DEPRECATION")
            val running = runCatching { activityManager.runningAppProcesses }.getOrNull().orEmpty()
            for (proc in running) {
                val pkg = proc.pkgList?.firstOrNull() ?: proc.processName
                if (pkg != context.packageName && seen.add(pkg)) {
                    val appInfo = runCatching { packageManager.getApplicationInfo(pkg, 0) }.getOrNull()
                    val name = if (appInfo != null) {
                        packageManager.getApplicationLabel(appInfo).toString()
                    } else {
                        pkg
                    }
                    val isSystem = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                    val icon = appInfo?.let { runCatching { packageManager.getApplicationIcon(it) }.getOrNull() }
                    list.add(
                        BackgroundAppInfo(
                            packageName = pkg,
                            appName = name,
                            lastUsedTimeMs = System.currentTimeMillis(),
                            foregroundTimeMs = 0L,
                            estimatedRamMb = 64,
                            isSystemApp = isSystem,
                            icon = icon
                        )
                    )
                }
            }

            list.sortedByDescending { it.lastUsedTimeMs }
        }

    suspend fun boostRam(packages: List<String>): Long = withContext(Dispatchers.IO) {
        val before = getRamInfoSnapshot().availableBytes
        for (pkg in packages) {
            if (pkg != context.packageName) {
                runCatching { activityManager.killBackgroundProcesses(pkg) }
            }
        }
        System.gc()
        delay(450L)
        val after = getRamInfoSnapshot().availableBytes
        (after - before).coerceAtLeast(0L)
    }

    fun observeBatteryInfo(): Flow<BatteryInfo> = callbackFlow {
        fun parseIntent(intent: Intent?): BatteryInfo {
            if (intent == null) return BatteryInfo()
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
            val pct = if (level >= 0) ((level * 100f) / scale).roundToInt() else 0

            val healthInt = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            val healthLabel = when (healthInt) {
                BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
                BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
                BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
                BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
                BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
                BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
                else -> "Unknown"
            }

            val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
            val tempC = tempTenths / 10f
            val voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY) ?: "Li-ion"

            val statusInt = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = statusInt == BatteryManager.BATTERY_STATUS_CHARGING ||
                statusInt == BatteryManager.BATTERY_STATUS_FULL
            val chargingStatus = when (statusInt) {
                BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
                BatteryManager.BATTERY_STATUS_FULL -> "Full"
                BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
                BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
                else -> "Unknown"
            }

            val pluggedInt = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            val pluggedSource = when (pluggedInt) {
                BatteryManager.BATTERY_PLUGGED_AC -> "AC Adapter"
                BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
                BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
                else -> "Battery"
            }

            return BatteryInfo(
                percentage = pct,
                healthLabel = healthLabel,
                isHealthy = healthInt == BatteryManager.BATTERY_HEALTH_GOOD && tempC < 42f,
                temperatureCelsius = tempC,
                voltageMv = voltage,
                technology = tech,
                chargingStatus = chargingStatus,
                pluggedSource = pluggedSource,
                isCharging = isCharging
            )
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                trySend(parseIntent(intent))
            }
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = context.registerReceiver(receiver, filter)
        trySend(parseIntent(sticky))

        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    suspend fun getAppBatteryUsage(hasUsageAccess: Boolean): List<AppBatteryUsageInfo> =
        withContext(Dispatchers.IO) {
            if (!hasUsageAccess) return@withContext emptyList()
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext emptyList()
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                now - 24L * 60L * 60L * 1000L,
                now
            ).orEmpty()

            val active = stats.filter { it.totalTimeInForeground > 60_000L }
                .sortedByDescending { it.totalTimeInForeground }
                .take(15)
            val totalFg = active.sumOf { it.totalTimeInForeground }.coerceAtLeast(1L)

            active.mapNotNull { stat ->
                val appInfo = runCatching { packageManager.getApplicationInfo(stat.packageName, 0) }.getOrNull()
                    ?: return@mapNotNull null
                val name = packageManager.getApplicationLabel(appInfo).toString()
                val icon = runCatching { packageManager.getApplicationIcon(appInfo) }.getOrNull()
                val fgMin = stat.totalTimeInForeground / 60_000L
                val pct = (stat.totalTimeInForeground.toFloat() / totalFg.toFloat()) * 100f
                AppBatteryUsageInfo(
                    packageName = stat.packageName,
                    appName = name,
                    foregroundMinutes = fgMin,
                    estimatedPercent = pct,
                    icon = icon
                )
            }
        }

    fun getStorageOverviewFast(): StorageOverview {
        val statFs = StatFs(Environment.getDataDirectory().path)
        val total = statFs.totalBytes
        val avail = statFs.availableBytes
        val used = (total - avail).coerceAtLeast(0L)
        val pct = if (total > 0L) ((used.toDouble() / total.toDouble()) * 100.0).roundToInt() else 0
        return StorageOverview(
            totalBytes = total,
            usedBytes = used,
            availableBytes = avail,
            usagePercent = pct.coerceIn(0, 100)
        )
    }

    data class StorageScanResult(
        val overview: StorageOverview,
        val cacheFiles: List<ScannedFileItem>,
        val largeFiles: List<ScannedFileItem>,
        val duplicateGroups: List<DuplicateGroup>,
        val unusedFiles: List<ScannedFileItem>
    )

    suspend fun scanDeviceStorage(): StorageScanResult = withContext(Dispatchers.IO) {
        val baseOverview = getStorageOverviewFast()
        val rootDir = Environment.getExternalStorageDirectory()

        var images = 0L
        var videos = 0L
        var audio = 0L
        var docs = 0L
        var apks = 0L
        var cacheTotal = 0L
        var other = 0L

        val cacheFiles = mutableListOf<ScannedFileItem>()
        val largeFiles = mutableListOf<ScannedFileItem>()
        val unusedFiles = mutableListOf<ScannedFileItem>()
        val sizeBuckets = mutableMapOf<Long, MutableList<File>>()

        val now = System.currentTimeMillis()
        val thirtyDaysMs = 30L * 24L * 60L * 60L * 1000L
        val largeThreshold = 10L * 1024L * 1024L // 10 MB
        val cacheFolderNames = setOf(
            "cache", ".cache", "thumbnails", ".thumbnails", "temp", "tmp",
            "exo", "glide_cache", "image_manager_disk_cache", "webview"
        )
        val cacheExtensions = setOf("cache", "tmp", "exo", "log", "bak")

        // Include app's own internal/external cache files
        listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { appCacheDir ->
            appCacheDir.walkTopDown().maxDepth(4).filter { it.isFile }.forEach { f ->
                val len = f.length()
                cacheTotal += len
                cacheFiles.add(
                    ScannedFileItem(
                        path = f.absolutePath,
                        name = f.name,
                        sizeBytes = len,
                        lastModifiedMs = f.lastModified(),
                        category = FileCategory.CACHE,
                        reason = "App storage cache",
                        isSelected = true
                    )
                )
            }
        }

        if (rootDir != null && rootDir.exists() && rootDir.canRead()) {
            val stack = ArrayDeque<Pair<File, Boolean>>()
            stack.add(rootDir to false)
            var visitedCount = 0

            while (stack.isNotEmpty() && visitedCount < 14000) {
                val (dir, inCacheDir) = stack.removeFirst()
                val children = dir.listFiles() ?: continue
                for (file in children) {
                    val lowerName = file.name.lowercase(Locale.US)
                    val isCacheNamed = lowerName in cacheFolderNames || lowerName.contains("thumbdata")
                    if (file.name.startsWith(".") && !isCacheNamed) continue
                    if (file.isDirectory) {
                        if (file.name != "Android" || dir != rootDir) {
                            stack.add(file to (inCacheDir || isCacheNamed))
                        }
                    } else {
                        visitedCount++
                        val len = file.length()
                        val ext = file.extension.lowercase(Locale.US)
                        val isCacheFile = inCacheDir || isCacheNamed || ext in cacheExtensions

                        if (isCacheFile) {
                            cacheTotal += len
                            cacheFiles.add(
                                ScannedFileItem(
                                    path = file.absolutePath,
                                    name = file.name,
                                    sizeBytes = len,
                                    lastModifiedMs = file.lastModified(),
                                    category = FileCategory.CACHE,
                                    reason = if (inCacheDir) "Storage cache folder" else "Cache / .$ext artifact",
                                    isSelected = true
                                )
                            )
                        }

                        when (ext) {
                            "jpg", "jpeg", "png", "webp", "gif", "heic" -> images += len
                            "mp4", "mkv", "avi", "mov", "3gp", "webm" -> videos += len
                            "mp3", "wav", "aac", "flac", "ogg", "m4a" -> audio += len
                            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "txt", "csv" -> docs += len
                            "apk", "xapk", "apks" -> apks += len
                            else -> other += len
                        }

                        if (len >= largeThreshold) {
                            largeFiles.add(
                                ScannedFileItem(
                                    path = file.absolutePath,
                                    name = file.name,
                                    sizeBytes = len,
                                    lastModifiedMs = file.lastModified(),
                                    category = FileCategory.LARGE,
                                    reason = "Large file (${formatBytes(len)})"
                                )
                            )
                        }

                        val isTempExt = ext in setOf("tmp", "log", "bak", "old", "cache")
                        val isOldUnused = (now - file.lastModified()) > thirtyDaysMs && ext == "apk"
                        if (len == 0L || isTempExt || isOldUnused) {
                            val reason = when {
                                len == 0L -> "Empty 0 B file"
                                isTempExt -> "Temporary / .$ext file"
                                else -> "Old installer APK (>30 days)"
                            }
                            unusedFiles.add(
                                ScannedFileItem(
                                    path = file.absolutePath,
                                    name = file.name,
                                    sizeBytes = len,
                                    lastModifiedMs = file.lastModified(),
                                    category = FileCategory.UNUSED,
                                    reason = reason
                                )
                            )
                        }

                        if (len in 1024L..(100L * 1024L * 1024L)) {
                            sizeBuckets.getOrPut(len) { mutableListOf() }.add(file)
                        }
                    }
                }
            }
        }

        // Duplicate detection via SHA-256 on same-size candidates
        val duplicateGroups = mutableListOf<DuplicateGroup>()
        for ((size, candidates) in sizeBuckets) {
            if (candidates.size < 2) continue
            val hashGroups = mutableMapOf<String, MutableList<File>>()
            for (candidate in candidates.take(20)) {
                val hash = computeSha256(candidate) ?: continue
                hashGroups.getOrPut(hash) { mutableListOf() }.add(candidate)
            }
            for ((hash, files) in hashGroups) {
                if (files.size >= 2) {
                    val items = files.mapIndexed { idx, f ->
                        ScannedFileItem(
                            path = f.absolutePath,
                            name = f.name,
                            sizeBytes = size,
                            lastModifiedMs = f.lastModified(),
                            category = FileCategory.DUPLICATE,
                            reason = if (idx == 0) "Original copy" else "Duplicate copy",
                            isSelected = idx > 0
                        )
                    }
                    duplicateGroups.add(DuplicateGroup(hash = hash, sizeBytes = size, files = items))
                }
            }
        }

        val updatedOverview = baseOverview.copy(
            imagesBytes = images,
            videosBytes = videos,
            audioBytes = audio,
            documentsBytes = docs,
            apksBytes = apks,
            cacheBytes = cacheTotal,
            otherBytes = other
        )

        StorageScanResult(
            overview = updatedOverview,
            cacheFiles = cacheFiles.sortedByDescending { it.sizeBytes },
            largeFiles = largeFiles.sortedByDescending { it.sizeBytes },
            duplicateGroups = duplicateGroups.sortedByDescending { it.sizeBytes * it.files.size },
            unusedFiles = unusedFiles.sortedByDescending { it.sizeBytes }
        )
    }

    suspend fun deleteFiles(paths: List<String>): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        for (p in paths) {
            val file = File(p)
            if (file.exists()) {
                val size = file.length()
                if (runCatching { file.delete() }.getOrDefault(false)) {
                    freed += size
                }
            }
        }
        freed
    }

    suspend fun scanPrivacyAndApps(hasUsageAccess: Boolean): List<AppPrivacyInfo> =
        withContext(Dispatchers.IO) {
            val packages: List<PackageInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getInstalledPackages(
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                packageManager.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }

            val usageMap = mutableMapOf<String, Long>()
            if (hasUsageAccess) {
                val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                if (usm != null) {
                    val now = System.currentTimeMillis()
                    usm.queryUsageStats(
                        UsageStatsManager.INTERVAL_WEEKLY,
                        now - 7L * 24L * 60L * 60L * 1000L,
                        now
                    )?.forEach { stat ->
                        usageMap[stat.packageName] = stat.totalTimeInForeground / 60_000L
                    }
                }
            }

            packages.mapNotNull { pkgInfo ->
                val appInfo = pkgInfo.applicationInfo ?: return@mapNotNull null
                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val appName = packageManager.getApplicationLabel(appInfo).toString()
                val icon = runCatching { packageManager.getApplicationIcon(appInfo) }.getOrNull()

                val requested = pkgInfo.requestedPermissions ?: emptyArray()
                val flags = pkgInfo.requestedPermissionsFlags ?: IntArray(0)
                val sensitive = mutableListOf<String>()

                requested.forEachIndexed { idx, perm ->
                    val isGranted = idx < flags.size &&
                        (flags[idx] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                    if (isGranted) {
                        when {
                            perm.contains("CAMERA") -> sensitive.add("Camera")
                            perm.contains("RECORD_AUDIO") -> sensitive.add("Microphone")
                            perm.contains("ACCESS_FINE_LOCATION") || perm.contains("ACCESS_COARSE_LOCATION") ->
                                sensitive.add("Location")
                            perm.contains("READ_CONTACTS") -> sensitive.add("Contacts")
                            perm.contains("READ_SMS") || perm.contains("RECEIVE_SMS") -> sensitive.add("SMS")
                            perm.contains("READ_PHONE_STATE") -> sensitive.add("Phone State")
                            perm.contains("READ_EXTERNAL_STORAGE") || perm.contains("MANAGE_EXTERNAL_STORAGE") ->
                                sensitive.add("Storage")
                        }
                    }
                }

                val uniqueSensitive = sensitive.distinct()
                val risk = (uniqueSensitive.size * 18).coerceAtMost(100)

                AppPrivacyInfo(
                    packageName = pkgInfo.packageName,
                    appName = appName,
                    versionName = pkgInfo.versionName ?: "1.0",
                    targetSdk = appInfo.targetSdkVersion,
                    installTimeMs = pkgInfo.firstInstallTime,
                    isSystemApp = isSystem,
                    foregroundMinutes7d = usageMap[pkgInfo.packageName] ?: 0L,
                    grantedSensitivePermissions = uniqueSensitive,
                    totalDeclaredPermissions = requested.size,
                    riskScore = risk,
                    icon = icon
                )
            }.sortedWith(compareBy<AppPrivacyInfo> { it.isSystemApp }.thenByDescending { it.riskScore })
        }

    suspend fun readDeviceHealth(batteryInfo: BatteryInfo): DeviceHealthInfo =
        withContext(Dispatchers.IO) {
            val ram = getRamInfoSnapshot()
            val storage = getStorageOverviewFast()
            val cpuUsage = sampleCpuUsagePercent()
            val cpuFreq = readCpuFreqMhz()
            val cpuThermal = readThermalZoneTemp()
            val cores = Runtime.getRuntime().availableProcessors()
            val arch = Build.SUPPORTED_ABIS.firstOrNull() ?: "ARM64"

            var score = 100
            if (ram.usagePercent > 80) score -= 18 else if (ram.usagePercent > 65) score -= 8
            if (storage.usagePercent > 85) score -= 18 else if (storage.usagePercent > 70) score -= 8
            if (cpuUsage > 75) score -= 14 else if (cpuUsage > 50) score -= 6
            if (batteryInfo.temperatureCelsius > 41f) score -= 15 else if (batteryInfo.temperatureCelsius > 37f) score -= 5
            if (!batteryInfo.isHealthy) score -= 10
            score = score.coerceIn(20, 100)

            val summary = when {
                score >= 85 -> "ডিভাইস চমৎকার অবস্থায় আছে (Optimal Performance)।"
                score >= 65 -> "ডিভাইস স্বাভাবিক অবস্থায় আছে, তবে হালকা ক্যাশে/র‍্যাম অপ্টিমাইজেশন উপকারী হবে।"
                else -> "ডিভাইসে র‍্যাম বা স্টোরেজ চাপ বেশি — Smart Cache এবং Storage Cleaner চালানো জরুরি।"
            }

            DeviceHealthInfo(
                overallScore = score,
                cpuCores = cores,
                cpuUsagePercent = cpuUsage,
                cpuFreqMhz = cpuFreq,
                hardwareArch = arch,
                ramUsagePercent = ram.usagePercent,
                storageUsagePercent = storage.usagePercent,
                batteryTempCelsius = batteryInfo.temperatureCelsius,
                cpuThermalCelsius = cpuThermal,
                batteryHealth = batteryInfo.healthLabel,
                reportSummary = summary
            )
        }

    private suspend fun sampleCpuUsagePercent(): Int {
        fun readStat(): Pair<Long, Long>? {
            return runCatching {
                val line = File("/proc/stat").bufferedReader().use { it.readLine() } ?: return null
                val parts = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
                if (parts.size < 4) return null
                val idle = parts[3] + (parts.getOrNull(4) ?: 0L)
                val total = parts.sum()
                total to idle
            }.getOrNull()
        }

        val first = readStat()
        if (first != null) {
            delay(250L)
            val second = readStat()
            if (second != null) {
                val totalDiff = (second.first - first.first).coerceAtLeast(1L)
                val idleDiff = (second.second - first.second).coerceAtLeast(0L)
                return (((totalDiff - idleDiff).toDouble() / totalDiff.toDouble()) * 100.0)
                    .roundToInt()
                    .coerceIn(4, 100)
            }
        }
        // Fallback estimation based on active memory load if /proc/stat is restricted on newer Android SELinux
        val ram = getRamInfoSnapshot()
        return (ram.usagePercent * 0.55f).roundToInt().coerceIn(8, 85)
    }

    private fun readCpuFreqMhz(): Int {
        return runCatching {
            val file = File("/sys/devices/system/cpu/cpu0/cpufreq/scaling_cur_freq")
            if (file.exists() && file.canRead()) {
                val khz = file.readText().trim().toIntOrNull() ?: 0
                khz / 1000
            } else {
                0
            }
        }.getOrDefault(0)
    }

    private fun readThermalZoneTemp(): Float? {
        for (i in 0..8) {
            val temp = runCatching {
                val f = File("/sys/class/thermal/thermal_zone$i/temp")
                if (f.exists() && f.canRead()) {
                    val raw = f.readText().trim().toFloatOrNull() ?: return@runCatching null
                    if (raw > 1000f) raw / 1000f else raw
                } else null
            }.getOrNull()
            if (temp != null && temp in 15f..95f) return temp
        }
        return null
    }

    private fun computeSha256(file: File): String? {
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { fis ->
                val buffer = ByteArray(8192)
                var read = fis.read(buffer)
                while (read > 0) {
                    digest.update(buffer, 0, read)
                    read = fis.read(buffer)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrNull()
    }

    private fun folderSize(dir: File?): Long {
        if (dir == null || !dir.exists()) return 0L
        var total = 0L
        dir.listFiles()?.forEach { f ->
            total += if (f.isDirectory) folderSize(f) else f.length()
        }
        return total
    }

    private fun deleteDirContents(dir: File): Long {
        if (!dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) {
                freed += deleteDirContents(child)
                runCatching { child.delete() }
            } else {
                val len = child.length()
                if (runCatching { child.delete() }.getOrDefault(false)) {
                    freed += len
                }
            }
        }
        return freed
    }
}
