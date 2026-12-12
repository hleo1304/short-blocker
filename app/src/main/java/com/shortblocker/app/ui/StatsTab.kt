package com.shortblocker.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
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
import com.shortblocker.app.ui.theme.PureBlack
import com.shortblocker.app.ui.theme.PureWhite
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class StatsAppFilter(
    val target: BlockTarget?,
    @param:StringRes val labelRes: Int
) {
    ALL(null, R.string.stats_new_filter_all),
    INSTA(BlockTarget.INSTAGRAM_REELS, R.string.stats_new_filter_insta),
    YOUTUBE(BlockTarget.YOUTUBE_SHORTS, R.string.stats_new_filter_youtube),
    TIKTOK(BlockTarget.TIKTOK, R.string.stats_new_filter_tiktok)
}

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
        target = BlockTarget.INSTAGRAM_REELS,
        labelRes = R.string.stats_new_filter_insta,
        pattern = BarVisualPattern.SOLID_BLACK
    ),
    ShortVideoLegendSpec(
        target = BlockTarget.YOUTUBE_SHORTS,
        labelRes = R.string.stats_new_filter_youtube,
        pattern = BarVisualPattern.DIAGONAL_HATCH
    ),
    ShortVideoLegendSpec(
        target = BlockTarget.TIKTOK,
        labelRes = R.string.stats_new_filter_tiktok,
        pattern = BarVisualPattern.OUTLINED_WHITE
    )
)

@Composable
fun StatsTabContent(
    snapshot: BlockerStatsSnapshot,
    nowEpochMs: Long,
    onRequestReset: () -> Unit
) {
    var selectedMetric by remember { mutableStateOf(StatsMetric.BLOCKS) }
    var selectedFilter by remember { mutableStateOf(StatsAppFilter.ALL) }
    var selectedDayDate by remember { mutableStateOf<LocalDate?>(null) }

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
                label = stringResource(R.string.stats_blocked_today_label),
                primaryValue = snapshot.todayBlocksTotal.toString(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            StatSummaryCard(
                label = stringResource(R.string.stats_new_blocked_week_label),
                primaryValue = snapshot.weekBlocksTotal.toString(),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        NerdStatsRowCard(
            peakHourText = BlockerStatsCalculator.formatPeakHourRange(snapshot.peakHour),
            lastBlockText = BlockerStatsCalculator.formatRelativeLastBlock(
                snapshot.lastBlockedEpochMs,
                nowEpochMs
            )
        )

        SectionHeader(title = stringResource(R.string.stats_new_section_7_days))

        SevenDayActivityCard(
            days = snapshot.last7Days,
            selectedMetric = selectedMetric,
            onSelectMetric = { selectedMetric = it },
            selectedFilter = selectedFilter,
            onSelectFilter = { selectedFilter = it },
            selectedDayDate = selectedDayDate,
            onToggleDay = { date ->
                selectedDayDate = if (selectedDayDate == date) null else date
            }
        )

        SectionHeader(title = stringResource(R.string.stats_section_by_app))

        AppBreakdownCard(
            byTarget = snapshot.byTarget,
            selectedMetric = selectedMetric
        )

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TextButton(
                onClick = onRequestReset,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = PureBlack.copy(alpha = 0.6f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.stats_reset_action),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline
                )
            }
        }
    }
}

@Composable
private fun StatSummaryCard(
    label: String,
    primaryValue: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = label,
                color = PureBlack,
                fontSize = 10.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = primaryValue,
                color = PureBlack,
                fontSize = 28.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun NerdStatsRowCard(
    peakHourText: String,
    lastBlockText: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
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
                    text = stringResource(R.string.stats_peak_hour_label),
                    color = PureBlack.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = peakHourText,
                    color = PureBlack,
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
                    .background(PureBlack.copy(alpha = 0.2f))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.stats_last_block_label),
                    color = PureBlack.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = lastBlockText,
                    color = PureBlack,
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
    selectedMetric: StatsMetric,
    onSelectMetric: (StatsMetric) -> Unit,
    selectedFilter: StatsAppFilter,
    onSelectFilter: (StatsAppFilter) -> Unit,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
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
                selectedFilter = selectedFilter,
                onSelectFilter = onSelectFilter
            )

            if (days.isEmpty()) {
                Text(
                    text = stringResource(R.string.stats_new_no_data),
                    color = PureBlack.copy(alpha = 0.6f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                val targetFilter = selectedFilter.target
                if (targetFilter == null) {
                    GroupedAllAppsChart(
                        days = days,
                        selectedMetric = selectedMetric,
                        selectedDayDate = selectedDayDate,
                        onToggleDay = onToggleDay
                    )
                    GroupedLegendRow()
                } else {
                    SingleAppChart(
                        days = days,
                        target = targetFilter,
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
                                selectedMetric = selectedMetric,
                                selectedFilter = selectedFilter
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
    val metrics = listOf(
        StatsMetric.BLOCKS to R.string.stats_new_metric_blocks,
        StatsMetric.TIME_SECONDS to R.string.stats_new_metric_time,
        StatsMetric.SCROLLS to R.string.stats_new_metric_scrolls
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(9.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            metrics.forEach { (metric, labelRes) ->
                val selected = selectedMetric == metric
                Surface(
                    onClick = { onSelectMetric(metric) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(6.dp),
                    color = if (selected) PureBlack else Color.Transparent
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(labelRes),
                            color = if (selected) PureWhite else PureBlack,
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

@Composable
private fun AppFilterRow(
    selectedFilter: StatsAppFilter,
    onSelectFilter: (StatsAppFilter) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        StatsAppFilter.entries.forEach { filter ->
            val selected = selectedFilter == filter
            Surface(
                onClick = { onSelectFilter(filter) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(8.dp),
                color = if (selected) PureBlack else Color.Transparent,
                border = BorderStroke(1.dp, PureBlack)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(filter.labelRes),
                        color = if (selected) PureWhite else PureBlack,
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
    }
}

@Composable
private fun GroupedAllAppsChart(
    days: List<DailyStats>,
    selectedMetric: StatsMetric,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    val barAreaHeight = 96.dp
    val valueHeight = 22.dp
    val maxBarValue = days.maxOf { day ->
        ShortVideoChartSpecs.maxOf { spec -> day.metricsFor(spec.target).valueFor(selectedMetric) }
    }.coerceAtLeast(1)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        days.forEachIndexed { index, day ->
            val isToday = index == days.lastIndex
            val isSelected = day.date == selectedDayDate
            val dayTotal = ShortVideoChartSpecs.sumOf { spec ->
                day.metricsFor(spec.target).valueFor(selectedMetric)
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .then(daySelectionModifier(isSelected))
                    .clickable { onToggleDay(day.date) }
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
                            BarValueLabel(text = formatMetricCompact(dayTotal, selectedMetric))
                            Spacer(modifier = Modifier.height(3.dp))
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            ShortVideoChartSpecs.forEach { spec ->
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
                                            .background(PureBlack.copy(alpha = 0.18f))
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                DayAxisLabel(day = day, isToday = isToday)
            }
        }
    }
}

@Composable
private fun SingleAppChart(
    days: List<DailyStats>,
    target: BlockTarget,
    selectedMetric: StatsMetric,
    selectedDayDate: LocalDate?,
    onToggleDay: (LocalDate) -> Unit
) {
    val barAreaHeight = 96.dp
    val valueHeight = 22.dp
    val values = days.map { it.metricsFor(target).valueFor(selectedMetric) }
    val maxValue = (values.maxOrNull() ?: 0).coerceAtLeast(1)
    val avgValue = if (values.isNotEmpty()) values.sum().toFloat() / values.size.toFloat() else 0f
    val avgFraction = (avgValue / maxValue.toFloat()).coerceIn(0f, 1f)
    val lastValueFraction = ((values.lastOrNull() ?: 0).toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
    val placeAvgOnStart = (values.lastOrNull() ?: 0) > 0 && abs(lastValueFraction - avgFraction) < 0.2f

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
                    val value = values[index]
                    val isSelected = day.date == selectedDayDate
                    val barHeight = if (value > 0) {
                        (barAreaHeight * (value.toFloat() / maxValue.toFloat())).coerceAtLeast(6.dp)
                    } else {
                        2.dp
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .then(daySelectionTopModifier(isSelected))
                            .clickable { onToggleDay(day.date) }
                            .padding(horizontal = 2.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (value > 0) {
                                BarValueLabel(text = formatMetricCompact(value, selectedMetric))
                                Spacer(modifier = Modifier.height(3.dp))
                            }

                            Box(
                                modifier = Modifier
                                    .width(18.dp)
                                    .height(barHeight)
                                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                    .background(
                                        if (value > 0) {
                                            PureBlack
                                        } else {
                                            PureBlack.copy(alpha = 0.2f)
                                        }
                                    )
                            )
                        }
                    }
                }
            }

            if (avgValue > 0f) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(barAreaHeight + valueHeight)
                ) {
                    val valueHeightPx = valueHeight.toPx()
                    val barAreaPx = barAreaHeight.toPx()
                    val lineY = valueHeightPx + barAreaPx * (1f - avgFraction)
                    drawLine(
                        color = PureBlack.copy(alpha = 0.75f),
                        start = Offset(0f, lineY),
                        end = Offset(size.width, lineY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                val bottomOffset = (barAreaHeight * avgFraction).coerceAtMost(barAreaHeight - 2.dp) + 3.dp
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomOffset, start = 4.dp, end = 4.dp),
                    contentAlignment = if (placeAvgOnStart) Alignment.BottomStart else Alignment.BottomEnd
                ) {
                    Text(
                        text = stringResource(
                            R.string.stats_new_avg_format,
                            formatAverageCompact(avgValue, selectedMetric)
                        ),
                        color = PureBlack,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(PureWhite.copy(alpha = 0.92f))
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    )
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
                val isToday = index == days.lastIndex
                val isSelected = day.date == selectedDayDate

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                        .then(daySelectionBottomModifier(isSelected))
                        .clickable { onToggleDay(day.date) }
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    DayAxisLabel(day = day, isToday = isToday)
                }
            }
        }
    }
}

@Composable
private fun BarValueLabel(text: String) {
    Text(
        text = text,
        color = PureBlack,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun DayAxisLabel(
    day: DailyStats,
    isToday: Boolean
) {
    if (isToday) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(PureBlack)
                .padding(horizontal = 5.dp, vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.stats_new_today_short),
                color = PureWhite,
                fontSize = 10.sp,
                lineHeight = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false
            )
        }
    } else {
        Text(
            text = BlockerStatsCalculator.frenchDayShort(day.date.dayOfWeek),
            color = PureBlack.copy(alpha = 0.72f),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun GroupedLegendRow() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShortVideoChartSpecs.forEach { spec ->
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
                    color = PureBlack.copy(alpha = 0.8f),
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

@Composable
private fun PatternedBarSwatch(
    pattern: BarVisualPattern,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 3.dp
) {
    val shape = RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius, bottomStart = 1.dp, bottomEnd = 1.dp)
    when (pattern) {
        BarVisualPattern.SOLID_BLACK -> {
            Box(
                modifier = modifier
                    .clip(shape)
                    .background(PureBlack)
            )
        }

        BarVisualPattern.DIAGONAL_HATCH -> {
            Canvas(
                modifier = modifier
                    .clip(shape)
                    .background(PureBlack.copy(alpha = 0.08f))
                    .border(1.dp, PureBlack, shape)
            ) {
                val step = 4.dp.toPx()
                val stroke = 1.2.dp.toPx()
                clipRect {
                    var x = -size.height
                    while (x < size.width + size.height) {
                        drawLine(
                            color = PureBlack,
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
                    .background(PureWhite)
                    .border(1.5.dp, PureBlack, shape)
            )
        }
    }
}

@Composable
private fun DayDetailBanner(
    day: DailyStats,
    isToday: Boolean,
    selectedMetric: StatsMetric,
    selectedFilter: StatsAppFilter
) {
    val dateHeader = buildString {
        if (isToday) {
            append(stringResource(R.string.stats_new_today_full))
        } else {
            append(BlockerStatsCalculator.frenchDayShort(day.date.dayOfWeek))
        }
        append(String.format(Locale.ROOT, " %02d/%02d", day.date.dayOfMonth, day.date.monthValue))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = PureBlack.copy(alpha = 0.04f),
        border = BorderStroke(1.dp, PureBlack.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val targetFilter = selectedFilter.target
            if (targetFilter == null) {
                val totalValue = ShortVideoChartSpecs.sumOf { spec ->
                    day.metricsFor(spec.target).valueFor(selectedMetric)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateHeader,
                        color = PureBlack,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(
                            R.string.stats_new_day_total_format,
                            formatMetricReadable(totalValue, selectedMetric)
                        ),
                        color = PureBlack,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShortVideoChartSpecs.forEach { spec ->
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
                                    color = PureBlack.copy(alpha = 0.7f),
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatMetricReadable(value, selectedMetric),
                                color = PureBlack,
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
                val metrics = day.metricsFor(targetFilter)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dateHeader,
                        color = PureBlack,
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(selectedFilter.labelRes),
                        color = PureBlack.copy(alpha = 0.75f),
                        fontSize = 12.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold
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
                        value = BlockerStatsCalculator.formatDurationReadable(metrics.timeSeconds),
                        modifier = Modifier.weight(1f)
                    )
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

@Composable
private fun DetailMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            color = PureBlack.copy(alpha = 0.65f),
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            color = PureBlack,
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
    selectedMetric: StatsMetric
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val infos = allTargetUiInfos()

            infos.forEachIndexed { index, info ->
                val stats = byTarget[info.target] ?: TargetPeriodStats()
                val label = stringResource(info.labelRes)
                val todayText = formatMetricReadable(stats.todayFor(selectedMetric), selectedMetric)
                val weekText = formatMetricReadable(stats.weekFor(selectedMetric), selectedMetric)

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
                        Icon(
                            painter = painterResource(id = info.iconRes),
                            contentDescription = stringResource(info.contentDescRes),
                            tint = PureBlack,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = label,
                            color = PureBlack,
                            fontSize = 15.sp,
                            lineHeight = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = stringResource(
                            R.string.stats_new_app_period_format,
                            todayText,
                            weekText
                        ),
                        color = PureBlack,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (index < infos.lastIndex) {
                    MonochromeDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

private fun daySelectionModifier(isSelected: Boolean): Modifier =
    if (isSelected) {
        Modifier
            .background(PureBlack.copy(alpha = 0.06f))
            .border(1.dp, PureBlack.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
    } else {
        Modifier
    }

private fun daySelectionTopModifier(isSelected: Boolean): Modifier =
    if (isSelected) {
        Modifier.background(PureBlack.copy(alpha = 0.06f))
    } else {
        Modifier
    }

private fun daySelectionBottomModifier(isSelected: Boolean): Modifier =
    if (isSelected) {
        Modifier.background(PureBlack.copy(alpha = 0.06f))
    } else {
        Modifier
    }

private fun formatMetricCompact(value: Int, metric: StatsMetric): String = when (metric) {
    StatsMetric.TIME_SECONDS -> BlockerStatsCalculator.formatDurationCompact(value)
    StatsMetric.BLOCKS, StatsMetric.SCROLLS -> value.toString()
}

private fun formatMetricReadable(value: Int, metric: StatsMetric): String = when (metric) {
    StatsMetric.TIME_SECONDS -> BlockerStatsCalculator.formatDurationReadable(value)
    StatsMetric.BLOCKS, StatsMetric.SCROLLS -> value.toString()
}

private fun formatAverageCompact(avg: Float, metric: StatsMetric): String = when (metric) {
    StatsMetric.TIME_SECONDS -> BlockerStatsCalculator.formatDurationCompact(avg.roundToInt())
    StatsMetric.BLOCKS, StatsMetric.SCROLLS -> {
        val rounded = avg.roundToInt()
        if (avg < 10f && abs(avg - rounded) >= 0.05f) {
            String.format(Locale.ROOT, "%.1f", avg)
        } else {
            rounded.toString()
        }
    }
}
