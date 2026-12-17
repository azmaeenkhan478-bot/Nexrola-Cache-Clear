package com.example.service

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.data.model.AutoCleanStepStatus
import com.example.data.model.CleaningMode

class SmartCleanerAccessibilityService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())

    companion object {
        @Volatile
        private var activeService: SmartCleanerAccessibilityService? = null

        fun isConnected(): Boolean = activeService != null

        fun triggerSystemPowerDialog(): Boolean {
            return activeService?.performGlobalAction(GLOBAL_ACTION_POWER_DIALOG) == true
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        activeService = this
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        activeService = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        activeService = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val state = AutoCleanCoordinator.state.value
        if (state.mode != CleaningMode.AUTOMATIC || state.status != AutoCleanStepStatus.RUNNING) {
            return
        }
        val currentItem = state.currentItem ?: return
        val pkgName = event?.packageName?.toString() ?: return
        if (pkgName != "com.android.settings") return

        val root = rootInActiveWindow ?: return
        try {
            // Step A: If we are on the Storage page and "Clear cache" button is visible
            val clearCacheNode = findNodeByKeywords(
                root,
                listOf("clear cache", "ক্যাশে সাফ করুন", "ক্যাশে মুছুন")
            )
            if (clearCacheNode != null) {
                if (AutoCleanCoordinator.clearClickAttemptedForPackage == currentItem.packageName) {
                    return
                }
                val clickableTarget = findClickableSelfOrParent(clearCacheNode)
                if (clickableTarget != null && clickableTarget.isEnabled) {
                    val clicked = clickableTarget.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    val delayMs = if (state.turboMode) 350L else 700L
                    handler.postDelayed({
                        AutoCleanCoordinator.markClearCacheClicked(
                            applicationContext,
                            currentItem.packageName,
                            succeeded = clicked
                        )
                    }, delayMs)
                } else {
                    // Clear cache is disabled (0 B cache already) -> mark done & move next
                    handler.postDelayed({
                        AutoCleanCoordinator.markClearCacheClicked(
                            applicationContext,
                            currentItem.packageName,
                            succeeded = true
                        )
                    }, 300L)
                }
                return
            }

            // Step B: On App Info main page, find and click "Storage & cache" / "Storage"
            if (AutoCleanCoordinator.storageStepAttemptedForPackage != currentItem.packageName) {
                val storageNode = findNodeByKeywords(
                    root,
                    listOf("storage & cache", "storage and cache", "storage", "স্টোরেজ")
                )
                if (storageNode != null) {
                    val clickableStorage = findClickableSelfOrParent(storageNode)
                    if (clickableStorage != null && clickableStorage.isEnabled) {
                        AutoCleanCoordinator.markStorageClicked(currentItem.packageName)
                        clickableStorage.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    }
                }
            }
        } finally {
            // rootInActiveWindow is recycled by the framework on newer APIs
        }
    }

    override fun onInterrupt() {
        // No-op
    }

    private fun findNodeByKeywords(
        root: AccessibilityNodeInfo,
        keywords: List<String>
    ): AccessibilityNodeInfo? {
        val text = root.text?.toString()?.trim()?.lowercase().orEmpty()
        val desc = root.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
        if (keywords.any { kw -> text == kw || text.contains(kw) || desc == kw || desc.contains(kw) }) {
            return root
        }
        for (i in 0 until root.childCount) {
            val child = root.getChild(i) ?: continue
            val match = findNodeByKeywords(child, keywords)
            if (match != null) return match
        }
        return null
    }

    private fun findClickableSelfOrParent(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        var current = node
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable) return current
            current = current.parent
            depth++
        }
        return null
    }
}
