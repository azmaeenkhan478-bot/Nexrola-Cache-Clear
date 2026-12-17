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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DeviceHealthInfo
import com.example.ui.components.MetricGaugeArc
import com.example.ui.components.SmartCleanerTopBar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors

@Composable
fun DeviceHealthScreen(
    health: DeviceHealthInfo,
    isLoading: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    val scoreColor = when {
        health.overallScore >= 80 -> telemetry.healthy
        health.overallScore >= 60 -> telemetry.warning
        else -> telemetry.critical
    }

    Scaffold(
        topBar = {
            SmartCleanerTopBar(
                title = "Device Health Analyzer",
                subtitle = "${health.cpuCores} Cores • ${health.hardwareArch}",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("health_refresh_button")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Diagnostics")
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
                                progress = health.overallScore / 100f,
                                centerLabel = "${health.overallScore}",
                                centerSubLabel = "Health Score",
                                accentColor = scoreColor
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            StatusBadgeChip(
                                text = when {
                                    health.overallScore >= 80 -> "Optimal Performance"
                                    health.overallScore >= 60 -> "Moderate Load"
                                    else -> "Needs Optimization"
                                },
                                color = scoreColor
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onRefresh,
                                enabled = !isLoading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("health_run_diagnostics_button")
                            ) {
                                if (isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(if (isLoading) "Analyzing Hardware..." else "Run Hardware Diagnostics")
                            }
                        }
                    }
                }

                // CPU Monitor
                item {
                    HealthMonitorCard(
                        icon = Icons.Filled.DeveloperBoard,
                        title = "CPU Monitor",
                        metric = "${health.cpuUsagePercent}%",
                        detail = if (health.cpuFreqMhz > 0) {
                            "${health.cpuCores} Cores • ${health.cpuFreqMhz} MHz • ${health.hardwareArch}"
                        } else {
                            "${health.cpuCores} Cores • ${health.hardwareArch}"
                        },
                        progress = health.cpuUsagePercent / 100f,
                        color = if (health.cpuUsagePercent > 75) telemetry.critical else telemetry.cyanAccent
                    )
                }

                // RAM Analysis
                item {
                    HealthMonitorCard(
                        icon = Icons.Filled.Memory,
                        title = "RAM Analysis",
                        metric = "${health.ramUsagePercent}%",
                        detail = "Current active memory utilization",
                        progress = health.ramUsagePercent / 100f,
                        color = if (health.ramUsagePercent > 80) telemetry.warning else telemetry.healthy
                    )
                }

                // Storage Analysis
                item {
                    HealthMonitorCard(
                        icon = Icons.Filled.SdStorage,
                        title = "Storage Pressure",
                        metric = "${health.storageUsagePercent}%",
                        detail = "Internal filesystem occupancy",
                        progress = health.storageUsagePercent / 100f,
                        color = if (health.storageUsagePercent > 85) telemetry.critical else MaterialTheme.colorScheme.secondary
                    )
                }

                // Temperature Monitor
                item {
                    val tempVal = health.cpuThermalCelsius ?: health.batteryTempCelsius
                    HealthMonitorCard(
                        icon = Icons.Filled.Thermostat,
                        title = "Temperature Monitor",
                        metric = String.format(java.util.Locale.US, "%.1f°C", tempVal),
                        detail = "Battery: ${health.batteryTempCelsius}°C • Health: ${health.batteryHealth}",
                        progress = (tempVal / 65f).coerceIn(0f, 1f),
                        color = if (tempVal > 42f) telemetry.critical else telemetry.healthy
                    )
                }

                // Performance Report
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, telemetry.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Assessment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Device Performance Report", style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = health.reportSummary.ifBlank { "ডায়াগনস্টিকস সম্পন্ন করতে Run Hardware Diagnostics চাপুন।" },
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthMonitorCard(
    icon: ImageVector,
    title: String,
    metric: String,
    detail: String,
    progress: Float,
    color: Color
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetry.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium)
                }
                Text(metric, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = color,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
