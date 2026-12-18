package com.example.ui.components

import android.Manifest
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.PermissionStatus
import com.example.service.SystemPermissionChecker
import com.example.ui.theme.LocalTelemetryColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartCleanerTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {}
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        navigationIcon = {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("top_bar_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background
        )
    )
}

@Composable
fun MetricGaugeArc(
    progress: Float,
    centerLabel: String,
    centerSubLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp,
    strokeWidth: Dp = 14.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "gauge_progress"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(strokeWidth / 2)) {
            val diameter = this.size.minDimension
            val topLeft = Offset(
                (this.size.width - diameter) / 2f,
                (this.size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)

            drawArc(
                color = trackColor,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke
            )

            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(accentColor.copy(alpha = 0.65f), accentColor, accentColor)
                ),
                startAngle = 140f,
                sweepAngle = 260f * animatedProgress,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = stroke
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = centerSubLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SparklineChart(
    samples: List<Int>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val fillStart = lineColor.copy(alpha = 0.25f)
    val fillEnd = lineColor.copy(alpha = 0.0f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
    ) {
        if (samples.size < 2) return@Canvas
        val w = size.width
        val h = size.height
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()

        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val y = h - ((value.coerceIn(0, 100) / 100f) * (h - 8f)) - 4f
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(fillStart, fillEnd))
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun AppDrawableIcon(
    drawable: Drawable?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp
) {
    val bitmap = remember(drawable) {
        drawable?.let { d ->
            if (d is BitmapDrawable && d.bitmap != null) {
                d.bitmap.asImageBitmap()
            } else {
                val w = d.intrinsicWidth.coerceAtLeast(48)
                val h = d.intrinsicHeight.coerceAtLeast(48)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                d.setBounds(0, 0, canvas.width, canvas.height)
                d.draw(canvas)
                bmp.asImageBitmap()
            }
        }
    }

    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Apps,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun StatusBadgeChip(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun LockedFeatureScreen(
    featureTitle: String,
    missingPermissionTitle: String,
    explanation: String,
    onGrantClick: () -> Unit,
    onBack: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(telemetry.critical.copy(alpha = 0.14f))
                .border(1.5.dp, telemetry.critical.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Locked",
                tint = telemetry.critical,
                modifier = Modifier.size(38.dp)
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "$featureTitle — Locked",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = missingPermissionTitle,
            style = MaterialTheme.typography.titleMedium,
            color = telemetry.warning,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = explanation,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onGrantClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("grant_missing_permission_button")
        ) {
            Icon(Icons.Filled.Security, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Permission চালু করুন (Allow)")
        }
        Spacer(modifier = Modifier.height(12.dp))
        OutlinedButton(
            onClick = onBack,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("locked_back_button")
        ) {
            Text("Dashboard-এ ফিরে যান")
        }
    }
}

@Composable
fun PermissionRequestDialog(
    permissions: PermissionStatus,
    onRefreshPermissions: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = LocalTelemetryColors.current

    val legacyStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshPermissions()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Permissions Required",
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "অ্যাপের ড্যাশবোর্ড ও সকল ফিচার আনলক করতে নিচের অনুমতিগুলো দিন। অনুমতি বন্ধ করলে সংশ্লিষ্ট ফিচার আবার Locked হবে।",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PermissionRowCard(
                    icon = Icons.Filled.FolderOpen,
                    title = "1. Storage & File Access (Core)",
                    subtitle = "Dashboard আনলক এবং Storage Cleaner স্ক্যানের জন্য আবশ্যক।",
                    isGranted = permissions.hasStorageAccess,
                    tag = "perm_storage_button",
                    onAllow = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            SystemPermissionChecker.openStoragePermissionSettings(context)
                        } else {
                            legacyStorageLauncher.launch(
                                arrayOf(
                                    Manifest.permission.READ_EXTERNAL_STORAGE,
                                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                                )
                            )
                        }
                    }
                )

                PermissionRowCard(
                    icon = Icons.Filled.QueryStats,
                    title = "2. Usage Access (Optional • Exact MB)",
                    subtitle = "প্রতিটি অ্যাপের সঠিক Cache MB দেখতে সহায়ক (না দিলেও Guided Clean চলবে)।",
                    isGranted = permissions.hasUsageAccess,
                    tag = "perm_usage_button",
                    onAllow = {
                        SystemPermissionChecker.openUsageAccessSettings(context)
                    }
                )

                if (!permissions.hasUsageAccess) {
                    RestrictedSettingsUsageCard(
                        onOpenAppInfo = { SystemPermissionChecker.openAppSettings(context, context.packageName) },
                        onOpenUsageAccess = { SystemPermissionChecker.openUsageAccessSettings(context) },
                        showUsageButton = false
                    )
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    PermissionRowCard(
                        icon = Icons.Filled.Notifications,
                        title = "3. Notifications (Optional)",
                        subtitle = "ক্লিনিং প্রগ্রেস এবং ব্যাটারি অ্যালার্ট দেখাতে।",
                        isGranted = permissions.hasNotificationAccess,
                        tag = "perm_notification_button",
                        onAllow = {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    )
                }

                val statusText = if (permissions.isDashboardUnlocked) {
                    if (permissions.hasUsageAccess) {
                        "Dashboard Unlocked — সব ফিচার সম্পূর্ণ চালু!"
                    } else {
                        "Dashboard Unlocked — Guided Mode-এ ব্যবহারের জন্য প্রস্তুত!"
                    }
                } else {
                    "Dashboard Locked — Storage অনুমতি দিন।"
                }
                StatusBadgeChip(
                    text = statusText,
                    color = if (permissions.isDashboardUnlocked) telemetry.healthy else telemetry.warning
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onRefreshPermissions()
                    onDismiss()
                },
                modifier = Modifier.testTag("perm_dialog_done_button")
            ) {
                Text(if (permissions.isDashboardUnlocked) "Continue" else "Keep Locked")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onRefreshPermissions,
                modifier = Modifier.testTag("perm_dialog_recheck_button")
            ) {
                Text("Recheck")
            }
        }
    )
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    isGranted: Boolean,
    tag: String,
    onAllow: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        ),
        border = BorderStroke(
            1.dp,
            if (isGranted) telemetry.healthy.copy(alpha = 0.5f) else telemetry.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isGranted) telemetry.healthy else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isGranted) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Allowed",
                    tint = telemetry.healthy,
                    modifier = Modifier.size(28.dp)
                )
            } else {
                Button(
                    onClick = onAllow,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag(tag)
                ) {
                    Text("Allow")
                }
            }
        }
    }
}

@Composable
fun RestrictedSettingsUsageCard(
    onOpenAppInfo: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    modifier: Modifier = Modifier,
    showUsageButton: Boolean = true
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = telemetry.warning.copy(alpha = 0.10f)
        ),
        border = BorderStroke(1.dp, telemetry.warning.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "Restricted Settings Fix",
                    tint = telemetry.warning,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "\"App was denied access\" সমাধান (Android 13–16)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = telemetry.warning
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "১) নিচের \"Open App Info\" চাপুন → ২) উপরের ডান কোণায় (⋮) মেনু থেকে \"Allow restricted settings\" দিন → ৩) তারপর \"Usage Access\" অন করুন। (অথবা এটি ছাড়াই Guided Clean ব্যবহার করুন)",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenAppInfo,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("open_app_info_restricted_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open App Info (⋮)", maxLines = 1)
                }
                if (showUsageButton) {
                    Button(
                        onClick = onOpenUsageAccess,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_usage_access_fix_button")
                    ) {
                        Icon(Icons.Filled.QueryStats, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Usage Access", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun AnimatedCyberDustbinCanvas(
    isScanning: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    val infinite = rememberInfiniteTransition(label = "dustbin_anim")
    val lidAngle by infinite.animateFloat(
        initialValue = if (isScanning) -24f else -8f,
        targetValue = if (isScanning) -4f else -14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 380 else 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lid_angle"
    )
    val particleY by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isScanning) 650 else 1800),
            repeatMode = RepeatMode.Restart
        ),
        label = "particle_y"
    )

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Glowing aura under dustbin
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accentColor.copy(alpha = 0.35f), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.62f),
                radius = w * 0.48f
            ),
            radius = w * 0.48f,
            center = Offset(w * 0.5f, h * 0.62f)
        )

        // Floating cache particles entering dustbin
        val p1Y = h * (0.12f + particleY * 0.25f)
        val p2Y = h * (0.06f + ((particleY + 0.5f) % 1f) * 0.28f)
        drawCircle(color = accentColor.copy(alpha = 1f - particleY), radius = w * 0.045f, center = Offset(w * 0.42f, p1Y))
        drawCircle(color = accentColor.copy(alpha = 0.85f), radius = w * 0.035f, center = Offset(w * 0.58f, p2Y))

        // Tilted lid
        rotate(degrees = lidAngle, pivot = Offset(w * 0.24f, h * 0.33f)) {
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(w * 0.22f, h * 0.27f),
                size = Size(w * 0.56f, h * 0.07f),
                cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
            )
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(w * 0.42f, h * 0.21f),
                size = Size(w * 0.16f, h * 0.06f),
                cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
            )
        }

        // Dustbin body (tapered cyber bin)
        val binPath = Path().apply {
            moveTo(w * 0.26f, h * 0.38f)
            lineTo(w * 0.74f, h * 0.38f)
            lineTo(w * 0.67f, h * 0.86f)
            lineTo(w * 0.33f, h * 0.86f)
            close()
        }
        drawPath(
            path = binPath,
            brush = Brush.verticalGradient(
                listOf(accentColor.copy(alpha = 0.32f), accentColor.copy(alpha = 0.12f))
            )
        )
        drawPath(
            path = binPath,
            color = accentColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )

        // Vertical ribs inside bin
        listOf(0.42f, 0.50f, 0.58f).forEach { rx ->
            drawLine(
                color = accentColor.copy(alpha = 0.8f),
                start = Offset(w * rx, h * 0.47f),
                end = Offset(w * (0.5f + (rx - 0.5f) * 0.8f), h * 0.77f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

