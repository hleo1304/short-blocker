package com.shortblocker.app.data

import java.time.DayOfWeek
import java.time.LocalDate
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
) {
    val recentAvgBlocksPerDay: Double
        get() = if (recentDaysCount > 0) recentBlocks.toDouble() / recentDaysCount.toDouble() else 0.0

    val previousAvgBlocksPerDay: Double
        get() = if (previousDaysCount > 0) previousBlocks.toDouble() / previousDaysCount.toDouble() else 0.0

    val recentAvgTimeSecondsPerDay: Double
        get() = if (recentDaysCount > 0) recentTimeSeconds.toDouble() / recentDaysCount.toDouble() else 0.0

    val previousAvgTimeSecondsPerDay: Double
        get() = if (previousDaysCount > 0) previousTimeSeconds.toDouble() / previousDaysCount.toDouble() else 0.0

    val recentAvgScrollsPerDay: Double
        get() = if (recentDaysCount > 0) recentScrolls.toDouble() / recentDaysCount.toDouble() else 0.0

    val previousAvgScrollsPerDay: Double
        get() = if (previousDaysCount > 0) previousScrolls.toDouble() / previousDaysCount.toDouble() else 0.0
}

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
    val protectionStreak: ProtectionStreakStatus = ProtectionStreakStatus(),
    val targetTimeShares: List<TargetShareEntry>,
    val usageTransfers: List<UsageTransferInsight>,
    val estimatedProtectedSeconds: Int,
    val estimatedSecondsPerBlockBasis: Int
)

/**
 * Pure Kotlin calculator for advanced local statistics.
 * Never fabricates missing data: unavailable metrics remain null or 0.
 */
object NerdStatsCalculator {

    const val QUOTA_FLUSH_TOLERANCE_SECONDS = 10

    private const val HOURS_PER_DAY = 24
    private const val DEFAULT_ESTIMATED_MINUTES_PER_BLOCK = 3
    private const val MIN_ESTIMATED_MINUTES_PER_BLOCK = 1
    private const val MAX_ESTIMATED_MINUTES_PER_BLOCK = 10
    private const val RECENT_TREND_DAYS = 3

    private const val MIN_TRANSFER_ACTIVE_DAYS = 4
    private const val MIN_TRANSFER_GROUP_DAYS = 2
    private const val MIN_TRANSFER_SHORT_BLOCKS = 5
    private const val MIN_TRANSFER_HIGH_AVG_SECONDS = 180.0
    private const val MIN_TRANSFER_DELTA_SECONDS = 120.0
    private const val MIN_TRANSFER_LIFT_RATIO = 1.25
    private const val MIN_TRANSFER_ZERO_BASE_HIGH_AVG_SECONDS = 300.0

    private val WEEKEND_DAYS = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

    fun compute(
        raw: NerdStatsRawData,
        dailyLimitSchedules: Map<BlockTarget, DailyLimitSchedule> = emptyMap(),
        generatedAtIso: String = "",
        quotaConfiguredDates: Map<BlockTarget, LocalDate> = emptyMap()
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
        val quotaHistorySorted = (if (raw.quotaHistoryDays.isNotEmpty()) raw.quotaHistoryDays else snapshot.last7Days)
            .sortedBy { it.date }
        val earliestActiveDay = quotaHistorySorted.firstOrNull { day ->
            day.totalFor(StatsMetric.BLOCKS, targets) > 0 ||
                day.totalFor(StatsMetric.TIME_SECONDS, targets) > 0 ||
                day.totalFor(StatsMetric.SCROLLS, targets) > 0
        }?.date
        val effectiveTrackingStart = raw.trackingStartDate ?: earliestActiveDay ?: raw.today
        val weekdayVsWeekend = computeWeekdayVsWeekend(sortedDays, targets)
        val rollingTrend = computeRollingTrend(sortedDays, targets)
        val quotaStreakDays = computeQuotaStreak(
            sortedDays = quotaHistorySorted,
            dailyLimitSchedules = dailyLimitSchedules,
            today = raw.today,
            trackingStartDate = effectiveTrackingStart,
            quotaConfiguredDates = quotaConfiguredDates
        )
        val targetTimeShares = computeTargetShares(targets, snapshot.byTarget, totalWeekTimeSeconds)
        val usageTransfers = computeUsageTransfers(sortedDays, targets)

        val basisMinutes = globalAverageSessionSeconds
            ?.let { (it / 60.0).roundToInt() }
            ?.coerceIn(MIN_ESTIMATED_MINUTES_PER_BLOCK, MAX_ESTIMATED_MINUTES_PER_BLOCK)
            ?: DEFAULT_ESTIMATED_MINUTES_PER_BLOCK
        val basisSeconds = basisMinutes * 60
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
            protectionStreak = raw.protectionStreak,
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

    /**
     * Counts consecutive completed days (strictly before [today]) where every active daily limit
     * was respected within [toleranceSeconds] (absorbing 5s watchdog flush overshoot).
     * - Excludes [today] while still in progress so the user is not credited before midnight,
     *   except if [today] has already violated an active limit (which immediately breaks the streak to 0).
     * - Supports arbitrary multi-week history without a 7-day cap.
     */
    fun computeQuotaStreak(
        sortedDays: List<DailyStats>,
        dailyLimitSchedules: Map<BlockTarget, DailyLimitSchedule>,
        today: LocalDate? = sortedDays.lastOrNull()?.date,
        trackingStartDate: LocalDate? = null,
        toleranceSeconds: Int = QUOTA_FLUSH_TOLERANCE_SECONDS,
        quotaConfiguredDates: Map<BlockTarget, LocalDate> = emptyMap()
    ): Int? {
        val activeSchedules = dailyLimitSchedules.filterValues { it.hasAnyLimit }
        if (activeSchedules.isEmpty()) return null
        val safeTolerance = toleranceSeconds.coerceAtLeast(0).toLong()

        fun isDayViolated(day: DailyStats): Pair<Boolean, Boolean> {
            var anyLimitApplied = false
            for ((target, schedule) in activeSchedules) {
                val configuredSince = quotaConfiguredDates[target]
                if (configuredSince != null && day.date.isBefore(configuredSince)) continue
                val limitMinutes = schedule.minutesFor(day.date.dayOfWeek)
                if (limitMinutes > 0) {
                    anyLimitApplied = true
                    val usedSeconds = day.metricsFor(target).timeSeconds.coerceAtLeast(0).toLong()
                    val maxAllowedSeconds = limitMinutes.toLong() * 60L + safeTolerance
                    if (usedSeconds > maxAllowedSeconds) {
                        return true to true
                    }
                }
            }
            return anyLimitApplied to false
        }

        if (today != null) {
            val todayEntry = sortedDays.firstOrNull { it.date == today }
            if (todayEntry != null) {
                val (_, violatedToday) = isDayViolated(todayEntry)
                if (violatedToday) return 0
            }
        }

        var streak = 0
        for (day in sortedDays.asReversed()) {
            if (today != null && !day.date.isBefore(today)) continue
            if (trackingStartDate != null && day.date.isBefore(trackingStartDate)) break
            val (anyLimitApplied, violated) = isDayViolated(day)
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
        if (activeDays.size < MIN_TRANSFER_ACTIVE_DAYS) return emptyList()

        val shortTargets = BlockTarget.scrollCapableTargets
        val dayShortBlocks = activeDays.map { day ->
            day to shortTargets.sumOf { day.metricsFor(it).blocks }
        }
        val totalShortBlocks = dayShortBlocks.sumOf { it.second }
        if (totalShortBlocks < MIN_TRANSFER_SHORT_BLOCKS) return emptyList()

        val averageShortBlocks = dayShortBlocks.map { it.second }.average()
        val highDays = dayShortBlocks.filter { it.second > averageShortBlocks }.map { it.first }
        val lowDays = dayShortBlocks.filter { it.second <= averageShortBlocks }.map { it.first }
        if (highDays.size < MIN_TRANSFER_GROUP_DAYS || lowDays.size < MIN_TRANSFER_GROUP_DAYS) {
            return emptyList()
        }

        val highDayBlocksBySource = shortTargets
            .map { target -> target to highDays.sumOf { it.metricsFor(target).blocks } }
            .filter { it.second > 0 }
        val totalHighShortBlocks = highDayBlocksBySource.sumOf { it.second }
        val dominantSource = highDayBlocksBySource
            .maxByOrNull { it.second }
            ?.takeIf { (_, count) -> totalHighShortBlocks > 0 && count * 2 >= totalHighShortBlocks }
            ?.first

        val candidates = targets.filter { !it.supportsScrolls }
        val insights = ArrayList<UsageTransferInsight>()
        for (candidate in candidates) {
            val highAvg = highDays.map { it.metricsFor(candidate).timeSeconds }.average()
            val lowAvg = lowDays.map { it.metricsFor(candidate).timeSeconds }.average()
            val delta = highAvg - lowAvg
            if (highAvg < MIN_TRANSFER_HIGH_AVG_SECONDS || delta < MIN_TRANSFER_DELTA_SECONDS) {
                continue
            }
            val lift = if (lowAvg > 0.0) highAvg / lowAvg else null
            val passesLift = if (lift != null) {
                lift >= MIN_TRANSFER_LIFT_RATIO
            } else {
                highAvg >= MIN_TRANSFER_ZERO_BASE_HIGH_AVG_SECONDS
            }
            if (passesLift) {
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
}
