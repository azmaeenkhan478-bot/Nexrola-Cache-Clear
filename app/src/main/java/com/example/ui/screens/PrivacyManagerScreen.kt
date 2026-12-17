package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.service.SystemPermissionChecker
import com.example.ui.components.AppDrawableIcon
import com.example.ui.components.SmartCleanerTopBar
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import com.example.ui.viewmodel.PrivacyManagerState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyManagerScreen(
    privacyState: PrivacyManagerState,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleSystemApps: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = LocalTelemetryColors.current

    LaunchedEffect(Unit) {
        if (privacyState.apps.isEmpty() && !privacyState.isLoading) {
            onRefresh()
        }
    }

    val userApps = remember(privacyState.apps) { privacyState.apps.filter { !it.isSystemApp } }
    val camCount = remember(userApps) { userApps.count { "Camera" in it.grantedSensitivePermissions } }
    val micCount = remember(userApps) { userApps.count { "Microphone" in it.grantedSensitivePermissions } }
    val locCount = remember(userApps) { userApps.count { "Location" in it.grantedSensitivePermissions } }

    val filtered = remember(privacyState.apps, privacyState.searchQuery, privacyState.showSystemApps) {
        privacyState.apps.filter { app ->
            val sysMatch = privacyState.showSystemApps || !app.isSystemApp
            val q = privacyState.searchQuery.trim()
            val qMatch = q.isEmpty() ||
                app.appName.contains(q, ignoreCase = true) ||
                app.packageName.contains(q, ignoreCase = true)
            sysMatch && qMatch
        }
    }

    Scaffold(
        topBar = {
            SmartCleanerTopBar(
                title = "Privacy & App Manager",
                subtitle = "${filtered.size} Apps",
                onBack = onBack,
                actions = {
                    IconButton(onClick = onRefresh, modifier = Modifier.testTag("privacy_refresh_button")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh Apps")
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
            Column(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
                // Privacy Overview Card
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, telemetry.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Privacy Overview (Installed User Apps)", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PrivacyStatItem("Camera", "$camCount apps", telemetry.warning)
                            PrivacyStatItem("Mic", "$micCount apps", telemetry.critical)
                            PrivacyStatItem("Location", "$locCount apps", telemetry.cyanAccent)
                            PrivacyStatItem("Total", "${userApps.size}", MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = privacyState.searchQuery,
                        onValueChange = onSearchChange,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        placeholder = { Text("Search apps...") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("privacy_search_input")
                    )
                    FilterChip(
                        selected = privacyState.showSystemApps,
                        onClick = onToggleSystemApps,
                        label = { Text("System") },
                        modifier = Modifier.testTag("privacy_system_filter")
                    )
                }

                if (privacyState.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filtered, key = { it.packageName }) { app ->
                            val riskColor = when {
                                app.riskScore >= 60 -> telemetry.critical
                                app.riskScore >= 30 -> telemetry.warning
                                else -> telemetry.healthy
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, telemetry.cardBorder)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        AppDrawableIcon(
                                            drawable = app.icon,
                                            contentDescription = app.appName,
                                            size = 42.dp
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
                                                text = "v${app.versionName} • SDK ${app.targetSdk} • 7d Usage: ${app.foregroundMinutes7d}m",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        StatusBadgeChip(
                                            text = "Risk ${app.riskScore}",
                                            color = riskColor
                                        )
                                    }

                                    if (app.grantedSensitivePermissions.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            app.grantedSensitivePermissions.forEach { perm ->
                                                StatusBadgeChip(text = perm, color = telemetry.warning)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { SystemPermissionChecker.openAppSettings(context, app.packageName) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("App Info")
                                        }
                                        if (!app.isSystemApp && app.packageName != context.packageName) {
                                            OutlinedButton(
                                                onClick = { SystemPermissionChecker.openUninstallApp(context, app.packageName) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                            ) {
                                                Icon(
                                                    Icons.Filled.DeleteForever,
                                                    contentDescription = null,
                                                    tint = telemetry.critical,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Uninstall", color = telemetry.critical)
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
    }
}

@Composable
private fun PrivacyStatItem(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }
}
