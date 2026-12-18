package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiChatMessage
import com.example.data.repository.DeviceTelemetryContext
import com.example.data.repository.GeniusAiRepository
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "GeniusAiViewModel"

sealed interface AiRunState {
    data object Idle : AiRunState
    data object Loading : AiRunState
    data class Streaming(val partialText: String) : AiRunState
    data class Success(val text: String) : AiRunState
    data class Error(val message: String) : AiRunState
}

data class GeniusAiUiState(
    val isOnlineMode: Boolean = true,
    val isFastMode: Boolean = true,
    val isNetworkConnected: Boolean = true,
    val runState: AiRunState = AiRunState.Idle,
    val messages: List<AiChatMessage> = emptyList()
)

class GeniusAiViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepo = GeniusAiRepository(application.applicationContext)
    private val conversationHistory = mutableListOf<Content>()
    private val connectivityManager =
        application.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private var lastUserPrompt: String? = null

    private val _uiState = MutableStateFlow(
        GeniusAiUiState(
            isNetworkConnected = aiRepo.isNetworkAvailable(),
            isOnlineMode = true,
            isFastMode = true
        )
    )
    val uiState: StateFlow<GeniusAiUiState> = _uiState.asStateFlow()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _uiState.update { it.copy(isNetworkConnected = true) }
        }

        override fun onLost(network: Network) {
            _uiState.update { it.copy(isNetworkConnected = aiRepo.isNetworkAvailable()) }
        }
    }

    init {
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
        }
    }

    override fun onCleared() {
        super.onCleared()
        runCatching {
            connectivityManager?.unregisterNetworkCallback(networkCallback)
        }
    }

    fun warmUpAiEngine() {
        viewModelScope.launch(Dispatchers.Default) {
            aiRepo.warmUpModels()
        }
    }

    fun refreshConnectivity() {
        val online = aiRepo.isNetworkAvailable()
        _uiState.update { it.copy(isNetworkConnected = online) }
    }

    fun setOnlineMode(enabled: Boolean) {
        val connected = aiRepo.isNetworkAvailable()
        _uiState.update {
            it.copy(
                isOnlineMode = enabled,
                isNetworkConnected = connected,
                runState = AiRunState.Idle
            )
        }
    }

    fun setFastMode(enabled: Boolean) {
        _uiState.update { it.copy(isFastMode = enabled) }
    }

    fun clearChat() {
        conversationHistory.clear()
        lastUserPrompt = null
        _uiState.update { it.copy(messages = emptyList(), runState = AiRunState.Idle) }
    }

    fun retryLastPrompt(telemetry: DeviceTelemetryContext) {
        val prompt = lastUserPrompt ?: return
        _uiState.update { it.copy(isOnlineMode = true) }
        sendPrompt(prompt, telemetry)
    }

    fun runSmartDeviceAnalysis(telemetry: DeviceTelemetryContext) {
        sendPrompt(
            prompt = "আমার ফোনের বর্তমান Cache, RAM, Storage, Battery এবং CPU ডেটা বিশ্লেষণ করে সংক্ষেপে Smart Device Analysis রিপোর্ট দাও।",
            telemetry = telemetry
        )
    }

    fun runCleaningSuggestions(telemetry: DeviceTelemetryContext) {
        sendPrompt(
            prompt = "আমার ডিভাইসের বর্তমান তথ্য অনুযায়ী সবচেয়ে জরুরি Cleaning Suggestions সংক্ষেপে দাও।",
            telemetry = telemetry
        )
    }

    fun runPerformanceAnalysis(telemetry: DeviceTelemetryContext) {
        sendPrompt(
            prompt = "আমার ডিভাইসের RAM, CPU, Thermal ও Storage চাপ দেখে স্পিড বাড়ানোর সেরা ৩টি উপায় বলো।",
            telemetry = telemetry
        )
    }

    fun sendPrompt(prompt: String, telemetry: DeviceTelemetryContext) {
        val trimmed = prompt.trim()
        if (trimmed.isEmpty()) return

        lastUserPrompt = trimmed
        val startTimeMs = System.currentTimeMillis()
        val userMsg = AiChatMessage(
            id = UUID.randomUUID().toString(),
            isUser = true,
            text = trimmed
        )

        val isConnected = aiRepo.isNetworkAvailable()
        val useFast = _uiState.value.isFastMode
        _uiState.update {
            it.copy(
                isNetworkConnected = isConnected,
                messages = it.messages + userMsg,
                runState = AiRunState.Loading
            )
        }

        // Offline Basic Mode ONLY when user explicitly toggles Offline Mode OR device truly has no network
        if (!_uiState.value.isOnlineMode || !isConnected) {
            val offlineText = aiRepo.generateOfflineBasicResponse(trimmed, telemetry)
            val elapsed = (System.currentTimeMillis() - startTimeMs).coerceAtLeast(1L)
            val botMsg = AiChatMessage(
                id = UUID.randomUUID().toString(),
                isUser = false,
                text = offlineText,
                isOfflineResponse = true,
                isFastMode = true,
                responseTimeMs = elapsed
            )
            _uiState.update {
                it.copy(
                    messages = it.messages + botMsg,
                    runState = AiRunState.Success(offlineText)
                )
            }
            return
        }

        // Online AI Mode via Firebase AI Logic + Google Search Grounding
        viewModelScope.launch {
            try {
                val reply = aiRepo.streamAnalysis(
                    userPrompt = trimmed,
                    telemetry = telemetry,
                    history = conversationHistory.toList(),
                    useFastMode = useFast
                ) { partial ->
                    _uiState.update { it.copy(runState = AiRunState.Streaming(partial)) }
                }

                if (reply.isNotBlank()) {
                    val elapsed = System.currentTimeMillis() - startTimeMs
                    conversationHistory.add(content("user") { text(trimmed) })
                    conversationHistory.add(content("model") { text(reply) })
                    val botMsg = AiChatMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = reply,
                        isOfflineResponse = false,
                        isFastMode = useFast,
                        responseTimeMs = elapsed
                    )
                    _uiState.update {
                        it.copy(
                            messages = it.messages + botMsg,
                            runState = AiRunState.Success(reply)
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(runState = AiRunState.Error("এআই থেকে কোনো উত্তর পাওয়া যায়নি।"))
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out after failover", e)
                _uiState.update {
                    it.copy(
                        runState = AiRunState.Error(
                            "নেটওয়ার্ক টাইমআউট হয়েছে। আবার চেষ্টা করুন অথবা Offline Basic Mode ব্যবহার করুন।"
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI Logic error", e)
                _uiState.update {
                    it.copy(
                        runState = AiRunState.Error(
                            e.localizedMessage ?: "AI সার্ভারে সংযোগ ব্যর্থ হয়েছে।"
                        )
                    )
                }
            }
        }
    }
}
