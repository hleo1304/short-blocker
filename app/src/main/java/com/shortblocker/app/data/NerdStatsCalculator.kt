package com.shortblocker.app.data

import java.time.DayOfWeek
import java.util.Locale
import kotlin.math.roundToInt

data class ImpulsivityMetrics(
    val rapidRepeatBlocks: Int,
    val maxBlocksInSingleHour: Int,
    val peakHourConcentrationPercent: Double?,
    val indexScore: Int?
)

data class WeekdayWeekendStats(
    val weekdayAvgBlocks: Double,
    val weekendAvgBlocks: Double,
    val weekdayAvgTimeSeconds: Double,
    val weekendAvgTimeSeconds: Double,
    val weekdayAvgScrolls: Double,
    val weekendAvgScrolls: Double,
    val timeRatioWeekendToWeekday: Double?,
    val blocksRatioWeekendToWeekday: Double?
)

data class RollingTrendStats(
    val recentDaysCount: Int,
    val previousDaysCount: Int,
    val recentBlocks: Int,
    val previousBlocks: Int,
    val blocksDeltaPercent: Double?,
    val recentTimeSeconds: Int,
    val previousTimeSeconds: Int,
    val timeDeltaPercent: Double?,
    val recentScrolls: Int,
    val previousScrolls: Int,
    val scrollsDeltaPercent: Double?
)

data class TargetShareEntry(
    val target: BlockTarget,
    val timeSeconds: Int,
    val sharePercent: Double,
    val blocks: Int,
    val scrolls: Int
)

data class UsageTransferInsight(
    val sourceShortVideoTarget: BlockTarget?,
    val substituteTarget: BlockTarget,
    val highBlockDaysAvgSeconds: Double,
    val lowBlockDaysAvgSeconds: Double,
    val liftRatio: Double?
)

data class NerdStatsReport(
    val generatedAtIso: String,
    val hasHourlyData: Boolean,
    val hasAnyData: Boolean,
    val totalWeekBlocks: Int,
    val totalWeekTimeSeconds: Int,
    val totalWeekScrolls: Int,
    val globalHourlyByMetric: Map<StatsMetric, List<Int>>,
    val targetHourlyByMetric: Map<BlockTarget, Map<StatsMetric, List<Int>>>,
    val hourlyPeakByMetric: Map<StatsMetric, Int?>,
    val hourlyTotalsByMetric: Map<StatsMetric, Int>,
    val scrollSpeedPerMinute: Double?,
    val scrollSpeedByTarget: Map<BlockTarget, Double?>,
    val averageSessionSecondsByTarget: Map<BlockTarget, Double?>,
    val globalAverageSessionSeconds: Double?,
    val sessionCountsByTarget: Map<BlockTarget, Int>,
    val impulsivity: ImpulsivityMetrics,
    val weekdayVsWeekend: WeekdayWeekendStats,
    val rollingTrend: RollingTrendStats,
    val quotaStreakDays: Int?,
    val targetTimeShares: List<TargetShareEntry>,
    val usageTransfers: List<UsageTransferInsight>,
    val estimatedProtectedSeconds: Int,
    val estimatedSecondsPerBlockBasis: Int
)

/**
 * Pure Kotlin calculator and local exporter (JSON / Markdown) for advanced statistics.
 * Never fabricates missing data: unavailable metrics remain null or 0.
 */
object NerdStatsCalculator {

    private const val HOURS_PER_DAY = 24
    private const val DEFAULT_ESTIMATED_SECONDS_PER_BLOCK = 180
    private const val MIN_ESTIMATED_SECONDS_PER_BLOCK = 60
    private const val MAX_ESTIMATED_SECONDS_PER_BLOCK = 600
    private const val RECENT_TREND_DAYS = 3

    private val WEEKEND_DAYS = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    fun compute(
        raw: NerdStatsRawData,
        dailyLimitSchedules: Map<BlockTarget, DailyLimitSchedule> = emptyMap(),
        generatedAtIso: String = ""
    ): NerdStatsReport {
        val snapshot = raw.snapshot
        val targets = buildList {
            val seen = LinkedHashSet<BlockTarget>()
            seen.addAll(raw.targets)
            seen.addAll(snapshot.byTarget.keys)
            addAll(seen)
        }

        val globalHourly = LinkedHashMap<StatsMetric, List<Int>>(StatsMetric.entries.size)
        val hourlyTotals = LinkedHashMap<StatsMetric, Int>(StatsMetric.entries.size)
        val hourlyPeaks = LinkedHashMap<StatsMetric, Int?>(StatsMetric.entries.size)

        for (metric in StatsMetric.entries) {
            val normalized = normalizeHours(raw.globalHourlyByMetric[metric])
            globalHourly[metric] = normalized
            hourlyTotals[metric] = normalized.sum()
            hourlyPeaks[metric] = findPeakHour(normalized)
        }

        val targetHourly = LinkedHashMap<BlockTarget, Map<StatsMetric, List<Int>>>(targets.size)
        var anyTargetHourly = false
        for (target in targets) {
            val rawForTarget = raw.targetHourlyByMetric[target]
            val perMetric = LinkedHashMap<StatsMetric, List<Int>>(StatsMetric.entries.size)
            for (metric in StatsMetric.entries) {
                val normalized = if (metric == StatsMetric.SCROLLS && !target.supportsScrolls) {
                    List(HOURS_PER_DAY) { 0 }
                } else {
                    normalizeHours(rawForTarget?.get(metric))
                }
                if (normalized.any { it > 0 }) {
                    anyTargetHourly = true
                }
                perMetric[metric] = normalized
            }
            targetHourly[target] = perMetric
        }

        val hasHourlyData = raw.hasHourlyData || hourlyTotals.values.any { it > 0 } || anyTargetHourly
        val totalWeekBlocks = snapshot.weekBlocksTotal.coerceAtLeast(0)
        val totalWeekTimeSeconds = snapshot.weekTimeSecondsTotal.coerceAtLeast(0)
        val totalWeekScrolls = snapshot.weekScrollsTotal.coerceAtLeast(0)
        val hasAnyData = totalWeekBlocks > 0 || totalWeekTimeSeconds > 0 || totalWeekScrolls > 0 || hasHourlyData

        val scrollSpeedByTarget = LinkedHashMap<BlockTarget, Double?>()
        var scrollableTotalScrolls = 0L
        var scrollableTotalSeconds = 0L
        for (target in targets) {
            if (!target.supportsScrolls) continue
            val stats = snapshot.byTarget[target]
            val scrolls = (stats?.weekScrolls ?: 0).coerceAtLeast(0)
            val timeSec = (stats?.weekTimeSeconds ?: 0).coerceAtLeast(0)
            scrollableTotalScrolls += scrolls.toLong()
            scrollableTotalSeconds += timeSec.toLong()
            scrollSpeedByTarget[target] = if (scrolls > 0 && timeSec > 0) {
                scrolls.toDouble() / (timeSec.toDouble() / 60.0)
            } else {
                null
            }
        }
        val scrollSpeedPerMinute = if (scrollableTotalScrolls > 0L && scrollableTotalSeconds > 0L) {
            scrollableTotalScrolls.toDouble() / (scrollableTotalSeconds.toDouble() / 60.0)
        } else {
            null
        }

        val sessionCountsByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)
        val avgSessionByTarget = LinkedHashMap<BlockTarget, Double?>(targets.size)
        var totalSessionTime = 0L
        var totalSessionCount = 0L
        for (target in targets) {
            val count = (raw.sessionCountsByTarget[target] ?: 0).coerceAtLeast(0)
            val timeSec = (snapshot.byTarget[target]?.weekTimeSeconds ?: 0).coerceAtLeast(0)
            sessionCountsByTarget[target] = count
            if (count > 0 && timeSec > 0) {
                avgSessionByTarget[target] = timeSec.toDouble() / count.toDouble()
                totalSessionTime += timeSec.toLong()
                totalSessionCount += count.toLong()
            } else {
                avgSessionByTarget[target] = null
            }
        }
        val globalAverageSessionSeconds = if (totalSessionCount > 0L && totalSessionTime > 0L) {
            totalSessionTime.toDouble() / totalSessionCount.toDouble()
        } else {
            null
        }

        val impulsivity = computeImpulsivity(
            rapidRepeatBlocks = raw.rapidBlockCountGlobal.coerceAtLeast(0),
            totalWeekBlocks = totalWeekBlocks,
            hourlyBlocks = globalHourly.getValue(StatsMetric.BLOCKS)
        )

        val sortedDays = snapshot.last7Days.sortedBy { it.date }
        val weekdayVsWeekend = computeWeekdayVsWeekend(sortedDays, targets)
        val rollingTrend = computeRollingTrend(sortedDays, targets)
        val quotaStreakDays = computeQuotaStreak(sortedDays, dailyLimitSchedules)
        val targetTimeShares = computeTargetShares(targets, snapshot.byTarget, totalWeekTimeSeconds)
        val usageTransfers = computeUsageTransfers(sortedDays, targets)

        val basisSeconds = globalAverageSessionSeconds
            ?.roundToInt()
            ?.coerceIn(MIN_ESTIMATED_SECONDS_PER_BLOCK, MAX_ESTIMATED_SECONDS_PER_BLOCK)
            ?: DEFAULT_ESTIMATED_SECONDS_PER_BLOCK
        val estimatedProtectedSeconds = if (totalWeekBlocks == 0) {
            0
        } else {
            (totalWeekBlocks.toLong() * basisSeconds.toLong())
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()
        }

        return NerdStatsReport(
            generatedAtIso = generatedAtIso,
            hasHourlyData = hasHourlyData,
            hasAnyData = hasAnyData,
            totalWeekBlocks = totalWeekBlocks,
            totalWeekTimeSeconds = totalWeekTimeSeconds,
            totalWeekScrolls = totalWeekScrolls,
            globalHourlyByMetric = globalHourly,
            targetHourlyByMetric = targetHourly,
            hourlyPeakByMetric = hourlyPeaks,
            hourlyTotalsByMetric = hourlyTotals,
            scrollSpeedPerMinute = scrollSpeedPerMinute,
            scrollSpeedByTarget = scrollSpeedByTarget,
            averageSessionSecondsByTarget = avgSessionByTarget,
            globalAverageSessionSeconds = globalAverageSessionSeconds,
            sessionCountsByTarget = sessionCountsByTarget,
            impulsivity = impulsivity,
            weekdayVsWeekend = weekdayVsWeekend,
            rollingTrend = rollingTrend,
            quotaStreakDays = quotaStreakDays,
            targetTimeShares = targetTimeShares,
            usageTransfers = usageTransfers,
            estimatedProtectedSeconds = estimatedProtectedSeconds,
            estimatedSecondsPerBlockBasis = basisSeconds
        )
    }

    private fun computeImpulsivity(
        rapidRepeatBlocks: Int,
        totalWeekBlocks: Int,
        hourlyBlocks: List<Int>
    ): ImpulsivityMetrics {
        val totalHourlyBlocks = hourlyBlocks.sum()
        val maxBlocksInHour = hourlyBlocks.maxOrNull() ?: 0
        val peakConcentration = if (totalHourlyBlocks > 0) {
            maxBlocksInHour.toDouble() * 100.0 / totalHourlyBlocks.toDouble()
        } else {
            null
        }
        val denominator = maxOf(totalWeekBlocks, totalHourlyBlocks)
        val indexScore = if (denominator <= 0) {
            null
        } else {
            val rapidComponent = (rapidRepeatBlocks.toDouble() / denominator.toDouble())
                .coerceIn(0.0, 1.0) * 45.0
            val concentrationComponent = ((peakConcentration ?: 0.0) / 100.0)
                .coerceIn(0.0, 1.0) * 30.0
            val activeHours = hourlyBlocks.count { it > 0 }
            val avgPerActiveHour = if (activeHours > 0) {
                totalHourlyBlocks.toDouble() / activeHours.toDouble()
            } else {
                0.0
            }
            val burstComponent = (avgPerActiveHour / 6.0).coerceIn(0.0, 1.0) * 25.0
            (rapidComponent + concentrationComponent + burstComponent)
                .roundToInt()
                .coerceIn(0, 100)
        }
        return ImpulsivityMetrics(
            rapidRepeatBlocks = rapidRepeatBlocks,
            maxBlocksInSingleHour = maxBlocksInHour,
            peakHourConcentrationPercent = peakConcentration,
            indexScore = indexScore
        )
    }

    private fun computeWeekdayVsWeekend(
        days: List<DailyStats>,
        targets: List<BlockTarget>
    ): WeekdayWeekendStats {
        val weekdays = days.filter { it.date.dayOfWeek !in WEEKEND_DAYS }
        val weekend = days.filter { it.date.dayOfWeek in WEEKEND_DAYS }

        fun avgFor(group: List<DailyStats>, metric: StatsMetric): Double {
            if (group.isEmpty()) return 0.0
            return group.sumOf { day -> day.totalFor(metric, targets).toLong() }.toDouble() / group.size.toDouble()
        }

        val weekdayAvgBlocks = avgFor(weekdays, StatsMetric.BLOCKS)
        val weekendAvgBlocks = avgFor(weekend, StatsMetric.BLOCKS)
        val weekdayAvgTime = avgFor(weekdays, StatsMetric.TIME_SECONDS)
        val weekendAvgTime = avgFor(weekend, StatsMetric.TIME_SECONDS)
        val weekdayAvgScrolls = avgFor(weekdays, StatsMetric.SCROLLS)
        val weekendAvgScrolls = avgFor(weekend, StatsMetric.SCROLLS)

        val timeRatio = if (weekdayAvgTime > 0.0 && weekend.isNotEmpty()) {
            weekendAvgTime / weekdayAvgTime
        } else {
            null
        }
        val blocksRatio = if (weekdayAvgBlocks > 0.0 && weekend.isNotEmpty()) {
            weekendAvgBlocks / weekdayAvgBlocks
        } else {
            null
        }

        return WeekdayWeekendStats(
            weekdayAvgBlocks = weekdayAvgBlocks,
            weekendAvgBlocks = weekendAvgBlocks,
            weekdayAvgTimeSeconds = weekdayAvgTime,
            weekendAvgTimeSeconds = weekendAvgTime,
            weekdayAvgScrolls = weekdayAvgScrolls,
            weekendAvgScrolls = weekendAvgScrolls,
            timeRatioWeekendToWeekday = timeRatio,
            blocksRatioWeekendToWeekday = blocksRatio
        )
    }

    /**
     * Compares the last 3 days against the preceding days in the 7-day window.
     * Delta percentages normalize by day count so a flat daily pace reports 0.0%.
     */
    private fun computeRollingTrend(
        sortedDays: List<DailyStats>,
        targets: List<BlockTarget>
    ): RollingTrendStats {
        val recentCount = minOf(RECENT_TREND_DAYS, sortedDays.size)
        val recent = sortedDays.takeLast(recentCount)
        val previous = sortedDays.dropLast(recentCount)

        fun sumFor(group: List<DailyStats>, metric: StatsMetric): Int =
            group.sumOf { day -> day.totalFor(metric, targets).toLong() }
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()

        fun deltaPercent(recentSum: Int, recentDays: Int, prevSum: Int, prevDays: Int): Double? {
            if (recentDays <= 0 || prevDays <= 0 || prevSum <= 0) return null
            val recentAvg = recentSum.toDouble() / recentDays.toDouble()
            val prevAvg = prevSum.toDouble() / prevDays.toDouble()
            return ((recentAvg - prevAvg) / prevAvg) * 100.0
        }

        val recentBlocks = sumFor(recent, StatsMetric.BLOCKS)
        val prevBlocks = sumFor(previous, StatsMetric.BLOCKS)
        val recentTime = sumFor(recent, StatsMetric.TIME_SECONDS)
        val prevTime = sumFor(previous, StatsMetric.TIME_SECONDS)
        val recentScrolls = sumFor(recent, StatsMetric.SCROLLS)
        val prevScrolls = sumFor(previous, StatsMetric.SCROLLS)

        return RollingTrendStats(
            recentDaysCount = recent.size,
            previousDaysCount = previous.size,
            recentBlocks = recentBlocks,
            previousBlocks = prevBlocks,
            blocksDeltaPercent = deltaPercent(recentBlocks, recent.size, prevBlocks, previous.size),
            recentTimeSeconds = recentTime,
            previousTimeSeconds = prevTime,
            timeDeltaPercent = deltaPercent(recentTime, recent.size, prevTime, previous.size),
            recentScrolls = recentScrolls,
            previousScrolls = prevScrolls,
            scrollsDeltaPercent = deltaPercent(recentScrolls, recent.size, prevScrolls, previous.size)
        )
    }

    private fun computeQuotaStreak(
        sortedDays: List<DailyStats>,
        dailyLimitSchedules: Map<BlockTarget, DailyLimitSchedule>
    ): Int? {
        val activeSchedules = dailyLimitSchedules.filterValues { it.hasAnyLimit }
        if (activeSchedules.isEmpty()) return null

        var streak = 0
        for (day in sortedDays.asReversed()) {
            var anyLimitApplied = false
            var violated = false
            for ((target, schedule) in activeSchedules) {
                val limitMinutes = schedule.minutesFor(day.date.dayOfWeek)
                if (limitMinutes > 0) {
                    anyLimitApplied = true
                    val usedSeconds = day.metricsFor(target).timeSeconds
                    if (usedSeconds.toLong() > limitMinutes.toLong() * 60L) {
                        violated = true
                        break
                    }
                }
            }
            if (violated) break
            if (anyLimitApplied) {
                streak += 1
            }
        }
        return streak
    }

    private fun computeTargetShares(
        targets: List<BlockTarget>,
        byTarget: Map<BlockTarget, TargetPeriodStats>,
        totalWeekTimeSeconds: Int
    ): List<TargetShareEntry> {
        val total = targets.sumOf { (byTarget[it]?.weekTimeSeconds ?: 0).coerceAtLeast(0).toLong() }
            .coerceAtLeast(totalWeekTimeSeconds.toLong())
        return targets.mapNotNull { target ->
            val stats = byTarget[target] ?: return@mapNotNull null
            val timeSec = stats.weekTimeSeconds.coerceAtLeast(0)
            val blocks = stats.weekBlocks.coerceAtLeast(0)
            val scrolls = if (target.supportsScrolls) stats.weekScrolls.coerceAtLeast(0) else 0
            if (timeSec == 0 && blocks == 0 && scrolls == 0) return@mapNotNull null
            val share = if (total > 0L) timeSec.toDouble() * 100.0 / total.toDouble() else 0.0
            TargetShareEntry(
                target = target,
                timeSeconds = timeSec,
                sharePercent = share,
                blocks = blocks,
                scrolls = scrolls
            )
        }.sortedWith(
            compareByDescending<TargetShareEntry> { it.timeSeconds }
                .thenByDescending { it.blocks }
                .thenBy { it.target }
        )
    }

    private fun computeUsageTransfers(
        days: List<DailyStats>,
        targets: List<BlockTarget>
    ): List<UsageTransferInsight> {
        val activeDays = days.filter { day ->
            day.totalFor(StatsMetric.BLOCKS, targets) > 0 ||
                day.totalFor(StatsMetric.TIME_SECONDS, targets) > 0
        }
        if (activeDays.size < 2) return emptyList()

        val shortTargets = BlockTarget.scrollCapableTargets
        val dayShortBlocks = activeDays.map { day ->
            day to shortTargets.sumOf { day.metricsFor(it).blocks }
        }
        if (dayShortBlocks.none { it.second > 0 }) return emptyList()

        val averageShortBlocks = dayShortBlocks.map { it.second }.average()
        val highDays = dayShortBlocks.filter { it.second > averageShortBlocks }.map { it.first }
        val lowDays = dayShortBlocks.filter { it.second <= averageShortBlocks }.map { it.first }
        if (highDays.isEmpty() || lowDays.isEmpty()) return emptyList()

        val dominantSource = shortTargets
            .map { target -> target to highDays.sumOf { it.metricsFor(target).blocks } }
            .filter { it.second > 0 }
            .maxByOrNull { it.second }
            ?.first

        val candidates = targets.filter { !it.supportsScrolls }
        val insights = ArrayList<UsageTransferInsight>()
        for (candidate in candidates) {
            val highAvg = highDays.map { it.metricsFor(candidate).timeSeconds }.average()
            val lowAvg = lowDays.map { it.metricsFor(candidate).timeSeconds }.average()
            if (highAvg > 0.0 && highAvg > lowAvg) {
                val lift = if (lowAvg > 0.0) highAvg / lowAvg else null
                insights.add(
                    UsageTransferInsight(
                        sourceShortVideoTarget = dominantSource,
                        substituteTarget = candidate,
                        highBlockDaysAvgSeconds = highAvg,
                        lowBlockDaysAvgSeconds = lowAvg,
                        liftRatio = lift
                    )
                )
            }
        }
        return insights.sortedByDescending { it.highBlockDaysAvgSeconds - it.lowBlockDaysAvgSeconds }
    }

    private fun normalizeHours(raw: List<Int>?): List<Int> {
        if (raw == null) return List(HOURS_PER_DAY) { 0 }
        return List(HOURS_PER_DAY) { hour -> (raw.getOrNull(hour) ?: 0).coerceAtLeast(0) }
    }

    private fun findPeakHour(hours: List<Int>): Int? {
        var bestHour: Int? = null
        var bestValue = 0
        for (hour in hours.indices) {
            val value = hours[hour]
            if (value > bestValue) {
                bestValue = value
                bestHour = hour
            }
        }
        return bestHour
    }

    fun exportAsJson(
        report: NerdStatsReport,
        targetLabels: Map<BlockTarget, String> = emptyMap()
    ): String {
        fun labelOf(target: BlockTarget): String = targetLabels[target] ?: target.fallbackDisplayName
        val sb = StringBuilder(2048)
        sb.appendLine("{")
        sb.appendLine("  \"generatedAt\": ${jsonString(report.generatedAtIso)},")
        sb.appendLine("  \"hasHourlyData\": ${report.hasHourlyData},")
        sb.appendLine("  \"hasAnyData\": ${report.hasAnyData},")
        sb.appendLine("  \"totals7d\": {")
        sb.appendLine("    \"blocks\": ${report.totalWeekBlocks},")
        sb.appendLine("    \"timeSeconds\": ${report.totalWeekTimeSeconds},")
        sb.appendLine("    \"scrolls\": ${report.totalWeekScrolls}")
        sb.appendLine("  },")

        sb.appendLine("  \"hourly24h\": {")
        val metricEntries = StatsMetric.entries
        metricEntries.forEachIndexed { idx, metric ->
            val values = report.globalHourlyByMetric[metric] ?: List(HOURS_PER_DAY) { 0 }
            val peak = report.hourlyPeakByMetric[metric]
            val total = report.hourlyTotalsByMetric[metric] ?: 0
            val comma = if (idx < metricEntries.lastIndex) "," else ""
            sb.appendLine("    \"${metric.name.lowercase(Locale.ROOT)}\": {")
            sb.appendLine("      \"total\": $total,")
            sb.appendLine("      \"peakHour\": ${peak?.toString() ?: "null"},")
            sb.appendLine("      \"hours\": [${values.joinToString(", ")}]")
            sb.appendLine("    }$comma")
        }
        sb.appendLine("  },")

        sb.appendLine("  \"scrollSpeed\": {")
        sb.appendLine("    \"globalPerMinute\": ${jsonDouble(report.scrollSpeedPerMinute)},")
        sb.appendLine("    \"byTarget\": {")
        val speedEntries = report.scrollSpeedByTarget.entries.toList()
        speedEntries.forEachIndexed { idx, (target, value) ->
            val comma = if (idx < speedEntries.lastIndex) "," else ""
            sb.appendLine("      ${jsonString(target.key)}: ${jsonDouble(value)}$comma")
        }
        sb.appendLine("    }")
        sb.appendLine("  },")

        sb.appendLine("  \"averageSessionSeconds\": {")
        sb.appendLine("    \"global\": ${jsonDouble(report.globalAverageSessionSeconds)},")
        sb.appendLine("    \"byTarget\": {")
        val sessionEntries = report.averageSessionSecondsByTarget.entries.toList()
        sessionEntries.forEachIndexed { idx, (target, value) ->
            val comma = if (idx < sessionEntries.lastIndex) "," else ""
            sb.appendLine("      ${jsonString(target.key)}: ${jsonDouble(value)}$comma")
        }
        sb.appendLine("    }")
        sb.appendLine("  },")

        sb.appendLine("  \"impulsivity\": {")
        sb.appendLine("    \"indexScore\": ${report.impulsivity.indexScore?.toString() ?: "null"},")
        sb.appendLine("    \"rapidRepeatBlocks\": ${report.impulsivity.rapidRepeatBlocks},")
        sb.appendLine("    \"maxBlocksInSingleHour\": ${report.impulsivity.maxBlocksInSingleHour},")
        sb.appendLine("    \"peakHourConcentrationPercent\": ${jsonDouble(report.impulsivity.peakHourConcentrationPercent)}")
        sb.appendLine("  },")

        val ww = report.weekdayVsWeekend
        sb.appendLine("  \"weekdayVsWeekend\": {")
        sb.appendLine("    \"weekdayAvgBlocks\": ${jsonDouble(ww.weekdayAvgBlocks)},")
        sb.appendLine("    \"weekendAvgBlocks\": ${jsonDouble(ww.weekendAvgBlocks)},")
        sb.appendLine("    \"weekdayAvgTimeSeconds\": ${jsonDouble(ww.weekdayAvgTimeSeconds)},")
        sb.appendLine("    \"weekendAvgTimeSeconds\": ${jsonDouble(ww.weekendAvgTimeSeconds)},")
        sb.appendLine("    \"weekdayAvgScrolls\": ${jsonDouble(ww.weekdayAvgScrolls)},")
        sb.appendLine("    \"weekendAvgScrolls\": ${jsonDouble(ww.weekendAvgScrolls)},")
        sb.appendLine("    \"timeRatioWeekendToWeekday\": ${jsonDouble(ww.timeRatioWeekendToWeekday)},")
        sb.appendLine("    \"blocksRatioWeekendToWeekday\": ${jsonDouble(ww.blocksRatioWeekendToWeekday)}")
        sb.appendLine("  },")

        val tr = report.rollingTrend
        sb.appendLine("  \"rollingTrend\": {")
        sb.appendLine("    \"recentDaysCount\": ${tr.recentDaysCount},")
        sb.appendLine("    \"previousDaysCount\": ${tr.previousDaysCount},")
        sb.appendLine("    \"recentBlocks\": ${tr.recentBlocks},")
        sb.appendLine("    \"previousBlocks\": ${tr.previousBlocks},")
        sb.appendLine("    \"blocksDeltaPercent\": ${jsonDouble(tr.blocksDeltaPercent)},")
        sb.appendLine("    \"recentTimeSeconds\": ${tr.recentTimeSeconds},")
        sb.appendLine("    \"previousTimeSeconds\": ${tr.previousTimeSeconds},")
        sb.appendLine("    \"timeDeltaPercent\": ${jsonDouble(tr.timeDeltaPercent)},")
        sb.appendLine("    \"recentScrolls\": ${tr.recentScrolls},")
        sb.appendLine("    \"previousScrolls\": ${tr.previousScrolls},")
        sb.appendLine("    \"scrollsDeltaPercent\": ${jsonDouble(tr.scrollsDeltaPercent)}")
        sb.appendLine("  },")

        sb.appendLine("  \"quotaStreakDays\": ${report.quotaStreakDays?.toString() ?: "null"},")
        sb.appendLine("  \"estimatedProtectedSeconds\": ${report.estimatedProtectedSeconds},")
        sb.appendLine("  \"estimatedSecondsPerBlockBasis\": ${report.estimatedSecondsPerBlockBasis},")

        sb.appendLine("  \"targetTimeShares\": [")
        report.targetTimeShares.forEachIndexed { idx, entry ->
            val comma = if (idx < report.targetTimeShares.lastIndex) "," else ""
            sb.appendLine("    {")
            sb.appendLine("      \"targetKey\": ${jsonString(entry.target.key)},")
            sb.appendLine("      \"label\": ${jsonString(labelOf(entry.target))},")
            sb.appendLine("      \"timeSeconds\": ${entry.timeSeconds},")
            sb.appendLine("      \"sharePercent\": ${jsonDouble(entry.sharePercent)},")
            sb.appendLine("      \"blocks\": ${entry.blocks},")
            sb.appendLine("      \"scrolls\": ${entry.scrolls}")
            sb.appendLine("    }$comma")
        }
        sb.appendLine("  ],")

        sb.appendLine("  \"usageTransfers\": [")
        report.usageTransfers.forEachIndexed { idx, item ->
            val comma = if (idx < report.usageTransfers.lastIndex) "," else ""
            sb.appendLine("    {")
            sb.appendLine("      \"sourceTargetKey\": ${item.sourceShortVideoTarget?.key?.let(::jsonString) ?: "null"},")
            sb.appendLine("      \"substituteTargetKey\": ${jsonString(item.substituteTarget.key)},")
            sb.appendLine("      \"substituteLabel\": ${jsonString(labelOf(item.substituteTarget))},")
            sb.appendLine("      \"highBlockDaysAvgSeconds\": ${jsonDouble(item.highBlockDaysAvgSeconds)},")
            sb.appendLine("      \"lowBlockDaysAvgSeconds\": ${jsonDouble(item.lowBlockDaysAvgSeconds)},")
            sb.appendLine("      \"liftRatio\": ${jsonDouble(item.liftRatio)}")
            sb.appendLine("    }$comma")
        }
        sb.appendLine("  ]")
        sb.append("}")
        return sb.toString()
    }

    fun exportAsMarkdown(
        report: NerdStatsReport,
        targetLabels: Map<BlockTarget, String> = emptyMap()
    ): String {
        fun labelOf(target: BlockTarget): String = targetLabels[target] ?: target.fallbackDisplayName
        fun fmtDouble(value: Double?, suffix: String = ""): String =
            if (value == null) "-" else String.format(Locale.ROOT, "%.1f%s", value, suffix)
        fun fmtPercentDelta(value: Double?): String = when {
            value == null -> "-"
            value >= 0.0 -> String.format(Locale.ROOT, "+%.1f%%", value)
            else -> String.format(Locale.ROOT, "%.1f%%", value)
        }
        fun fmtPeak(hour: Int?): String =
            if (hour == null) "-" else String.format(Locale.ROOT, "%02dh-%02dh", hour, (hour + 1) % 24)

        val sb = StringBuilder(2048)
        sb.appendLine("# Short Blocker - Stats for nerds")
        if (report.generatedAtIso.isNotBlank()) {
            sb.appendLine("Generated at: ${report.generatedAtIso}")
        }
        sb.appendLine()
        sb.appendLine("## 7-Day Totals")
        sb.appendLine("- Blocks: ${report.totalWeekBlocks}")
        sb.appendLine("- Time: ${BlockerStatsCalculator.formatDurationReadable(report.totalWeekTimeSeconds)} (${report.totalWeekTimeSeconds}s)")
        sb.appendLine("- Scrolls: ${report.totalWeekScrolls}")
        sb.appendLine("- Estimated protected time: ${BlockerStatsCalculator.formatDurationReadable(report.estimatedProtectedSeconds)} (basis: ${report.estimatedSecondsPerBlockBasis}s/block)")
        sb.appendLine()

        sb.appendLine("## 24h Hourly Summary")
        if (!report.hasHourlyData) {
            sb.appendLine("- Collecting hourly data.")
        } else {
            sb.appendLine("| Metric | Total | Peak hour |")
            sb.appendLine("| :--- | ---: | :--- |")
            for (metric in StatsMetric.entries) {
                sb.appendLine(
                    "| ${metric.name} | ${report.hourlyTotalsByMetric[metric] ?: 0} | ${fmtPeak(report.hourlyPeakByMetric[metric])} |"
                )
            }
        }
        sb.appendLine()

        sb.appendLine("## Advanced Metrics")
        sb.appendLine("- Scroll speed (global): ${fmtDouble(report.scrollSpeedPerMinute, " scrolls/min")}")
        sb.appendLine("- Average session (global): ${report.globalAverageSessionSeconds?.let { BlockerStatsCalculator.formatDurationReadable(it.roundToInt()) } ?: "-"}")
        sb.appendLine("- Impulsivity index: ${report.impulsivity.indexScore?.let { "$it/100" } ?: "-"}")
        sb.appendLine("- Rapid repeat blocks (<= 5 min): ${report.impulsivity.rapidRepeatBlocks}")
        sb.appendLine("- Peak hour concentration: ${fmtDouble(report.impulsivity.peakHourConcentrationPercent, "%")}")
        sb.appendLine("- Quota streak: ${report.quotaStreakDays?.let { "$it day(s)" } ?: "No quota configured"}")
        sb.appendLine()

        val ww = report.weekdayVsWeekend
        sb.appendLine("## Weekday vs Weekend (Daily Avg)")
        sb.appendLine("| Metric | Weekday | Weekend | Ratio (WE/WD) |")
        sb.appendLine("| :--- | ---: | ---: | ---: |")
        sb.appendLine("| Blocks | ${fmtDouble(ww.weekdayAvgBlocks)} | ${fmtDouble(ww.weekendAvgBlocks)} | ${fmtDouble(ww.blocksRatioWeekendToWeekday, "x")} |")
        sb.appendLine("| Time (s) | ${fmtDouble(ww.weekdayAvgTimeSeconds)} | ${fmtDouble(ww.weekendAvgTimeSeconds)} | ${fmtDouble(ww.timeRatioWeekendToWeekday, "x")} |")
        sb.appendLine("| Scrolls | ${fmtDouble(ww.weekdayAvgScrolls)} | ${fmtDouble(ww.weekendAvgScrolls)} | - |")
        sb.appendLine()

        val tr = report.rollingTrend
        sb.appendLine("## Rolling Trend (${tr.recentDaysCount}d vs prev ${tr.previousDaysCount}d)")
        sb.appendLine("- Blocks: ${tr.recentBlocks} vs ${tr.previousBlocks} (${fmtPercentDelta(tr.blocksDeltaPercent)})")
        sb.appendLine("- Time (s): ${tr.recentTimeSeconds} vs ${tr.previousTimeSeconds} (${fmtPercentDelta(tr.timeDeltaPercent)})")
        sb.appendLine("- Scrolls: ${tr.recentScrolls} vs ${tr.previousScrolls} (${fmtPercentDelta(tr.scrollsDeltaPercent)})")
        sb.appendLine()

        sb.appendLine("## Time Share by Target")
        if (report.targetTimeShares.isEmpty()) {
            sb.appendLine("- No target activity recorded yet.")
        } else {
            sb.appendLine("| Target | Time (s) | Share | Blocks | Scrolls |")
            sb.appendLine("| :--- | ---: | ---: | ---: | ---: |")
            for (entry in report.targetTimeShares) {
                sb.appendLine(
                    "| ${labelOf(entry.target)} | ${entry.timeSeconds} | ${fmtDouble(entry.sharePercent, "%")} | ${entry.blocks} | ${entry.scrolls} |"
                )
            }
        }
        sb.appendLine()

        sb.appendLine("## Observed Usage Transfers")
        if (report.usageTransfers.isEmpty()) {
            sb.appendLine("- Not enough multi-day data or no positive transfer observed.")
        } else {
            for (item in report.usageTransfers) {
                val sourceLabel = item.sourceShortVideoTarget?.let(::labelOf) ?: "Short video"
                val liftText = item.liftRatio?.let { String.format(Locale.ROOT, "%.2fx", it) } ?: "n/a"
                sb.appendLine(
                    "- $sourceLabel -> ${labelOf(item.substituteTarget)}: ${fmtDouble(item.highBlockDaysAvgSeconds, "s")} on high-block days vs ${fmtDouble(item.lowBlockDaysAvgSeconds, "s")} on low-block days (lift: $liftText)"
                )
            }
        }
        return sb.toString().trimEnd()
    }

    private fun jsonDouble(value: Double?): String {
        if (value == null || value.isNaN() || value.isInfinite()) return "null"
        return String.format(Locale.ROOT, "%.2f", value)
    }

    private fun jsonString(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format(Locale.ROOT, "\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
