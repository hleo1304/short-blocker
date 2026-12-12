package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsCalculator
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.DailyTargetMetrics
import com.shortblocker.app.data.StatsMetric
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.TargetPeriodStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class BlockerStatsPreferencesTest {

    private class InMemoryStatsStore : StatsStore {
        private val data = LinkedHashMap<String, Any>()

        override fun getInt(key: String, defaultValue: Int): Int =
            (data[key] as? Int) ?: defaultValue

        override fun getLong(key: String, defaultValue: Long): Long =
            (data[key] as? Long) ?: defaultValue

        override fun getString(key: String, defaultValue: String?): String? =
            (data[key] as? String) ?: defaultValue

        override fun allKeys(): Set<String> = data.keys.toSet()

        override fun edit(block: StatsStoreEditor.() -> Unit) {
            val editor = object : StatsStoreEditor {
                override fun putInt(key: String, value: Int) {
                    data[key] = value
                }

                override fun putLong(key: String, value: Long) {
                    data[key] = value
                }

                override fun putString(key: String, value: String) {
                    data[key] = value
                }

                override fun remove(key: String) {
                    data.remove(key)
                }

                override fun clear() {
                    data.clear()
                }
            }
            editor.block()
        }

        fun seedInt(key: String, value: Int) {
            data[key] = value
        }
    }

    @Test
    fun findPeakHour_returnsNullWhenEmptyAndEarliestMaxWhenPopulated() {
        assertNull(BlockerStatsCalculator.findPeakHour(IntArray(24)))

        val counts = IntArray(24)
        counts[14] = 3
        counts[22] = 5
        counts[23] = 5
        assertEquals(22, BlockerStatsCalculator.findPeakHour(counts))
        assertEquals("22h-23h", BlockerStatsCalculator.formatPeakHourRange(22))
        assertEquals("23h-00h", BlockerStatsCalculator.formatPeakHourRange(23))
        assertEquals("-", BlockerStatsCalculator.formatPeakHourRange(null))
    }

    @Test
    fun formatRelativeLastBlock_formatsElapsedMinutesHoursAndDays() {
        val now = 1_700_000_000_000L
        assertEquals("-", BlockerStatsCalculator.formatRelativeLastBlock(null, now))
        assertEquals("à l'instant", BlockerStatsCalculator.formatRelativeLastBlock(now - 20_000L, now))
        assertEquals("il y a 12 min", BlockerStatsCalculator.formatRelativeLastBlock(now - 12 * 60_000L, now))
        assertEquals("il y a 3 h", BlockerStatsCalculator.formatRelativeLastBlock(now - 3 * 3_600_000L, now))
        assertEquals("il y a 2 j", BlockerStatsCalculator.formatRelativeLastBlock(now - 48 * 3_600_000L, now))
    }

    @Test
    fun formatDurationCompactAndReadable_formatZeroSecondsMinutesAndHours() {
        assertEquals("0", BlockerStatsCalculator.formatDurationCompact(0))
        assertEquals("45s", BlockerStatsCalculator.formatDurationCompact(45))
        assertEquals("12m", BlockerStatsCalculator.formatDurationCompact(12 * 60))
        assertEquals("1h", BlockerStatsCalculator.formatDurationCompact(3_600))
        assertEquals("1h25", BlockerStatsCalculator.formatDurationCompact(85 * 60))

        assertEquals("0 min", BlockerStatsCalculator.formatDurationReadable(0))
        assertEquals("45 s", BlockerStatsCalculator.formatDurationReadable(45))
        assertEquals("12 min", BlockerStatsCalculator.formatDurationReadable(12 * 60))
        assertEquals("1h", BlockerStatsCalculator.formatDurationReadable(3_600))
        assertEquals("1h25", BlockerStatsCalculator.formatDurationReadable(85 * 60))
    }

    @Test
    fun frenchDays_mapInitialAndShortLabelsCorrectly() {
        assertEquals("L", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.MONDAY))
        assertEquals("M", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.TUESDAY))
        assertEquals("M", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.WEDNESDAY))
        assertEquals("J", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.THURSDAY))
        assertEquals("V", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.FRIDAY))
        assertEquals("S", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.SATURDAY))
        assertEquals("D", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.SUNDAY))

        assertEquals("Lun", BlockerStatsCalculator.frenchDayShort(DayOfWeek.MONDAY))
        assertEquals("Mar", BlockerStatsCalculator.frenchDayShort(DayOfWeek.TUESDAY))
        assertEquals("Mer", BlockerStatsCalculator.frenchDayShort(DayOfWeek.WEDNESDAY))
        assertEquals("Jeu", BlockerStatsCalculator.frenchDayShort(DayOfWeek.THURSDAY))
        assertEquals("Ven", BlockerStatsCalculator.frenchDayShort(DayOfWeek.FRIDAY))
        assertEquals("Sam", BlockerStatsCalculator.frenchDayShort(DayOfWeek.SATURDAY))
        assertEquals("Dim", BlockerStatsCalculator.frenchDayShort(DayOfWeek.SUNDAY))
    }

    @Test
    fun rolling7Days_tracksBlocksTimeAndScrollsPerTargetIncludingTikTok() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val day1 = LocalDate.of(2026, 11, 28)
        val day2 = LocalDate.of(2026, 11, 29)

        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = day1, hourOfDay = 21, nowEpochMs = 1_000L)
        stats.recordBlock(BlockTarget.TIKTOK, date = day1, hourOfDay = 21, nowEpochMs = 2_000L)
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 120, date = day1)
        stats.recordScroll(BlockTarget.TIKTOK, count = 15, date = day1)

        stats.recordBlock(BlockTarget.BRAWL_STARS, date = day1, hourOfDay = 22, nowEpochMs = 3_000L)
        stats.recordTimeSeconds(BlockTarget.BRAWL_STARS, deltaSeconds = 300, date = day1)

        val day1Snap = stats.getSnapshot(today = day1)
        assertEquals(3, day1Snap.todayBlocksTotal)
        assertEquals(3, day1Snap.weekBlocksTotal)
        assertEquals(420, day1Snap.todayTimeSecondsTotal)
        assertEquals(420, day1Snap.weekTimeSecondsTotal)
        assertEquals(15, day1Snap.todayScrollsTotal)
        assertEquals(15, day1Snap.weekScrollsTotal)

        assertEquals(
            TargetPeriodStats(
                todayBlocks = 1,
                weekBlocks = 1,
                todayTimeSeconds = 120,
                weekTimeSeconds = 120,
                todayScrolls = 15,
                weekScrolls = 15
            ),
            day1Snap.byTarget[BlockTarget.TIKTOK]
        )

        // Reading on day2 resets today totals immediately while keeping 7-day rolling totals
        val day2ReadBeforeWrite = stats.getSnapshot(today = day2)
        assertEquals(0, day2ReadBeforeWrite.todayBlocksTotal)
        assertEquals(3, day2ReadBeforeWrite.weekBlocksTotal)
        assertEquals(0, day2ReadBeforeWrite.todayTimeSecondsTotal)
        assertEquals(420, day2ReadBeforeWrite.weekTimeSecondsTotal)
        assertEquals(0, day2ReadBeforeWrite.todayScrollsTotal)
        assertEquals(15, day2ReadBeforeWrite.weekScrollsTotal)
        assertEquals(
            TargetPeriodStats(
                todayBlocks = 0,
                weekBlocks = 1,
                todayTimeSeconds = 0,
                weekTimeSeconds = 120,
                todayScrolls = 0,
                weekScrolls = 15
            ),
            day2ReadBeforeWrite.byTarget[BlockTarget.TIKTOK]
        )

        // Recording on day2 updates both today and week totals
        stats.recordBlock(BlockTarget.YOUTUBE_SHORTS, date = day2, hourOfDay = 22, nowEpochMs = 5_000L)
        stats.recordTimeSeconds(BlockTarget.YOUTUBE_SHORTS, deltaSeconds = 90, date = day2)
        stats.recordScroll(BlockTarget.YOUTUBE_SHORTS, count = 8, date = day2)
        // Non-positive deltas are ignored
        stats.recordTimeSeconds(BlockTarget.YOUTUBE_SHORTS, deltaSeconds = 0, date = day2)
        stats.recordScroll(BlockTarget.YOUTUBE_SHORTS, count = -2, date = day2)

        val day2Snap = stats.getSnapshot(today = day2)
        assertEquals(1, day2Snap.todayBlocksTotal)
        assertEquals(4, day2Snap.weekBlocksTotal)
        assertEquals(90, day2Snap.todayTimeSecondsTotal)
        assertEquals(510, day2Snap.weekTimeSecondsTotal)
        assertEquals(8, day2Snap.todayScrollsTotal)
        assertEquals(23, day2Snap.weekScrollsTotal)
        assertEquals(21, day2Snap.peakHour)
        assertEquals(5_000L, day2Snap.lastBlockedEpochMs)

        val day1Stats = day2Snap.last7Days.first { it.date == day1 }
        assertEquals(DailyTargetMetrics(blocks = 1, timeSeconds = 120, scrolls = 15), day1Stats.metricsFor(BlockTarget.TIKTOK))
        assertEquals(2, day1Stats.totalFor(StatsMetric.BLOCKS, BlockTarget.shortVideoTargets))
        assertEquals(1, day1Stats.totalFor(StatsMetric.BLOCKS, BlockTarget.gameTargets))
    }

    @Test
    fun rollingWindow_excludesAndPrunesEntriesOlderThanSevenDays() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 11, 29)
        val sevenDaysAgo = today.minusDays(7)
        val sixDaysAgo = today.minusDays(6)

        // Legacy key and > 7 days entries
        store.seedInt("daily_shorts_$sevenDaysAgo", 5)
        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = sevenDaysAgo, hourOfDay = 9, nowEpochMs = 100L)
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 180, date = sevenDaysAgo)
        stats.recordScroll(BlockTarget.TIKTOK, count = 20, date = sevenDaysAgo)

        // Boundary day (6 days ago -> included in 7-day rolling window)
        stats.recordBlock(BlockTarget.TIKTOK, date = sixDaysAgo, hourOfDay = 18, nowEpochMs = 200L)
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 60, date = sixDaysAgo)
        stats.recordScroll(BlockTarget.TIKTOK, count = 4, date = sixDaysAgo)

        // Today triggers pruning of keys older than today.minusDays(6)
        stats.recordBlock(BlockTarget.YOUTUBE_SHORTS, date = today, hourOfDay = 20, nowEpochMs = 700L)

        val snap = stats.getSnapshot(today = today)
        assertEquals(7, snap.last7Days.size)
        assertEquals(sixDaysAgo, snap.last7Days.first().date)
        assertEquals(today, snap.last7Days.last().date)

        assertEquals(2, snap.weekBlocksTotal)
        assertEquals(60, snap.weekTimeSecondsTotal)
        assertEquals(4, snap.weekScrollsTotal)

        assertFalse(store.allKeys().contains("daily_shorts_$sevenDaysAgo"))
        assertFalse(store.allKeys().contains("daily_blocks_${sevenDaysAgo}_${BlockTarget.INSTAGRAM_REELS.key}"))
        assertFalse(store.allKeys().contains("daily_time_${sevenDaysAgo}_${BlockTarget.TIKTOK.key}"))
        assertFalse(store.allKeys().contains("daily_scrolls_${sevenDaysAgo}_${BlockTarget.TIKTOK.key}"))
    }

    @Test
    fun resetStats_clearsAllCountersAndHistory() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 11, 29)

        stats.recordBlock(BlockTarget.TIKTOK, date = today, hourOfDay = 21, nowEpochMs = 9_000L)
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 180, date = today)
        stats.recordScroll(BlockTarget.TIKTOK, count = 12, date = today)
        stats.resetStats()

        val snap = stats.getSnapshot(today = today)
        assertEquals(0, snap.todayBlocksTotal)
        assertEquals(0, snap.weekBlocksTotal)
        assertEquals(0, snap.todayTimeSecondsTotal)
        assertEquals(0, snap.weekTimeSecondsTotal)
        assertEquals(0, snap.todayScrollsTotal)
        assertEquals(0, snap.weekScrollsTotal)
        assertNull(snap.peakHour)
        assertNull(snap.lastBlockedEpochMs)
        assertEquals(0, snap.byTarget.getValue(BlockTarget.TIKTOK).weekFor(StatsMetric.BLOCKS))
    }
}
