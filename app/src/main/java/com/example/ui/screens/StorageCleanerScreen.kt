package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.PermissionStatus
import com.example.data.model.ScannedFileItem
import com.example.data.model.formatBytes
import com.example.service.SystemPermissionChecker
import com.example.ui.components.LockedFeatureScreen
import com.example.ui.components.SmartCleanerTopBar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.viewmodel.StorageCleanerState

@Composable
fun StorageCleanerScreen(
    permissions: PermissionStatus,
    storageState: StorageCleanerState,
    onBack: () -> Unit,
    onScanStorage: () -> Unit,
    onToggleCacheFile: (String) -> Unit,
    onToggleLargeFile: (String) -> Unit,
    onToggleUnusedFile: (String) -> Unit,
    onToggleDuplicateFile: (String, String) -> Unit,
    onClearAllStorageCache: () -> Unit,
    onDeleteSelected: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = LocalTelemetryColors.current

    if (!permissions.hasStorageAccess) {
        Scaffold(
            topBar = { SmartCleanerTopBar(title = "Storage Cache", onBack = onBack) }
        ) { padding ->
            Box(modifier = Modifier.padding(padding)) {
                LockedFeatureScreen(
                    featureTitle = "Storage Cache",
                    missingPermissionTitle = "Storage Access Permission প্রয়োজন",
                    explanation = "Storage Cache, Large Files, Duplicate Files এবং Unused Files স্ক্যান করে জায়গা খালি করতে Storage Access অনুমতি দিন।",
                    onGrantClick = { SystemPermissionChecker.openStoragePermissionSettings(context) },
                    onBack = onBack
                )
            }
        }
        return
    }

    LaunchedEffect(Unit) {
        if (!storageState.hasScannedOnce && !storageState.isScanning) {
            onScanStorage()
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showClearCacheConfirm by remember { mutableStateOf(false) }

    val selectedBytes = remember(storageState) {
        val cacheSum = storageState.cacheFiles.filter { it.isSelected }.sumOf { it.sizeBytes }
        val largeSum = storageState.largeFiles.filter { it.isSelected }.sumOf { it.sizeBytes }
        val unusedSum = storageState.unusedFiles.filter { it.isSelected }.sumOf { it.sizeBytes }
        val dupSum = storageState.duplicateGroups.sumOf { grp ->
            grp.files.filter { it.isSelected }.sumOf { it.sizeBytes }
        }
        cacheSum + largeSum + unusedSum + dupSum
    }

    val selectedCount = remember(storageState) {
        storageState.cacheFiles.count { it.isSelected } +
            storageState.largeFiles.count { it.isSelected } +
            storageState.unusedFiles.count { it.isSelected } +
            storageState.duplicateGroups.sumOf { grp -> grp.files.count { it.isSelected } }
    }

    Scaffold(
        topBar = {
            SmartCleanerTopBar(
                title = "Storage Cache",
                subtitle = "${formatBytes(storageState.overview.availableBytes)} Free",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onScanStorage, modifier = Modifier.testTag("storage_rescan_button")) {
                        Icon(Icons.Filled.Radar, contentDescription = "Scan Storage")
                    }
                }
            )
        },
        bottomBar = {
            if (selectedCount > 0) {
                Surface(tonalElevation = 6.dp, shadowElevation = 8.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("$selectedCount files selected", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                formatBytes(selectedBytes),
                                style = MaterialTheme.typography.titleMedium,
                                color = telemetry.critical,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { showDeleteConfirm = true },
                            colors = ButtonDefaults.buttonColors(containerColor = telemetry.critical),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("storage_delete_selected_button")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Delete Selected")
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
                val ov = storageState.overview
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetry.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Used Storage", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatBytes(ov.usedBytes), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Available", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatBytes(ov.availableBytes), style = MaterialTheme.typography.titleLarge, color = telemetry.healthy, fontWeight = FontWeight.Bold)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(formatBytes(ov.totalBytes), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { ov.usagePercent / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        // Storage Analysis Category Breakdown
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StorageCategoryChip("Cache", ov.cacheBytes, telemetry.critical)
                            StorageCategoryChip("Images", ov.imagesBytes, telemetry.cyanAccent)
                            StorageCategoryChip("Videos", ov.videosBytes, telemetry.aiAccent)
                            StorageCategoryChip("Audio", ov.audioBytes, telemetry.healthy)
                            StorageCategoryChip("Docs/APK", ov.documentsBytes + ov.apksBytes, telemetry.warning)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, telemetry.cyanAccent.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Storage Cache Memory",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${formatBytes(ov.cacheBytes)} (${storageState.cacheFiles.size}টি ক্যাশ ফাইল)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = { showClearCacheConfirm = true },
                                    enabled = !storageState.isScanning && (ov.cacheBytes > 0L || storageState.cacheFiles.isNotEmpty()),
                                    colors = ButtonDefaults.buttonColors(containerColor = telemetry.cyanAccent),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("clear_storage_cache_button")
                                ) {
                                    Icon(Icons.Filled.CleaningServices, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Clear Cache")
                                }
                            }
                        }
                        if (storageState.isScanning) {
                            Spacer(modifier = Modifier.height(10.dp))
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                "Scanning cache, thumbnails, large & duplicate files...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (storageState.lastDeletedBytes != null && storageState.lastDeletedBytes > 0L) {
                            Spacer(modifier = Modifier.height(8.dp))
                            StatusBadgeChip(
                                text = "মুক্ত হয়েছে: ${formatBytes(storageState.lastDeletedBytes)}",
                                color = telemetry.healthy
                            )
                        }
                    }
                }

                ScrollableTabRow(
                    selectedTabIndex = selectedTab,
                    edgePadding = 12.dp
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Cache (${storageState.cacheFiles.size})", maxLines = 1) },
                        modifier = Modifier.testTag("storage_tab_cache")
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Large (${storageState.largeFiles.size})", maxLines = 1) },
                        modifier = Modifier.testTag("storage_tab_large")
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Duplicates (${storageState.duplicateGroups.size})", maxLines = 1) },
                        modifier = Modifier.testTag("storage_tab_duplicates")
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Unused (${storageState.unusedFiles.size})", maxLines = 1) },
                        modifier = Modifier.testTag("storage_tab_unused")
                    )
                }

                when (selectedTab) {
                    0 -> {
                        if (storageState.cacheFiles.isEmpty() && !storageState.isScanning) {
                            EmptyStatePanel(
                                icon = Icons.Filled.Cached,
                                title = "কোনো Storage Cache File নেই",
                                subtitle = "স্টোরেজে কোনো ক্যাশ, থাম্বনেইল বা .cache / .tmp মেমোরি জমে নেই।"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(storageState.cacheFiles, key = { it.path }) { file ->
                                    ScannedFileRow(file = file, onToggle = { onToggleCacheFile(file.path) })
                                }
                            }
                        }
                    }

                    1 -> {
                        if (storageState.largeFiles.isEmpty() && !storageState.isScanning) {
                            EmptyStatePanel(
                                icon = Icons.Filled.SdStorage,
                                title = "কোনো Large File (≥10 MB) পাওয়া যায়নি",
                                subtitle = "ডিভাইসে বড় অপ্রয়োজনীয় ফাইল নেই।"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(storageState.largeFiles, key = { it.path }) { file ->
                                    ScannedFileRow(file = file, onToggle = { onToggleLargeFile(file.path) })
                                }
                            }
                        }
                    }

                    2 -> {
                        if (storageState.duplicateGroups.isEmpty() && !storageState.isScanning) {
                            EmptyStatePanel(
                                icon = Icons.Filled.ContentCopy,
                                title = "কোনো Duplicate File নেই",
                                subtitle = "SHA-256 কনটেন্ট চেক করে কোনো ডুপ্লিকেট ফাইল পাওয়া যায়নি।"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(storageState.duplicateGroups, key = { it.hash }) { group ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                        border = BorderStroke(1.dp, telemetry.cardBorder)
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = "${group.files.size} Identical Copies",
                                                    style = MaterialTheme.typography.titleMedium
                                                )
                                                StatusBadgeChip(
                                                    text = "${formatBytes(group.sizeBytes)} each",
                                                    color = telemetry.warning
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(6.dp))
                                            group.files.forEach { file ->
                                                ScannedFileRow(
                                                    file = file,
                                                    onToggle = { onToggleDuplicateFile(group.hash, file.path) }
                                                )
                                                Spacer(modifier = Modifier.height(6.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    3 -> {
                        if (storageState.unusedFiles.isEmpty() && !storageState.isScanning) {
                            EmptyStatePanel(
                                icon = Icons.Filled.CleaningServices,
                                title = "কোনো Unused / Temp File নেই",
                                subtitle = "টেম্পোরারি (.tmp, .log, .bak), খালি ফাইল বা পুরনো APK পাওয়া যায়নি।"
                            )
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(storageState.unusedFiles, key = { it.path }) { file ->
                                    ScannedFileRow(file = file, onToggle = { onToggleUnusedFile(file.path) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearCacheConfirm) {
        AlertDialog(
            onDismissRequest = { showClearCacheConfirm = false },
            icon = { Icon(Icons.Filled.CleaningServices, contentDescription = null, tint = telemetry.cyanAccent) },
            title = { Text("Clear Storage Cache?") },
            text = {
                Text(
                    "স্টোরেজে জমে থাকা ${storageState.cacheFiles.size}টি ক্যাশ ফাইল (${formatBytes(storageState.overview.cacheBytes)}) এবং অ্যাপ ক্যাশ পরিষ্কার করা হবে।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearCacheConfirm = false
                        onClearAllStorageCache()
                    },
                    modifier = Modifier.testTag("confirm_clear_storage_cache_button")
                ) {
                    Text("Clear Storage Cache")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Selected Files?") },
            text = {
                Text("$selectedCount টি ফাইল (${formatBytes(selectedBytes)}) স্থায়ীভাবে মুছে ফেলা হবে। এই কাজটি ফেরানো যাবে না।")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteSelected()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = telemetry.critical)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StorageCategoryChip(label: String, bytes: Long, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatBytes(bytes), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ScannedFileRow(
    file: ScannedFileItem,
    onToggle: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        onClick = onToggle,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        border = BorderStroke(
            1.dp,
            if (file.isSelected) telemetry.critical.copy(alpha = 0.6f) else telemetry.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = file.isSelected, onCheckedChange = { onToggle() })
            Icon(Icons.Filled.InsertDriveFile, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${file.reason} • ${file.path}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formatBytes(file.sizeBytes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
