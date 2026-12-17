package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.BatteryInfo
import com.example.data.model.PermissionStatus
import com.example.data.model.RamInfo
import com.example.data.model.StorageOverview
import com.example.data.model.formatBytes
import com.example.service.SystemPermissionChecker
import com.example.ui.components.StatusBadgeChip
import com.example.ui.theme.LocalTelemetryColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun NexrolaSplashScreen(
    onFinished: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    val infiniteTransition = rememberInfiniteTransition(label = "splash_orbital")

    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )
    val rippleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_progress"
    )
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val emblemScale = remember { Animatable(0.35f) }
    val emblemRotation = remember { Animatable(-28f) }
    val titleAlpha = remember { Animatable(0f) }
    val titleSlideY = remember { Animatable(28f) }
    val bootProgress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                )
            )
        }
        launch {
            emblemRotation.animateTo(
                targetValue = 0f,
                animationSpec = tween(700, easing = FastOutSlowInEasing)
            )
        }
        delay(220L)
        launch {
            titleAlpha.animateTo(1f, animationSpec = tween(550))
        }
        launch {
            titleSlideY.animateTo(0f, animationSpec = tween(550, easing = FastOutSlowInEasing))
        }
        launch {
            bootProgress.animateTo(1f, animationSpec = tween(1700, easing = FastOutSlowInEasing))
        }
        delay(2050L)
        onFinished()
    }

    val bootStageLabel = when {
        bootProgress.value < 0.35f -> "Initializing Nexrola Core..."
        bootProgress.value < 0.70f -> "Calibrating Smart Cache & RAM Engine..."
        bootProgress.value < 0.95f -> "Connecting AI & Power Telemetry..."
        else -> "Ready to Boost"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF132652),
                        Color(0xFF0A132B),
                        Color(0xFF050914)
                    ),
                    radius = 1200f
                )
            )
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp, vertical = 20.dp)
        ) {
            // Centered Cyber Orbital Radar + Spring-Animated Center Emblem
            Box(
                modifier = Modifier.size(230.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = size.minDimension * 0.36f

                    // Ambient central glow aura
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                telemetry.cyanAccent.copy(alpha = 0.24f),
                                telemetry.aiAccent.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = baseRadius * 2.15f * glowPulse
                        ),
                        center = center,
                        radius = baseRadius * 2.15f * glowPulse
                    )

                    // 3 Staggered Expanding Sonar Ripples
                    for (i in 0..2) {
                        val phase = (rippleProgress + i / 3f) % 1f
                        val r = baseRadius * (0.85f + phase * 1.55f)
                        val alpha = (1f - phase) * 0.38f
                        drawCircle(
                            color = if (i % 2 == 0) telemetry.cyanAccent.copy(alpha = alpha) else telemetry.aiAccent.copy(alpha = alpha),
                            radius = r,
                            center = center,
                            style = Stroke(width = (2.5f * (1f - phase) + 0.8f).dp.toPx())
                        )
                    }

                    // Outer Counter-Rotating Energy Arcs
                    val outerDiameter = baseRadius * 2.25f
                    val outerTopLeft = Offset(center.x - outerDiameter / 2f, center.y - outerDiameter / 2f)
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                telemetry.cyanAccent.copy(alpha = 0.88f),
                                telemetry.aiAccent.copy(alpha = 0.72f),
                                Color.Transparent
                            ),
                            center = center
                        ),
                        startAngle = orbitAngle,
                        sweepAngle = 125f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = Size(outerDiameter, outerDiameter),
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = telemetry.aiAccent.copy(alpha = 0.6f),
                        startAngle = -orbitAngle * 1.35f,
                        sweepAngle = 95f,
                        useCenter = false,
                        topLeft = outerTopLeft,
                        size = Size(outerDiameter, outerDiameter),
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Inner Orbital Track
                    val innerRadius = baseRadius * 0.94f
                    val innerDiameter = innerRadius * 2f
                    drawArc(
                        color = telemetry.cyanAccent.copy(alpha = 0.52f),
                        startAngle = -orbitAngle * 1.8f,
                        sweepAngle = 215f,
                        useCenter = false,
                        topLeft = Offset(center.x - innerRadius, center.y - innerRadius),
                        size = Size(innerDiameter, innerDiameter),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                    )

                    // Orbiting Data Particles swirling around the emblem
                    for (p in 0 until 8) {
                        val angleDeg = orbitAngle * (if (p % 2 == 0) 1f else -1.2f) + p * 45f
                        val rad = (angleDeg * PI / 180.0).toFloat()
                        val particleDist = baseRadius * (1.0f + (p % 3) * 0.16f)
                        val px = center.x + cos(rad) * particleDist
                        val py = center.y + sin(rad) * particleDist
                        val dotColor = if (p % 2 == 0) telemetry.cyanAccent else telemetry.aiAccent
                        drawCircle(
                            color = dotColor.copy(alpha = 0.88f),
                            radius = if (p % 2 == 0) 3.6.dp.toPx() else 2.4.dp.toPx(),
                            center = Offset(px, py)
                        )
                    }
                }

                // Spring-Animated Center Emblem
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .graphicsLayer {
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                            rotationZ = emblemRotation.value
                        }
                        .clip(CircleShape)
                        .background(Color(0xFF0A142D))
                        .border(
                            width = 2.5.dp,
                            brush = Brush.linearGradient(
                                listOf(telemetry.cyanAccent, telemetry.aiAccent)
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_nexrola_dustbin_1797500226244),
                        contentDescription = "Nexrola Dustbin Emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .clip(CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Staggered Title & Brand Reveal
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = titleAlpha.value
                    translationY = titleSlideY.value
                }
            ) {
                StatusBadgeChip(
                    text = "NEXT-GEN ANDROID OPTIMIZER",
                    color = telemetry.aiAccent
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "NEXROLA",
                    style = MaterialTheme.typography.displayLarge.copy(
                        letterSpacing = (4f + titleAlpha.value * 4f).sp
                    ),
                    color = telemetry.cyanAccent,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "CACHE CLEAR",
                    style = MaterialTheme.typography.titleLarge.copy(letterSpacing = 5.sp),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Smart Cache • RAM Boost • Storage • Battery • AI",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFB2C4E0),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Animated Cyber Boot Progress Capsule
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .fillMaxWidth()
                    .alpha(titleAlpha.value)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(Color(0xFF172549))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(bootProgress.value)
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(telemetry.cyanAccent, telemetry.aiAccent)
                                )
                            )
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = bootStageLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = telemetry.cyanAccent.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            OutlinedButton(
                onClick = onFinished,
                border = BorderStroke(1.2.dp, telemetry.cyanAccent.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = telemetry.cyanAccent.copy(alpha = 0.14f),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("splash_enter_button")
            ) {
                Text("Enter Nexrola", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun SequentialPermissionScreen(
    permissions: PermissionStatus,
    ramInfo: RamInfo,
    storageOverview: StorageOverview,
    batteryInfo: BatteryInfo,
    onRefreshPermissions: () -> Unit,
    onFinishOnboarding: () -> Unit,
    onSkipToLockedDashboard: () -> Unit
) {
    val context = LocalContext.current
    val telemetry = LocalTelemetryColors.current

    // Determine initial step based on what's not granted yet
    var currentStep by remember {
        mutableIntStateOf(
            when {
                !permissions.hasStorageAccess -> 0
                !permissions.hasUsageAccess -> 1
                !permissions.hasAccessibilityAccess -> 2
                else -> 3
            }
        )
    }

    // Automatically advance smoothly when user grants the current step's permission!
    LaunchedEffect(permissions, currentStep) {
        when (currentStep) {
            0 -> if (permissions.hasStorageAccess) {
                delay(350L)
                currentStep = 1
            }
            1 -> if (permissions.hasUsageAccess) {
                delay(350L)
                currentStep = 2
            }
            2 -> if (permissions.hasAccessibilityAccess) {
                delay(350L)
                currentStep = 3
            }
        }
    }

    val legacyStorageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onRefreshPermissions()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
        onFinishOnboarding()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Text(
                    text = "NEXROLA CACHE CLEAR",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ধাপে ধাপে পারমিশন সেটআপ",
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))

                // 4-step animated progress indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    repeat(4) { step ->
                        val active = step <= currentStep
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Permission ${currentStep + 1} of 4",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Sequential Animated Card (Only ONE permission at a time!)
                AnimatedContent(
                    targetState = currentStep,
                    transitionSpec = {
                        (slideInHorizontally(animationSpec = tween(360)) { width -> width / 2 } +
                            fadeIn(animationSpec = tween(320))) togetherWith
                            (slideOutHorizontally(animationSpec = tween(320)) { width -> -width / 2 } +
                                fadeOut(animationSpec = tween(260)))
                    },
                    label = "sequential_permission_step"
                ) { step ->
                    when (step) {
                        0 -> PermissionStepCard(
                            stepTitle = "Step 1: অ্যাপ ও ডিভাইস তথ্য পারমিশন",
                            badge = "Core Device & Storage",
                            icon = Icons.Filled.FolderOpen,
                            accent = telemetry.cyanAccent,
                            description = "Nexrola অ্যাপটি চালাতে এবং আপনার মোবাইলের কত GB Storage, কত GB RAM, কত % চার্জ ও ভোল্টেজ (V) আছে তা দেখতে প্রথমে Storage & Device অনুমতি দিন।",
                            previewChips = listOf(
                                "RAM: ${formatBytes(ramInfo.totalBytes)}",
                                "Storage: ${formatBytes(storageOverview.totalBytes)}",
                                "Charge: ${batteryInfo.percentage}%",
                                "Volt: ${String.format(Locale.US, "%.2f V", batteryInfo.voltageVolts)}"
                            ),
                            isGranted = permissions.hasStorageAccess,
                            primaryButtonText = if (permissions.hasStorageAccess) "OK • Next" else "Allow & Continue",
                            primaryTag = "seq_perm_step1_btn",
                            onPrimaryClick = {
                                if (permissions.hasStorageAccess) {
                                    currentStep = 1
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    SystemPermissionChecker.openStoragePermissionSettings(context)
                                } else {
                                    legacyStorageLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.READ_EXTERNAL_STORAGE,
                                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                                        )
                                    )
                                }
                            },
                            secondaryButtonText = "Skip (Dashboard Locked থাকবে)",
                            onSecondaryClick = onSkipToLockedDashboard
                        )

                        1 -> PermissionStepCard(
                            stepTitle = "Step 2: Smart Cache ও RAM Cache পারমিশন",
                            badge = "Usage Access",
                            icon = Icons.Filled.QueryStats,
                            accent = MaterialTheme.colorScheme.secondary,
                            description = "ফোনের প্রতিটি অ্যাপে কত MB/GB Cache জমে আছে এবং কোন অ্যাপগুলো RAM ব্যবহার করছে তা স্ক্যান করতে Usage Access অনুমতি দিন।",
                            previewChips = listOf(
                                "Per-App Cache GB/MB",
                                "Large Cache Apps",
                                "App Memory Usage"
                            ),
                            isGranted = permissions.hasUsageAccess,
                            primaryButtonText = if (permissions.hasUsageAccess) "OK • Next" else "Allow Usage Access",
                            primaryTag = "seq_perm_step2_btn",
                            onPrimaryClick = {
                                if (permissions.hasUsageAccess) {
                                    currentStep = 2
                                } else {
                                    SystemPermissionChecker.openUsageAccessSettings(context)
                                }
                            },
                            secondaryButtonText = "Later (Cache Locked থাকবে)",
                            onSecondaryClick = { currentStep = 2 }
                        )

                        2 -> PermissionStepCard(
                            stepTitle = "Step 3: Automatic Cache Clear পারমিশন",
                            badge = "Accessibility Automation",
                            icon = Icons.Filled.AccessibilityNew,
                            accent = telemetry.warning,
                            description = "ক্যাশ ক্লিয়ার অটোমেটিক করার জন্য Accessibility পারমিশন দিন। এটি চালু থাকলে Nexrola নিজে একের পর এক অ্যাপের Settings খুলে Cache Clear করবে।",
                            previewChips = listOf(
                                "Auto UI Cache Clear",
                                "Turbo Speed Cleaning",
                                "Hands-Free Queue"
                            ),
                            isGranted = permissions.hasAccessibilityAccess,
                            primaryButtonText = if (permissions.hasAccessibilityAccess) "OK • Next" else "Allow Auto Cache Clear",
                            primaryTag = "seq_perm_step3_btn",
                            onPrimaryClick = {
                                if (permissions.hasAccessibilityAccess) {
                                    currentStep = 3
                                } else {
                                    SystemPermissionChecker.openAccessibilitySettings(context)
                                }
                            },
                            secondaryButtonText = "Manual Mode-এ চলুন • Next",
                            onSecondaryClick = { currentStep = 3 }
                        )

                        else -> PermissionStepCard(
                            stepTitle = "Step 4: Battery Level ও Power Monitor",
                            badge = "Battery Telemetry",
                            icon = Icons.Filled.BatteryChargingFull,
                            accent = telemetry.healthy,
                            description = "সবশেষে মোবাইলের ব্যাটারি লেভেল (%), ভোল্টেজ (V), তাপমাত্রা (°C) এবং চার্জিং মনিটরিং চালু করতে অনুমতি (OK) দিন। এরপর অ্যাপের মূল ড্যাশবোর্ড খুলে যাবে।",
                            previewChips = listOf(
                                "Battery: ${batteryInfo.percentage}%",
                                "Voltage: ${String.format(Locale.US, "%.2f V", batteryInfo.voltageVolts)}",
                                "Temp: ${batteryInfo.temperatureCelsius}°C",
                                "Health: ${batteryInfo.healthLabel}"
                            ),
                            isGranted = permissions.hasNotificationAccess,
                            primaryButtonText = "OK • Enter Nexrola",
                            primaryTag = "seq_perm_step4_btn",
                            onPrimaryClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !permissions.hasNotificationAccess) {
                                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onFinishOnboarding()
                                }
                            },
                            secondaryButtonText = null,
                            onSecondaryClick = {}
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                TextButton(
                    onClick = onRefreshPermissions,
                    modifier = Modifier.testTag("seq_recheck_button")
                ) {
                    Icon(Icons.Filled.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("পারমিশন স্ট্যাটাস রিফ্রেশ করুন")
                }
            }
        }
    }
}

@Composable
private fun PermissionStepCard(
    stepTitle: String,
    badge: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    description: String,
    previewChips: List<String>,
    isGranted: Boolean,
    primaryButtonText: String,
    primaryTag: String,
    onPrimaryClick: () -> Unit,
    secondaryButtonText: String?,
    onSecondaryClick: () -> Unit
) {
    val telemetry = LocalTelemetryColors.current
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, if (isGranted) telemetry.healthy.copy(alpha = 0.6f) else accent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.5.dp, accent.copy(alpha = 0.4f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGranted) Icons.Filled.CheckCircle else icon,
                    contentDescription = badge,
                    tint = if (isGranted) telemetry.healthy else accent,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            StatusBadgeChip(
                text = if (isGranted) "$badge • Allowed" else badge,
                color = if (isGranted) telemetry.healthy else accent
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stepTitle,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(16.dp))

            // Live device info chips
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                previewChips.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { label ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onPrimaryClick,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag(primaryTag)
            ) {
                Text(
                    text = primaryButtonText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF071226)
                )
            }

            if (secondaryButtonText != null) {
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSecondaryClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(secondaryButtonText)
                }
            }
        }
    }
}
