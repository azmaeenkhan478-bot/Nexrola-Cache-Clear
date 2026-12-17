package com.example.service

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.example.MainActivity
import com.example.data.model.AppCacheInfo
import com.example.data.model.AutoCleanState
import com.example.data.model.AutoCleanStepStatus
import com.example.data.model.CleanQueueItem
import com.example.data.model.CleaningMode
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
    private var watchdogJob: Job? = null
    private var onSessionComplete: ((AutoCleanState) -> Unit)? = null

    private val _state = MutableStateFlow(AutoCleanState())
    val state: StateFlow<AutoCleanState> = _state.asStateFlow()

    @Volatile
    var storageStepAttemptedForPackage: String? = null
        private set

    @Volatile
    var clearClickAttemptedForPackage: String? = null
        private set

    fun startSession(
        context: Context,
        apps: List<AppCacheInfo>,
        mode: CleaningMode,
        turboMode: Boolean,
        onComplete: (AutoCleanState) -> Unit
    ) {
        if (apps.isEmpty()) return
        onSessionComplete = onComplete
        storageStepAttemptedForPackage = null
        clearClickAttemptedForPackage = null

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
            cleanedBytes = 0L,
            statusMessage = if (mode == CleaningMode.AUTOMATIC) {
                "${first.appName}-এর Settings খোলা হচ্ছে (Auto UI Automation)..."
            } else {
                "${first.appName}-এর Storage Settings খুলে Cache Clear করুন"
            }
        )

        if (mode == CleaningMode.AUTOMATIC) {
            launchAppSettings(context, first.packageName)
            scheduleWatchdog(context, first.packageName)
        }
    }

    fun openCurrentAppInManualMode(context: Context) {
        val current = _state.value.currentItem ?: return
        launchAppSettings(context, current.packageName)
    }

    fun markStorageClicked(packageName: String) {
        storageStepAttemptedForPackage = packageName
    }

    fun markClearCacheClicked(context: Context, packageName: String, succeeded: Boolean) {
        clearClickAttemptedForPackage = packageName
        watchdogJob?.cancel()

        val current = _state.value
        val item = current.currentItem ?: return
        if (item.packageName != packageName) return

        if (succeeded) {
            advanceToNext(context, cleaned = true, failedAuto = false)
        } else {
            _state.value = current.copy(
                status = AutoCleanStepStatus.NEEDS_MANUAL_TAP,
                statusMessage = "${item.appName}: স্বয়ংক্রিয়ভাবে Clear করা সম্ভব হয়নি — অনুগ্রহ করে নিজে Clear Cache চাপুন বা Skip করুন।"
            )
        }
    }

    fun confirmManualStepDone(context: Context, wasCleaned: Boolean) {
        watchdogJob?.cancel()
        advanceToNext(context, cleaned = wasCleaned, failedAuto = !wasCleaned)
    }

    fun skipCurrentApp(context: Context) {
        watchdogJob?.cancel()
        advanceToNext(context, cleaned = false, failedAuto = true)
    }

    fun cancelSession() {
        watchdogJob?.cancel()
        val current = _state.value
        val cancelledState = current.copy(
            status = AutoCleanStepStatus.CANCELLED,
            statusMessage = "ক্লিনিং বাতিল করা হয়েছে"
        )
        _state.value = cancelledState
        onSessionComplete?.invoke(cancelledState)
        onSessionComplete = null
    }

    fun resetToIdle() {
        watchdogJob?.cancel()
        _state.value = AutoCleanState()
        storageStepAttemptedForPackage = null
        clearClickAttemptedForPackage = null
    }

    private fun advanceToNext(context: Context, cleaned: Boolean, failedAuto: Boolean) {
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
        val addedBytes = if (cleaned) (current.currentItem?.cacheBytes ?: 0L) else 0L
        val nextIndex = current.currentIndex + 1

        if (nextIndex >= updatedQueue.size) {
            val doneState = current.copy(
                status = AutoCleanStepStatus.COMPLETED,
                queue = updatedQueue,
                currentIndex = updatedQueue.size,
                cleanedBytes = current.cleanedBytes + addedBytes,
                statusMessage = "সব নির্বাচিত অ্যাপের Cache Clean সম্পন্ন হয়েছে!"
            )
            _state.value = doneState
            onSessionComplete?.invoke(doneState)
            onSessionComplete = null
            bringAppToFront(context)
            return
        }

        val nextApp = updatedQueue[nextIndex]
        storageStepAttemptedForPackage = null
        clearClickAttemptedForPackage = null

        _state.value = current.copy(
            status = AutoCleanStepStatus.RUNNING,
            queue = updatedQueue,
            currentIndex = nextIndex,
            cleanedBytes = current.cleanedBytes + addedBytes,
            statusMessage = if (current.mode == CleaningMode.AUTOMATIC) {
                "পরবর্তী অ্যাপ: ${nextApp.appName}-এর Settings খোলা হচ্ছে..."
            } else {
                "পরবর্তী অ্যাপ: ${nextApp.appName}-এর Cache Clear করুন"
            }
        )

        if (current.mode == CleaningMode.AUTOMATIC) {
            val stepDelay = if (current.turboMode) 350L else 850L
            scope.launch {
                delay(stepDelay)
                if (_state.value.status == AutoCleanStepStatus.RUNNING) {
                    launchAppSettings(context, nextApp.packageName)
                    scheduleWatchdog(context, nextApp.packageName)
                }
            }
        }
    }

    private fun scheduleWatchdog(context: Context, expectedPackage: String) {
        watchdogJob?.cancel()
        val timeoutMs = if (_state.value.turboMode) 5500L else 7500L
        watchdogJob = scope.launch {
            delay(timeoutMs)
            val current = _state.value
            if (current.status == AutoCleanStepStatus.RUNNING &&
                current.mode == CleaningMode.AUTOMATIC &&
                current.currentItem?.packageName == expectedPackage
            ) {
                _state.value = current.copy(
                    status = AutoCleanStepStatus.NEEDS_MANUAL_TAP,
                    statusMessage = "${current.currentItem?.appName}: অটোমেটিক বাটন পাওয়া যায়নি — অনুগ্রহ করে নিজে Clear Cache চাপুন, অথবা Smart Cleaner-এ ফিরে আসুন।"
                )
                bringAppToFront(context)
            }
        }
    }

    private fun launchAppSettings(context: Context, packageName: String) {
        try {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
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
