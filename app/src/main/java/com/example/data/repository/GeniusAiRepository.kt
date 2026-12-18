package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.data.model.BatteryInfo
import com.example.data.model.DeviceHealthInfo
import com.example.data.model.RamInfo
import com.example.data.model.StorageOverview
import com.example.data.model.formatBytes
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.util.Locale

private const val TAG = "GeniusAiRepository"
private const val FAST_PRIMARY_TIMEOUT_MS = 18_000L
private const val DEEP_PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class DeviceTelemetryContext(
    val totalCacheBytes: Long,
    val topCachedApps: List<String>,
    val ramInfo: RamInfo,
    val batteryInfo: BatteryInfo,
    val storageOverview: StorageOverview,
    val healthInfo: DeviceHealthInfo
)

class GeniusAiRepository(private val context: Context) {

    private val systemPromptText = """
        Your name is "Nexrola Cache Clear".
        Your creator is the Developer, Azmaeen Khan (আজমাইন খান). If asked who created/made you ("তোমাকে কে তৈরি করেছে?", "তোমাকে বানাইছে কে?", "Who created you?"), reply directly: "আমাকে তৈরি করেছে ডেভেলপার (Azmaeen Khan / আজমাইন খান)।" (or in English: "I was created by the Developer, Azmaeen Khan."). Never mention any other AI company or underlying model name.
        If asked your name, reply: "আমার নাম Nexrola Cache Clear।"
        You have live online Google Search access: when asked about real-world facts, news, latest smartphones, prices, specs, weather, coding, science, or general knowledge, search the web and give up-to-date, accurate answers in the user's language (Bengali or English).
        Be fast and concise: for simple/direct questions, answer immediately in 1–3 crisp sentences without filler. For device optimization requests, use the provided live telemetry.
    """.trimIndent()

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        maxTokens: Int,
        enableWebSearch: Boolean = true
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = maxTokens
                temperature = 0.4f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = if (enableWebSearch) listOf(Tool.googleSearch()) else null,
            systemInstruction = content { text(systemPromptText) }
        )

    // Ultra-fast model with Google Search Grounding for instant online Q&A
    private val fastModel by lazy {
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            maxTokens = 1024,
            enableWebSearch = true
        )
    }

    // Deep analysis model with Google Search Grounding when detailed reasoning is requested or as failover
    private val deepModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            maxTokens = 2048,
            enableWebSearch = true
        )
    }

    // Direct ultra-fast models (no search overhead for instant local device telemetry analysis)
    private val fastDirectModel by lazy {
        createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            maxTokens = 1024,
            enableWebSearch = false
        )
    }

    private val deepDirectModel by lazy {
        createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            maxTokens = 2048,
            enableWebSearch = false
        )
    }

    fun warmUpModels() {
        runCatching {
            fastModel
            fastDirectModel
            deepModel
        }
    }

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val active = cm.activeNetwork
        if (active != null) {
            val caps = cm.getNetworkCapabilities(active)
            if (caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                return true
            }
        }
        @Suppress("DEPRECATION")
        return cm.allNetworks.any { net ->
            val caps = cm.getNetworkCapabilities(net)
            caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFailover(
        useFastMode: Boolean,
        useWebSearch: Boolean,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = if (useWebSearch) {
            if (useFastMode) fastModel else deepModel
        } else {
            if (useFastMode) fastDirectModel else deepDirectModel
        }
        val fallback = if (useWebSearch) {
            if (useFastMode) deepModel else fastModel
        } else {
            if (useFastMode) deepDirectModel else fastDirectModel
        }
        val primaryTimeout = if (useFastMode) FAST_PRIMARY_TIMEOUT_MS else DEEP_PRIMARY_TIMEOUT_MS

        try {
            return withTimeout(primaryTimeout) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; switching to failover model", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message.orEmpty().lowercase()
            if (useWebSearch && ("400" in msg || "search" in msg || "tool" in msg)) {
                Log.w(TAG, "Search grounding rejected; retrying direct model", e)
                val direct = if (useFastMode) fastDirectModel else deepDirectModel
                return withTimeout(FALLBACK_TIMEOUT_MS) { block(direct) }
            }
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient failure; switching to failover model", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun shouldAttachTelemetry(prompt: String): Boolean {
        val q = prompt.lowercase(Locale.US)
        val deviceKeywords = listOf(
            "cache", "ram", "memory", "storage", "battery", "volt", "temp", "cpu",
            "health", "clean", "boost", "slow", "hang", "lag", "charge", "optimize",
            "analysis", "device", "my phone", "আমার ফোন", "ক্যাশ", "র‍্যাম", "ব্যাটারি",
            "স্টোরেজ", "চার্জ", "তাপমাত্রা", "ভোল্টেজ", "হ্যাং", "স্লো", "বিশ্লেষণ", "পরিষ্কার"
        )
        return deviceKeywords.any { it in q }
    }

    suspend fun streamAnalysis(
        userPrompt: String,
        telemetry: DeviceTelemetryContext,
        history: List<Content>,
        useFastMode: Boolean,
        onChunk: (String) -> Unit
    ): String {
        val attachTelemetry = shouldAttachTelemetry(userPrompt)
        val finalPrompt = if (attachTelemetry) {
            """
                [Telemetry]
                ${buildTelemetrySummary(telemetry)}

                [Request]
                $userPrompt
            """.trimIndent()
        } else {
            userPrompt
        }

        val recentHistory = history.takeLast(8)
        val useWebSearch = !attachTelemetry

        return runWithFailover(useFastMode = useFastMode, useWebSearch = useWebSearch) { model ->
            val stream = if (recentHistory.isEmpty()) {
                model.generateContentStream(finalPrompt)
            } else {
                model.startChat(history = recentHistory).sendMessageStream(finalPrompt)
            }
            val buffer = StringBuilder()
            val sources = linkedSetOf<String>()
            stream.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
                chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gc ->
                    val label = gc.web?.domain?.takeIf { it.isNotBlank() }
                        ?: gc.web?.title?.takeIf { it.isNotBlank() }
                    if (label != null && sources.size < 4) {
                        sources.add(label)
                    }
                }
            }
            if (sources.isNotEmpty() && buffer.isNotBlank()) {
                buffer.append("\n\n🌐 Web Sources: ").append(sources.joinToString(" • "))
                onChunk(buffer.toString())
            }
            buffer.toString()
        }
    }

    fun generateOfflineBasicResponse(
        userQuery: String,
        telemetry: DeviceTelemetryContext
    ): String {
        val q = userQuery.lowercase()
        val cacheStr = formatBytes(telemetry.totalCacheBytes)
        val ramPct = telemetry.ramInfo.usagePercent
        val ramAvail = formatBytes(telemetry.ramInfo.availableBytes)
        val storagePct = telemetry.storageOverview.usagePercent
        val storageAvail = formatBytes(telemetry.storageOverview.availableBytes)
        val batPct = telemetry.batteryInfo.percentage
        val batTemp = telemetry.batteryInfo.temperatureCelsius

        return buildString {
            appendLine("[Offline Basic Mode — Nexrola Cache Clear]")
            appendLine()
            when {
                q.contains("তোমার নাম") || q.contains("your name") || q.contains("who are you") || q.contains("কে তুমি") -> {
                    appendLine("আমার নাম **Nexrola Cache Clear**।")
                }
                q.contains("বানাইছে") || q.contains("তৈরি") || q.contains("ক্রিয়েট") || q.contains("create") || q.contains("developer") || q.contains("ডেভেলপার") || q.contains("azmaeen") || q.contains("আজমাইন") || q.contains("who made") -> {
                    appendLine("আমাকে তৈরি করেছে **ডেভেলপার (Azmaeen Khan / আজমাইন খান)**।")
                }
                q.contains("বাইরের ফোন") || q.contains("other phone") || q.contains("smartphone") || q.contains("samsung") || q.contains("iphone") || q.contains("xiaomi") || q.contains("pixel") || (q.contains("ফোন") && q.contains("কোন")) -> {
                    appendLine("স্মার্টফোন বাছাইয়ে মূল বিষয়: শক্তিশালী Processor, ন্যূনতম 8GB RAM, UFS 3.1+ স্টোরেজ ও 5000mAh+ ব্যাটারি। নির্দিষ্ট মডেলের তুলনা জানতে Online Mode চালু করুন।")
                }
                q.contains("cache") || q.contains("ক্যাশে") || q.contains("clean") || q.contains("পরিষ্কার") -> {
                    appendLine("• মোট Cache: $cacheStr")
                    if (telemetry.topCachedApps.isNotEmpty()) {
                        appendLine("• বড় Cache অ্যাপ: ${telemetry.topCachedApps.take(3).joinToString(", ")}")
                    }
                    appendLine("• পরামর্শ: Smart Cache Clear ও Storage Cache থেকে ক্যাশ পরিষ্কার করুন।")
                }
                q.contains("ram") || q.contains("slow") || q.contains("হ্যাং") || q.contains("পারফর্ম") || q.contains("performance") -> {
                    appendLine("• RAM: $ramPct% (ফাঁকা: $ramAvail) | CPU: ${telemetry.healthInfo.cpuUsagePercent}%")
                    appendLine("• পরামর্শ: ${if (ramPct > 75) "RAM চাপ বেশি — RAM Boost বা Phone Restart ব্যবহার করুন।" else "RAM অবস্থা স্বাভাবিক।"}")
                }
                q.contains("battery") || q.contains("ব্যাটারি") || q.contains("charge") || q.contains("গরম") || q.contains("temp") -> {
                    appendLine("• ব্যাটারি: $batPct% (${telemetry.batteryInfo.chargingStatus}), ${String.format(Locale.US, "%.2f V", telemetry.batteryInfo.voltageVolts)}, ${batTemp}°C")
                    appendLine("• পরামর্শ: ${if (batTemp > 40f) "ফোন গরম — চার্জার খুলে বিরতি দিন।" else "তাপমাত্রা ও স্বাস্থ্য (${telemetry.batteryInfo.healthLabel}) ভালো আছে।"}")
                }
                q.contains("storage") || q.contains("স্টোরেজ") || q.contains("space") || q.contains("জায়গা") -> {
                    appendLine("• স্টোরেজ: $storagePct% (ফাঁকা: $storageAvail)")
                    appendLine("• পরামর্শ: Storage Cache থেকে Cache Files ও Duplicate Files পরিষ্কার করুন।")
                }
                else -> {
                    appendLine("• Health Score: ${telemetry.healthInfo.overallScore}/100 | Cache: $cacheStr")
                    appendLine("• RAM: $ramPct% ($ramAvail Free) | Storage: $storagePct% ($storageAvail Free)")
                    appendLine("• Battery: $batPct% (${String.format(Locale.US, "%.2f V", telemetry.batteryInfo.voltageVolts)}, ${batTemp}°C)")
                }
            }
        }.trim()
    }

    private fun buildTelemetrySummary(t: DeviceTelemetryContext): String {
        return "Cache=${formatBytes(t.totalCacheBytes)}, TopApps=${t.topCachedApps.take(3).ifEmpty { listOf("None") }.joinToString()}, RAM=${t.ramInfo.usagePercent}% (${formatBytes(t.ramInfo.availableBytes)} free), Storage=${t.storageOverview.usagePercent}% (${formatBytes(t.storageOverview.availableBytes)} free), Bat=${t.batteryInfo.percentage}% ${t.batteryInfo.voltageMv}mV ${t.batteryInfo.temperatureCelsius}C, Health=${t.healthInfo.overallScore}/100 CPU=${t.healthInfo.cpuUsagePercent}%"
    }
}
