package com.example.service

import android.app.usage.StorageStatsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.storage.StorageManager
import android.provider.Settings
import com.example.MainActivity
import com.example.data.model.AppCacheInfo
import com.example.data.model.AutoCleanState
import com.example.data.model.AutoCleanStepStatus
import com.example.data.model.CleanQueueItem
import com.example.data.model.CleaningMode
import com.example.data.model.formatBytes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

object AutoCleanCoordinator {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var advanceJob: Job? = null
    private var onSessionComplete: ((AutoCleanState) -> Unit)? = null
    private var awaitingSettingsReturn: Boolean = false
    private var settingsOpenedAtMs: Long = 0L

    private val _state = MutableStateFlow(AutoCleanState())
    val state: StateFlow<AutoCleanState> = _state.asStateFlow()

    fun beginInstantTurboClean(apps: List<AppCacheInfo>, turboMode: Boolean) {
        advanceJob?.cancel()
        awaitingSettingsReturn = false
        val queue = apps.map {
            CleanQueueItem(
                packageName = it.packageName,
                appName = it.appName,
                cacheBytes = it.cacheBytes
            )
        }
        _state.value = AutoCleanState(
            status = AutoCleanStepStatus.RUNNING,
            mode = CleaningMode.AUTOMATIC,
            turboMode = turboMode,
            queue = queue,
            currentIndex = 0,
            cleanedBytes = 0L,
            autoStorageFreedBytes = 0L,
            autoRamFreedBytes = 0L,
            isDeepQueueReady = false,
            statusMessage = "⚡ Turbo Auto Clean চলছে: ডিভাইস ক্যাশ, থাম্বনেইল এবং ব্যাকগ্রাউন্ড RAM পরিষ্কার হচ্ছে..."
        )
    }

    fun finishInstantTurboClean(
        storageFreedBytes: Long,
        ramFreedBytes: Long,
        hasRemainingApps: Boolean
    ) {
        val current = _state.value
        val totalInstantFreed = storageFreedBytes
        val summaryMsg = buildString {
            append("⚡ অটো-ক্লিন সম্পন্ন: ")
            append(formatBytes(totalInstantFreed))
            append(" ক্যাশ")
            if (ramFreedBytes > 0L) {
                append(" + ")
                append(formatBytes(ramFreedBytes))
                append(" RAM ফ্রি হয়েছে!")
            } else {
                append(" ও ব্যাকগ্রাউন্ড প্রসেস পরিষ্কার হয়েছে!")
            }
            if (hasRemainingApps) {
                append("\n\nঅ্যাপের প্রাইভেট সিস্টেম ক্যাশ আরও গভীরভাবে সরাতে 'Deep Auto-Queue' চাপুন (প্রতি অ্যাপে Clear Cache চেপে Back করলেই পরেরটি নিজে খুলবে)।")
            }
        }
        _state.value = current.copy(
            status = AutoCleanStepStatus.COMPLETED,
            currentIndex = if (hasRemainingApps) 0 else current.queue.size,
            cleanedBytes = totalInstantFreed,
            autoStorageFreedBytes = storageFreedBytes,
            autoRamFreedBytes = ramFreedBytes,
            isDeepQueueReady = hasRemainingApps,
            statusMessage = summaryMsg
        )
    }

    fun startSession(
        context: Context,
        apps: List<AppCacheInfo>,
        mode: CleaningMode,
        turboMode: Boolean,
        onComplete: (AutoCleanState) -> Unit
    ) {
        if (apps.isEmpty()) return
        onSessionComplete = onComplete
        awaitingSettingsReturn = false

        val queue = apps.map {
            CleanQueueItem(
                packageName = it.packageName,
                appName = it.appName,
                cacheBytes = it.cacheBytes
            )
        }
        val first = queue.first()
        _state.value = AutoCleanState(
            status = AutoCleanStepStatus.RUNNING,
            mode = mode,
            turboMode = turboMode,
            queue = queue,
            currentIndex = 0,
            cleanedBytes = _state.value.autoStorageFreedBytes,
            autoStorageFreedBytes = _state.value.autoStorageFreedBytes,
            autoRamFreedBytes = _state.value.autoRamFreedBytes,
            isDeepQueueReady = false,
            statusMessage = if (mode == CleaningMode.AUTOMATIC) {
                "⚡ ${first.appName}-এর Settings খোলা হচ্ছে — Clear cache চেপে Back করলেই পরের অ্যাপ অটো খুলবে!"
            } else {
                "${first.appName}-এর Storage Settings খুলে Cache Clear করুন"
            }
        )

        if (mode == CleaningMode.AUTOMATIC) {
            openSettingsForAutoResume(context, first.packageName)
        }
    }

    fun launchDeepQueueFromCurrent(
        context: Context,
        turboMode: Boolean,
        onComplete: (AutoCleanState) -> Unit
    ) {
        val current = _state.value
        if (current.queue.isEmpty()) return
        onSessionComplete = onComplete
        val first = current.queue.first()
        awaitingSettingsReturn = false
        _state.value = current.copy(
            status = AutoCleanStepStatus.RUNNING,
            mode = CleaningMode.AUTOMATIC,
            turboMode = turboMode,
            currentIndex = 0,
            isDeepQueueReady = false,
            statusMessage = "⚡ ${first.appName}-এর Settings খোলা হচ্ছে — Clear cache চেপে Back করলেই পরের অ্যাপ অটো খুলবে!"
        )
        openSettingsForAutoResume(context, first.packageName)
    }

    /**
     * Called automatically from MainActivity/NavHost ON_RESUME whenever the user returns from App Info Settings.
     * In AUTOMATIC (Turbo) mode, automatically advances to the next app with zero extra taps!
     */
    fun onHostResumed(context: Context) {
        val current = _state.value
        if (!awaitingSettingsReturn) return
        if (current.status != AutoCleanStepStatus.RUNNING &&
            current.status != AutoCleanStepStatus.NEEDS_MANUAL_TAP
        ) {
            awaitingSettingsReturn = false
            return
        }

        val elapsedAway = System.currentTimeMillis() - settingsOpenedAtMs
        awaitingSettingsReturn = false

        if (elapsedAway < 650L) {
            // Too brief to have cleared cache; prompt user gently
            _state.value = current.copy(
                status = AutoCleanStepStatus.NEEDS_MANUAL_TAP,
                statusMessage = "${current.currentItem?.appName ?: "App"}: Storage & cache > Clear cache চাপুন অথবা Skip করুন।"
            )
            return
        }

        val item = current.currentItem ?: return
        val actualFreed = measureActualClearedBytes(context, item.packageName, item.cacheBytes)

        if (current.mode == CleaningMode.AUTOMATIC) {
            // Auto-advance at Turbo speed!
            advanceToNext(
                context = context,
                cleaned = true,
                failedAuto = false,
                measuredFreedBytes = actualFreed
            )
        } else {
            _state.value = current.copy(
                status = AutoCleanStepStatus.NEEDS_MANUAL_TAP,
                statusMessage = "${item.appName}: Clear cache করা হলে 'Cleared • Next' চাপুন।"
            )
        }
    }

    fun openCurrentAppInManualMode(context: Context) {
        val current = _state.value.currentItem ?: return
        openSettingsForAutoResume(context, current.packageName)
    }

    fun confirmManualStepDone(context: Context, wasCleaned: Boolean) {
        advanceJob?.cancel()
        awaitingSettingsReturn = false
        val item = _state.value.currentItem
        val actualFreed = if (wasCleaned && item != null) {
            measureActualClearedBytes(context, item.packageName, item.cacheBytes)
        } else {
            0L
        }
        advanceToNext(
            context = context,
            cleaned = wasCleaned,
            failedAuto = !wasCleaned,
            measuredFreedBytes = actualFreed
        )
    }

    fun skipCurrentApp(context: Context) {
        advanceJob?.cancel()
        awaitingSettingsReturn = false
        advanceToNext(context, cleaned = false, failedAuto = true, measuredFreedBytes = 0L)
    }

    fun cancelSession() {
        advanceJob?.cancel()
        awaitingSettingsReturn = false
        val current = _state.value
        val cancelledState = current.copy(
            status = AutoCleanStepStatus.CANCELLED,
            isDeepQueueReady = false,
            statusMessage = "ক্লিনিং বাতিল করা হয়েছে"
        )
        _state.value = cancelledState
        onSessionComplete?.invoke(cancelledState)
        onSessionComplete = null
    }

    fun resetToIdle() {
        advanceJob?.cancel()
        awaitingSettingsReturn = false
        _state.value = AutoCleanState()
    }

    private fun advanceToNext(
        context: Context,
        cleaned: Boolean,
        failedAuto: Boolean,
        measuredFreedBytes: Long
    ) {
        val current = _state.value
        if (current.status == AutoCleanStepStatus.IDLE || current.status == AutoCleanStepStatus.COMPLETED) {
            return
        }

        val updatedQueue = current.queue.mapIndexed { idx, qItem ->
            if (idx == current.currentIndex) {
                qItem.copy(cleaned = cleaned, failedAuto = failedAuto)
            } else {
                qItem
            }
        }
        val addedBytes = if (cleaned) measuredFreedBytes else 0L
        val nextIndex = current.currentIndex + 1

        if (nextIndex >= updatedQueue.size) {
            val doneState = current.copy(
                status = AutoCleanStepStatus.COMPLETED,
                queue = updatedQueue,
                currentIndex = updatedQueue.size,
                cleanedBytes = current.cleanedBytes + addedBytes,
                isDeepQueueReady = false,
                statusMessage = "⚡ সব নির্বাচিত অ্যাপের Cache Clean সম্পন্ন হয়েছে!"
            )
            _state.value = doneState
            onSessionComplete?.invoke(doneState)
            onSessionComplete = null
            bringAppToFront(context)
            return
        }

        val nextApp = updatedQueue[nextIndex]
        _state.value = current.copy(
            status = AutoCleanStepStatus.RUNNING,
            queue = updatedQueue,
            currentIndex = nextIndex,
            cleanedBytes = current.cleanedBytes + addedBytes,
            statusMessage = if (current.mode == CleaningMode.AUTOMATIC) {
                "⚡ অটো-অ্যাডভান্স: ${nextApp.appName}-এর Settings খোলা হচ্ছে..."
            } else {
                "পরবর্তী অ্যাপ: ${nextApp.appName}-এর Cache Clear করুন"
            }
        )

        if (current.mode == CleaningMode.AUTOMATIC) {
            val stepDelay = if (current.turboMode) 180L else 480L
            advanceJob?.cancel()
            advanceJob = scope.launch {
                delay(stepDelay)
                if (_state.value.status == AutoCleanStepStatus.RUNNING) {
                    openSettingsForAutoResume(context, nextApp.packageName)
                }
            }
        }
    }

    private fun measureActualClearedBytes(
        context: Context,
        packageName: String,
        previousBytes: Long
    ): Long {
        if (previousBytes <= 0L) return 0L
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            SystemPermissionChecker.hasUsageStatsAccess(context)
        ) {
            val remaining = runCatching {
                val ssm = context.getSystemService(Context.STORAGE_STATS_SERVICE) as? StorageStatsManager
                ssm?.queryStatsForPackage(
                    StorageManager.UUID_DEFAULT,
                    packageName,
                    Process.myUserHandle()
                )?.cacheBytes
            }.getOrNull()
            if (remaining != null) {
                return (previousBytes - remaining).coerceAtLeast(0L)
            }
        }
        return previousBytes
    }

    private fun openSettingsForAutoResume(context: Context, packageName: String) {
        try {
            settingsOpenedAtMs = System.currentTimeMillis()
            awaitingSettingsReturn = true
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            awaitingSettingsReturn = false
            _state.value = _state.value.copy(
                status = AutoCleanStepStatus.NEEDS_MANUAL_TAP,
                statusMessage = "অ্যাপ Settings খোলা যায়নি — অনুগ্রহ করে নিজে Clear করুন।"
            )
        }
    }

    private fun bringAppToFront(context: Context) {
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            // Safe ignore
        }
    }
}
