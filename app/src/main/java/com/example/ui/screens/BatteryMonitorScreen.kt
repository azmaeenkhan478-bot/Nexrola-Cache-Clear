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
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.TipsAndUpdates
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.service.SystemPermissionChecker
import com.example.ui.components.AppDrawableIcon
import com.example.ui.components.MetricGaugeArc
import com.example.ui.components.SmartCleanerTopBar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.viewmodel.BatteryMonitorState

@Composable
fun BatteryMonitorScreen(
    batteryState: BatteryMonitorState,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = LocalTelemetryColors.current
    val bat = batteryState.batteryInfo

    val batColor = when {
        bat.percentage <= 20 -> telemetry.critical
        bat.isCharging -> telemetry.cyanAccent
        else -> telemetry.healthy
    }

    val tempColor = when {
        bat.temperatureCelsius >= 42f -> telemetry.critical
        bat.temperatureCelsius >= 37f -> telemetry.warning
        else -> telemetry.healthy
    }

    val tips = remember(bat.percentage, bat.temperatureCelsius, bat.isCharging, bat.healthLabel) {
        buildList {
            if (bat.temperatureCelsius >= 40f) {
                add("ব্যাটারির তাপমাত্রা বেশি (${bat.temperatureCelsius}°C) — গেমিং বা চার্জিং কিছুক্ষণ বিরতি দিন।")
            }
            if (bat.percentage <= 25 && !bat.isCharging) {
                add("চার্জ ২৫%-এর নিচে — Power Saving Mode চালু করুন।")
            }
            if (bat.isCharging && bat.percentage >= 90) {
                add("ব্যাটারি প্রায় ফুল (${bat.percentage}%) — দীর্ঘস্থায়ী স্বাস্থ্যের জন্য চার্জার খুলে ফেলতে পারেন।")
            }
            add("অটো-ব্রাইটনেস ব্যবহার করুন এবং অপ্রয়োজনীয় লোকেশন/ব্লুটুথ বন্ধ রাখুন।")
        }
    }

    Scaffold(
        topBar = {
            SmartCleanerTopBar(
                title = "Battery Monitor",
                subtitle = "${bat.chargingStatus} • ${bat.pluggedSource}",
                onBack = onBack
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
                                progress = bat.percentage / 100f,
                                centerLabel = "${bat.percentage}%",
                                centerSubLabel = bat.chargingStatus,
                                accentColor = batColor
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            StatusBadgeChip(
                                text = "Power Source: ${bat.pluggedSource}",
                                color = batColor
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = { SystemPermissionChecker.openBatterySaverSettings(context) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("battery_saver_settings_button")
                            ) {
                                Icon(Icons.Filled.BatterySaver, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Battery Saver Settings")
                            }
                        }
                    }
                }

                // Telemetry Grid (Health, Temperature, Voltage, Tech)
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BatteryMetricTile(
                            icon = if (bat.isHealthy) Icons.Filled.HealthAndSafety else Icons.Filled.BatteryAlert,
                            label = "Battery Health",
                            value = bat.healthLabel,
                            color = if (bat.isHealthy) telemetry.healthy else telemetry.critical,
                            modifier = Modifier.weight(1f)
                        )
                        BatteryMetricTile(
                            icon = Icons.Filled.Thermostat,
                            label = "Temperature",
                            value = "${bat.temperatureCelsius}°C",
                            color = tempColor,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BatteryMetricTile(
                            icon = Icons.Filled.ElectricBolt,
                            label = "Voltage",
                            value = "${bat.voltageMv} mV",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        BatteryMetricTile(
                            icon = Icons.Filled.BatteryChargingFull,
                            label = "Technology",
                            value = bat.technology,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Suggestions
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
                                Text("Battery Saving Suggestions", style = MaterialTheme.typography.titleMedium)
                            }
                            tips.forEach { tip ->
                                Text(
                                    text = "• $tip",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Battery Usage by App
                item {
                    Text(
                        text = "Battery Usage by Apps (24h)",
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                if (batteryState.appUsageList.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, telemetry.cardBorder)
                        ) {
                            Text(
                                text = "কোনো সাম্প্রতিক ফোরগ্রাউন্ড ব্যাটারি ডেটা পাওয়া যায়নি।",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(batteryState.appUsageList, key = { it.packageName }) { item ->
                        Card(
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
                                    drawable = item.icon,
                                    contentDescription = item.appName,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(item.appName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = String.format(java.util.Locale.US, "%.1f%% (%dm)", item.estimatedPercent, item.foregroundMinutes),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    LinearProgressIndicator(
                                        progress = { (item.estimatedPercent / 100f).coerceIn(0.03f, 1f) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryMetricTile(
    icon: ImageVector,
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetry.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontWeight = FontWeight.Bold)
        }
    }
}
