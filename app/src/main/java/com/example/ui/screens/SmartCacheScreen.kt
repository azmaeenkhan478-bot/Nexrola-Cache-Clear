package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CleaningHistoryEntity
import com.example.data.local.IgnoredAppEntity
import com.example.data.model.AppCacheInfo
import com.example.data.model.AutoCleanState
import com.example.data.model.AutoCleanStepStatus
import com.example.data.model.CleaningMode
import com.example.data.model.CleaningSettings
import com.example.data.model.PermissionStatus
import com.example.data.model.formatBytes
import com.example.service.SystemPermissionChecker
import com.example.ui.components.AnimatedCyberDustbinCanvas
import com.example.ui.components.AppDrawableIcon
import com.example.ui.components.LockedFeatureScreen
import com.example.ui.components.SmartCleanerTopBar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.viewmodel.CacheCleanerState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SmartCacheScreen(
    permissions: PermissionStatus,
    cacheState: CacheCleanerState,
    settings: CleaningSettings,
    history: List<CleaningHistoryEntity>,
    ignoredApps: List<IgnoredAppEntity>,
    autoCleanState: AutoCleanState,
    onBack: () -> Unit,
    onScan: () -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onDeselectAll: () -> Unit,
    onToggleIgnore: (AppCacheInfo) -> Unit,
    onRemoveIgnored: (String) -> Unit,
    onStartClean: (CleaningMode) -> Unit,
    onOpenManualSettings: () -> Unit,
    onConfirmManualDone: (Boolean) -> Unit,
    onSkipStep: () -> Unit,
    onCancelClean: () -> Unit,
    onDismissCleanResult: () -> Unit,
    onSetTurboMode: (Boolean) -> Unit,
    onSetAutoSkipIgnored: (Boolean) -> Unit,
    onSetShowSystemApps: (Boolean) -> Unit,
    onSetMinCacheThresholdMb: (Int) -> Unit,
    onClearHistory: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = LocalTelemetryColors.current

    if (!permissions.isSmartCacheUnlocked) {
        Scaffold(
            topBar = { SmartCleanerTopBar(title = "Smart Cache Cleaner", onBack = onBack) }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                LockedFeatureScreen(
                    featureTitle = "Smart Cache Cleaner",
                    missingPermissionTitle = "Usage Access Permission প্রয়োজন",
                    explanation = "অ্যাপ-ভিত্তিক Cache Size স্ক্যান এবং Large Cache Apps দেখার জন্য Usage Access অনুমতি চালু করুন। অনুমতি বন্ধ করলে এই ফিচার আবার Locked হবে।",
                    onGrantClick = { SystemPermissionChecker.openUsageAccessSettings(context) },
                    onBack = onBack
                )
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showLargeOnly by remember { mutableStateOf(false) }
    var showAccessibilityGateDialog by remember { mutableStateOf(false) }

    val displayedApps = remember(cacheState.allApps, cacheState.largeCacheApps, showLargeOnly) {
        if (showLargeOnly) cacheState.largeCacheApps else cacheState.allApps
    }

    Scaffold(
        topBar = {
            SmartCleanerTopBar(
                title = "Smart Cache Cleaner",
                subtitle = if (settings.turboModeEnabled) "Turbo Mode ON" else "Standard Mode",
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = onScan,
                        modifier = Modifier.testTag("cache_rescan_button")
                    ) {
                        Icon(Icons.Filled.Radar, contentDescription = "Smart Cache Scan")
                    }
                }
            )
        },
        bottomBar = {
            if (selectedTab == 0) {
                Surface(
                    tonalElevation = 6.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Selected: ${cacheState.selectedCount} apps",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = formatBytes(cacheState.selectedCacheBytes),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onStartClean(CleaningMode.MANUAL) },
                                enabled = cacheState.selectedCount > 0 && !cacheState.isScanning,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("manual_clean_button")
                            ) {
                                Icon(Icons.Filled.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Manual", maxLines = 1)
                            }
                            Button(
                                onClick = {
                                    if (!permissions.isAutoCleanUnlocked) {
                                        showAccessibilityGateDialog = true
                                    } else {
                                        onStartClean(CleaningMode.AUTOMATIC)
                                    }
                                },
                                enabled = cacheState.selectedCount > 0 && !cacheState.isScanning,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .height(50.dp)
                                    .testTag("automatic_clean_button")
                            ) {
                                Icon(
                                    imageVector = if (permissions.isAutoCleanUnlocked) {
                                        Icons.Filled.AutoFixHigh
                                    } else {
                                        Icons.Filled.Lock
                                    },
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Automatic Clean", maxLines = 1)
                            }
                        }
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
                // Premium Nexrola Cache Boost Hero Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, telemetry.cyanAccent.copy(alpha = 0.45f)),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF0E1A35))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF0B132B), Color(0xFF13264A))
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(58.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF071024)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            painter = painterResource(id = R.drawable.img_nexrola_dustbin_1797500226244),
                                            contentDescription = "Cache Dustbin",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .alpha(0.55f)
                                        )
                                        AnimatedCyberDustbinCanvas(
                                            isScanning = cacheState.isScanning,
                                            accentColor = telemetry.cyanAccent,
                                            size = 48.dp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Nexrola Cache Boost",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = telemetry.cyanAccent
                                        )
                                        Text(
                                            text = if (cacheState.isScanning) "Scanning..." else formatBytes(cacheState.totalCacheBytes),
                                            style = MaterialTheme.typography.headlineMedium,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${cacheState.largeCacheApps.size} Large Cache Apps",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF9FB3D1)
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = if (settings.turboModeEnabled) telemetry.warning else Color(0xFF9FB3D1),
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Turbo", style = MaterialTheme.typography.labelLarge, color = Color.White)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Switch(
                                            checked = settings.turboModeEnabled,
                                            onCheckedChange = onSetTurboMode,
                                            modifier = Modifier.testTag("turbo_mode_switch")
                                        )
                                    }
                                    StatusBadgeChip(
                                        text = if (permissions.isAutoCleanUnlocked) {
                                            "Auto Clean: ON"
                                        } else {
                                            "Auto Clean: Locked"
                                        },
                                        color = if (permissions.isAutoCleanUnlocked) telemetry.healthy else telemetry.warning
                                    )
                                }
                            }

                            if (cacheState.isScanning) {
                                Spacer(modifier = Modifier.height(10.dp))
                                LinearProgressIndicator(
                                    color = telemetry.cyanAccent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Sub-tabs: Apps / Ignored / History / Settings
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Apps (${cacheState.allApps.size})", maxLines = 1) },
                        modifier = Modifier.testTag("cache_tab_apps")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Ignored (${ignoredApps.size})", maxLines = 1) },
                        modifier = Modifier.testTag("cache_tab_ignored")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("History", maxLines = 1) },
                        modifier = Modifier.testTag("cache_tab_history")
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Settings", maxLines = 1) },
                        modifier = Modifier.testTag("cache_tab_settings")
                    )
                }

                when (selectedTab) {
                    0 -> {
                        // Filter & Select All Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = !showLargeOnly,
                                    onClick = { showLargeOnly = false },
                                    label = { Text("All (${cacheState.allApps.size})") },
                                    modifier = Modifier.testTag("filter_all_apps")
                                )
                                FilterChip(
                                    selected = showLargeOnly,
                                    onClick = { showLargeOnly = true },
                                    label = { Text("Large (${cacheState.largeCacheApps.size})") },
                                    modifier = Modifier.testTag("filter_large_apps")
                                )
                            }
                            Row {
                                TextButton(
                                    onClick = onSelectAll,
                                    modifier = Modifier.testTag("select_all_cache")
                                ) { Text("All") }
                                TextButton(
                                    onClick = onDeselectAll,
                                    modifier = Modifier.testTag("deselect_all_cache")
                                ) { Text("None") }
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(displayedApps, key = { it.packageName }) { app ->
                                AppCacheRow(
                                    app = app,
                                    onToggleSelect = { onToggleSelect(app.packageName) },
                                    onToggleIgnore = { onToggleIgnore(app) }
                                )
                            }
                        }
                    }

                    1 -> {
                        if (ignoredApps.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Filled.VisibilityOff,
                                title = "কোনো Ignored App নেই",
                                subtitle = "Apps ট্যাবে আইকনে ট্যাপ করে যেকোনো অ্যাপকে Ignored লিস্টে রাখতে পারবেন।"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(ignoredApps, key = { it.packageName }) { ignored ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, telemetry.cardBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ignored.appName, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    ignored.packageName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { onRemoveIgnored(ignored.packageName) },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Remove")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    2 -> {
                        if (history.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Filled.History,
                                title = "Cleaning History খালি",
                                subtitle = "প্রথমবার Cache Clean করার পর এখানে প্রতিটি সেশনের রেকর্ড দেখাবে।"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        TextButton(onClick = onClearHistory) {
                                            Text("Clear History")
                                        }
                                    }
                                }
                                items(history, key = { it.id }) { entry ->
                                    val dateStr = remember(entry.timestampMs) {
                                        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
                                            .format(Date(entry.timestampMs))
                                    }
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, telemetry.cardBorder)
                                    ) {
                                        Column(modifier = Modifier.padding(14.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                StatusBadgeChip(
                                                    text = "${entry.mode} Mode" + if (entry.turboModeUsed) " • Turbo" else "",
                                                    color = telemetry.cyanAccent
                                                )
                                                Text(
                                                    text = dateStr,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = entry.summary,
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item {
                                SettingToggleCard(
                                    title = "Turbo Mode",
                                    subtitle = "অটোমেটিক ক্লিনিংয়ের গতি বাড়ায় এবং বড় ক্যাশে অ্যাপ আগে প্রসেস করে।",
                                    checked = settings.turboModeEnabled,
                                    onCheckedChange = onSetTurboMode
                                )
                            }
                            item {
                                SettingToggleCard(
                                    title = "Auto-skip Ignored Apps",
                                    subtitle = "Ignored লিস্টের অ্যাপগুলো Select All থেকে বাদ রাখবে।",
                                    checked = settings.autoSkipIgnored,
                                    onCheckedChange = onSetAutoSkipIgnored
                                )
                            }
                            item {
                                SettingToggleCard(
                                    title = "Show System Apps",
                                    subtitle = "স্ক্যান তালিকায় সিস্টেম অ্যাপগুলোও দেখাবে।",
                                    checked = settings.showSystemApps,
                                    onCheckedChange = onSetShowSystemApps
                                )
                            }
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, telemetry.cardBorder)
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Text(
                                            text = "Minimum Auto-Select Cache: ${settings.minCacheThresholdMb} MB",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Slider(
                                            value = settings.minCacheThresholdMb.toFloat(),
                                            onValueChange = { onSetMinCacheThresholdMb(it.toInt()) },
                                            valueRange = 0f..50f,
                                            steps = 9
                                        )
                                    }
                                }
                            }
                            item {
                                Card(
                                    onClick = { SystemPermissionChecker.openAccessibilitySettings(context) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, telemetry.cardBorder)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Accessibility Service Settings", style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = if (permissions.isAutoCleanUnlocked) "Enabled — Automatic Clean Active" else "Disabled — Tap to Enable",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
    }

    // Accessibility Gate Dialog
    if (showAccessibilityGateDialog) {
        AlertDialog(
            onDismissRequest = { showAccessibilityGateDialog = false },
            icon = { Icon(Icons.Filled.AccessibilityNew, contentDescription = null, tint = telemetry.warning) },
            title = { Text("Accessibility Permission Locked") },
            text = {
                Text(
                    "Automatic Mode-এ অ্যাপ নিজে একের পর এক App Settings খুলে Cache Clear করবে। এজন্য Accessibility Permission চালু করা আবশ্যক। আপনি চাইলে Manual Mode-ও ব্যবহার করতে পারেন।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showAccessibilityGateDialog = false
                        SystemPermissionChecker.openAccessibilitySettings(context)
                    }
                ) {
                    Text("Accessibility চালু করুন")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showAccessibilityGateDialog = false
                        onStartClean(CleaningMode.MANUAL)
                    }
                ) {
                    Text("Manual Clean ব্যবহার করুন")
                }
            }
        )
    }

    // Cleaning Progress / Fallback / Result Dialog
    if (autoCleanState.status != AutoCleanStepStatus.IDLE) {
        CleaningProgressDialog(
            state = autoCleanState,
            onOpenSettings = onOpenManualSettings,
            onConfirmDone = { onConfirmManualDone(true) },
            onSkip = onSkipStep,
            onCancel = onCancelClean,
            onDismissCompleted = onDismissCleanResult
        )
    }
}

@Composable
private fun AppCacheRow(
    app: AppCacheInfo,
    onToggleSelect: () -> Unit,
    onToggleIgnore: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        onClick = onToggleSelect,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (app.isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else telemetry.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = app.isSelected,
                onCheckedChange = { onToggleSelect() },
                enabled = !app.isIgnored
            )
            AppDrawableIcon(
                drawable = app.icon,
                contentDescription = app.appName,
                size = 40.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.isLargeCache) {
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusBadgeChip(text = "Large", color = telemetry.warning)
                    }
                }
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatBytes(app.cacheBytes),
                style = MaterialTheme.typography.labelLarge,
                color = if (app.isLargeCache) telemetry.warning else MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onToggleIgnore) {
                Icon(
                    imageVector = Icons.Filled.VisibilityOff,
                    contentDescription = if (app.isIgnored) "Unignore App" else "Ignore App",
                    tint = if (app.isIgnored) telemetry.critical else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CleaningProgressDialog(
    state: AutoCleanState,
    onOpenSettings: () -> Unit,
    onConfirmDone: () -> Unit,
    onSkip: () -> Unit,
    onCancel: () -> Unit,
    onDismissCompleted: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    val isFinished = state.status == AutoCleanStepStatus.COMPLETED || state.status == AutoCleanStepStatus.CANCELLED

    AlertDialog(
        onDismissRequest = { if (isFinished) onDismissCompleted() },
        icon = {
            Icon(
                imageVector = if (isFinished) Icons.Filled.CheckCircle else Icons.Filled.DeleteSweep,
                contentDescription = null,
                tint = if (isFinished) telemetry.healthy else MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = when {
                    state.status == AutoCleanStepStatus.COMPLETED -> "Cleaning Completed"
                    state.status == AutoCleanStepStatus.CANCELLED -> "Cleaning Cancelled"
                    state.mode == CleaningMode.AUTOMATIC -> "Automatic Cache Cleaning"
                    else -> "Manual Cache Cleaning"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LinearProgressIndicator(
                    progress = { state.progressFraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${state.currentIndex.coerceAtMost(state.queue.size)} / ${state.queue.size} অ্যাপ • পরিষ্কার: ${formatBytes(state.cleanedBytes)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = state.statusMessage,
                    style = MaterialTheme.typography.bodyMedium
                )
                state.currentItem?.let { item ->
                    if (!isFinished) {
                        HorizontalDivider()
                        Text(
                            text = "Current: ${item.appName} (${formatBytes(item.cacheBytes)})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            when {
                isFinished -> {
                    Button(onClick = onDismissCompleted, modifier = Modifier.testTag("clean_done_button")) {
                        Text("Done")
                    }
                }
                state.mode == CleaningMode.MANUAL || state.status == AutoCleanStepStatus.NEEDS_MANUAL_TAP -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onOpenSettings) {
                            Text("Settings")
                        }
                        Button(onClick = onConfirmDone) {
                            Text("Cleared • Next")
                        }
                    }
                }
                else -> {
                    Button(onClick = onSkip) {
                        Text("Skip App")
                    }
                }
            }
        },
        dismissButton = {
            if (!isFinished) {
                TextButton(onClick = onCancel) {
                    Text("Cancel")
                }
            }
        }
    )
}

@Composable
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, telemetry.cardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
