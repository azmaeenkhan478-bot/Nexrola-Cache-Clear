package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AiChatMessage
import com.example.data.model.formatBytes
import com.example.data.repository.DeviceTelemetryContext
import com.example.ui.components.SmartCleanerTopBar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.viewmodel.AiRunState
import com.example.ui.viewmodel.GeniusAiUiState
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GeniusAiScreen(
    uiState: GeniusAiUiState,
    hasAiPermission: Boolean,
    telemetryContext: DeviceTelemetryContext,
    onGrantAiPermission: () -> Unit,
    onRevokeAiPermission: () -> Unit,
    onBack: () -> Unit,
    onWarmUpAi: () -> Unit,
    onToggleOnlineMode: (Boolean) -> Unit,
    onToggleFastMode: (Boolean) -> Unit,
    onSmartDeviceAnalysis: () -> Unit,
    onCleaningSuggestions: () -> Unit,
    onPerformanceAnalysis: () -> Unit,
    onSendQuestion: (String) -> Unit,
    onRetryOnline: () -> Unit,
    onClearChat: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(hasAiPermission) {
        if (hasAiPermission) {
            onWarmUpAi()
        }
    }

    // Just-in-time AI Permission Gate (asked when entering Genius AI!)
    if (!hasAiPermission) {
        Scaffold(
            topBar = {
                SmartCleanerTopBar(
                    title = "Genius AI Pro",
                    subtitle = "AI Permission Required",
                    onBack = onBack
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + scaleIn(initialScale = 0.94f)
                ) {
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.5.dp, telemetry.aiAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.widthIn(max = 520.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, telemetry.aiAccent.copy(alpha = 0.65f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_ai_orb_1797499462493),
                                    contentDescription = "Genius AI Neural Core",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            StatusBadgeChip(text = "Genius AI Permission Gate", color = telemetry.aiAccent)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Genius AI ব্যবহারের অনুমতি দিন",
                                style = MaterialTheme.typography.headlineMedium,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "Nexrola Genius AI Pro আপনার ডিভাইসের RAM, Cache, Storage এবং Battery ভোল্টেজ ও তাপমাত্রার ডেটা বিশ্লেষণ করে অ্যাডভান্সড অপ্টিমাইজেশন পরামর্শ দেবে। এআই ব্যবহার করতে নিচের Allow বাটনে চাপ দিন।",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(20.dp))
                            Button(
                                onClick = onGrantAiPermission,
                                colors = ButtonDefaults.buttonColors(containerColor = telemetry.aiAccent),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("grant_ai_permission_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Allow AI Access", fontWeight = FontWeight.Bold)
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = onBack,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Not Now")
                            }
                        }
                    }
                }
            }
        }
        return
    }

    val isStreamingOrLoading = uiState.runState is AiRunState.Loading || uiState.runState is AiRunState.Streaming

    LaunchedEffect(uiState.messages.size, uiState.runState) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(uiState.messages.lastIndex)
        }
    }

    Scaffold(
        topBar = {
            SmartCleanerTopBar(
                title = "Nexrola Cache Clear AI",
                subtitle = when {
                    !uiState.isOnlineMode || !uiState.isNetworkConnected -> "Offline Basic Mode"
                    uiState.isFastMode -> "Turbo Fast AI Active"
                    else -> "Deep Analysis Mode Active"
                },
                onBack = onBack,
                actions = {
                    if (uiState.messages.isNotEmpty()) {
                        IconButton(onClick = onClearChat, modifier = Modifier.testTag("ai_clear_chat_button")) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Clear Chat")
                        }
                    }
                    IconButton(onClick = onRevokeAiPermission, modifier = Modifier.testTag("ai_lock_button")) {
                        Icon(Icons.Filled.Lock, contentDescription = "Lock AI Permission")
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("ফোন বা যেকোনো বিষয়ে প্রশ্ন করুন...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_question_input")
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            if (inputText.isNotBlank() && !isStreamingOrLoading) {
                                val q = inputText
                                inputText = ""
                                onSendQuestion(q)
                            }
                        },
                        enabled = inputText.isNotBlank() && !isStreamingOrLoading,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(telemetry.aiAccent)
                            .testTag("ai_send_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send Question",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
                // Premium Neural Core Header with Live Telemetry Strip
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF101936)),
                    border = BorderStroke(1.dp, telemetry.aiAccent.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF0E1632), Color(0xFF1D1748))
                                )
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_ai_orb_1797499462493),
                                contentDescription = "Genius AI Pro",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Nexrola Cache Clear AI",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    StatusBadgeChip(text = "PRO", color = telemetry.aiAccent)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (uiState.isOnlineMode && uiState.isNetworkConnected) {
                                            Icons.Filled.Cloud
                                        } else {
                                            Icons.Filled.CloudOff
                                        },
                                        contentDescription = null,
                                        tint = if (uiState.isOnlineMode && uiState.isNetworkConnected) {
                                            telemetry.healthy
                                        } else {
                                            telemetry.warning
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (!uiState.isNetworkConnected) {
                                            "No Internet — Offline Basic Mode"
                                        } else if (uiState.isOnlineMode) {
                                            "Online AI • Web Search Active"
                                        } else {
                                            "Offline Basic Mode"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFB8C7E0)
                                    )
                                }
                            }
                            Switch(
                                checked = uiState.isOnlineMode,
                                onCheckedChange = onToggleOnlineMode,
                                modifier = Modifier.testTag("ai_mode_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        // Response Speed Selector: Turbo Fast AI vs Deep Think
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = uiState.isFastMode,
                                onClick = { onToggleFastMode(true) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Bolt,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Turbo Fast AI", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = telemetry.cyanAccent.copy(alpha = 0.25f),
                                    selectedLabelColor = telemetry.cyanAccent,
                                    selectedLeadingIconColor = telemetry.cyanAccent,
                                    labelColor = Color(0xFFB8C7E0),
                                    iconColor = Color(0xFFB8C7E0)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_fast_mode_chip")
                            )
                            FilterChip(
                                selected = !uiState.isFastMode,
                                onClick = { onToggleFastMode(false) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Psychology,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Deep Think", maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = telemetry.aiAccent.copy(alpha = 0.28f),
                                    selectedLabelColor = Color.White,
                                    selectedLeadingIconColor = Color.White,
                                    labelColor = Color(0xFFB8C7E0),
                                    iconColor = Color(0xFFB8C7E0)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ai_deep_mode_chip")
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        // Live Telemetry Context Pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            TelemetryMiniPill("Cache ${formatBytes(telemetryContext.totalCacheBytes)}", Modifier.weight(1f))
                            TelemetryMiniPill("RAM ${telemetryContext.ramInfo.usagePercent}%", Modifier.weight(1f))
                            TelemetryMiniPill("Bat ${telemetryContext.batteryInfo.percentage}% ${String.format(Locale.US, "%.1fV", telemetryContext.batteryInfo.voltageVolts)}", Modifier.weight(1f))
                        }
                    }
                }

                // Quick Action Analysis Chips
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = onSmartDeviceAnalysis,
                        enabled = !isStreamingOrLoading,
                        leadingIcon = { Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Smart Device Analysis") },
                        modifier = Modifier.testTag("ai_chip_device_analysis")
                    )
                    AssistChip(
                        onClick = onCleaningSuggestions,
                        enabled = !isStreamingOrLoading,
                        leadingIcon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Cleaning Suggestions") },
                        modifier = Modifier.testTag("ai_chip_cleaning")
                    )
                    AssistChip(
                        onClick = onPerformanceAnalysis,
                        enabled = !isStreamingOrLoading,
                        leadingIcon = { Icon(Icons.Filled.Speed, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Performance Analysis") },
                        modifier = Modifier.testTag("ai_chip_performance")
                    )
                    AssistChip(
                        onClick = { onSendQuestion("আমার ব্যাটারির চার্জ, ভোল্টেজ ও তাপমাত্রা বিশ্লেষণ করে ব্যাটারি দীর্ঘস্থায়ী করার উপায় বলো।") },
                        enabled = !isStreamingOrLoading,
                        leadingIcon = { Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        label = { Text("Battery Doctor") },
                        modifier = Modifier.testTag("ai_chip_battery_doctor")
                    )
                }

                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (uiState.messages.isEmpty() && uiState.runState == AiRunState.Idle) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                                border = BorderStroke(1.dp, telemetry.cardBorder)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Security, contentDescription = null, tint = telemetry.healthy)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("AI Permission Unlocked", style = MaterialTheme.typography.titleMedium)
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "আমি Nexrola Cache Clear AI — আপনার ফোনের লাইভ পারফরম্যান্স বিশ্লেষণ করার পাশাপাশি বাইরের যেকোনো ফোন, টেকনোলজি বা সাধারণ বিষয়ের প্রশ্নেরও উত্তর দিতে প্রস্তুত।",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    items(uiState.messages, key = { it.id }) { msg ->
                        ChatBubble(message = msg)
                    }

                    when (val run = uiState.runState) {
                        is AiRunState.Loading -> {
                            item {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = if (uiState.isFastMode) "দ্রুত উত্তর তৈরি হচ্ছে..." else "গভীরভাবে বিশ্লেষণ করছে...",
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }

                        is AiRunState.Streaming -> {
                            item {
                                ChatBubble(
                                    message = AiChatMessage(
                                        id = "streaming",
                                        isUser = false,
                                        text = run.partialText
                                    )
                                )
                            }
                        }

                        is AiRunState.Error -> {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = telemetry.critical.copy(alpha = 0.14f)
                                    ),
                                    border = BorderStroke(1.dp, telemetry.critical.copy(alpha = 0.45f))
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = "AI Error",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = telemetry.critical,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(run.message, style = MaterialTheme.typography.bodyMedium)
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(onClick = onRetryOnline) {
                                                Text("Retry Online")
                                            }
                                            TextButton(onClick = { onToggleOnlineMode(false) }) {
                                                Text("Offline Basic Mode")
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFF1A254D)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFDCE6F7),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ChatBubble(message: AiChatMessage) {
    val telemetry = LocalTelemetryColors.current
    val align = if (message.isUser) Alignment.End else Alignment.Start
    val bg = if (message.isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = align
    ) {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = bg),
            border = if (message.isUser) null else BorderStroke(1.dp, telemetry.cardBorder),
            modifier = Modifier.widthIn(max = 560.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                if (!message.isUser) {
                    val speedSuffix = message.responseTimeMs?.let { ms ->
                        if (ms < 1000L) " • ${ms}ms"
                        else " • ${String.format(Locale.US, "%.1fs", ms / 1000.0)}"
                    }.orEmpty()
                    val badgeLabel = when {
                        message.isOfflineResponse -> "Offline Fast$speedSuffix"
                        message.isFastMode -> "Turbo Fast AI$speedSuffix"
                        else -> "Deep AI$speedSuffix"
                    }
                    val badgeColor = when {
                        message.isOfflineResponse -> telemetry.warning
                        message.isFastMode -> telemetry.cyanAccent
                        else -> telemetry.aiAccent
                    }
                    StatusBadgeChip(
                        text = badgeLabel,
                        color = badgeColor
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        }
    }
}
