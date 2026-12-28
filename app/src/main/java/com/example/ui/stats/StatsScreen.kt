package com.example.ui.stats

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.util.FormatUtils
import kotlin.math.max

@Composable
fun StatsScreen(
    uiState: StatsUiState,
    onSelectPeriod: (StatsPeriod) -> Unit,
    onSelectDay: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.stats_title),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            item {
                PeriodSegmentedControl(
                    selectedPeriod = uiState.period,
                    onSelectPeriod = onSelectPeriod
                )
            }

            item {
                ChartCard(
                    uiState = uiState,
                    onSelectDay = onSelectDay
                )
            }

            if (!uiState.hasAnyRecordedSteps) {
                item {
                    EmptyStatsBanner()
                }
            }

            item {
                SummaryMetricsGrid(uiState = uiState)
            }

            if (uiState.bestDay != null) {
                item {
                    BestDayCard(item = uiState.bestDay)
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.stats_history_heading),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            items(
                items = uiState.items.asReversed(),
                key = { it.dateEpochDay }
            ) { item ->
                DailyHistoryRow(
                    item = item,
                    isDailyGoalEnabled = uiState.isDailyGoalEnabled,
                    maxStepsInPeriod = uiState.maxStepsInPeriod,
                    isSelected = item.dateEpochDay == uiState.selectedItem?.dateEpochDay,
                    onClick = { onSelectDay(item.dateEpochDay) }
                )
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun PeriodSegmentedControl(
    selectedPeriod: StatsPeriod,
    onSelectPeriod: (StatsPeriod) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(100.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PeriodTabButton(
                label = stringResource(R.string.stats_period_week),
                selected = selectedPeriod == StatsPeriod.WEEK,
                onClick = { onSelectPeriod(StatsPeriod.WEEK) },
                testTag = "period_week_tab",
                modifier = Modifier.weight(1f)
            )
            PeriodTabButton(
                label = stringResource(R.string.stats_period_month),
                selected = selectedPeriod == StatsPeriod.MONTH,
                onClick = { onSelectPeriod(StatsPeriod.MONTH) },
                testTag = "period_month_tab",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PeriodTabButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainer,
        label = "period_tab_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "period_tab_fg"
    )

    Surface(
        color = bg,
        shape = RoundedCornerShape(100.dp),
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(100.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg
            )
        }
    }
}

@Composable
private fun ChartCard(
    uiState: StatsUiState,
    onSelectDay: (Long) -> Unit
) {
    val selected = uiState.selectedItem

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = selected?.displayDate ?: stringResource(R.string.stats_selected_day_hint),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = FormatUtils.formatSteps(selected?.steps ?: 0),
                            style = MaterialTheme.typography.displayMedium.copy(fontSize = 30.sp, lineHeight = 36.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.stats_steps_short),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }

                if (selected != null) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "${FormatUtils.formatDistanceKm(selected.distanceMeters)} ${stringResource(R.string.unit_km)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        if (uiState.isDailyGoalEnabled) {
                            if (selected.isGoalReached) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = stringResource(R.string.cd_goal_reached),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.today_goal_done),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(
                                        R.string.stats_goal_line,
                                        FormatUtils.formatSteps(selected.goalSteps)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            StepBarChart(
                items = uiState.items,
                goalSteps = uiState.currentGoalSteps,
                isDailyGoalEnabled = uiState.isDailyGoalEnabled,
                selectedEpochDay = selected?.dateEpochDay,
                isMonthMode = uiState.period == StatsPeriod.MONTH,
                onSelectDay = onSelectDay
            )
        }
    }
}

@Composable
private fun StepBarChart(
    items: List<DailyStatItem>,
    goalSteps: Int,
    isDailyGoalEnabled: Boolean,
    selectedEpochDay: Long?,
    isMonthMode: Boolean,
    onSelectDay: (Long) -> Unit
) {
    val chartDesc = stringResource(R.string.cd_stats_chart)
    if (items.isEmpty()) return

    val maxData = items.maxOfOrNull { it.steps } ?: 0
    val baselineMax = if (isDailyGoalEnabled) max(maxData, goalSteps) else maxData
    val scaleMax = max(baselineMax, 1000).toFloat() * 1.12f

    val reachedColor = MaterialTheme.colorScheme.primary
    val activeColor = if (isDailyGoalEnabled) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.42f)
    } else {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
    }
    val selectedActiveColor = MaterialTheme.colorScheme.onBackground
    val emptyBarColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val goalLineColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
    val dotColor = MaterialTheme.colorScheme.onBackground

    val revealProgress = androidx.compose.runtime.remember(isMonthMode, items.size) {
        androidx.compose.animation.core.Animatable(0f)
    }
    androidx.compose.runtime.LaunchedEffect(isMonthMode, items.size) {
        revealProgress.snapTo(0.15f)
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = chartDesc }
            .testTag("stats_bar_chart")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .pointerInput(items) {
                    detectTapGestures { offset ->
                        val slotWidth = size.width / items.size.toFloat()
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, items.lastIndex)
                        onSelectDay(items[idx].dateEpochDay)
                    }
                }
        ) {
            val topPadding = 12.dp.toPx()
            val chartHeight = size.height - topPadding
            val count = items.size
            val slotWidth = size.width / count.toFloat()
            val barWidth = (slotWidth * if (isMonthMode) 0.62f else 0.50f)
                .coerceIn(4.dp.toPx(), 28.dp.toPx())
            val cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)

            // Dashed daily goal reference line (only when goal is enabled)
            if (isDailyGoalEnabled) {
                val goalY = size.height - (goalSteps / scaleMax).coerceIn(0f, 1f) * chartHeight
                drawLine(
                    color = goalLineColor,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            }

            val animFactor = revealProgress.value
            items.forEachIndexed { index, item ->
                val centerX = slotWidth * index + slotWidth / 2f
                val left = centerX - barWidth / 2f
                val isSelected = item.dateEpochDay == selectedEpochDay

                // Subtle full-height backdrop rail for the selected day
                if (isSelected) {
                    drawRoundRect(
                        color = emptyBarColor.copy(alpha = 0.55f),
                        topLeft = Offset(left - 3.dp.toPx(), topPadding),
                        size = Size(barWidth + 6.dp.toPx(), chartHeight),
                        cornerRadius = CornerRadius(barWidth, barWidth)
                    )
                }

                val valueFraction = ((item.steps / scaleMax).coerceIn(0f, 1f)) * animFactor
                val rawHeight = valueFraction * chartHeight
                val barHeight = if (item.steps > 0) {
                    max(rawHeight, 6.dp.toPx())
                } else {
                    4.dp.toPx()
                }
                val topY = size.height - barHeight

                val isHighlightedGoal = isDailyGoalEnabled && item.isGoalReached
                val barColor = when {
                    item.steps == 0 -> emptyBarColor
                    isSelected && !isHighlightedGoal -> if (isDailyGoalEnabled) selectedActiveColor else reachedColor
                    isHighlightedGoal -> reachedColor
                    else -> activeColor
                }

                drawRoundRect(
                    color = barColor,
                    topLeft = Offset(left, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = cornerRadius
                )

                if (isSelected) {
                    drawCircle(
                        color = if (isHighlightedGoal || !isDailyGoalEnabled) reachedColor else dotColor,
                        radius = 3.dp.toPx(),
                        center = Offset(centerX, (topY - 7.dp.toPx()).coerceAtLeast(3.dp.toPx()))
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Axis labels (sparse for 30-day mode so text never overlaps)
        Row(modifier = Modifier.fillMaxWidth()) {
            items.forEachIndexed { index, item ->
                val showLabel = if (!isMonthMode) {
                    true
                } else {
                    index == 0 || index == items.lastIndex || (items.size - 1 - index) % 6 == 0
                }
                val isSelected = item.dateEpochDay == selectedEpochDay
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (showLabel) {
                        Text(
                            text = item.axisLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStatsBanner() {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.BarChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stats_empty_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.stats_empty_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SummaryMetricsGrid(uiState: StatsUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryStatCard(
                label = stringResource(R.string.stats_total_steps),
                value = FormatUtils.formatSteps(uiState.totalSteps),
                modifier = Modifier.weight(1f)
            )
            SummaryStatCard(
                label = stringResource(R.string.stats_total_distance),
                value = "${FormatUtils.formatDistanceKm(uiState.totalDistanceMeters, compact = true)} ${stringResource(R.string.unit_km)}",
                modifier = Modifier.weight(1f)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryStatCard(
                label = stringResource(R.string.stats_average_steps),
                value = FormatUtils.formatSteps(uiState.averageSteps),
                modifier = Modifier.weight(1f)
            )
            SummaryStatCard(
                label = if (uiState.isDailyGoalEnabled) {
                    stringResource(R.string.stats_goals_reached)
                } else {
                    stringResource(R.string.stats_active_days)
                },
                value = stringResource(
                    R.string.stats_goals_format,
                    if (uiState.isDailyGoalEnabled) uiState.goalsReachedCount else uiState.activeDaysCount,
                    uiState.period.daysCount
                ),
                highlight = if (uiState.isDailyGoalEnabled) {
                    uiState.goalsReachedCount > 0
                } else {
                    uiState.activeDaysCount > 0
                },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = if (highlight) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BestDayCard(item: DailyStatItem) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.EmojiEvents,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.stats_best_day),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                Text(
                    text = item.displayDate,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = FormatUtils.formatSteps(item.steps),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Text(
                    text = "${FormatUtils.formatDistanceKm(item.distanceMeters)} ${stringResource(R.string.unit_km)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun DailyHistoryRow(
    item: DailyStatItem,
    isDailyGoalEnabled: Boolean,
    maxStepsInPeriod: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val targetFraction = if (isDailyGoalEnabled) {
        item.progressFraction
    } else if (maxStepsInPeriod > 0) {
        (item.steps.toFloat() / maxStepsInPeriod.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val showGoalCheck = isDailyGoalEnabled && item.isGoalReached

    Surface(
        color = if (isSelected) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) {
                MaterialTheme.colorScheme.outline
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.width(92.dp)) {
                Text(
                    text = item.displayDate,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (item.isToday) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "${FormatUtils.formatDistanceKm(item.distanceMeters)} ${stringResource(R.string.unit_km)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Sleek inline progress bar
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            ) {
                val fillFraction by animateFloatAsState(
                    targetValue = targetFraction,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "row_progress_${item.dateEpochDay}"
                )
                if (fillFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fillFraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(100.dp))
                            .background(
                                if (showGoalCheck) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.widthIn(min = 68.dp)
            ) {
                Text(
                    text = FormatUtils.formatSteps(item.steps),
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = 15.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (showGoalCheck) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = stringResource(R.string.cd_goal_reached),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
