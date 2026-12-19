package com.example.focuslock

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.focuslock.ui.theme.AmberContainer
import com.example.focuslock.ui.theme.AmberWarning
import com.example.focuslock.ui.theme.EmeraldContainer
import com.example.focuslock.ui.theme.EmeraldGlow
import com.example.focuslock.ui.theme.EmeraldPrimary
import com.example.focuslock.ui.theme.FocuslockTheme
import com.example.focuslock.ui.theme.ObsidianBackground
import com.example.focuslock.ui.theme.ObsidianBorder
import com.example.focuslock.ui.theme.ObsidianSurface
import com.example.focuslock.ui.theme.ObsidianSurfaceElevated
import com.example.focuslock.ui.theme.OnEmerald
import com.example.focuslock.ui.theme.TextMuted
import com.example.focuslock.ui.theme.TextPrimary
import com.example.focuslock.ui.theme.TextSecondary
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            FocuslockTheme {
                FocusLockScreen { minutes ->
                    val intent = Intent(this@MainActivity, FocusLockService::class.java).apply {
                        putExtra(FocusLockService.EXTRA_MINUTES, minutes)
                    }
                    ContextCompat.startForegroundService(this@MainActivity, intent)
                }
            }
        }
    }
}

@Composable
fun FocusLockScreen(onLockClicked: (Int) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasUsageAccess by remember { mutableStateOf(PermissionHelper.hasUsageAccess(context)) }
    var hasOverlay by remember { mutableStateOf(PermissionHelper.hasOverlayPermission(context)) }

    // Re-check permissions every time the user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasUsageAccess = PermissionHelper.hasUsageAccess(context)
                hasOverlay = PermissionHelper.hasOverlayPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    FocusLockScreenContent(
        hasUsageAccess = hasUsageAccess,
        hasOverlay = hasOverlay,
        onRequestUsageAccess = { PermissionHelper.openUsageAccessSettings(context) },
        onRequestOverlay = { PermissionHelper.openOverlaySettings(context) },
        onLockClicked = onLockClicked,
    )
}

@Composable
fun FocusLockScreenContent(
    hasUsageAccess: Boolean,
    hasOverlay: Boolean,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
    onLockClicked: (Int) -> Unit,
) {
    var selectedMinutes by remember { mutableIntStateOf(30) }
    var activeLockMinutes by remember { mutableStateOf<Int?>(null) }

    val allPermissionsGranted = hasUsageAccess && hasOverlay
    val presets = listOf(10, 15, 30, 60, 90)
    val allowedApps = listOf("Phone", "Messages", "WhatsApp", "Gemini")

    val unlockTimeText = remember(selectedMinutes) {
        val formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
        LocalTime.now().plusMinutes(selectedMinutes.toLong()).format(formatter)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground),
    ) {
        // Subtle radial ambient glow behind the focus dial
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        EmeraldPrimary.copy(alpha = 0.14f),
                        EmeraldPrimary.copy(alpha = 0.03f),
                        Color.Transparent,
                    ),
                    center = Offset(size.width / 2f, size.height * 0.28f),
                    radius = size.width * 0.72f,
                ),
                radius = size.width * 0.72f,
                center = Offset(size.width / 2f, size.height * 0.28f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar
                TopHeaderBar(
                    allPermissionsGranted = allPermissionsGranted,
                    isLocked = activeLockMinutes != null,
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Hero circular timer dial
                FocusDial(
                    selectedMinutes = selectedMinutes,
                    unlockTimeText = unlockTimeText,
                )

                Spacer(modifier = Modifier.height(14.dp))

            // Tactile slider with -5 / +5 step controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StepCircleButton(
                    label = "-5",
                    enabled = selectedMinutes > 1,
                ) {
                    selectedMinutes = (selectedMinutes - 5).coerceAtLeast(1)
                }

                Slider(
                    value = selectedMinutes.toFloat(),
                    onValueChange = { selectedMinutes = it.toInt().coerceIn(1, 120) },
                    valueRange = 1f..120f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = EmeraldGlow,
                        activeTrackColor = EmeraldPrimary,
                        inactiveTrackColor = ObsidianSurfaceElevated,
                    ),
                )

                StepCircleButton(
                    label = "+5",
                    enabled = selectedMinutes < 120,
                ) {
                    selectedMinutes = (selectedMinutes + 5).coerceAtMost(120)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick duration presets
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                presets.forEach { preset ->
                    PresetPill(
                        label = if (preset == 60) "1h" else "${preset}m",
                        selected = selectedMinutes == preset,
                        modifier = Modifier.weight(1f),
                    ) {
                        selectedMinutes = preset
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Permission setup card (collapses smoothly once both permissions are granted)
            AnimatedVisibility(
                visible = !allPermissionsGranted,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    PermissionsCard(
                        hasUsageAccess = hasUsageAccess,
                        hasOverlay = hasOverlay,
                        onRequestUsageAccess = onRequestUsageAccess,
                        onRequestOverlay = onRequestOverlay,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // Allowed apps summary card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = "ALWAYS ACCESSIBLE",
                        color = TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.2.sp,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        allowedApps.forEach { appName ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObsidianSurfaceElevated,
                                border = BorderStroke(1.dp, ObsidianBorder),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(EmeraldPrimary),
                                    )
                                    Text(
                                        text = appName,
                                        color = TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Active session confirmation banner
            AnimatedVisibility(
                visible = activeLockMinutes != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldContainer,
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CheckGlyph(color = EmeraldGlow, size = 18.dp)
                        Text(
                            text = "Focus Lock running for ${formatDurationLabel(activeLockMinutes ?: selectedMinutes)}",
                            color = EmeraldGlow,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

                Spacer(modifier = Modifier.height(12.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Primary CTA Button pinned cleanly at the bottom
            Button(
                onClick = {
                    activeLockMinutes = selectedMinutes
                    onLockClicked(selectedMinutes)
                },
                enabled = allPermissionsGranted,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = OnEmerald,
                    disabledContainerColor = ObsidianSurfaceElevated,
                    disabledContentColor = TextSecondary,
                ),
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .height(56.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LockGlyph(
                        color = if (allPermissionsGranted) OnEmerald else TextSecondary,
                        size = 18.dp,
                    )
                    Text(
                        text = if (allPermissionsGranted) {
                            "Lock Down · ${formatDurationLabel(selectedMinutes)}"
                        } else {
                            "Grant Permissions to Lock"
                        },
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun TopHeaderBar(
    allPermissionsGranted: Boolean,
    isLocked: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                modifier = Modifier.size(40.dp),
                shape = RoundedCornerShape(12.dp),
                color = EmeraldContainer,
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    LockGlyph(color = EmeraldGlow, size = 18.dp)
                }
            }
            Column {
                Text(
                    text = "Focus Lock",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp,
                )
                Text(
                    text = "Distraction-free mode",
                    color = TextSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        val badgeBg = when {
            isLocked -> EmeraldContainer
            allPermissionsGranted -> EmeraldContainer
            else -> AmberContainer
        }
        val badgeColor = when {
            isLocked -> EmeraldGlow
            allPermissionsGranted -> EmeraldGlow
            else -> AmberWarning
        }
        val badgeText = when {
            isLocked -> "Active"
            allPermissionsGranted -> "Ready"
            else -> "Setup"
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = badgeBg,
            border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f)),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(badgeColor),
                )
                Text(
                    text = badgeText,
                    color = badgeColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun FocusDial(
    selectedMinutes: Int,
    unlockTimeText: String,
) {
    val progressTarget = (selectedMinutes.toFloat() / 120f).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "dialProgress",
    )

    Box(
        modifier = Modifier.size(216.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 14.dp.toPx()
            val inset = 22.dp.toPx()
            val arcDiameter = size.minDimension - (inset * 2)
            val topLeft = Offset(inset, inset)
            val arcSize = Size(arcDiameter, arcDiameter)
            val center = Offset(size.width / 2f, size.height / 2f)

            // Outer subtle tick marks
            val tickCount = 48
            val outerRadius = (size.minDimension / 2f) - 2.dp.toPx()
            val innerTickRadius = outerRadius - 6.dp.toPx()
            for (i in 0 until tickCount) {
                val fraction = i.toFloat() / tickCount.toFloat()
                val angleDeg = -90.0 + (fraction * 360.0)
                val angleRad = (angleDeg * PI) / 180.0
                val isLit = fraction <= animatedProgress
                val start = Offset(
                    x = center.x + (innerTickRadius * cos(angleRad)).toFloat(),
                    y = center.y + (innerTickRadius * sin(angleRad)).toFloat(),
                )
                val end = Offset(
                    x = center.x + (outerRadius * cos(angleRad)).toFloat(),
                    y = center.y + (outerRadius * sin(angleRad)).toFloat(),
                )
                drawLine(
                    color = if (isLit) EmeraldPrimary.copy(alpha = 0.65f) else ObsidianBorder,
                    start = start,
                    end = end,
                    strokeWidth = if ((i % 4) == 0) 2.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Inner dark disc
            drawCircle(
                color = ObsidianSurface,
                radius = (arcDiameter / 2f) - (strokeWidth / 2f),
                center = center,
            )

            // Base circular track
            drawArc(
                color = ObsidianSurfaceElevated,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Active sweep arc
            val sweep = (animatedProgress * 360f).coerceAtLeast(4f)
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        EmeraldPrimary,
                        EmeraldGlow,
                        EmeraldPrimary,
                    ),
                    center = center,
                ),
                startAngle = -90f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            // Bright indicator dot at the tip of the arc
            val tipAngleRad = ((-90.0 + sweep) * PI) / 180.0
            val ringRadius = arcDiameter / 2f
            val tipCenter = Offset(
                x = center.x + (ringRadius * cos(tipAngleRad)).toFloat(),
                y = center.y + (ringRadius * sin(tipAngleRad)).toFloat(),
            )
            drawCircle(
                color = Color.White,
                radius = 4.dp.toPx(),
                center = tipCenter,
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            val hours = selectedMinutes / 60
            val mins = selectedMinutes % 60
            val primaryValue = if (hours > 0) {
                if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
            } else {
                selectedMinutes.toString()
            }
            val unitLabel = if (hours > 0) "FOCUS SESSION" else "MINUTES"

            Text(
                text = primaryValue,
                style = TextStyle(
                    color = TextPrimary,
                    fontSize = if ((hours > 0) && (mins > 0)) 40.sp else 54.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1.5).sp,
                    fontFeatureSettings = "tnum",
                ),
            )
            Text(
                text = unitLabel,
                color = TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.6.sp,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(50),
                color = ObsidianSurfaceElevated,
            ) {
                Text(
                    text = "Until $unlockTimeText",
                    color = EmeraldGlow,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun StepCircleButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        shape = CircleShape,
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = if (enabled) TextPrimary else TextMuted,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun PresetPill(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) EmeraldContainer else ObsidianSurface,
        label = "presetBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) EmeraldPrimary else ObsidianBorder,
        label = "presetBorder",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) EmeraldGlow else TextSecondary,
        label = "presetText",
    )

    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = textColor,
                fontSize = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun PermissionsCard(
    hasUsageAccess: Boolean,
    hasOverlay: Boolean,
    onRequestUsageAccess: () -> Unit,
    onRequestOverlay: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.35f)),
    ) {
        Column(modifier = Modifier.padding(vertical = 14.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(AmberWarning),
                )
                Text(
                    text = "PERMISSIONS REQUIRED",
                    color = AmberWarning,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            PermissionRow(
                title = "Usage Access",
                subtitle = "Detects when a blocked app opens",
                granted = hasUsageAccess,
                onClick = onRequestUsageAccess,
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 18.dp),
                color = ObsidianBorder,
            )

            PermissionRow(
                title = "Display Over Other Apps",
                subtitle = "Shows the Focus Lock overlay screen",
                granted = hasOverlay,
                onClick = onRequestOverlay,
            )
        }
    }
}

@Composable
fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        if (granted) {
            Surface(
                shape = RoundedCornerShape(50),
                color = EmeraldContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    CheckGlyph(color = EmeraldGlow, size = 14.dp)
                    Text(
                        text = "Allowed",
                        color = EmeraldGlow,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(50),
                color = AmberContainer,
                border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.4f)),
            ) {
                Text(
                    text = "Enable",
                    color = AmberWarning,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                )
            }
        }
    }
}

@Composable
private fun LockGlyph(
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Shackle
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(w * 0.27f, h * 0.12f),
            size = Size(w * 0.46f, h * 0.46f),
            style = stroke,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.27f, h * 0.35f),
            end = Offset(w * 0.27f, h * 0.48f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        drawLine(
            color = color,
            start = Offset(w * 0.73f, h * 0.35f),
            end = Offset(w * 0.73f, h * 0.48f),
            strokeWidth = stroke.width,
            cap = StrokeCap.Round,
        )
        // Lock body
        drawRoundRect(
            color = color,
            topLeft = Offset(w * 0.18f, h * 0.46f),
            size = Size(w * 0.64f, h * 0.44f),
            cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
        )
    }
}

@Composable
private fun CheckGlyph(
    color: Color,
    size: Dp,
) {
    Canvas(modifier = Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.18f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.76f)
            lineTo(w * 0.84f, h * 0.26f)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = w * 0.15f, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

private fun formatDurationLabel(minutes: Int): String {
    val hours = minutes / 60
    val remainder = minutes % 60
    return when {
        hours == 0 -> "$minutes min"
        remainder == 0 -> "${hours}h"
        else -> "${hours}h ${remainder}m"
    }
}

@Preview(name = "Focus Lock - Ready", showSystemUi = true)
@Composable
fun FocusLockReadyPreview() {
    FocuslockTheme {
        FocusLockScreenContent(
            hasUsageAccess = true,
            hasOverlay = true,
            onRequestUsageAccess = {},
            onRequestOverlay = {},
        ) {}
    }
}

@Preview(name = "Focus Lock - Setup", showSystemUi = true)
@Composable
fun FocusLockSetupPreview() {
    FocuslockTheme {
        FocusLockScreenContent(
            hasUsageAccess = true,
            hasOverlay = false,
            onRequestUsageAccess = {},
            onRequestOverlay = {},
        ) {}
    }
}
