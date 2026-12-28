package com.example.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.SensorsOff
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun TodayScreen(
    uiState: TodayUiState,
    onToggleTracking: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenStrideSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TodayHeader(uiState = uiState)

            Spacer(modifier = Modifier.height(16.dp))

            // Contextual banners appear only when action or hardware notice is needed
            AnimatedVisibility(
                visible = !uiState.hasHardwareSensor,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                InfoBannerCard(
                    title = stringResource(R.string.sensor_unavailable_title),
                    body = stringResource(R.string.sensor_unavailable_body),
                    icon = Icons.Rounded.SensorsOff,
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            AnimatedVisibility(
                visible = uiState.hasHardwareSensor && !uiState.hasActivityPermission,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                InfoBannerCard(
                    title = stringResource(R.string.permission_banner_title),
                    body = stringResource(R.string.permission_banner_body),
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    actionLabel = stringResource(R.string.action_grant),
                    onAction = onRequestActivityPermission,
                    actionTestTag = "grant_activity_permission_button",
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            AnimatedVisibility(
                visible = uiState.hasHardwareSensor &&
                    uiState.hasActivityPermission &&
                    !uiState.hasNotificationPermission,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                InfoBannerCard(
                    title = stringResource(R.string.notification_banner_title),
                    body = stringResource(R.string.notification_banner_body),
                    icon = Icons.Rounded.NotificationsActive,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    actionLabel = stringResource(R.string.action_allow_notifications),
                    onAction = onRequestNotificationPermission,
                    actionTestTag = "grant_notification_permission_button",
                    modifier = Modifier.padding(bottom = 14.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Hero Circular Progress Ring
            BoxWithConstraints(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val ringSize = min(maxWidth.value - 24f, 296f).coerceAtLeast(220f).dp
                StepProgressRing(
                    uiState = uiState,
                    ringSize = ringSize
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Key Metrics Pair: Distance & Step Length
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val (distVal, distUnit) = uiState.distanceValueAndUnit
                MetricTileCard(
                    title = stringResource(R.string.metric_distance_title),
                    value = distVal,
                    unit = distUnit,
                    caption = if (uiState.isDailyGoalEnabled) {
                        stringResource(R.string.today_goal_of, uiState.formattedGoal)
                    } else {
                        stringResource(R.string.today_distance_caption)
                    },
                    icon = Icons.Rounded.Route,
                    iconTint = MaterialTheme.colorScheme.primary,
                    iconBg = MaterialTheme.colorScheme.primaryContainer,
                    iconContentDesc = stringResource(R.string.cd_distance_icon),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("distance_metric_card")
                )

                MetricTileCard(
                    title = stringResource(R.string.metric_step_length_title),
                    value = uiState.stepLengthCm.toString(),
                    unit = stringResource(R.string.unit_cm),
                    caption = if (uiState.useManualStepLength) {
                        stringResource(R.string.metric_mode_manual)
                    } else {
                        stringResource(R.string.metric_mode_auto)
                    },
                    icon = Icons.Rounded.Straighten,
                    iconTint = MaterialTheme.colorScheme.secondary,
                    iconBg = MaterialTheme.colorScheme.secondaryContainer,
                    iconContentDesc = stringResource(R.string.cd_stride_icon),
                    showChevron = true,
                    onClick = onOpenStrideSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("stride_metric_card")
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Tracking Control Pill Button
            val canRun = uiState.hasHardwareSensor && uiState.hasActivityPermission
            val buttonLabel = when {
                !uiState.hasActivityPermission && uiState.hasHardwareSensor ->
                    stringResource(R.string.action_start_tracking)
                uiState.isTrackingEnabled -> stringResource(R.string.action_pause_tracking)
                else -> stringResource(R.string.action_resume_tracking)
            }
            val buttonColors = if (uiState.isTrackingEnabled && canRun) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onBackground,
                    contentColor = MaterialTheme.colorScheme.surface
                )
            } else {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }

            Button(
                onClick = {
                    if (!uiState.hasActivityPermission && uiState.hasHardwareSensor) {
                        onRequestActivityPermission()
                    } else {
                        onToggleTracking()
                    }
                },
                enabled = uiState.hasHardwareSensor,
                colors = buttonColors,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("tracking_toggle_button")
            ) {
                Icon(
                    imageVector = if (uiState.isTrackingEnabled && canRun) {
                        Icons.Rounded.Pause
                    } else {
                        Icons.Rounded.PlayArrow
                    },
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun TodayHeader(uiState: TodayUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = uiState.dateHeader,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        StatusPill(uiState = uiState)
    }
}

@Composable
private fun StatusPill(uiState: TodayUiState) {
    val (label, bg, fg, dotColor) = when {
        !uiState.hasHardwareSensor -> Quad(
            stringResource(R.string.status_no_sensor),
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            MaterialTheme.colorScheme.tertiary
        )
        !uiState.hasActivityPermission -> Quad(
            stringResource(R.string.status_permission_needed),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            MaterialTheme.colorScheme.primary
        )
        uiState.isTrackingEnabled -> Quad(
            stringResource(R.string.status_active),
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            MaterialTheme.colorScheme.secondary
        )
        else -> Quad(
            stringResource(R.string.status_paused),
            MaterialTheme.colorScheme.surfaceContainer,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    Surface(
        color = bg,
        shape = RoundedCornerShape(100.dp),
        modifier = Modifier.testTag("tracking_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StepProgressRing(
    uiState: TodayUiState,
    ringSize: Dp
) {
    val animatedSweep by animateFloatAsState(
        targetValue = uiState.progressFraction * 360f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessVeryLow
        ),
        label = "step_ring_sweep"
    )
    val arcColor by animateColorAsState(
        targetValue = if (uiState.isGoalReached) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.primary
        },
        label = "step_ring_color"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val innerSurface = MaterialTheme.colorScheme.surface
    val tickColor = MaterialTheme.colorScheme.outlineVariant
    val ringDescription = stringResource(R.string.cd_step_ring)

    Surface(
        color = innerSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 0.dp,
        modifier = Modifier
            .size(ringSize)
            .semantics { contentDescription = ringDescription }
            .testTag("step_progress_ring")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
            ) {
                val strokeWidth = 18.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(
                    (size.width - diameter) / 2f,
                    (size.height - diameter) / 2f
                )
                val arcSize = Size(diameter, diameter)

                // Subtle dial ticks inside the track ring for Scandinavian instrument precision
                val center = Offset(size.width / 2f, size.height / 2f)
                val tickOuter = diameter / 2f - strokeWidth * 0.85f
                val tickInner = tickOuter - 5.dp.toPx()
                for (i in 0 until 24) {
                    val angleRad = (i * 15.0 - 90.0) * (PI / 180.0)
                    val major = i % 6 == 0
                    val innerR = if (major) tickInner - 3.dp.toPx() else tickInner
                    drawLine(
                        color = tickColor,
                        start = Offset(
                            center.x + (cos(angleRad) * innerR).toFloat(),
                            center.y + (sin(angleRad) * innerR).toFloat()
                        ),
                        end = Offset(
                            center.x + (cos(angleRad) * tickOuter).toFloat(),
                            center.y + (sin(angleRad) * tickOuter).toFloat()
                        ),
                        strokeWidth = if (major) 2.dp.toPx() else 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Full background track
                drawArc(
                    color = trackColor,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Active progress arc
                if (animatedSweep > 0.5f) {
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = Offset(topLeft.x, topLeft.y),
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }
            }

            // Inner Typography Stack
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 42.dp)
            ) {
                Text(
                    text = stringResource(R.string.today_steps_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = uiState.formattedSteps,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (uiState.steps >= 100000) 40.sp else 50.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    modifier = Modifier.testTag("today_steps_count")
                )

                AnimatedVisibility(visible = uiState.isDailyGoalEnabled) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            color = if (uiState.isGoalReached) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            shape = RoundedCornerShape(100.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (uiState.isGoalReached) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = stringResource(R.string.cd_goal_reached),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.today_goal_done),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                } else {
                                    Text(
                                        text = stringResource(
                                            R.string.today_goal_left,
                                            uiState.formattedRemaining
                                        ),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "· ${uiState.progressPercent}%",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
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
private fun MetricTileCard(
    title: String,
    value: String,
    unit: String,
    caption: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    iconBg: Color,
    iconContentDesc: String,
    modifier: Modifier = Modifier,
    showChevron: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = iconContentDesc,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                if (showChevron) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )

            Spacer(modifier = Modifier.height(2.dp))

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 26.sp, lineHeight = 32.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InfoBannerCard(
    title: String,
    body: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionTestTag: String? = null
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.85f)
                )
                if (actionLabel != null && onAction != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    TextButton(
                        onClick = onAction,
                        modifier = Modifier
                            .then(
                                if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier
                            )
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
