package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

enum class BlockTarget(val key: String, val isShortVideo: Boolean) {
    INSTAGRAM_REELS("instagram_reels", true),
    YOUTUBE_SHORTS("youtube_shorts", true),
    BRAWL_STARS("brawl_stars", false),
    CLASH_OF_CLANS("clash_of_clans", false),
    CLASH_ROYALE("clash_royale", false)
}

data class DailyShortStat(
    val date: LocalDate,
    val count: Int
)

data class TargetStats(
    val today: Int,
    val total: Int
)

data class BlockerStatsSnapshot(
    val todayTotal: Int,
    val allTimeTotal: Int,
    val todaySavedMinutes: Int,
    val allTimeSavedMinutes: Int,
    val byTarget: Map<BlockTarget, TargetStats>,
    val last7DaysShorts: List<DailyShortStat>,
    val peakHour: Int?,
    val lastBlockedEpochMs: Long?
)

object BlockerStatsCalculator {

    const val MINUTES_PER_SHORT_BLOCK = 10
    const val MINUTES_PER_GAME_BLOCK = 15
    const val ROLLING_DAYS = 7

    fun calculateSavedMinutes(shortBlocks: Int, gameBlocks: Int): Int =
        shortBlocks.coerceAtLeast(0) * MINUTES_PER_SHORT_BLOCK +
            gameBlocks.coerceAtLeast(0) * MINUTES_PER_GAME_BLOCK

    fun calculateSavedMinutes(countsByTarget: Map<BlockTarget, Int>): Int {
        var total = 0
        for ((target, count) in countsByTarget) {
            val safeCount = count.coerceAtLeast(0)
            val perBlock = if (target.isShortVideo) MINUTES_PER_SHORT_BLOCK else MINUTES_PER_GAME_BLOCK
            total += safeCount * perBlock
        }
        return total
    }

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

    fun formatDurationMinutes(totalMinutes: Int): String {
        if (totalMinutes <= 0) return "0 min"
        if (totalMinutes < 60) return "$totalMinutes min"
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return if (minutes == 0) {
            "${hours}h"
        } else {
            "${hours}h ${minutes}min"
        }
    }

    fun formatPeakHourRange(hour: Int?): String {
        if (hour == null || hour !in 0..23) return "—"
        return "%02dh–%02dh".format(Locale.ROOT, hour, (hour + 1) % 24)
    }

    fun formatRelativeLastBlock(lastBlockedEpochMs: Long?, nowEpochMs: Long): String {
        if (lastBlockedEpochMs == null || lastBlockedEpochMs <= 0L) return "—"
        val diffMinutes = (nowEpochMs - lastBlockedEpochMs).coerceAtLeast(0L) / 60_000L
        return when {
            diffMinutes < 1L -> "à l'instant"
            diffMinutes < 60L -> "il y a $diffMinutes min"
            diffMinutes < 24L * 60L -> "il y a ${diffMinutes / 60L} h"
            else -> "il y a ${diffMinutes / (24L * 60L)} j"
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
 * Lightweight, zero-background-overhead stats persistence backed by a dedicated [SharedPreferences] file.
 */
class BlockerStatsPreferences internal constructor(
    private val store: StatsStore
) {

    constructor(context: Context) : this(
        SharedPreferencesStatsStore(
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        )
    )

    @Synchronized
    fun recordBlock(
        target: BlockTarget,
        date: LocalDate = LocalDate.now(),
        hourOfDay: Int = LocalTime.now().hour,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        val todayIso = date.toString()
        val storedDate = store.getString(KEY_TODAY_DATE)
        val isNewDay = storedDate != todayIso

        val newAllTimeTotal = store.getInt(KEY_TOTAL_ALL_TIME) + 1
        val newTargetAllTime = store.getInt(totalTargetKey(target)) + 1

        val currentTodayTotal = if (isNewDay) 0 else store.getInt(KEY_TODAY_TOTAL)
        val currentTargetToday = if (isNewDay) 0 else store.getInt(todayTargetKey(target))

        val dailyKey = dailyShortsKey(todayIso)
        val newDailyShorts = if (target.isShortVideo) store.getInt(dailyKey) + 1 else 0

        val clampedHour = hourOfDay.coerceIn(0, 23)
        val hourKey = hourCountKey(clampedHour)
        val newHourCount = store.getInt(hourKey) + 1

        val cutoffDate = date.minusDays((BlockerStatsCalculator.ROLLING_DAYS - 1).toLong())
        val staleKeys = if (isNewDay) {
            store.allKeys().filter { key ->
                if (!key.startsWith(PREFIX_DAILY_SHORTS)) {
                    false
                } else {
                    val parsed = runCatching {
                        LocalDate.parse(key.removePrefix(PREFIX_DAILY_SHORTS))
                    }.getOrNull()
                    parsed == null || parsed.isBefore(cutoffDate)
                }
            }
        } else {
            emptyList()
        }

        store.edit {
            if (isNewDay) {
                putString(KEY_TODAY_DATE, todayIso)
                putInt(KEY_TODAY_TOTAL, 1)
                for (entry in BlockTarget.entries) {
                    putInt(todayTargetKey(entry), if (entry == target) 1 else 0)
                }
                for (staleKey in staleKeys) {
                    remove(staleKey)
                }
            } else {
                putInt(KEY_TODAY_TOTAL, currentTodayTotal + 1)
                putInt(todayTargetKey(target), currentTargetToday + 1)
            }

            putInt(KEY_TOTAL_ALL_TIME, newAllTimeTotal)
            putInt(totalTargetKey(target), newTargetAllTime)

            if (target.isShortVideo) {
                putInt(dailyKey, newDailyShorts)
            }

            putInt(hourKey, newHourCount)
            putLong(KEY_LAST_BLOCKED_EPOCH_MS, nowEpochMs)
        }
    }

    @Synchronized
    fun getSnapshot(today: LocalDate = LocalDate.now()): BlockerStatsSnapshot {
        val todayIso = today.toString()
        val isSameDay = store.getString(KEY_TODAY_DATE) == todayIso

        val byTarget = LinkedHashMap<BlockTarget, TargetStats>(BlockTarget.entries.size)
        val todayCounts = LinkedHashMap<BlockTarget, Int>(BlockTarget.entries.size)
        val totalCounts = LinkedHashMap<BlockTarget, Int>(BlockTarget.entries.size)

        for (target in BlockTarget.entries) {
            val todayCount = if (isSameDay) store.getInt(todayTargetKey(target)) else 0
            val totalCount = store.getInt(totalTargetKey(target))
            byTarget[target] = TargetStats(today = todayCount, total = totalCount)
            todayCounts[target] = todayCount
            totalCounts[target] = totalCount
        }

        val todayTotal = if (isSameDay) store.getInt(KEY_TODAY_TOTAL) else 0
        val allTimeTotal = store.getInt(KEY_TOTAL_ALL_TIME)

        val last7DaysShorts = ArrayList<DailyShortStat>(BlockerStatsCalculator.ROLLING_DAYS)
        for (offset in (BlockerStatsCalculator.ROLLING_DAYS - 1) downTo 0) {
            val d = today.minusDays(offset.toLong())
            last7DaysShorts.add(
                DailyShortStat(
                    date = d,
                    count = store.getInt(dailyShortsKey(d.toString()))
                )
            )
        }

        val hourCounts = IntArray(24) { hour -> store.getInt(hourCountKey(hour)) }
        val peakHour = BlockerStatsCalculator.findPeakHour(hourCounts)
        val lastBlockedEpochMs = store.getLong(KEY_LAST_BLOCKED_EPOCH_MS, 0L).takeIf { it > 0L }

        return BlockerStatsSnapshot(
            todayTotal = todayTotal,
            allTimeTotal = allTimeTotal,
            todaySavedMinutes = BlockerStatsCalculator.calculateSavedMinutes(todayCounts),
            allTimeSavedMinutes = BlockerStatsCalculator.calculateSavedMinutes(totalCounts),
            byTarget = byTarget,
            last7DaysShorts = last7DaysShorts,
            peakHour = peakHour,
            lastBlockedEpochMs = lastBlockedEpochMs
        )
    }

    @Synchronized
    fun resetStats() {
        store.edit { clear() }
    }

    companion object {
        const val PREFS_NAME = "short_blocker_stats_prefs"
        private const val KEY_TODAY_DATE = "today_date"
        private const val KEY_TODAY_TOTAL = "today_total"
        private const val KEY_TOTAL_ALL_TIME = "total_all_time"
        private const val KEY_LAST_BLOCKED_EPOCH_MS = "last_blocked_epoch_ms"
        private const val PREFIX_TODAY_TARGET = "today_target_"
        private const val PREFIX_TOTAL_TARGET = "total_target_"
        private const val PREFIX_DAILY_SHORTS = "daily_shorts_"
        private const val PREFIX_HOUR_COUNT = "hour_count_"

        private fun todayTargetKey(target: BlockTarget): String = "$PREFIX_TODAY_TARGET${target.key}"
        private fun totalTargetKey(target: BlockTarget): String = "$PREFIX_TOTAL_TARGET${target.key}"
        private fun dailyShortsKey(isoDate: String): String = "$PREFIX_DAILY_SHORTS$isoDate"
        private fun hourCountKey(hour: Int): String = "$PREFIX_HOUR_COUNT$hour"
    }
}
