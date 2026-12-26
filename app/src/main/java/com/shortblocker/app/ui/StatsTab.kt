package com.shortblocker.app.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsCalculator
import com.shortblocker.app.data.BlockerStatsSnapshot
import com.shortblocker.app.data.DailyStats
import com.shortblocker.app.data.StatsMetric
import com.shortblocker.app.data.TargetPeriodStats
import com.shortblocker.app.ui.theme.LocalShortBlockerThemeTokens
import java.time.LocalDate
import java.util.Locale

private enum class BarVisualPattern {
    SOLID_BLACK,
    DIAGONAL_HATCH,
    OUTLINED_WHITE
}

private data class ShortVideoLegendSpec(
    val target: BlockTarget,
    @param:StringRes val labelRes: Int,
    val pattern: BarVisualPattern
)

private val ShortVideoChartSpecs = listOf(
    ShortVideoLegendSpec(
        target = BlockTarget.InstagramReels,
        labelRes = R.string.stats_new_filter_insta,
        pattern = BarVisualPattern.SOLID_BLACK
    ),
    ShortVideoLegendSpec(
        target = BlockTarget.YoutubeShorts,
        labelRes = R.string.stats_new_filter_yt_shorts,
        pattern = BarVisualPattern.DIAGONAL_HATCH
    ),
    ShortVideoLegendSpec(
        target = BlockTarget.TikTok,
        labelRes = R.string.stats_new_filter_tiktok,
        pattern = BarVisualPattern.OUTLINED_WHITE
    )
)

private const val MAX_DAY_DETAIL_TARGETS = 6

private val MetricOptions = listOf(
    StatsMetric.BLOCKS to R.string.stats_new_metric_blocks,
    StatsMetric.TIME_SECONDS to R.string.stats_new_metric_time,
    StatsMetric.SCROLLS to R.string.stats_new_metric_scrolls
)

private data class SingleAppChartData(
    val values: List<Int>,
    val maxValue: Int
)

@Composable
fun StatsTabContent(
    activeTargets: List<BlockTarget>,
    statsHiddenTargetKeys: Set<String> = emptySet(),
    snapshot: BlockerStatsSnapshot,
    nowEpochMs: Long
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    var selectedMetric by rememberSaveable { mutableStateOf(StatsMetric.BLOCKS) }
    var selectedTargetFilterKey by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDayIso by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedTargetFilter = remember(selectedTargetFilterKey) {
        selectedTargetFilterKey?.let { BlockTarget.fromKey(it) }
    }
    val selectedDayDate = remember(selectedDayIso) {
        selectedDayIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }

    val eligibleTargets = remember(selectedMetric, activeTargets, statsHiddenTargetKeys, snapshot) {
        val base = if (selectedMetric == StatsMetric.SCROLLS) {
            BlockTarget.scrollCapableTargets
        } else {
            val withWeekActivity = snapshot.byTarget
                .filter { (_, stats) -> stats.weekBlocks > 0 || stats.weekTimeSeconds > 0 }
                .keys
            (activeTargets + withWeekActivity).distinct()
        }
        base.filter { it.key !in statsHiddenTargetKeys }
    }

    LaunchedEffect(selectedMetric, eligibleTargets) {
        val current = selectedTargetFilter
        if (current != null &&
            (current !in eligibleTargets ||
                (selectedMetric == StatsMetric.SCROLLS && !current.supportsScrolls))
        ) {
            selectedTargetFilterKey = null
        }
    }

    val targetFilter = selectedTargetFilter?.takeIf { target ->
        target in eligibleTargets && (selectedMetric != StatsMetric.SCROLLS || target.supportsScrolls)
    }
    val todayLabelRes = when (selectedMetric) {
        StatsMetric.BLOCKS -> R.string.stats_new_blocked_today_label
        StatsMetric.TIME_SECONDS -> R.string.stats_new_time_today_label
        StatsMetric.SCROLLS -> R.string.stats_new_scrolls_today_label
    }
    val weekLabelRes = when (selectedMetric) {
        StatsMetric.BLOCKS -> R.string.stats_new_blocked_week_label
        StatsMetric.TIME_SECONDS -> R.string.stats_new_time_week_label
        StatsMetric.SCROLLS -> R.string.stats_new_scrolls_week_label
    }
    val lastActivityLabelRes = when (selectedMetric) {
        StatsMetric.BLOCKS -> R.string.stats_new_last_block_label
        StatsMetric.TIME_SECONDS -> R.string.stats_new_last_session_label
        StatsMetric.SCROLLS -> R.string.stats_new_last_scroll_label
    }

    val todayRawValue = remember(snapshot, selectedMetric, targetFilter, eligibleTargets, statsHiddenTargetKeys) {
        if (targetFilter == null && statsHiddenTargetKeys.isNotEmpty()) {
            eligibleTargets.sumOf { target -> snapshot.byTarget[target]?.todayFor(selectedMetric) ?: 0 }
        } else {
            snapshot.todayTotalFor(selectedMetric, targetFilter)
        }
    }
    val weekRawValue = remember(snapshot, selectedMetric, targetFilter, eligibleTargets, statsHiddenTargetKeys) {
        if (targetFilter == null && statsHiddenTargetKeys.isNotEmpty()) {
            eligibleTargets.sumOf { target -> snapshot.byTarget[target]?.weekFor(selectedMetric) ?: 0 }
        } else {
            snapshot.weekTotalFor(selectedMetric, targetFilter)
        }
    }

    val todayFormattedValue = remember(todayRawValue, selectedMetric, configuration) {
        formatMetricReadable(
            context = context,
            value = todayRawValue,
            metric = selectedMetric
        )
    }
    val weekFormattedValue = remember(weekRawValue, selectedMetric, configuration) {
        formatMetricReadable(
            context = context,
            value = weekRawValue,
            metric = selectedMetric
        )
    }
    val peakHourText = remember(
        snapshot,
        selectedMetric,
        targetFilter,
        eligibleTargets,
        statsHiddenTargetKeys,
        configuration
    ) {
        val peakHour = when {
            targetFilter != null -> snapshot.peakHourFor(selectedMetric, targetFilter)
            eligibleTargets.isEmpty() -> null
            snapshot.hourlyByTargetAndMetric.isNotEmpty() || statsHiddenTargetKeys.isNotEmpty() ->
                snapshot.peakHourFor(selectedMetric, eligibleTargets)
            else -> snapshot.peakHourFor(selectedMetric, null)
        }
        BlockerStatsCalculator.formatPeakHourRange(context, peakHour)
    }
    val lastActivityText = remember(
        snapshot,
        selectedMetric,
        targetFilter,
        eligibleTargets,
        statsHiddenTargetKeys,
        nowEpochMs,
        configuration
    ) {
        val lastEpochMs = when {
            targetFilter != null -> snapshot.lastActivityEpochMsFor(selectedMetric, targetFilter)
            eligibleTargets.isEmpty() -> null
            snapshot.lastActivityEpochMsByTargetAndMetric.isNotEmpty() || statsHiddenTargetKeys.isNotEmpty() ->
                snapshot.lastActivityEpochMsFor(selectedMetric, eligibleTargets)
            else -> snapshot.lastActivityEpochMsFor(selectedMetric, null)
        }
        BlockerStatsCalculator.formatRelativeLastBlock(context, lastEpochMs, nowEpochMs)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatSummaryCard(
                label = stringResource(todayLabelRes),
                primaryValue = todayFormattedValue,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            StatSummaryCard(
                label = stringResource(weekLabelRes),
                primaryValue = weekFormattedValue,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        NerdStatsRowCard(
            peakLabel = stringResource(R.string.stats_new_peak_hour_label),
            peakHourText = peakHourText,
            lastActivityLabel = stringResource(lastActivityLabelRes),
            lastActivityText = lastActivityText
        )

        SectionHeader(title = stringResource(R.string.stats_new_section_7_days))

        SevenDayActivityCard(
            days = snapshot.last7Days,
            eligibleTargets = eligibleTargets,
            selectedMetric = selectedMetric,
            onSelectMetric = { metric ->
                selectedMetric = metric
                if (metric == StatsMetric.SCROLLS && selectedTargetFilter?.supportsScrolls == false) {
                    selectedTargetFilterKey = null
                }
            },
            selectedTargetFilter = targetFilter,
            onSelectTargetFilter = { selectedTargetFilterKey = it?.key },
            selectedDayDate = selectedDayDate,
            onToggleDay = { date ->
                selectedDayIso = if (selectedDayDate == date) null else date.toString()
            }
        )

        SectionHeader(title = stringResource(R.string.stats_section_by_app))

        AppBreakdownCard(
            byTarget = snapshot.byTarget,
            eligibleTargets = eligibleTargets,
            selectedMetric = selectedMetric,
            targetFilter = targetFilter
        )
    }
}

@Composable
private fun StatSummaryCard(
    label: String,
    primaryValue: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                color = colors.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 13.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.4.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = primaryValue,
                color = colors.onSurface,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = tokens.numberFontFamily,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NerdStatsRowCard(
    peakLabel: String,
    peakHourText: String,
    lastActivityLabel: String,
    lastActivityText: String
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = peakLabel,
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = peakHourText,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(colors.outlineVariant)
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = lastActivityLabel,
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = lastActivityText,
                    color = colors.onSurface,
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SevenDayActivityCard(
    days: List<DailyStats>,
    eligibleTargets: List<BlockTarget>,
    selectedMetric: StatsMetric,
    onSelectMetric: (StatsMetric) -> Unit,
    selectedTargetFilter: BlockTarget?,
    onSelectTargetFilter: (BlockTarget?) -> Unit,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    val visibleShortVideoSpecs = remember(eligibleTargets) {
        ShortVideoChartSpecs.filter { it.target in eligibleTargets }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MetricSegmentedSelector(
                selectedMetric = selectedMetric,
                onSelectMetric = onSelectMetric
            )

            AppFilterRow(
                eligibleTargets = eligibleTargets,
                selectedTargetFilter = selectedTargetFilter,
                onSelectTargetFilter = onSelectTargetFilter
            )

            if (eligibleTargets.isEmpty()) {
                Text(
                    text = stringResource(R.string.stats_all_targets_hidden),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else if (days.isEmpty()) {
                Text(
                    text = stringResource(R.string.stats_new_no_data),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                if (selectedTargetFilter == null) {
                    if (selectedMetric == StatsMetric.SCROLLS) {
                        GroupedAllAppsChart(
                            days = days,
                            specs = visibleShortVideoSpecs,
                            selectedMetric = selectedMetric,
                            selectedDayDate = selectedDayDate,
                            onToggleDay = onToggleDay
                        )
                        GroupedLegendRow(specs = visibleShortVideoSpecs)
                    } else {
                        AggregatedAllAppsChart(
                            days = days,
                            eligibleTargets = eligibleTargets,
                            selectedMetric = selectedMetric,
                            selectedDayDate = selectedDayDate,
                            onToggleDay = onToggleDay
                        )
                    }
                } else {
                    SingleAppChart(
                        days = days,
                        target = selectedTargetFilter,
                        selectedMetric = selectedMetric,
                        selectedDayDate = selectedDayDate,
                        onToggleDay = onToggleDay
                    )
                }

                val selectedIndex = days.indexOfFirst { it.date == selectedDayDate }
                val selectedDay = days.getOrNull(selectedIndex)
                AnimatedVisibility(visible = selectedDay != null) {
                    if (selectedDay != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MonochromeDivider()
                            DayDetailBanner(
                                day = selectedDay,
                                isToday = selectedIndex == days.lastIndex,
                                eligibleTargets = eligibleTargets,
                                visibleShortVideoSpecs = visibleShortVideoSpecs,
                                selectedMetric = selectedMetric,
                                targetFilter = selectedTargetFilter
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricSegmentedSelector(
    selectedMetric: StatsMetric,
    onSelectMetric: (StatsMetric) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.controlCornerRadius),
        color = colors.surfaceVariant,
        border = BorderStroke(tokens.cardBorderWidth, colors.outlineVariant)
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MetricOptions.forEach { (metric, labelRes) ->
                    val selected = selectedMetric == metric
                    Surface(
                        onClick = { onSelectMetric(metric) },
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(6.dp),
                        color = if (selected) colors.primary else Color.Transparent
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                color = if (selected) colors.onPrimary else colors.onSurface,
                                fontSize = 12.sp,
                                lineHeight = 15.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppFilterRow(
    eligibleTargets: List<BlockTarget>,
    selectedTargetFilter: BlockTarget?,
    onSelectTargetFilter: (BlockTarget?) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colors = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    val fadeColor = colors.surface

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawWithContent {
                    drawContent()
                    if (scrollState.canScrollForward) {
                        val fadeWidth = 24.dp.toPx().coerceAtMost(size.width * 0.25f)
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, fadeColor),
                                startX = size.width - fadeWidth,
                                endX = size.width
                            ),
                            topLeft = Offset(size.width - fadeWidth, 0f),
                            size = Size(fadeWidth, size.height)
                        )
                    }
                }
                .horizontalScroll(scrollState),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                label = stringResource(R.string.stats_new_filter_all),
                selected = selectedTargetFilter == null,
                onClick = { onSelectTargetFilter(null) }
            )

            eligibleTargets.forEach { target ->
                key(target.key) {
                    val chipLabel = remember(target, configuration) {
                        targetShortFilterLabel(context, target)
                    }
                    FilterChip(
                        label = chipLabel,
                        selected = selectedTargetFilter == target,
                        onClick = { onSelectTargetFilter(target) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        onClick = onClick,
        modifier = Modifier.height(32.dp),
        shape = RoundedCornerShape(8.dp),
        color = if (selected) colors.primary else colors.surface,
        border = BorderStroke(1.dp, if (selected) colors.primary else tokens.cardBorderColor)
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) colors.onPrimary else colors.onSurface,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun GroupedAllAppsChart(
    days: List<DailyStats>,
    specs: List<ShortVideoLegendSpec>,
    selectedMetric: StatsMetric,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    LocalConfiguration.current
    val barAreaHeight = 96.dp
    val valueHeight = 22.dp
    val maxBarValue = remember(days, specs, selectedMetric) {
        if (specs.isEmpty()) 1 else {
            days.maxOf { day ->
                specs.maxOf { spec -> day.metricsFor(spec.target).valueFor(selectedMetric) }
            }.coerceAtLeast(1)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEachIndexed { index, day ->
            key(day.date) {
                val isToday = index == days.lastIndex
                val isSelected = day.date == selectedDayDate
                val dayTotal = remember(day, specs, selectedMetric) {
                    specs.sumOf { spec ->
                        day.metricsFor(spec.target).valueFor(selectedMetric)
                    }
                }
                val onClickDay = remember(day.date, onToggleDay) {
                    { onToggleDay(day.date) }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .then(daySelectionModifier(isSelected, tokens.accentMuted, colors.outline))
                        .clickable(onClick = onClickDay)
                        .padding(vertical = 4.dp, horizontal = 1.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(barAreaHeight + valueHeight),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (dayTotal > 0) {
                                BarValueLabel(text = formatMetricCompact(context, dayTotal, selectedMetric))
                                Spacer(modifier = Modifier.height(3.dp))
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                specs.forEach { spec ->
                                    val value = day.metricsFor(spec.target).valueFor(selectedMetric)
                                    val barHeight = if (value > 0) {
                                        (barAreaHeight * (value.toFloat() / maxBarValue.toFloat()))
                                            .coerceAtLeast(6.dp)
                                    } else {
                                        2.dp
                                    }

                                    if (value > 0) {
                                        PatternedBarSwatch(
                                            pattern = spec.pattern,
                                            modifier = Modifier
                                                .width(7.dp)
                                                .height(barHeight),
                                            cornerRadius = 2.dp
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .width(7.dp)
                                                .height(barHeight)
                                                .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                                .background(tokens.chartTrackColor)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        DayAxisLabel(day = day, isToday = isToday)
                    }
                }
            }
        }
    }
}

@Composable
private fun AggregatedAllAppsChart(
    days: List<DailyStats>,
    eligibleTargets: List<BlockTarget>,
    selectedMetric: StatsMetric,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    val chartData = remember(days, eligibleTargets, selectedMetric) {
        val values = days.map { day ->
            eligibleTargets.sumOf { target -> day.metricsFor(target).valueFor(selectedMetric) }
        }
        val maxValue = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        SingleAppChartData(
            values = values,
            maxValue = maxValue
        )
    }

    SingleSeriesBarChart(
        days = days,
        chartData = chartData,
        selectedMetric = selectedMetric,
        selectedDayDate = selectedDayDate,
        onToggleDay = onToggleDay
    )
}

@Composable
private fun SingleAppChart(
    days: List<DailyStats>,
    target: BlockTarget,
    selectedMetric: StatsMetric,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    val chartData = remember(days, target, selectedMetric) {
        val values = days.map { it.metricsFor(target).valueFor(selectedMetric) }
        val maxValue = (values.maxOrNull() ?: 0).coerceAtLeast(1)
        SingleAppChartData(
            values = values,
            maxValue = maxValue
        )
    }

    SingleSeriesBarChart(
        days = days,
        chartData = chartData,
        selectedMetric = selectedMetric,
        selectedDayDate = selectedDayDate,
        onToggleDay = onToggleDay
    )
}

@Composable
private fun SingleSeriesBarChart(
    days: List<DailyStats>,
    chartData: SingleAppChartData,
    selectedMetric: StatsMetric,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    LocalConfiguration.current
    val barAreaHeight = 96.dp
    val valueHeight = 22.dp

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(barAreaHeight + valueHeight)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { index, day ->
                    key(day.date) {
                        val value = chartData.values[index]
                        val isSelected = day.date == selectedDayDate
                        val barHeight = if (value > 0) {
                            (barAreaHeight * (value.toFloat() / chartData.maxValue.toFloat()))
                                .coerceAtLeast(6.dp)
                        } else {
                            2.dp
                        }
                        val onClickDay = remember(day.date, onToggleDay) {
                            { onToggleDay(day.date) }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                .then(daySelectionTopModifier(isSelected, tokens.accentMuted))
                                .clickable(onClick = onClickDay)
                                .padding(horizontal = 2.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                if (value > 0) {
                                    BarValueLabel(
                                        text = formatMetricCompact(context, value, selectedMetric)
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                }

                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(barHeight)
                                        .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                        .background(
                                            if (value > 0) {
                                                tokens.chartBarColor
                                            } else {
                                                tokens.chartTrackColor
                                            }
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            days.forEachIndexed { index, day ->
                key(day.date) {
                    val isToday = index == days.lastIndex
                    val isSelected = day.date == selectedDayDate
                    val onClickDay = remember(day.date, onToggleDay) {
                        { onToggleDay(day.date) }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                            .then(daySelectionBottomModifier(isSelected, tokens.accentMuted))
                            .clickable(onClick = onClickDay)
                            .padding(vertical = 4.dp)
                            .height(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        DayAxisLabel(day = day, isToday = isToday)
                    }
                }
            }
        }
    }
}

@Composable
private fun BarValueLabel(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurface,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun DayAxisLabel(
    day: DailyStats,
    isToday: Boolean
) {
    val colors = MaterialTheme.colorScheme
    if (isToday) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(colors.primary)
                .padding(horizontal = 3.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.stats_new_today_short),
                color = colors.onPrimary,
                fontSize = 9.5.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Text(
            text = stringResource(BlockerStatsCalculator.dayShortRes(day.date.dayOfWeek)),
            color = colors.onSurfaceVariant,
            fontSize = 10.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GroupedLegendRow(specs: List<ShortVideoLegendSpec>) {
    val colors = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        specs.forEach { spec ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PatternedBarSwatch(
                    pattern = spec.pattern,
                    modifier = Modifier.size(11.dp),
                    cornerRadius = 2.dp
                )
                Text(
                    text = stringResource(spec.labelRes),
                    color = colors.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PatternedBarSwatch(
    pattern: BarVisualPattern,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 3.dp
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    val hatchColor = tokens.chartBarSecondaryColor
    val shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius, bottomStart = 1.dp, bottomEnd = 1.dp)
    when (pattern) {
        BarVisualPattern.SOLID_BLACK -> {
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(tokens.chartBarColor)
            )
        }

        BarVisualPattern.DIAGONAL_HATCH -> {
            Canvas(
                modifier = modifier
                    .clip(shape)
                    .background(tokens.chartTrackColor.copy(alpha = 0.4f))
                    .border(1.dp, colors.outline, shape)
            ) {
                val step = 4.dp.toPx()
                val stroke = 1.2.dp.toPx()
                clipRect {
                    var x = -size.height
                    while (x < size.width + size.height) {
                        drawLine(
                            color = hatchColor,
                            start = Offset(x, size.height),
                            end = Offset(x + size.height, 0f),
                            strokeWidth = stroke
                        )
                        x += step
                    }
                }
            }
        }

        BarVisualPattern.OUTLINED_WHITE -> {
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(colors.surface)
                    .border(1.5.dp, colors.outline, shape)
            )
        }
    }
}

@Composable
private fun DayDetailBanner(
    day: DailyStats,
    isToday: Boolean,
    eligibleTargets: List<BlockTarget>,
    visibleShortVideoSpecs: List<ShortVideoLegendSpec>,
    selectedMetric: StatsMetric,
    targetFilter: BlockTarget?
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colors = MaterialTheme.colorScheme
    val dayName = if (isToday) {
        stringResource(R.string.stats_new_today_full)
    } else {
        stringResource(BlockerStatsCalculator.dayShortRes(day.date.dayOfWeek))
    }
    val dateHeader = "$dayName${String.format(Locale.ROOT, " %02d/%02d", day.date.dayOfMonth, day.date.monthValue)}"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (targetFilter == null) {
                if (selectedMetric == StatsMetric.SCROLLS) {
                    val totalValue = visibleShortVideoSpecs.sumOf { spec ->
                        day.metricsFor(spec.target).valueFor(selectedMetric)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateHeader,
                            color = colors.onSurface,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.stats_new_day_total_format,
                                formatMetricReadable(context, totalValue, selectedMetric)
                            ),
                            color = colors.onSurface,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visibleShortVideoSpecs.forEach { spec ->
                            val value = day.metricsFor(spec.target).valueFor(selectedMetric)
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    PatternedBarSwatch(
                                        pattern = spec.pattern,
                                        modifier = Modifier.size(9.dp),
                                        cornerRadius = 1.dp
                                    )
                                    Text(
                                        text = stringResource(spec.labelRes),
                                        color = colors.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatMetricReadable(context, value, selectedMetric),
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    val activeDayEntries = remember(day, eligibleTargets, selectedMetric) {
                        eligibleTargets
                            .map { target -> target to day.metricsFor(target).valueFor(selectedMetric) }
                            .filter { (_, value) -> value > 0 }
                            .sortedByDescending { (_, value) -> value }
                    }
                    val totalValue = activeDayEntries.sumOf { (_, value) -> value }
                    val visibleEntries = activeDayEntries.take(MAX_DAY_DETAIL_TARGETS)
                    val extraCount = (activeDayEntries.size - visibleEntries.size).coerceAtLeast(0)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateHeader,
                            color = colors.onSurface,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        Text(
                            text = stringResource(
                                R.string.stats_new_day_total_format,
                                formatMetricReadable(context, totalValue, selectedMetric)
                            ),
                            color = colors.onSurface,
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (visibleEntries.isEmpty()) {
                        Text(
                            text = stringResource(R.string.stats_new_day_no_activity),
                            color = colors.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 14.sp
                        )
                    } else {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            visibleEntries.forEach { (target, value) ->
                                val shortLabel = remember(target, configuration) {
                                    targetShortFilterLabel(context, target)
                                }
                                val iconCd = remember(target, configuration) {
                                    targetContentDescription(context, target)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    MonochromeTargetIcon(
                                        target = target,
                                        contentDescription = iconCd,
                                        tintForVector = colors.onSurface,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "$shortLabel: ${formatMetricReadable(context, value, selectedMetric)}",
                                        color = colors.onSurface,
                                        fontSize = 11.sp,
                                        lineHeight = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (extraCount > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.stats_new_day_more_apps_format,
                                        extraCount
                                    ),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            } else {
                val metrics = day.metricsFor(targetFilter)
                val targetLabel = remember(targetFilter, configuration) {
                    targetFilter.getDisplayName(context)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateHeader,
                        color = colors.onSurface,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    )
                    Text(
                        text = targetLabel,
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DetailMetricCell(
                        label = stringResource(R.string.stats_new_detail_blocks),
                        value = metrics.blocks.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    DetailMetricCell(
                        label = stringResource(R.string.stats_new_detail_time),
                        value = BlockerStatsCalculator.formatDurationReadable(context, metrics.timeSeconds),
                        modifier = Modifier.weight(1f)
                    )
                    if (targetFilter.supportsScrolls) {
                        DetailMetricCell(
                            label = stringResource(R.string.stats_new_detail_scrolls),
                            value = metrics.scrolls.toString(),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = colors.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = colors.onSurface,
            fontSize = 13.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppBreakdownCard(
    byTarget: Map<BlockTarget, TargetPeriodStats>,
    eligibleTargets: List<BlockTarget>,
    selectedMetric: StatsMetric,
    targetFilter: BlockTarget?
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val targetsToShow = remember(targetFilter, eligibleTargets, selectedMetric) {
                val baseTargets = if (targetFilter != null) {
                    listOf(targetFilter)
                } else {
                    eligibleTargets
                }
                if (selectedMetric == StatsMetric.SCROLLS) {
                    baseTargets.filter { it.supportsScrolls }
                } else {
                    baseTargets
                }
            }

            if (targetsToShow.isEmpty()) {
                Text(
                    text = stringResource(R.string.stats_all_targets_hidden),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }

            targetsToShow.forEachIndexed { index, target ->
                key(target.key) {
                    val stats = byTarget[target] ?: TargetPeriodStats()
                    val label = remember(target, configuration) { target.getDisplayName(context) }
                    val iconCd = remember(target, configuration) { targetContentDescription(context, target) }
                    val todayText = formatMetricReadable(context, stats.todayFor(selectedMetric), selectedMetric)
                    val weekText = formatMetricReadable(context, stats.weekFor(selectedMetric), selectedMetric)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            MonochromeTargetIcon(
                                target = target,
                                contentDescription = iconCd,
                                tintForVector = colors.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = label,
                                color = colors.onSurface,
                                fontSize = 15.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Column(
                            modifier = Modifier.widthIn(max = 140.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.stats_app_today_format, todayText),
                                color = colors.onSurface,
                                fontSize = 13.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.stats_app_week_format, weekText),
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (index < targetsToShow.lastIndex) {
                        MonochromeDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

private fun daySelectionModifier(isSelected: Boolean, accentMuted: Color, borderColor: Color): Modifier =
    if (isSelected) {
        Modifier
            .background(accentMuted.copy(alpha = 0.6f))
            .border(1.dp, borderColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
    } else {
        Modifier
    }

private fun daySelectionTopModifier(isSelected: Boolean, accentMuted: Color): Modifier =
    if (isSelected) {
        Modifier.background(accentMuted.copy(alpha = 0.6f))
    } else {
        Modifier
    }

private fun daySelectionBottomModifier(isSelected: Boolean, accentMuted: Color): Modifier =
    if (isSelected) {
        Modifier.background(accentMuted.copy(alpha = 0.6f))
    } else {
        Modifier
    }

private fun formatMetricCompact(context: Context, value: Int, metric: StatsMetric): String = when (metric) {
    StatsMetric.TIME_SECONDS -> BlockerStatsCalculator.formatDurationCompact(context, value)
    StatsMetric.BLOCKS, StatsMetric.SCROLLS -> formatCountCompact(value)
}

private fun formatCountCompact(value: Int): String {
    if (value < 1_000) return value.toString()
    if (value < 10_000) {
        val tenths = (value + 50) / 100
        return if (tenths >= 100 || tenths % 10 == 0) {
            "${tenths / 10}k"
        } else {
            "${tenths / 10}.${tenths % 10}k"
        }
    }
    return "${value / 1_000}k"
}

private fun formatMetricReadable(context: Context, value: Int, metric: StatsMetric): String = when (metric) {
    StatsMetric.TIME_SECONDS -> BlockerStatsCalculator.formatDurationReadable(context, value)
    StatsMetric.BLOCKS, StatsMetric.SCROLLS -> value.toString()
}
