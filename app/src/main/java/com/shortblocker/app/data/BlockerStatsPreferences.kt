package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.StringRes
import com.shortblocker.app.R
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

enum class StatsMetric {
    BLOCKS,
    TIME_SECONDS,
    SCROLLS
}

data class DailyTargetMetrics(
    val blocks: Int = 0,
    val timeSeconds: Int = 0,
    val scrolls: Int = 0
) {
    fun valueFor(metric: StatsMetric): Int = when (metric) {
        StatsMetric.BLOCKS -> blocks
        StatsMetric.TIME_SECONDS -> timeSeconds
        StatsMetric.SCROLLS -> scrolls
    }
}

data class DailyStats(
    val date: LocalDate,
    val byTarget: Map<BlockTarget, DailyTargetMetrics>
) {
    fun metricsFor(target: BlockTarget): DailyTargetMetrics =
        byTarget[target] ?: DailyTargetMetrics()

    fun totalFor(
        metric: StatsMetric,
        targets: Collection<BlockTarget> = byTarget.keys
    ): Int = targets.sumOf { metricsFor(it).valueFor(metric) }
}

data class TargetPeriodStats(
    val todayBlocks: Int = 0,
    val weekBlocks: Int = 0,
    val todayTimeSeconds: Int = 0,
    val weekTimeSeconds: Int = 0,
    val todayScrolls: Int = 0,
    val weekScrolls: Int = 0
) {
    fun todayFor(metric: StatsMetric): Int = when (metric) {
        StatsMetric.BLOCKS -> todayBlocks
        StatsMetric.TIME_SECONDS -> todayTimeSeconds
        StatsMetric.SCROLLS -> todayScrolls
    }

    fun weekFor(metric: StatsMetric): Int = when (metric) {
        StatsMetric.BLOCKS -> weekBlocks
        StatsMetric.TIME_SECONDS -> weekTimeSeconds
        StatsMetric.SCROLLS -> weekScrolls
    }
}

data class BlockerStatsSnapshot(
    val todayBlocksTotal: Int,
    val weekBlocksTotal: Int,
    val todayTimeSecondsTotal: Int,
    val weekTimeSecondsTotal: Int,
    val todayScrollsTotal: Int,
    val weekScrollsTotal: Int,
    val byTarget: Map<BlockTarget, TargetPeriodStats>,
    val last7Days: List<DailyStats>,
    val peakHour: Int?,
    val lastBlockedEpochMs: Long?,
    val peakHourByMetric: Map<StatsMetric, Int?> = emptyMap(),
    val lastActivityEpochMsByMetric: Map<StatsMetric, Long?> = emptyMap(),
    val peakHourByTargetAndMetric: Map<BlockTarget, Map<StatsMetric, Int?>> = emptyMap(),
    val lastActivityEpochMsByTargetAndMetric: Map<BlockTarget, Map<StatsMetric, Long?>> = emptyMap()
) {
    fun todayTotalFor(metric: StatsMetric, targetFilter: BlockTarget? = null): Int {
        if (targetFilter != null) {
            return byTarget[targetFilter]?.todayFor(metric) ?: 0
        }
        return when (metric) {
            StatsMetric.BLOCKS -> todayBlocksTotal
            StatsMetric.TIME_SECONDS -> todayTimeSecondsTotal
            StatsMetric.SCROLLS -> todayScrollsTotal
        }
    }

    fun weekTotalFor(metric: StatsMetric, targetFilter: BlockTarget? = null): Int {
        if (targetFilter != null) {
            return byTarget[targetFilter]?.weekFor(metric) ?: 0
        }
        return when (metric) {
            StatsMetric.BLOCKS -> weekBlocksTotal
            StatsMetric.TIME_SECONDS -> weekTimeSecondsTotal
            StatsMetric.SCROLLS -> weekScrollsTotal
        }
    }

    fun peakHourFor(metric: StatsMetric, targetFilter: BlockTarget? = null): Int? {
        if (targetFilter != null) {
            return peakHourByTargetAndMetric[targetFilter]?.get(metric)
        }
        return peakHourByMetric[metric] ?: if (metric == StatsMetric.BLOCKS) peakHour else null
    }

    fun lastActivityEpochMsFor(metric: StatsMetric, targetFilter: BlockTarget? = null): Long? {
        if (targetFilter != null) {
            return lastActivityEpochMsByTargetAndMetric[targetFilter]?.get(metric)
        }
        return lastActivityEpochMsByMetric[metric]
            ?: if (metric == StatsMetric.BLOCKS) lastBlockedEpochMs else null
    }
}

data class NerdStatsRawData(
    val snapshot: BlockerStatsSnapshot,
    val targets: List<BlockTarget>,
    val globalHourlyByMetric: Map<StatsMetric, List<Int>>,
    val targetHourlyByMetric: Map<BlockTarget, Map<StatsMetric, List<Int>>>,
    val sessionCountsByTarget: Map<BlockTarget, Int>,
    val rapidBlockCountGlobal: Int,
    val rapidBlockCountsByTarget: Map<BlockTarget, Int>,
    val hasHourlyData: Boolean
)

object BlockerStatsCalculator {

    const val ROLLING_DAYS = 7

    fun findPeakHour(hourCounts: IntArray): Int? {
        val limit = minOf(24, hourCounts.size)
        var bestHour: Int? = null
        var bestCount = 0
        for (hour in 0 until limit) {
            val count = hourCounts[hour]
            if (count > bestCount) {
                bestCount = count
                bestHour = hour
            }
        }
        return bestHour
    }

    fun formatPeakHourRange(hour: Int?): String {
        if (hour == null || hour !in 0..23) return "-"
        return "%02dh-%02dh".format(Locale.ROOT, hour, (hour + 1) % 24)
    }

    fun formatPeakHourRange(context: Context, hour: Int?): String {
        if (hour == null || hour !in 0..23) return "-"
        return context.getString(R.string.stats_peak_hour_range_format, hour, (hour + 1) % 24)
    }

    fun formatRelativeLastBlock(lastBlockedEpochMs: Long?, nowEpochMs: Long): String {
        if (lastBlockedEpochMs == null || lastBlockedEpochMs <= 0L) return "-"
        val diffMinutes = (nowEpochMs - lastBlockedEpochMs).coerceAtLeast(0L) / 60_000L
        return when {
            diffMinutes < 1L -> "à l'instant"
            diffMinutes < 60L -> "il y a $diffMinutes min"
            diffMinutes < 24L * 60L -> "il y a ${diffMinutes / 60L} h"
            else -> "il y a ${diffMinutes / (24L * 60L)} j"
        }
    }

    fun formatRelativeLastBlock(
        context: Context,
        lastBlockedEpochMs: Long?,
        nowEpochMs: Long
    ): String {
        if (lastBlockedEpochMs == null || lastBlockedEpochMs <= 0L) return "-"
        val diffMinutes = (nowEpochMs - lastBlockedEpochMs).coerceAtLeast(0L) / 60_000L
        return when {
            diffMinutes < 1L -> context.getString(R.string.stats_relative_just_now)
            diffMinutes < 60L -> context.getString(
                R.string.stats_relative_minutes_ago,
                diffMinutes.toInt()
            )
            diffMinutes < 24L * 60L -> context.getString(
                R.string.stats_relative_hours_ago,
                (diffMinutes / 60L).toInt()
            )
            else -> context.getString(
                R.string.stats_relative_days_ago,
                (diffMinutes / (24L * 60L)).toInt()
            )
        }
    }

    fun formatDurationCompact(totalSeconds: Int): String {
        if (totalSeconds <= 0) return "0"
        if (totalSeconds < 60) return "${totalSeconds}s"
        val totalMinutes = totalSeconds / 60
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours == 0 -> "${mins}m"
            mins == 0 -> "${hours}h"
            else -> "%dh%02d".format(Locale.ROOT, hours, mins)
        }
    }

    fun formatDurationCompact(context: Context, totalSeconds: Int): String {
        if (totalSeconds <= 0) return "0"
        if (totalSeconds < 60) {
            return context.getString(R.string.duration_compact_seconds_format, totalSeconds)
        }
        val totalMinutes = totalSeconds / 60
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours == 0 -> context.getString(R.string.duration_compact_minutes_format, mins)
            mins == 0 -> context.getString(R.string.duration_hours_format, hours)
            else -> context.getString(R.string.duration_hours_minutes_format, hours, mins)
        }
    }

    fun formatDurationReadable(totalSeconds: Int): String {
        if (totalSeconds <= 0) return "0 min"
        if (totalSeconds < 60) return "$totalSeconds s"
        val totalMinutes = totalSeconds / 60
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours == 0 -> "$mins min"
            mins == 0 -> "${hours}h"
            else -> "%dh%02d".format(Locale.ROOT, hours, mins)
        }
    }

    fun formatDurationReadable(context: Context, totalSeconds: Int): String {
        if (totalSeconds <= 0) return context.getString(R.string.duration_zero_min)
        if (totalSeconds < 60) {
            return context.getString(R.string.duration_seconds_format, totalSeconds)
        }
        val totalMinutes = totalSeconds / 60
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return when {
            hours == 0 -> context.getString(R.string.duration_minutes_format, mins)
            mins == 0 -> context.getString(R.string.duration_hours_format, hours)
            else -> context.getString(R.string.duration_hours_minutes_format, hours, mins)
        }
    }

    fun frenchDayInitial(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "L"
        DayOfWeek.TUESDAY -> "M"
        DayOfWeek.WEDNESDAY -> "M"
        DayOfWeek.THURSDAY -> "J"
        DayOfWeek.FRIDAY -> "V"
        DayOfWeek.SATURDAY -> "S"
        DayOfWeek.SUNDAY -> "D"
    }

    @StringRes
    fun dayInitialRes(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
        DayOfWeek.MONDAY -> R.string.day_initial_mon
        DayOfWeek.TUESDAY -> R.string.day_initial_tue
        DayOfWeek.WEDNESDAY -> R.string.day_initial_wed
        DayOfWeek.THURSDAY -> R.string.day_initial_thu
        DayOfWeek.FRIDAY -> R.string.day_initial_fri
        DayOfWeek.SATURDAY -> R.string.day_initial_sat
        DayOfWeek.SUNDAY -> R.string.day_initial_sun
    }

    fun dayInitial(context: Context, dayOfWeek: DayOfWeek): String =
        context.getString(dayInitialRes(dayOfWeek))

    fun frenchDayShort(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Lun"
        DayOfWeek.TUESDAY -> "Mar"
        DayOfWeek.WEDNESDAY -> "Mer"
        DayOfWeek.THURSDAY -> "Jeu"
        DayOfWeek.FRIDAY -> "Ven"
        DayOfWeek.SATURDAY -> "Sam"
        DayOfWeek.SUNDAY -> "Dim"
    }

    @StringRes
    fun dayShortRes(dayOfWeek: DayOfWeek): Int = when (dayOfWeek) {
        DayOfWeek.MONDAY -> R.string.day_short_mon
        DayOfWeek.TUESDAY -> R.string.day_short_tue
        DayOfWeek.WEDNESDAY -> R.string.day_short_wed
        DayOfWeek.THURSDAY -> R.string.day_short_thu
        DayOfWeek.FRIDAY -> R.string.day_short_fri
        DayOfWeek.SATURDAY -> R.string.day_short_sat
        DayOfWeek.SUNDAY -> R.string.day_short_sun
    }

    fun dayShort(context: Context, dayOfWeek: DayOfWeek): String =
        context.getString(dayShortRes(dayOfWeek))
}

internal class SessionTimeAccumulator {
    private val pendingMsByTarget = HashMap<BlockTarget, Long>()

    @Synchronized
    fun addElapsedMs(target: BlockTarget, deltaMs: Long): Int {
        if (deltaMs <= 0L) return 0
        val currentPending = pendingMsByTarget[target] ?: 0L
        val totalMs = currentPending + deltaMs
        val wholeSeconds = (totalMs / 1_000L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        val consumedMs = wholeSeconds.toLong() * 1_000L
        val remainingMs = (totalMs - consumedMs).coerceAtLeast(0L)
        if (remainingMs > 0L) {
            pendingMsByTarget[target] = remainingMs
        } else {
            pendingMsByTarget.remove(target)
        }
        return wholeSeconds
    }

    @Synchronized
    fun pendingMs(target: BlockTarget): Long = pendingMsByTarget[target] ?: 0L

    @Synchronized
    fun clear(target: BlockTarget? = null) {
        if (target == null) {
            pendingMsByTarget.clear()
        } else {
            pendingMsByTarget.remove(target)
        }
    }
}

internal interface StatsStore {
    fun getInt(key: String, defaultValue: Int = 0): Int
    fun getLong(key: String, defaultValue: Long = 0L): Long
    fun getString(key: String, defaultValue: String? = null): String?
    fun allKeys(): Set<String>
    fun edit(block: StatsStoreEditor.() -> Unit)
}

internal interface StatsStoreEditor {
    fun putInt(key: String, value: Int)
    fun putLong(key: String, value: Long)
    fun putString(key: String, value: String)
    fun remove(key: String)
    fun clear()
}

internal class SharedPreferencesStatsStore(
    private val prefs: SharedPreferences
) : StatsStore {

    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)

    override fun getLong(key: String, defaultValue: Long): Long = prefs.getLong(key, defaultValue)

    override fun getString(key: String, defaultValue: String?): String? =
        prefs.getString(key, defaultValue)

    override fun allKeys(): Set<String> = prefs.all.keys.toSet()

    override fun edit(block: StatsStoreEditor.() -> Unit) {
        val editor = prefs.edit()
        val wrapper = object : StatsStoreEditor {
            override fun putInt(key: String, value: Int) {
                editor.putInt(key, value)
            }

            override fun putLong(key: String, value: Long) {
                editor.putLong(key, value)
            }

            override fun putString(key: String, value: String) {
                editor.putString(key, value)
            }

            override fun remove(key: String) {
                editor.remove(key)
            }

            override fun clear() {
                editor.clear()
            }
        }
        wrapper.block()
        editor.apply()
    }
}

/**
 * Lightweight, zero-background-overhead stats persistence backed by a dedicated [SharedPreferences] file
 * with a 7-day rolling window per target (built-in specials and dynamic generic apps).
 */
class BlockerStatsPreferences internal constructor(
    private val store: StatsStore,
    private val rawPrefs: SharedPreferences? = null
) {

    constructor(context: Context) : this(
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private constructor(prefs: SharedPreferences) : this(
        store = SharedPreferencesStatsStore(prefs),
        rawPrefs = prefs
    )

    init {
        migrateLegacyGamesIfNeeded()
    }

    @Synchronized
    fun recordBlock(
        target: BlockTarget,
        date: LocalDate = LocalDate.now(),
        hourOfDay: Int = LocalTime.now().hour,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        migrateLegacyGamesIfNeeded()
        recordMetricActivity(
            metric = StatsMetric.BLOCKS,
            target = target,
            delta = 1,
            date = date,
            hourOfDay = hourOfDay,
            nowEpochMs = nowEpochMs
        )
    }

    @Synchronized
    fun recordTimeSeconds(
        target: BlockTarget,
        deltaSeconds: Int,
        date: LocalDate = LocalDate.now(),
        hourOfDay: Int = LocalTime.now().hour,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        if (deltaSeconds <= 0) return
        migrateLegacyGamesIfNeeded()
        recordMetricActivity(
            metric = StatsMetric.TIME_SECONDS,
            target = target,
            delta = deltaSeconds,
            date = date,
            hourOfDay = hourOfDay,
            nowEpochMs = nowEpochMs
        )
    }

    @Synchronized
    fun recordScroll(
        target: BlockTarget,
        count: Int = 1,
        date: LocalDate = LocalDate.now(),
        hourOfDay: Int = LocalTime.now().hour,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        if (count <= 0 || !target.supportsScrolls) return
        migrateLegacyGamesIfNeeded()
        recordMetricActivity(
            metric = StatsMetric.SCROLLS,
            target = target,
            delta = count,
            date = date,
            hourOfDay = hourOfDay,
            nowEpochMs = nowEpochMs
        )
    }

    private fun recordMetricActivity(
        metric: StatsMetric,
        target: BlockTarget,
        delta: Int,
        date: LocalDate,
        hourOfDay: Int,
        nowEpochMs: Long
    ) {
        if (delta <= 0) return
        if (metric == StatsMetric.SCROLLS && !target.supportsScrolls) return

        val todayIso = date.toString()
        val dailyKey = dailyKey(metric, todayIso, target)
        val newDailyValue = saturatingAdd(store.getInt(dailyKey), delta)

        val clampedHour = hourOfDay.coerceIn(0, 23)
        val globalHourKey = globalHourKey(metric, clampedHour)
        val newGlobalHourValue = saturatingAdd(store.getInt(globalHourKey), delta)
        val targetHourKey = targetHourKey(metric, target, clampedHour)
        val newTargetHourValue = saturatingAdd(store.getInt(targetHourKey), delta)

        val globalLastKey = globalLastActivityKey(metric)
        val targetLastKey = targetLastActivityKey(metric, target)
        val previousTargetLast = store.getLong(targetLastKey, 0L)
        val newGlobalLast = if (nowEpochMs > 0L) {
            maxOf(store.getLong(globalLastKey, 0L), nowEpochMs)
        } else {
            0L
        }
        val newTargetLast = if (nowEpochMs > 0L) {
            maxOf(previousTargetLast, nowEpochMs)
        } else {
            0L
        }

        val shouldIncrementSession = metric == StatsMetric.TIME_SECONDS &&
            nowEpochMs > 0L &&
            (previousTargetLast <= 0L || nowEpochMs - previousTargetLast >= SESSION_GAP_MS)
        val sessionCountKey = if (shouldIncrementSession) sessionCountKey(target) else null
        val newSessionCount = sessionCountKey?.let { saturatingAdd(store.getInt(it), 1) }
        val dailySessionKey = if (shouldIncrementSession) dailySessionsKey(todayIso, target) else null
        val newDailySessionCount = dailySessionKey?.let { saturatingAdd(store.getInt(it), 1) }

        val shouldIncrementRapidBlock = metric == StatsMetric.BLOCKS &&
            nowEpochMs > 0L &&
            previousTargetLast > 0L &&
            (nowEpochMs - previousTargetLast) in 1L..RAPID_BLOCK_WINDOW_MS
        val rapidTargetKey = if (shouldIncrementRapidBlock) rapidBlocksTargetKey(target) else null
        val newRapidTargetCount = rapidTargetKey?.let { saturatingAdd(store.getInt(it), 1) }
        val newRapidGlobalCount = if (shouldIncrementRapidBlock) {
            saturatingAdd(store.getInt(KEY_RAPID_BLOCKS_TOTAL), 1)
        } else {
            null
        }

        val pruneInfo = preparePrune(date)

        store.edit {
            putInt(dailyKey, newDailyValue)
            putInt(globalHourKey, newGlobalHourValue)
            putInt(targetHourKey, newTargetHourValue)
            if (newGlobalLast > 0L) {
                putLong(globalLastKey, newGlobalLast)
            }
            if (newTargetLast > 0L) {
                putLong(targetLastKey, newTargetLast)
            }
            if (sessionCountKey != null && newSessionCount != null) {
                putInt(sessionCountKey, newSessionCount)
            }
            if (dailySessionKey != null && newDailySessionCount != null) {
                putInt(dailySessionKey, newDailySessionCount)
            }
            if (rapidTargetKey != null && newRapidTargetCount != null) {
                putInt(rapidTargetKey, newRapidTargetCount)
            }
            if (newRapidGlobalCount != null) {
                putInt(KEY_RAPID_BLOCKS_TOTAL, newRapidGlobalCount)
            }
            applyPrune(pruneInfo)
        }
    }

    @Synchronized
    fun getSnapshot(
        today: LocalDate = LocalDate.now(),
        configuredTargets: Collection<BlockTarget> = BlockTarget.builtInSpecialTargets
    ): BlockerStatsSnapshot {
        migrateLegacyGamesIfNeeded()
        val targets = resolveEffectiveTargets(configuredTargets)
        val todayIso = today.toString()
        val last7Days = ArrayList<DailyStats>(BlockerStatsCalculator.ROLLING_DAYS)

        val todayBlocksByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)
        val weekBlocksByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)
        val todayTimeByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)
        val weekTimeByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)
        val todayScrollsByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)
        val weekScrollsByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)

        for (target in targets) {
            todayBlocksByTarget[target] = 0
            weekBlocksByTarget[target] = 0
            todayTimeByTarget[target] = 0
            weekTimeByTarget[target] = 0
            todayScrollsByTarget[target] = 0
            weekScrollsByTarget[target] = 0
        }

        for (offset in (BlockerStatsCalculator.ROLLING_DAYS - 1) downTo 0) {
            val date = today.minusDays(offset.toLong())
            val iso = date.toString()
            val isToday = iso == todayIso
            val dayByTarget = LinkedHashMap<BlockTarget, DailyTargetMetrics>(targets.size)

            for (target in targets) {
                val blocks = store.getInt(dailyBlocksKey(iso, target)).coerceAtLeast(0)
                val timeSeconds = store.getInt(dailyTimeKey(iso, target)).coerceAtLeast(0)
                val scrolls = if (target.supportsScrolls) {
                    store.getInt(dailyScrollsKey(iso, target)).coerceAtLeast(0)
                } else {
                    0
                }
                dayByTarget[target] = DailyTargetMetrics(
                    blocks = blocks,
                    timeSeconds = timeSeconds,
                    scrolls = scrolls
                )

                weekBlocksByTarget[target] = saturatingAdd(weekBlocksByTarget.getValue(target), blocks)
                weekTimeByTarget[target] = saturatingAdd(weekTimeByTarget.getValue(target), timeSeconds)
                weekScrollsByTarget[target] = saturatingAdd(weekScrollsByTarget.getValue(target), scrolls)

                if (isToday) {
                    todayBlocksByTarget[target] = blocks
                    todayTimeByTarget[target] = timeSeconds
                    todayScrollsByTarget[target] = scrolls
                }
            }

            last7Days.add(DailyStats(date = date, byTarget = dayByTarget))
        }

        val byTarget = LinkedHashMap<BlockTarget, TargetPeriodStats>(targets.size)
        var todayBlocksTotal = 0
        var weekBlocksTotal = 0
        var todayTimeSecondsTotal = 0
        var weekTimeSecondsTotal = 0
        var todayScrollsTotal = 0
        var weekScrollsTotal = 0

        for (target in targets) {
            val tb = todayBlocksByTarget.getValue(target)
            val wb = weekBlocksByTarget.getValue(target)
            val tt = todayTimeByTarget.getValue(target)
            val wt = weekTimeByTarget.getValue(target)
            val ts = todayScrollsByTarget.getValue(target)
            val ws = weekScrollsByTarget.getValue(target)

            todayBlocksTotal = saturatingAdd(todayBlocksTotal, tb)
            weekBlocksTotal = saturatingAdd(weekBlocksTotal, wb)
            todayTimeSecondsTotal = saturatingAdd(todayTimeSecondsTotal, tt)
            weekTimeSecondsTotal = saturatingAdd(weekTimeSecondsTotal, wt)
            todayScrollsTotal = saturatingAdd(todayScrollsTotal, ts)
            weekScrollsTotal = saturatingAdd(weekScrollsTotal, ws)

            byTarget[target] = TargetPeriodStats(
                todayBlocks = tb,
                weekBlocks = wb,
                todayTimeSeconds = tt,
                weekTimeSeconds = wt,
                todayScrolls = ts,
                weekScrolls = ws
            )
        }

        val peakHourByMetric = LinkedHashMap<StatsMetric, Int?>(StatsMetric.entries.size)
        val lastActivityEpochMsByMetric = LinkedHashMap<StatsMetric, Long?>(StatsMetric.entries.size)
        for (metric in StatsMetric.entries) {
            val hourCounts = IntArray(24) { hour ->
                store.getInt(globalHourKey(metric, hour)).coerceAtLeast(0)
            }
            peakHourByMetric[metric] = BlockerStatsCalculator.findPeakHour(hourCounts)
            lastActivityEpochMsByMetric[metric] =
                store.getLong(globalLastActivityKey(metric), 0L).takeIf { it > 0L }
        }

        val peakHourByTargetAndMetric =
            LinkedHashMap<BlockTarget, Map<StatsMetric, Int?>>(targets.size)
        val lastActivityEpochMsByTargetAndMetric =
            LinkedHashMap<BlockTarget, Map<StatsMetric, Long?>>(targets.size)
        for (target in targets) {
            val targetPeaks = LinkedHashMap<StatsMetric, Int?>(StatsMetric.entries.size)
            val targetLasts = LinkedHashMap<StatsMetric, Long?>(StatsMetric.entries.size)
            for (metric in StatsMetric.entries) {
                if (metric == StatsMetric.SCROLLS && !target.supportsScrolls) {
                    targetPeaks[metric] = null
                    targetLasts[metric] = null
                    continue
                }
                val hourCounts = IntArray(24) { hour ->
                    store.getInt(targetHourKey(metric, target, hour)).coerceAtLeast(0)
                }
                targetPeaks[metric] = BlockerStatsCalculator.findPeakHour(hourCounts)
                targetLasts[metric] =
                    store.getLong(targetLastActivityKey(metric, target), 0L).takeIf { it > 0L }
            }
            peakHourByTargetAndMetric[target] = targetPeaks
            lastActivityEpochMsByTargetAndMetric[target] = targetLasts
        }

        val peakHour = peakHourByMetric[StatsMetric.BLOCKS]
        val lastBlockedEpochMs = lastActivityEpochMsByMetric[StatsMetric.BLOCKS]

        return BlockerStatsSnapshot(
            todayBlocksTotal = todayBlocksTotal,
            weekBlocksTotal = weekBlocksTotal,
            todayTimeSecondsTotal = todayTimeSecondsTotal,
            weekTimeSecondsTotal = weekTimeSecondsTotal,
            todayScrollsTotal = todayScrollsTotal,
            weekScrollsTotal = weekScrollsTotal,
            byTarget = byTarget,
            last7Days = last7Days,
            peakHour = peakHour,
            lastBlockedEpochMs = lastBlockedEpochMs,
            peakHourByMetric = peakHourByMetric,
            lastActivityEpochMsByMetric = lastActivityEpochMsByMetric,
            peakHourByTargetAndMetric = peakHourByTargetAndMetric,
            lastActivityEpochMsByTargetAndMetric = lastActivityEpochMsByTargetAndMetric
        )
    }

    @Synchronized
    fun getNerdStatsRawData(
        today: LocalDate = LocalDate.now(),
        configuredTargets: Collection<BlockTarget> = BlockTarget.builtInSpecialTargets
    ): NerdStatsRawData {
        val snapshot = getSnapshot(today = today, configuredTargets = configuredTargets)
        val targets = resolveEffectiveTargets(configuredTargets)

        val globalHourlyByMetric = LinkedHashMap<StatsMetric, List<Int>>(StatsMetric.entries.size)
        var hasHourlyData = false
        for (metric in StatsMetric.entries) {
            val hours = List(24) { hour ->
                store.getInt(globalHourKey(metric, hour)).coerceAtLeast(0)
            }
            if (hours.any { it > 0 }) {
                hasHourlyData = true
            }
            globalHourlyByMetric[metric] = hours
        }

        val targetHourlyByMetric = LinkedHashMap<BlockTarget, Map<StatsMetric, List<Int>>>(targets.size)
        val sessionCountsByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)
        val rapidBlockCountsByTarget = LinkedHashMap<BlockTarget, Int>(targets.size)

        for (target in targets) {
            val perMetric = LinkedHashMap<StatsMetric, List<Int>>(StatsMetric.entries.size)
            for (metric in StatsMetric.entries) {
                val hours = if (metric == StatsMetric.SCROLLS && !target.supportsScrolls) {
                    List(24) { 0 }
                } else {
                    List(24) { hour ->
                        store.getInt(targetHourKey(metric, target, hour)).coerceAtLeast(0)
                    }
                }
                if (hours.any { it > 0 }) {
                    hasHourlyData = true
                }
                perMetric[metric] = hours
            }
            targetHourlyByMetric[target] = perMetric

            var rollingSessions = 0
            for (offset in (BlockerStatsCalculator.ROLLING_DAYS - 1) downTo 0) {
                val iso = today.minusDays(offset.toLong()).toString()
                rollingSessions = saturatingAdd(
                    rollingSessions,
                    store.getInt(dailySessionsKey(iso, target)).coerceAtLeast(0)
                )
            }
            val sessionCount = if (rollingSessions > 0) {
                rollingSessions
            } else {
                store.getInt(sessionCountKey(target)).coerceAtLeast(0)
            }
            sessionCountsByTarget[target] = sessionCount
            rapidBlockCountsByTarget[target] =
                store.getInt(rapidBlocksTargetKey(target)).coerceAtLeast(0)
        }

        val rapidBlockCountGlobal = store.getInt(KEY_RAPID_BLOCKS_TOTAL).coerceAtLeast(0)

        return NerdStatsRawData(
            snapshot = snapshot,
            targets = targets,
            globalHourlyByMetric = globalHourlyByMetric,
            targetHourlyByMetric = targetHourlyByMetric,
            sessionCountsByTarget = sessionCountsByTarget,
            rapidBlockCountGlobal = rapidBlockCountGlobal,
            rapidBlockCountsByTarget = rapidBlockCountsByTarget,
            hasHourlyData = hasHourlyData
        )
    }

    @Synchronized
    fun resetStats() {
        store.edit {
            clear()
            putInt(KEY_LEGACY_GAMES_MIGRATED_V1, 1)
        }
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun resolveEffectiveTargets(configuredTargets: Collection<BlockTarget>): List<BlockTarget> {
        val ordered = LinkedHashSet<BlockTarget>()
        ordered.addAll(BlockTarget.builtInSpecialTargets)
        ordered.addAll(configuredTargets)
        val discovered = discoverStoredTargets().sorted()
        ordered.addAll(discovered)
        return ordered.toList()
    }

    private fun discoverStoredTargets(): Set<BlockTarget> {
        val found = HashSet<BlockTarget>()
        for (key in store.allKeys()) {
            val rawTargetKey: String? = when {
                key.startsWith(PREFIX_DAILY_BLOCKS) ->
                    key.removePrefix(PREFIX_DAILY_BLOCKS).substringAfter('_', missingDelimiterValue = "")

                key.startsWith(PREFIX_DAILY_TIME) ->
                    key.removePrefix(PREFIX_DAILY_TIME).substringAfter('_', missingDelimiterValue = "")

                key.startsWith(PREFIX_DAILY_SCROLLS) ->
                    key.removePrefix(PREFIX_DAILY_SCROLLS).substringAfter('_', missingDelimiterValue = "")

                key.startsWith(PREFIX_DAILY_SESSIONS) ->
                    key.removePrefix(PREFIX_DAILY_SESSIONS).substringAfter('_', missingDelimiterValue = "")

                key.startsWith(PREFIX_SESSION_COUNT) ->
                    key.removePrefix(PREFIX_SESSION_COUNT)

                key.startsWith(PREFIX_RAPID_BLOCKS) && key != KEY_RAPID_BLOCKS_TOTAL ->
                    key.removePrefix(PREFIX_RAPID_BLOCKS)

                key.startsWith(PREFIX_HOUR_BLOCKS) ->
                    extractHourTargetKey(key.removePrefix(PREFIX_HOUR_BLOCKS))

                key.startsWith(PREFIX_HOUR_TIME) ->
                    extractHourTargetKey(key.removePrefix(PREFIX_HOUR_TIME))

                key.startsWith(PREFIX_HOUR_SCROLLS) ->
                    extractHourTargetKey(key.removePrefix(PREFIX_HOUR_SCROLLS))

                key.startsWith(PREFIX_LAST_BLOCKED_TARGET) && key.endsWith(SUFFIX_EPOCH_MS) && key != KEY_LAST_BLOCKED_EPOCH_MS ->
                    key.removePrefix(PREFIX_LAST_BLOCKED_TARGET).removeSuffix(SUFFIX_EPOCH_MS)

                key.startsWith(PREFIX_LAST_TIME_TARGET) && key.endsWith(SUFFIX_EPOCH_MS) && key != KEY_LAST_TIME_EPOCH_MS ->
                    key.removePrefix(PREFIX_LAST_TIME_TARGET).removeSuffix(SUFFIX_EPOCH_MS)

                key.startsWith(PREFIX_LAST_SCROLL_TARGET) && key.endsWith(SUFFIX_EPOCH_MS) && key != KEY_LAST_SCROLL_EPOCH_MS ->
                    key.removePrefix(PREFIX_LAST_SCROLL_TARGET).removeSuffix(SUFFIX_EPOCH_MS)

                else -> null
            }
            if (!rawTargetKey.isNullOrBlank()) {
                BlockTarget.fromKey(rawTargetKey)?.let { found.add(it) }
            }
        }
        return found
    }

    private fun extractHourTargetKey(remainder: String): String? {
        if (!remainder.contains('_')) return null
        val hourPart = remainder.substringAfterLast('_')
        val hour = hourPart.toIntOrNull() ?: return null
        if (hour !in 0..23) return null
        return remainder.substringBeforeLast('_')
    }

    @Synchronized
    private fun migrateLegacyGamesIfNeeded() {
        if (store.getInt(KEY_LEGACY_GAMES_MIGRATED_V1, 0) == 1) return

        val allKeys = store.allKeys()
        if (allKeys.isEmpty()) {
            store.edit { putInt(KEY_LEGACY_GAMES_MIGRATED_V1, 1) }
            return
        }

        val intUpdates = LinkedHashMap<String, Int>()
        val longUpdates = LinkedHashMap<String, Long>()
        val keysToRemove = ArrayList<String>()

        fun mergeInt(oldKey: String, newKey: String) {
            if (oldKey !in allKeys) return
            val oldVal = store.getInt(oldKey, 0).coerceAtLeast(0)
            val baseVal = intUpdates[newKey] ?: store.getInt(newKey, 0).coerceAtLeast(0)
            intUpdates[newKey] = saturatingAdd(baseVal, oldVal)
            keysToRemove.add(oldKey)
        }

        fun mergeLongMax(oldKey: String, newKey: String) {
            if (oldKey !in allKeys) return
            val oldVal = store.getLong(oldKey, 0L)
            val baseVal = longUpdates[newKey] ?: store.getLong(newKey, 0L)
            val merged = maxOf(baseVal, oldVal)
            if (merged > 0L) {
                longUpdates[newKey] = merged
            }
            keysToRemove.add(oldKey)
        }

        for ((legacyKey, pkg) in BlockTarget.LEGACY_GAME_KEYS_TO_PACKAGES) {
            val canonicalKey = "${BlockTarget.APP_KEY_PREFIX}$pkg"

            for (key in allKeys) {
                when {
                    key.startsWith(PREFIX_DAILY_BLOCKS) -> {
                        val rem = key.removePrefix(PREFIX_DAILY_BLOCKS)
                        if (rem.substringAfter('_', "") == legacyKey) {
                            val iso = rem.substringBefore('_')
                            mergeInt(key, "$PREFIX_DAILY_BLOCKS${iso}_$canonicalKey")
                        }
                    }

                    key.startsWith(PREFIX_DAILY_TIME) -> {
                        val rem = key.removePrefix(PREFIX_DAILY_TIME)
                        if (rem.substringAfter('_', "") == legacyKey) {
                            val iso = rem.substringBefore('_')
                            mergeInt(key, "$PREFIX_DAILY_TIME${iso}_$canonicalKey")
                        }
                    }

                    key.startsWith(PREFIX_DAILY_SCROLLS) -> {
                        val rem = key.removePrefix(PREFIX_DAILY_SCROLLS)
                        if (rem.substringAfter('_', "") == legacyKey) {
                            keysToRemove.add(key)
                        }
                    }
                }
            }

            for (hour in 0..23) {
                mergeInt("$PREFIX_HOUR_BLOCKS${legacyKey}_$hour", "$PREFIX_HOUR_BLOCKS${canonicalKey}_$hour")
                mergeInt("$PREFIX_HOUR_TIME${legacyKey}_$hour", "$PREFIX_HOUR_TIME${canonicalKey}_$hour")
                val oldScrollHour = "$PREFIX_HOUR_SCROLLS${legacyKey}_$hour"
                if (oldScrollHour in allKeys) {
                    keysToRemove.add(oldScrollHour)
                }
            }

            mergeLongMax("last_blocked_${legacyKey}_epoch_ms", "last_blocked_${canonicalKey}_epoch_ms")
            mergeLongMax("last_time_${legacyKey}_epoch_ms", "last_time_${canonicalKey}_epoch_ms")
            val oldScrollLast = "last_scroll_${legacyKey}_epoch_ms"
            if (oldScrollLast in allKeys) {
                keysToRemove.add(oldScrollLast)
            }
        }

        store.edit {
            for ((k, v) in intUpdates) {
                putInt(k, v)
            }
            for ((k, v) in longUpdates) {
                putLong(k, v)
            }
            for (k in keysToRemove) {
                remove(k)
            }
            putInt(KEY_LEGACY_GAMES_MIGRATED_V1, 1)
        }
    }

    private data class PrunePlan(
        val pruneDateIso: String?,
        val staleKeys: List<String>
    )

    private fun preparePrune(date: LocalDate): PrunePlan {
        val todayIso = date.toString()
        val lastPruneRaw = store.getString(KEY_LAST_PRUNE_DATE)
        if (lastPruneRaw == todayIso) {
            return PrunePlan(pruneDateIso = null, staleKeys = emptyList())
        }
        val lastPruneDate = lastPruneRaw?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (lastPruneDate != null && !date.isAfter(lastPruneDate)) {
            return PrunePlan(pruneDateIso = null, staleKeys = emptyList())
        }
        val cutoffDate = date.minusDays((BlockerStatsCalculator.ROLLING_DAYS - 1).toLong())
        val staleKeys = store.allKeys().filter { key -> isStaleDailyKey(key, cutoffDate) }
        return PrunePlan(pruneDateIso = todayIso, staleKeys = staleKeys)
    }

    private fun StatsStoreEditor.applyPrune(plan: PrunePlan) {
        val pruneDate = plan.pruneDateIso ?: return
        putString(KEY_LAST_PRUNE_DATE, pruneDate)
        for (staleKey in plan.staleKeys) {
            remove(staleKey)
        }
    }

    private fun isStaleDailyKey(key: String, cutoffDate: LocalDate): Boolean {
        val datePart = when {
            key.startsWith(PREFIX_DAILY_BLOCKS) ->
                key.removePrefix(PREFIX_DAILY_BLOCKS).substringBefore('_')

            key.startsWith(PREFIX_DAILY_TIME) ->
                key.removePrefix(PREFIX_DAILY_TIME).substringBefore('_')

            key.startsWith(PREFIX_DAILY_SCROLLS) ->
                key.removePrefix(PREFIX_DAILY_SCROLLS).substringBefore('_')

            key.startsWith(PREFIX_DAILY_SESSIONS) ->
                key.removePrefix(PREFIX_DAILY_SESSIONS).substringBefore('_')

            key.startsWith(PREFIX_LEGACY_DAILY_SHORTS) ->
                key.removePrefix(PREFIX_LEGACY_DAILY_SHORTS)

            else -> return false
        }
        val parsed = runCatching { LocalDate.parse(datePart) }.getOrNull()
        return parsed == null || parsed.isBefore(cutoffDate)
    }

    companion object {
        const val PREFS_NAME = "short_blocker_stats_prefs"
        const val SESSION_GAP_MS = 60_000L
        const val RAPID_BLOCK_WINDOW_MS = 5 * 60_000L
        private const val KEY_LEGACY_GAMES_MIGRATED_V1 = "legacy_games_migrated_v1"
        private const val KEY_LAST_BLOCKED_EPOCH_MS = "last_blocked_epoch_ms"
        private const val KEY_LAST_TIME_EPOCH_MS = "last_time_epoch_ms"
        private const val KEY_LAST_SCROLL_EPOCH_MS = "last_scroll_epoch_ms"
        private const val KEY_LAST_PRUNE_DATE = "last_prune_date"
        private const val KEY_RAPID_BLOCKS_TOTAL = "rapid_blocks_total"
        private const val PREFIX_DAILY_BLOCKS = "daily_blocks_"
        private const val PREFIX_DAILY_TIME = "daily_time_"
        private const val PREFIX_DAILY_SCROLLS = "daily_scrolls_"
        private const val PREFIX_DAILY_SESSIONS = "daily_sessions_"
        private const val PREFIX_SESSION_COUNT = "session_count_"
        private const val PREFIX_RAPID_BLOCKS = "rapid_blocks_"
        private const val PREFIX_LEGACY_DAILY_SHORTS = "daily_shorts_"
        private const val PREFIX_HOUR_COUNT = "hour_count_"
        private const val PREFIX_HOUR_BLOCKS = "hour_blocks_"
        private const val PREFIX_HOUR_TIME = "hour_time_"
        private const val PREFIX_HOUR_SCROLLS = "hour_scrolls_"
        private const val PREFIX_LAST_BLOCKED_TARGET = "last_blocked_"
        private const val PREFIX_LAST_TIME_TARGET = "last_time_"
        private const val PREFIX_LAST_SCROLL_TARGET = "last_scroll_"
        private const val SUFFIX_EPOCH_MS = "_epoch_ms"

        private fun saturatingAdd(existing: Int, delta: Int): Int =
            (existing.coerceAtLeast(0).toLong() + delta.coerceAtLeast(0).toLong())
                .coerceAtMost(Int.MAX_VALUE.toLong())
                .toInt()

        private fun dailyKey(metric: StatsMetric, isoDate: String, target: BlockTarget): String =
            when (metric) {
                StatsMetric.BLOCKS -> dailyBlocksKey(isoDate, target)
                StatsMetric.TIME_SECONDS -> dailyTimeKey(isoDate, target)
                StatsMetric.SCROLLS -> dailyScrollsKey(isoDate, target)
            }

        private fun dailyBlocksKey(isoDate: String, target: BlockTarget): String =
            "$PREFIX_DAILY_BLOCKS${isoDate}_${target.key}"

        private fun dailyTimeKey(isoDate: String, target: BlockTarget): String =
            "$PREFIX_DAILY_TIME${isoDate}_${target.key}"

        private fun dailyScrollsKey(isoDate: String, target: BlockTarget): String =
            "$PREFIX_DAILY_SCROLLS${isoDate}_${target.key}"

        private fun dailySessionsKey(isoDate: String, target: BlockTarget): String =
            "$PREFIX_DAILY_SESSIONS${isoDate}_${target.key}"

        private fun sessionCountKey(target: BlockTarget): String =
            "$PREFIX_SESSION_COUNT${target.key}"

        private fun rapidBlocksTargetKey(target: BlockTarget): String =
            "$PREFIX_RAPID_BLOCKS${target.key}"

        private fun globalHourKey(metric: StatsMetric, hour: Int): String = when (metric) {
            StatsMetric.BLOCKS -> "$PREFIX_HOUR_COUNT$hour"
            StatsMetric.TIME_SECONDS -> "$PREFIX_HOUR_TIME$hour"
            StatsMetric.SCROLLS -> "$PREFIX_HOUR_SCROLLS$hour"
        }

        private fun targetHourKey(metric: StatsMetric, target: BlockTarget, hour: Int): String =
            when (metric) {
                StatsMetric.BLOCKS -> "$PREFIX_HOUR_BLOCKS${target.key}_$hour"
                StatsMetric.TIME_SECONDS -> "$PREFIX_HOUR_TIME${target.key}_$hour"
                StatsMetric.SCROLLS -> "$PREFIX_HOUR_SCROLLS${target.key}_$hour"
            }

        private fun globalLastActivityKey(metric: StatsMetric): String = when (metric) {
            StatsMetric.BLOCKS -> KEY_LAST_BLOCKED_EPOCH_MS
            StatsMetric.TIME_SECONDS -> KEY_LAST_TIME_EPOCH_MS
            StatsMetric.SCROLLS -> KEY_LAST_SCROLL_EPOCH_MS
        }

        private fun targetLastActivityKey(metric: StatsMetric, target: BlockTarget): String =
            when (metric) {
                StatsMetric.BLOCKS -> "$PREFIX_LAST_BLOCKED_TARGET${target.key}$SUFFIX_EPOCH_MS"
                StatsMetric.TIME_SECONDS -> "$PREFIX_LAST_TIME_TARGET${target.key}$SUFFIX_EPOCH_MS"
                StatsMetric.SCROLLS -> "$PREFIX_LAST_SCROLL_TARGET${target.key}$SUFFIX_EPOCH_MS"
            }
    }
}
