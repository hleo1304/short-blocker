package com.shortblocker.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsCalculator
import com.shortblocker.app.data.ImpulsivityMetrics
import com.shortblocker.app.data.NerdStatsCalculator
import com.shortblocker.app.data.NerdStatsReport
import com.shortblocker.app.data.RollingTrendStats
import com.shortblocker.app.data.StatsMetric
import com.shortblocker.app.data.TargetShareEntry
import com.shortblocker.app.data.UsageTransferInsight
import com.shortblocker.app.data.WeekdayWeekendStats
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

private const val HOURS_IN_DAY = 24
private const val COPY_FEEDBACK_DURATION_MS = 3_000L

private val NerdMetricOptions = listOf(
    StatsMetric.BLOCKS to R.string.stats_new_metric_blocks,
    StatsMetric.TIME_SECONDS to R.string.stats_new_metric_time,
    StatsMetric.SCROLLS to R.string.stats_new_metric_scrolls
)

private enum class ExportFeedbackKind {
    JSON,
    MARKDOWN
}

@Composable
fun NerdStatsScreen(
    report: NerdStatsReport,
    targetLabels: Map<BlockTarget, String>,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val colorScheme = MaterialTheme.colorScheme
    val scrollState = rememberScrollState()
    var selectedMetric by remember { mutableStateOf(StatsMetric.BLOCKS) }
    var selectedHour by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(selectedMetric) {
        selectedHour = null
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colorScheme.background,
        contentColor = colorScheme.onBackground
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            NerdTopBar(onClose = onClose)

            NerdDivider()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!report.hasAnyData && !report.hasHourlyData) {
                    EmptyCollectingCard()
                }

                NerdSectionHeader(title = stringResource(R.string.nerd_section_hourly))
                HourlyDistributionCard(
                    report = report,
                    selectedMetric = selectedMetric,
                    onSelectMetric = { selectedMetric = it },
                    selectedHour = selectedHour,
                    onSelectHour = { selectedHour = if (selectedHour == it) null else it }
                )

                NerdSectionHeader(title = stringResource(R.string.nerd_section_metrics))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ScrollSpeedCard(
                        report = report,
                        targetLabels = targetLabels,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    ImpulsivityCard(
                        impulsivity = report.impulsivity,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                AverageSessionCard(
                    report = report,
                    targetLabels = targetLabels
                )

                WeekdayWeekendCard(stats = report.weekdayVsWeekend)

                RollingTrendCard(trend = report.rollingTrend)

                QuotaStreakCard(streakDays = report.quotaStreakDays)

                NerdSectionHeader(title = stringResource(R.string.nerd_section_insights))
                ProtectedTimeCard(
                    protectedSeconds = report.estimatedProtectedSeconds,
                    basisSeconds = report.estimatedSecondsPerBlockBasis
                )

                TimeShareBreakdownCard(
                    shares = report.targetTimeShares,
                    targetLabels = targetLabels
                )

                UsageTransfersCard(
                    transfers = report.usageTransfers,
                    targetLabels = targetLabels
                )

                NerdSectionHeader(title = stringResource(R.string.nerd_section_export))
                LocalExportCard(
                    report = report,
                    targetLabels = targetLabels
                )

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun NerdTopBar(onClose: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    val closeCd = stringResource(R.string.action_close)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.nerd_title),
                    color = colorScheme.onBackground,
                    fontSize = 20.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant)
                ) {
                    Text(
                        text = stringResource(R.string.nerd_badge_local),
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 0.6.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.nerd_subtitle),
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Surface(
            onClick = onClose,
            shape = RoundedCornerShape(10.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outline),
            modifier = Modifier
                .size(38.dp)
                .semantics { contentDescription = closeCd }
        ) {
            Box(contentAlignment = Alignment.Center) {
                CloseCrossIcon(
                    color = colorScheme.onSurface,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun CloseCrossIcon(
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, 0f),
            end = Offset(size.width, size.height),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(size.width, 0f),
            end = Offset(0f, size.height),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun NerdSectionHeader(title: String) {
    val colorScheme = MaterialTheme.colorScheme
    Text(
        text = title,
        color = colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.1.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
    )
}

@Composable
private fun NerdDivider() {
    val colorScheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(colorScheme.outlineVariant.copy(alpha = 0.45f))
    )
}

@Composable
private fun NerdCard(
    modifier: Modifier = Modifier,
    strongBorder: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colorScheme.surface,
        border = BorderStroke(
            width = if (strongBorder) 1.5.dp else 1.dp,
            color = if (strongBorder) colorScheme.outline else colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun EmptyCollectingCard() {
    val colorScheme = MaterialTheme.colorScheme
    NerdCard(strongBorder = true) {
        Text(
            text = stringResource(R.string.nerd_empty_title),
            color = colorScheme.onSurface,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(R.string.nerd_empty_body),
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun HourlyDistributionCard(
    report: NerdStatsReport,
    selectedMetric: StatsMetric,
    onSelectMetric: (StatsMetric) -> Unit,
    selectedHour: Int?,
    onSelectHour: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val values = remember(report, selectedMetric) {
        report.globalHourlyByMetric[selectedMetric] ?: List(HOURS_IN_DAY) { 0 }
    }
    val total = remember(report, selectedMetric) {
        report.hourlyTotalsByMetric[selectedMetric] ?: values.sum()
    }
    val peakHour = remember(report, selectedMetric) {
        report.hourlyPeakByMetric[selectedMetric]
    }
    val maxValue = remember(values) { values.maxOrNull() ?: 0 }

    NerdCard(strongBorder = true) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(9.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                NerdMetricOptions.forEach { (metric, labelRes) ->
                    val selected = selectedMetric == metric
                    Surface(
                        onClick = { onSelectMetric(metric) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(6.dp),
                        color = if (selected) colorScheme.primary else Color.Transparent
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                color = if (selected) colorScheme.onPrimary else colorScheme.onSurface,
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

        if (!report.hasHourlyData || total == 0) {
            Text(
                text = stringResource(R.string.nerd_hourly_collecting),
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 12.dp)
            )
        } else {
            val peakRange = remember(peakHour) {
                BlockerStatsCalculator.formatPeakHourRange(context, peakHour)
            }
            val totalText = remember(total, selectedMetric) {
                formatMetricValue(context, total, selectedMetric)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nerd_hourly_peak_format, peakRange),
                    color = colorScheme.onSurface,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = stringResource(R.string.nerd_hourly_total_format, totalText),
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            HourlyHistogramCanvas(
                values = values,
                maxValue = maxValue,
                peakHour = peakHour,
                selectedHour = selectedHour,
                onTapHour = onSelectHour
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("00h", "06h", "12h", "18h", "23h").forEach { tick ->
                    Text(
                        text = tick,
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            if (selectedHour != null && selectedHour in 0 until HOURS_IN_DAY) {
                val hourRange = BlockerStatsCalculator.formatPeakHourRange(context, selectedHour)
                val hourVal = formatMetricValue(context, values[selectedHour], selectedMetric)
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.nerd_hourly_selected_format, hourRange, hourVal),
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            NerdDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nerd_heatmap_label),
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.nerd_heatmap_legend),
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            HourlyHeatmapCanvas(
                values = values,
                maxValue = maxValue,
                selectedHour = selectedHour,
                onTapHour = onSelectHour
            )
        }
    }
}

@Composable
private fun HourlyHistogramCanvas(
    values: List<Int>,
    maxValue: Int,
    peakHour: Int?,
    selectedHour: Int?,
    onTapHour: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val barColor = colorScheme.onSurface.copy(alpha = 0.55f)
    val peakColor = colorScheme.primary
    val selectedColor = colorScheme.onSurface
    val baselineColor = colorScheme.outlineVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(104.dp)
            .pointerInput(values) {
                detectTapGestures { offset ->
                    val slotWidth = size.width / HOURS_IN_DAY.toFloat()
                    if (slotWidth > 0f) {
                        val hour = (offset.x / slotWidth).toInt().coerceIn(0, HOURS_IN_DAY - 1)
                        onTapHour(hour)
                    }
                }
            }
    ) {
        val safeMax = maxValue.coerceAtLeast(1).toFloat()
        val topPadding = 10.dp.toPx()
        val bottomPadding = 2.dp.toPx()
        val chartHeight = (size.height - topPadding - bottomPadding).coerceAtLeast(1f)
        val slotWidth = size.width / HOURS_IN_DAY.toFloat()
        val gap = (slotWidth * 0.24f).coerceAtLeast(1.dp.toPx())
        val barWidth = (slotWidth - gap).coerceAtLeast(2.dp.toPx())
        val baselineY = size.height - bottomPadding

        drawLine(
            color = baselineColor,
            start = Offset(0f, baselineY),
            end = Offset(size.width, baselineY),
            strokeWidth = 1.dp.toPx()
        )

        for (hour in 0 until HOURS_IN_DAY) {
            val value = values.getOrElse(hour) { 0 }
            val x = hour * slotWidth + gap / 2f
            val isPeak = peakHour == hour && value > 0
            val isSelected = selectedHour == hour

            if (value <= 0) {
                drawRect(
                    color = baselineColor.copy(alpha = 0.45f),
                    topLeft = Offset(x, baselineY - 2.dp.toPx()),
                    size = Size(barWidth, 2.dp.toPx())
                )
            } else {
                val barHeight = ((value.toFloat() / safeMax) * chartHeight).coerceAtLeast(4.dp.toPx())
                val topY = baselineY - barHeight
                val fill = when {
                    isSelected -> selectedColor
                    isPeak -> peakColor
                    else -> barColor
                }
                drawRoundRect(
                    color = fill,
                    topLeft = Offset(x, topY),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                )
                if (isPeak) {
                    drawCircle(
                        color = peakColor,
                        radius = 2.5.dp.toPx(),
                        center = Offset(x + barWidth / 2f, (topY - 5.dp.toPx()).coerceAtLeast(2.5.dp.toPx()))
                    )
                }
                if (isSelected) {
                    drawLine(
                        color = selectedColor,
                        start = Offset(x, baselineY + 1.dp.toPx()),
                        end = Offset(x + barWidth, baselineY + 1.dp.toPx()),
                        strokeWidth = 2.dp.toPx()
                    )
                }
            }
        }
    }
}

@Composable
private fun HourlyHeatmapCanvas(
    values: List<Int>,
    maxValue: Int,
    selectedHour: Int?,
    onTapHour: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val baseCellColor = colorScheme.surfaceVariant
    val activeBase = colorScheme.onSurface
    val borderColor = colorScheme.outlineVariant
    val selectedBorderColor = colorScheme.primary

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(26.dp)
            .pointerInput(values) {
                detectTapGestures { offset ->
                    val slotWidth = size.width / HOURS_IN_DAY.toFloat()
                    if (slotWidth > 0f) {
                        val hour = (offset.x / slotWidth).toInt().coerceIn(0, HOURS_IN_DAY - 1)
                        onTapHour(hour)
                    }
                }
            }
    ) {
        val safeMax = maxValue.coerceAtLeast(1).toFloat()
        val slotWidth = size.width / HOURS_IN_DAY.toFloat()
        val gap = 1.5.dp.toPx()
        val cellWidth = (slotWidth - gap).coerceAtLeast(2.dp.toPx())
        val corner = CornerRadius(2.dp.toPx(), 2.dp.toPx())

        for (hour in 0 until HOURS_IN_DAY) {
            val value = values.getOrElse(hour) { 0 }
            val x = hour * slotWidth + gap / 2f
            val isSelected = selectedHour == hour
            val topLeft = Offset(x, 1.dp.toPx())
            val cellSize = Size(cellWidth, size.height - 2.dp.toPx())

            drawRoundRect(
                color = baseCellColor,
                topLeft = topLeft,
                size = cellSize,
                cornerRadius = corner
            )

            if (value > 0) {
                val alpha = (0.14f + 0.86f * (value.toFloat() / safeMax)).coerceIn(0.14f, 1f)
                drawRoundRect(
                    color = activeBase.copy(alpha = alpha),
                    topLeft = topLeft,
                    size = cellSize,
                    cornerRadius = corner
                )
            }

            drawRoundRect(
                color = if (isSelected) selectedBorderColor else borderColor.copy(alpha = 0.55f),
                topLeft = topLeft,
                size = cellSize,
                cornerRadius = corner,
                style = Stroke(width = if (isSelected) 1.5.dp.toPx() else 0.75.dp.toPx())
            )
        }
    }
}

@Composable
private fun ScrollSpeedCard(
    report: NerdStatsReport,
    targetLabels: Map<BlockTarget, String>,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val valueText = report.scrollSpeedPerMinute?.let {
        stringResource(R.string.nerd_scroll_speed_value_format, String.format(Locale.ROOT, "%.1f", it))
    } ?: "-"

    NerdCard(modifier = modifier) {
        Text(
            text = stringResource(R.string.nerd_scroll_speed_title),
            color = colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = valueText,
            color = colorScheme.onSurface,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        val nonNullTargets = report.scrollSpeedByTarget.entries.mapNotNull { (target, speed) ->
            speed?.let { target to it }
        }
        if (nonNullTargets.isEmpty()) {
            Text(
                text = stringResource(R.string.nerd_no_data_dash),
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                nonNullTargets.forEach { (target, speed) ->
                    val label = targetLabels[target] ?: target.fallbackDisplayName
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = label,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = String.format(Locale.ROOT, "%.1f", speed),
                            color = colorScheme.onSurface,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ImpulsivityCard(
    impulsivity: ImpulsivityMetrics,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val scoreText = impulsivity.indexScore?.let { "$it/100" } ?: "-"
    val concText = impulsivity.peakHourConcentrationPercent?.let {
        String.format(Locale.ROOT, "%.0f%%", it)
    } ?: "-"

    NerdCard(modifier = modifier) {
        Text(
            text = stringResource(R.string.nerd_impulsivity_title),
            color = colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            lineHeight = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = scoreText,
            color = colorScheme.onSurface,
            fontSize = 20.sp,
            lineHeight = 24.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.nerd_impulsivity_rapid_format, impulsivity.rapidRepeatBlocks),
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 13.sp
            )
            Text(
                text = stringResource(R.string.nerd_impulsivity_peak_conc_format, concText),
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 13.sp
            )
        }
    }
}

@Composable
private fun AverageSessionCard(
    report: NerdStatsReport,
    targetLabels: Map<BlockTarget, String>
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val globalText = report.globalAverageSessionSeconds?.let {
        BlockerStatsCalculator.formatDurationReadable(context, it.roundToInt())
    } ?: "-"

    NerdCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nerd_avg_session_title),
                color = colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = globalText,
                color = colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }

        val entries = report.averageSessionSecondsByTarget.entries
            .filter { it.value != null }
            .sortedByDescending { it.value ?: 0.0 }

        if (entries.isEmpty()) {
            Text(
                text = stringResource(R.string.nerd_avg_session_empty),
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        } else {
            NerdDivider()
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                entries.forEach { (target, avgSec) ->
                    val label = targetLabels[target] ?: target.fallbackDisplayName
                    val count = report.sessionCountsByTarget[target] ?: 0
                    val durationText = BlockerStatsCalculator.formatDurationReadable(
                        context,
                        (avgSec ?: 0.0).roundToInt()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            color = colorScheme.onSurface,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.nerd_avg_session_row_format, durationText, count),
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekdayWeekendCard(stats: WeekdayWeekendStats) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val ratioText = stats.timeRatioWeekendToWeekday?.let {
        String.format(Locale.ROOT, "%.2fx", it)
    } ?: "-"

    NerdCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nerd_weekday_weekend_title),
                color = colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.nerd_weekday_weekend_ratio_format, ratioText),
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.nerd_weekday_label),
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
                MetricMiniLine(
                    label = stringResource(R.string.stats_new_metric_blocks),
                    value = String.format(Locale.ROOT, "%.1f", stats.weekdayAvgBlocks)
                )
                MetricMiniLine(
                    label = stringResource(R.string.stats_new_metric_time),
                    value = BlockerStatsCalculator.formatDurationCompact(context, stats.weekdayAvgTimeSeconds.roundToInt())
                )
                MetricMiniLine(
                    label = stringResource(R.string.stats_new_metric_scrolls),
                    value = String.format(Locale.ROOT, "%.1f", stats.weekdayAvgScrolls)
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(colorScheme.outlineVariant.copy(alpha = 0.5f))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.nerd_weekend_label),
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.5.sp
                )
                MetricMiniLine(
                    label = stringResource(R.string.stats_new_metric_blocks),
                    value = String.format(Locale.ROOT, "%.1f", stats.weekendAvgBlocks)
                )
                MetricMiniLine(
                    label = stringResource(R.string.stats_new_metric_time),
                    value = BlockerStatsCalculator.formatDurationCompact(context, stats.weekendAvgTimeSeconds.roundToInt())
                )
                MetricMiniLine(
                    label = stringResource(R.string.stats_new_metric_scrolls),
                    value = String.format(Locale.ROOT, "%.1f", stats.weekendAvgScrolls)
                )
            }
        }
    }
}

@Composable
private fun MetricMiniLine(label: String, value: String) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp
        )
        Text(
            text = value,
            color = colorScheme.onSurface,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RollingTrendCard(trend: RollingTrendStats) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    NerdCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.nerd_rolling_trend_title),
                color = colorScheme.onSurface,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(
                    R.string.nerd_rolling_trend_window_format,
                    trend.recentDaysCount,
                    trend.previousDaysCount
                ),
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TrendRow(
                label = stringResource(R.string.stats_new_metric_blocks),
                recent = trend.recentBlocks.toString(),
                previous = trend.previousBlocks.toString(),
                deltaPercent = trend.blocksDeltaPercent
            )
            TrendRow(
                label = stringResource(R.string.stats_new_metric_time),
                recent = BlockerStatsCalculator.formatDurationCompact(context, trend.recentTimeSeconds),
                previous = BlockerStatsCalculator.formatDurationCompact(context, trend.previousTimeSeconds),
                deltaPercent = trend.timeDeltaPercent
            )
            TrendRow(
                label = stringResource(R.string.stats_new_metric_scrolls),
                recent = trend.recentScrolls.toString(),
                previous = trend.previousScrolls.toString(),
                deltaPercent = trend.scrollsDeltaPercent
            )
        }
    }
}

@Composable
private fun TrendRow(
    label: String,
    recent: String,
    previous: String,
    deltaPercent: Double?
) {
    val colorScheme = MaterialTheme.colorScheme
    val deltaText = when {
        deltaPercent == null -> "-"
        deltaPercent >= 0.0 -> String.format(Locale.ROOT, "+%.1f%%", deltaPercent)
        else -> String.format(Locale.ROOT, "%.1f%%", deltaPercent)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = "$recent / $previous",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = deltaText,
            color = colorScheme.onSurface,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun QuotaStreakCard(streakDays: Int?) {
    val colorScheme = MaterialTheme.colorScheme
    val valueText = if (streakDays == null) {
        stringResource(R.string.nerd_quota_none)
    } else {
        stringResource(R.string.nerd_quota_streak_value_format, streakDays)
    }

    NerdCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.nerd_quota_streak_title),
                    color = colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.nerd_quota_streak_subtitle),
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = valueText,
                color = colorScheme.onSurface,
                fontSize = if (streakDays == null) 12.sp else 16.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun ProtectedTimeCard(
    protectedSeconds: Int,
    basisSeconds: Int
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val durationText = BlockerStatsCalculator.formatDurationReadable(context, protectedSeconds)
    val basisText = BlockerStatsCalculator.formatDurationReadable(context, basisSeconds)

    NerdCard(strongBorder = true) {
        Text(
            text = stringResource(R.string.nerd_protected_time_title),
            color = colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp
        )
        Text(
            text = durationText,
            color = colorScheme.onSurface,
            fontSize = 26.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = stringResource(R.string.nerd_protected_time_basis_format, basisText),
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun TimeShareBreakdownCard(
    shares: List<TargetShareEntry>,
    targetLabels: Map<BlockTarget, String>
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    NerdCard {
        Text(
            text = stringResource(R.string.nerd_time_share_title),
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )

        if (shares.isEmpty()) {
            Text(
                text = stringResource(R.string.nerd_time_share_empty),
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                shares.forEach { entry ->
                    val label = targetLabels[entry.target] ?: entry.target.fallbackDisplayName
                    val durationText = BlockerStatsCalculator.formatDurationCompact(context, entry.timeSeconds)
                    val pctText = String.format(Locale.ROOT, "%.1f%%", entry.sharePercent)
                    val fraction = (entry.sharePercent / 100.0).toFloat().coerceIn(0f, 1f)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                color = colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$durationText ($pctText)",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }

                        HorizontalProportionBar(fraction = fraction)
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizontalProportionBar(fraction: Float) {
    val colorScheme = MaterialTheme.colorScheme
    val trackColor = colorScheme.surfaceVariant
    val fillColor = colorScheme.onSurface
    val borderColor = colorScheme.outlineVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
    ) {
        val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner
        )
        if (fraction > 0f) {
            val fillWidth = (size.width * fraction).coerceAtLeast(4.dp.toPx()).coerceAtMost(size.width)
            drawRoundRect(
                color = fillColor,
                topLeft = Offset.Zero,
                size = Size(fillWidth, size.height),
                cornerRadius = corner
            )
        }
        drawRoundRect(
            color = borderColor.copy(alpha = 0.55f),
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
            style = Stroke(width = 0.75.dp.toPx())
        )
    }
}

@Composable
private fun UsageTransfersCard(
    transfers: List<UsageTransferInsight>,
    targetLabels: Map<BlockTarget, String>
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    NerdCard {
        Text(
            text = stringResource(R.string.nerd_transfer_title),
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )

        if (transfers.isEmpty()) {
            Text(
                text = stringResource(R.string.nerd_transfer_empty),
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                transfers.forEach { item ->
                    val sourceLabel = item.sourceShortVideoTarget?.let {
                        targetLabels[it] ?: it.fallbackDisplayName
                    } ?: stringResource(R.string.nerd_transfer_source_generic)
                    val subLabel = targetLabels[item.substituteTarget]
                        ?: item.substituteTarget.fallbackDisplayName
                    val highText = BlockerStatsCalculator.formatDurationCompact(
                        context,
                        item.highBlockDaysAvgSeconds.roundToInt()
                    )
                    val lowText = BlockerStatsCalculator.formatDurationCompact(
                        context,
                        item.lowBlockDaysAvgSeconds.roundToInt()
                    )
                    val liftText = item.liftRatio?.let {
                        String.format(Locale.ROOT, "%.2fx", it)
                    } ?: "-"

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "$sourceLabel -> $subLabel",
                                color = colorScheme.onSurface,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = stringResource(
                                    R.string.nerd_transfer_row_format,
                                    highText,
                                    lowText,
                                    liftText
                                ),
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalExportCard(
    report: NerdStatsReport,
    targetLabels: Map<BlockTarget, String>
) {
    val colorScheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    var copiedFeedback by remember { mutableStateOf<ExportFeedbackKind?>(null) }

    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback != null) {
            delay(COPY_FEEDBACK_DURATION_MS)
            copiedFeedback = null
        }
    }

    NerdCard {
        Text(
            text = stringResource(R.string.nerd_export_privacy_note),
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = {
                    val json = NerdStatsCalculator.exportAsJson(report, targetLabels)
                    copyToClipboard(context, "short_blocker_stats_json", json)
                    copiedFeedback = ExportFeedbackKind.JSON
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.surface,
                border = BorderStroke(1.5.dp, colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.nerd_export_json),
                        color = colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = {
                    val markdown = NerdStatsCalculator.exportAsMarkdown(report, targetLabels)
                    copyToClipboard(context, "short_blocker_stats_markdown", markdown)
                    copiedFeedback = ExportFeedbackKind.MARKDOWN
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                color = colorScheme.surface,
                border = BorderStroke(1.5.dp, colorScheme.outline)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.nerd_export_markdown),
                        color = colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        val currentFeedback = copiedFeedback
        if (currentFeedback != null) {
            val feedbackRes = when (currentFeedback) {
                ExportFeedbackKind.JSON -> R.string.nerd_export_copied_json
                ExportFeedbackKind.MARKDOWN -> R.string.nerd_export_copied_markdown
            }
            Text(
                text = stringResource(feedbackRes),
                color = colorScheme.onSurface,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun formatMetricValue(context: Context, value: Int, metric: StatsMetric): String = when (metric) {
    StatsMetric.BLOCKS, StatsMetric.SCROLLS -> value.toString()
    StatsMetric.TIME_SECONDS -> BlockerStatsCalculator.formatDurationReadable(context, value)
}
