package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PermissionStatus
import com.example.data.model.formatBytes
import com.example.service.SystemPermissionChecker
import com.example.ui.components.AppDrawableIcon
import com.example.ui.components.MetricGaugeArc
import com.example.ui.components.SmartCleanerTopBar
import com.example.ui.components.SparklineChart
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.viewmodel.RamBoostState

@Composable
fun RamBoostScreen(
    permissions: PermissionStatus,
    ramState: RamBoostState,
    onBack: () -> Unit,
    onBoost: () -> Unit,
    onRefreshApps: () -> Unit,
    onPhoneRestart: () -> Boolean,
    onRestartApp: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = LocalTelemetryColors.current
    val ram = ramState.ramInfo
    var showRestartDialog by remember { mutableStateOf(false) }
    var showPowerGuideDialog by remember { mutableStateOf(false) }
    var restartFeedback by remember { mutableStateOf<String?>(null) }

    val gaugeColor = when {
        ram.usagePercent >= 85 -> telemetry.critical
        ram.usagePercent >= 65 -> telemetry.warning
        else -> telemetry.healthy
    }

    val suggestions = remember(ram.usagePercent, ramState.backgroundApps.size, ram.isLowMemory) {
        buildList {
            if (ram.usagePercent >= 75 || ram.isLowMemory) {
                add("RAM চাপ বেশি (${ram.usagePercent}%) — অব্যবহৃত ব্যাকগ্রাউন্ড অ্যাপ বন্ধ করুন।")
            } else {
                add("RAM ব্যবহার স্বাভাবিক সীমার মধ্যে আছে (${ram.usagePercent}%)।")
            }
            if (ramState.backgroundApps.size > 6) {
                add("${ramState.backgroundApps.size}টি অ্যাপ সাম্প্রতিক/ব্যাকগ্রাউন্ডে সক্রিয় আছে — Boost চালান।")
            }
            add("স্থায়ী স্পিডের জন্য ভারী অ্যাপগুলো ব্যবহার শেষে বন্ধ করুন বা Restart Option ব্যবহার করুন।")
        }
    }

    Scaffold(
        topBar = {
            SmartCleanerTopBar(
                title = "RAM Boost",
                subtitle = "Live Memory Monitor",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefreshApps, modifier = Modifier.testTag("ram_refresh_button")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Background Apps")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(max = 860.dp)
            ) {
                // RAM Gauge + Used/Available Breakdown
                item {
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetry.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            MetricGaugeArc(
                                progress = ram.usagePercent / 100f,
                                centerLabel = "${ram.usagePercent}%",
                                centerSubLabel = "RAM Usage",
                                accentColor = gaugeColor
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                RamStatPill("Used RAM", formatBytes(ram.usedBytes), gaugeColor)
                                RamStatPill("Available RAM", formatBytes(ram.availableBytes), telemetry.healthy)
                                RamStatPill("Total RAM", formatBytes(ram.totalBytes), MaterialTheme.colorScheme.primary)
                            }

                            if (ram.historySamples.size >= 2) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Real-time RAM Monitor",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.Start)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                SparklineChart(samples = ram.historySamples, lineColor = gaugeColor)
                            }

                            if (ramState.lastFreedBytes != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                StatusBadgeChip(
                                    text = if (ramState.lastFreedBytes > 0L) {
                                        "RAM Optimized: ${formatBytes(ramState.lastFreedBytes)} মুক্ত হয়েছে"
                                    } else {
                                        "Background processes refreshed & GC executed"
                                    },
                                    color = telemetry.healthy
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onBoost,
                                    enabled = !ramState.isBoosting,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .height(50.dp)
                                        .testTag("ram_boost_button")
                                ) {
                                    if (ramState.isBoosting) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(Icons.Filled.RocketLaunch, contentDescription = null)
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (ramState.isBoosting) "Boosting..." else "Boost RAM")
                                }

                                OutlinedButton(
                                    onClick = { showRestartDialog = true },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("ram_restart_button")
                                ) {
                                    Icon(Icons.Filled.PowerSettingsNew, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Phone Restart", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            if (restartFeedback != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                StatusBadgeChip(
                                    text = restartFeedback!!,
                                    color = telemetry.cyanAccent
                                )
                            }
                        }
                    }
                }

                // Connected Phone Restart Card
                item {
                    Card(
                        onClick = { showRestartDialog = true },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetry.cyanAccent.copy(alpha = 0.55f)),
                        modifier = Modifier.testTag("ram_phone_restart_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = "Phone Restart",
                                tint = telemetry.cyanAccent,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Phone Restart (RAM Connected)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "ট্যাপ করলে ব্যাকগ্রাউন্ড RAM অপ্টিমাইজ হয়ে ফোনের রিস্টার্ট ও পাওয়ার রিফ্রেশ গাইড চালু হবে।",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                StatusBadgeChip(
                                    text = "RAM Boost + Restart Ready",
                                    color = telemetry.healthy
                                )
                            }
                        }
                    }
                }

                // Optimization Suggestions
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetry.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.TipsAndUpdates, contentDescription = null, tint = telemetry.warning)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Optimization Suggestions", style = MaterialTheme.typography.titleMedium)
                            }
                            suggestions.forEach { tip ->
                                Text(
                                    text = "• $tip",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Background Apps Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Background App Information (${ramState.backgroundApps.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (ramState.isLoadingApps) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                }

                items(ramState.backgroundApps, key = { it.packageName }) { app ->
                    Card(
                        onClick = { SystemPermissionChecker.openAppSettings(context, app.packageName) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetry.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppDrawableIcon(
                                drawable = app.icon,
                                contentDescription = app.appName,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (app.isSystemApp) "System Process" else "Background App • Tap for Settings",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadgeChip(
                                text = "~${app.estimatedRamMb} MB",
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRestartDialog) {
        AlertDialog(
            onDismissRequest = { showRestartDialog = false },
            icon = { Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = telemetry.cyanAccent) },
            title = { Text("Phone Restart & RAM Boost") },
            text = {
                Text(
                    "\"Boost & Restart Phone\" চাপলে আগে ব্যাকগ্রাউন্ড RAM সম্পূর্ণ অপ্টিমাইজ হবে এবং এরপর ডিভাইস রিস্টার্ট নির্দেশনা ও Soft Refresh চালু হবে।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRestartDialog = false
                        onPhoneRestart()
                        restartFeedback = "RAM Boost সম্পন্ন! পাওয়ার বাটন চেপে Restart দিন"
                        showPowerGuideDialog = true
                    },
                    modifier = Modifier.testTag("confirm_phone_restart_button")
                ) {
                    Text("Boost & Restart Phone")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(
                        onClick = {
                            showRestartDialog = false
                            onRestartApp()
                        }
                    ) {
                        Text("Soft Refresh")
                    }
                    TextButton(onClick = { showRestartDialog = false }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }

    if (showPowerGuideDialog) {
        AlertDialog(
            onDismissRequest = { showPowerGuideDialog = false },
            icon = { Icon(Icons.Filled.PowerSettingsNew, contentDescription = null, tint = telemetry.healthy) },
            title = { Text("RAM Boost Complete — Restart Ready") },
            text = {
                Text(
                    "ব্যাকগ্রাউন্ড অ্যাপ ও RAM ক্যাশ পরিষ্কার করা হয়েছে। এখন আপনার ফোনের Power বাটন (অথবা Power + Volume Up) ২ সেকেন্ড চেপে ধরে \"Restart\" চাপুন।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPowerGuideDialog = false
                        onRestartApp()
                    },
                    modifier = Modifier.testTag("soft_restart_after_boost_button")
                ) {
                    Text("Soft Refresh App")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPowerGuideDialog = false
                        SystemPermissionChecker.openSystemDeviceSettings(context)
                    }
                ) {
                    Text("Device Settings")
                }
            }
        )
    }
}

@Composable
private fun RamStatPill(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }
}
