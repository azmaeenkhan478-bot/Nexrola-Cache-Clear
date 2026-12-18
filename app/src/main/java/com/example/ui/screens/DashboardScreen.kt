package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BatteryInfo
import com.example.data.model.DeviceHealthInfo
import com.example.data.model.PermissionStatus
import com.example.data.model.RamInfo
import com.example.data.model.StorageOverview
import com.example.data.model.formatBytes
import com.example.ui.components.AnimatedCyberDustbinCanvas
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.viewmodel.CacheCleanerState
import java.util.Locale

@Composable
fun DashboardScreen(
    permissions: PermissionStatus,
    cacheState: CacheCleanerState,
    ramInfo: RamInfo,
    batteryInfo: BatteryInfo,
    storageOverview: StorageOverview,
    healthInfo: DeviceHealthInfo,
    isAiOnline: Boolean,
    isAiPermissionGranted: Boolean,
    onOpenPermissions: () -> Unit,
    onOpenSequentialSetup: () -> Unit,
    onScanAndClean: () -> Unit,
    onNavigateFeature: (String) -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    val isUnlocked = permissions.isDashboardUnlocked
    val isCacheUnlocked = permissions.isSmartCacheUnlocked

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            // Compact Bottom Dustbin Dock (drawn + illustrated dustbin)
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 12.dp,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, telemetry.cardBorder.copy(alpha = 0.6f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0B132B)),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_nexrola_dustbin_1797500226244),
                                contentDescription = "Nexrola Dustbin",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .alpha(0.55f)
                            )
                            AnimatedCyberDustbinCanvas(
                                isScanning = cacheState.isScanning,
                                accentColor = telemetry.cyanAccent,
                                size = 40.dp
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Nexrola Dustbin",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = when {
                                    !isUnlocked -> "Cache: -- MB (Storage Permission দিন)"
                                    permissions.hasExactCacheStats -> "Trash Ready: ${formatBytes(cacheState.totalCacheBytes)}"
                                    storageOverview.cacheBytes > 0L -> "Storage Cache: ${formatBytes(storageOverview.cacheBytes)}"
                                    else -> "Guided Clean: ${cacheState.allApps.size} Apps Ready"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Button(
                        onClick = onScanAndClean,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = telemetry.cyanAccent,
                            contentColor = Color(0xFF071226)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("bottom_dustbin_clean_button")
                    ) {
                        Text(
                            text = if (isUnlocked) "Empty Bin" else "Unlock",
                            fontWeight = FontWeight.Bold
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
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.widthIn(max = 860.dp)
            ) {
                // Brand Header
                item(span = { GridItemSpan(2) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "NEXROLA CACHE CLEAR",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Device Dashboard",
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StatusBadgeChip(
                                text = if (isUnlocked) "Unlocked" else "Locked",
                                color = if (isUnlocked) telemetry.healthy else telemetry.critical
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            IconButton(
                                onClick = onOpenPermissions,
                                modifier = Modifier.testTag("dashboard_permissions_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Security,
                                    contentDescription = "Manage Permissions",
                                    tint = if (isUnlocked) telemetry.healthy else telemetry.warning
                                )
                            }
                        }
                    }
                }

                // Hero Telemetry Card
                item(span = { GridItemSpan(2) }) {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, telemetry.cardBorder),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1A35)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_cleaner_1797499462487),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .matchParentSize()
                                    .alpha(0.30f)
                            )
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color(0x990B132B), Color(0xEE0B132B))
                                        )
                                    )
                            )

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Total Cache",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = Color(0xFFB8C7E0)
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val totalCacheDisplay = when {
                                            !isUnlocked -> "-- MB"
                                            cacheState.isScanning -> "Scanning..."
                                            permissions.hasExactCacheStats -> formatBytes(cacheState.totalCacheBytes)
                                            storageOverview.cacheBytes > 0L -> formatBytes(storageOverview.cacheBytes)
                                            else -> "${cacheState.allApps.size} Apps"
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = totalCacheDisplay,
                                                style = MaterialTheme.typography.displayLarge,
                                                color = Color.White,
                                                modifier = Modifier.testTag("dashboard_total_cache_text")
                                            )
                                            if (cacheState.isScanning) {
                                                Spacer(modifier = Modifier.width(10.dp))
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(22.dp),
                                                    color = telemetry.cyanAccent,
                                                    strokeWidth = 2.5.dp
                                                )
                                            }
                                        }
                                    }
                                    AnimatedCyberDustbinCanvas(
                                        isScanning = cacheState.isScanning,
                                        accentColor = telemetry.cyanAccent,
                                        size = 76.dp
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (!isUnlocked) {
                                        "Permission দেওয়ার পর তথ্য দেখাবে"
                                    } else {
                                        "RAM ${formatBytes(ramInfo.usedBytes)}/${formatBytes(ramInfo.totalBytes)} • Storage ${storageOverview.usagePercent}% • ${batteryInfo.percentage}% (${String.format(Locale.US, "%.2fV", batteryInfo.voltageVolts)})"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (!isUnlocked) telemetry.warning else Color(0xFF9FB3D1)
                                )

                                Spacer(modifier = Modifier.height(14.dp))
                                Button(
                                    onClick = onScanAndClean,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = telemetry.cyanAccent,
                                        contentColor = Color(0xFF071226)
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("scan_and_clean_button")
                                ) {
                                    Icon(
                                        imageVector = if (isUnlocked) Icons.Filled.Radar else Icons.Filled.LockOpen,
                                        contentDescription = null
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isUnlocked) "Scan & Boost Cache" else "Step-by-Step Permission চালু করুন",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                // 4 LARGE HEROIC FEATURE CARDS (Smart Cache Clear, RAM Boost, Storage Cache, Battery Monitor)
                item {
                    LargeTelemetryFeatureCard(
                        id = "smart_cache",
                        title = "Smart Cache Clear",
                        primaryMetric = when {
                            !isCacheUnlocked -> "-- MB"
                            permissions.hasExactCacheStats -> formatBytes(cacheState.totalCacheBytes)
                            else -> "${cacheState.allApps.size} Apps"
                        },
                        secondaryMetric = if (permissions.hasExactCacheStats) "Exact MB + Guided Auto" else "Guided Auto Ready",
                        icon = Icons.Filled.CleaningServices,
                        accent = telemetry.cyanAccent,
                        isLocked = !isCacheUnlocked,
                        graphicType = CardGraphicType.CACHE_BIN,
                        progress = if (isCacheUnlocked) 0.72f else 0.15f,
                        onClick = {
                            if (!isUnlocked) onOpenSequentialSetup() else onNavigateFeature("smart_cache")
                        }
                    )
                }

                item {
                    LargeTelemetryFeatureCard(
                        id = "ram_boost",
                        title = "RAM Boost",
                        primaryMetric = if (!isUnlocked) "--%" else "${ramInfo.usagePercent}%",
                        secondaryMetric = if (!isUnlocked) "Locked" else "${formatBytes(ramInfo.usedBytes)} / ${formatBytes(ramInfo.totalBytes)}",
                        icon = Icons.Filled.Memory,
                        accent = MaterialTheme.colorScheme.secondary,
                        isLocked = !isUnlocked,
                        graphicType = CardGraphicType.RAM_WAVE,
                        progress = ramInfo.usagePercent / 100f,
                        onClick = {
                            if (!isUnlocked) onOpenSequentialSetup() else onNavigateFeature("ram_boost")
                        }
                    )
                }

                item {
                    LargeTelemetryFeatureCard(
                        id = "storage_cleaner",
                        title = "Storage Cache",
                        primaryMetric = if (!isUnlocked) "-- GB" else "${storageOverview.usagePercent}%",
                        secondaryMetric = if (!isUnlocked) "Locked" else "${formatBytes(storageOverview.availableBytes)} Free",
                        icon = Icons.Filled.SdStorage,
                        accent = telemetry.warning,
                        isLocked = !isUnlocked,
                        graphicType = CardGraphicType.STORAGE_BARS,
                        progress = storageOverview.usagePercent / 100f,
                        onClick = {
                            if (!isUnlocked) onOpenSequentialSetup() else onNavigateFeature("storage_cleaner")
                        }
                    )
                }

                item {
                    LargeTelemetryFeatureCard(
                        id = "battery_monitor",
                        title = "Battery Monitor",
                        primaryMetric = if (!isUnlocked) "--%" else "${batteryInfo.percentage}%",
                        secondaryMetric = if (!isUnlocked) "Locked" else "${String.format(Locale.US, "%.2fV", batteryInfo.voltageVolts)} • ${batteryInfo.temperatureCelsius}°C",
                        icon = Icons.Filled.BatteryChargingFull,
                        accent = telemetry.healthy,
                        isLocked = !isUnlocked,
                        graphicType = CardGraphicType.BATTERY_PULSE,
                        progress = batteryInfo.percentage / 100f,
                        onClick = {
                            if (!isUnlocked) onOpenSequentialSetup() else onNavigateFeature("battery_monitor")
                        }
                    )
                }

                // Premium Genius AI Banner Card
                item(span = { GridItemSpan(2) }) {
                    Card(
                        onClick = {
                            if (!isUnlocked) onOpenSequentialSetup() else onNavigateFeature("genius_ai")
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.2.dp, telemetry.aiAccent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feature_card_genius_ai")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_ai_orb_1797499462493),
                                contentDescription = "Genius AI",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = telemetry.aiAccent, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Genius AI Pro", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = when {
                                        !isUnlocked -> "Dashboard Locked"
                                        !isAiPermissionGranted -> "Tap to Allow AI Permission"
                                        isAiOnline -> "Online AI Mode • Smart Analysis"
                                        else -> "Offline Basic Mode Ready"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadgeChip(
                                text = if (!isAiPermissionGranted) "AI Gate" else "PRO",
                                color = telemetry.aiAccent
                            )
                        }
                    }
                }

                // Secondary Suite: Privacy Manager & Device Health
                item {
                    CompactUtilityCard(
                        title = "Privacy Manager",
                        metric = if (!isUnlocked) "Locked" else "App Audit",
                        icon = Icons.Filled.PrivacyTip,
                        accent = Color(0xFFEC4899),
                        isLocked = !isUnlocked,
                        tag = "feature_card_privacy_manager",
                        onClick = {
                            if (!isUnlocked) onOpenSequentialSetup() else onNavigateFeature("privacy_manager")
                        }
                    )
                }

                item {
                    CompactUtilityCard(
                        title = "Device Health",
                        metric = if (!isUnlocked) "--/100" else "${healthInfo.overallScore}/100",
                        icon = Icons.Filled.HealthAndSafety,
                        accent = telemetry.cyanAccent,
                        isLocked = !isUnlocked,
                        tag = "feature_card_device_health",
                        onClick = {
                            if (!isUnlocked) onOpenSequentialSetup() else onNavigateFeature("device_health")
                        }
                    )
                }
            }
        }
    }
}

private enum class CardGraphicType {
    CACHE_BIN,
    RAM_WAVE,
    STORAGE_BARS,
    BATTERY_PULSE
}

@Composable
private fun LargeTelemetryFeatureCard(
    id: String,
    title: String,
    primaryMetric: String,
    secondaryMetric: String,
    icon: ImageVector,
    accent: Color,
    isLocked: Boolean,
    graphicType: CardGraphicType,
    progress: Float,
    onClick: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isLocked) telemetry.cardBorder.copy(alpha = 0.45f) else accent.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(198.dp)
            .testTag("feature_card_$id")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(accent.copy(alpha = 0.12f), Color.Transparent)
                    )
                )
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(24.dp))
                    }
                    if (isLocked) {
                        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = telemetry.warning, modifier = Modifier.size(18.dp))
                    }
                }

                // Unique custom vector/Canvas telemetry graphic per card
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    when (graphicType) {
                        CardGraphicType.CACHE_BIN -> {
                            drawArc(
                                color = accent.copy(alpha = 0.25f),
                                startAngle = 160f,
                                sweepAngle = 220f,
                                useCenter = false,
                                topLeft = Offset(w * 0.25f, 2f),
                                size = Size(w * 0.5f, h * 1.4f),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = accent,
                                startAngle = 160f,
                                sweepAngle = 220f * progress.coerceIn(0.1f, 1f),
                                useCenter = false,
                                topLeft = Offset(w * 0.25f, 2f),
                                size = Size(w * 0.5f, h * 1.4f),
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        CardGraphicType.RAM_WAVE -> {
                            val path = Path().apply {
                                moveTo(0f, h * 0.7f)
                                lineTo(w * 0.22f, h * 0.45f)
                                lineTo(w * 0.42f, h * 0.65f)
                                lineTo(w * 0.62f, h * 0.25f)
                                lineTo(w * 0.80f, h * 0.52f)
                                lineTo(w, h * (1f - progress.coerceIn(0.15f, 0.85f)))
                            }
                            drawPath(
                                path = path,
                                color = accent,
                                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        CardGraphicType.STORAGE_BARS -> {
                            val bars = 6
                            val barW = w / (bars * 1.7f)
                            for (i in 0 until bars) {
                                val filled = (i + 1) / bars.toFloat() <= progress + 0.1f
                                val barH = h * (0.4f + (i * 0.1f))
                                drawLine(
                                    color = if (filled) accent else accent.copy(alpha = 0.2f),
                                    start = Offset(i * barW * 1.7f + barW / 2f, h),
                                    end = Offset(i * barW * 1.7f + barW / 2f, h - barH),
                                    strokeWidth = barW,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                        CardGraphicType.BATTERY_PULSE -> {
                            val pulsePath = Path().apply {
                                moveTo(0f, h * 0.55f)
                                lineTo(w * 0.28f, h * 0.55f)
                                lineTo(w * 0.40f, h * 0.15f)
                                lineTo(w * 0.54f, h * 0.88f)
                                lineTo(w * 0.66f, h * 0.35f)
                                lineTo(w * 0.78f, h * 0.55f)
                                lineTo(w, h * 0.55f)
                            }
                            drawPath(
                                path = pulsePath,
                                color = accent,
                                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = primaryMetric,
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (isLocked) telemetry.warning else accent,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                    Text(
                        text = secondaryMetric,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactUtilityCard(
    title: String,
    metric: String,
    icon: ImageVector,
    accent: Color,
    isLocked: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetry.cardBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(26.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    metric,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isLocked) telemetry.warning else accent,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
