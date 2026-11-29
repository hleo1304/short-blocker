package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsCalculator
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.TargetStats
import org.junit.Assert.assertEquals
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
    }

    @Test
    fun savedTimeCalculator_applies10MinForShortsAnd15MinForGames() {
        assertEquals(0, BlockerStatsCalculator.calculateSavedMinutes(shortBlocks = 0, gameBlocks = 0))
        assertEquals(20, BlockerStatsCalculator.calculateSavedMinutes(shortBlocks = 2, gameBlocks = 0))
        assertEquals(30, BlockerStatsCalculator.calculateSavedMinutes(shortBlocks = 0, gameBlocks = 2))
        assertEquals(
            60,
            BlockerStatsCalculator.calculateSavedMinutes(
                mapOf(
                    BlockTarget.INSTAGRAM_REELS to 2, // 20
                    BlockTarget.YOUTUBE_SHORTS to 1,  // 10
                    BlockTarget.BRAWL_STARS to 1,     // 15
                    BlockTarget.CLASH_OF_CLANS to 1,  // 15
                    BlockTarget.CLASH_ROYALE to 0     // 0
                )
            )
        )
    }

    @Test
    fun formatDurationMinutes_formatsMinutesAndHoursCleanly() {
        assertEquals("0 min", BlockerStatsCalculator.formatDurationMinutes(0))
        assertEquals("45 min", BlockerStatsCalculator.formatDurationMinutes(45))
        assertEquals("1h", BlockerStatsCalculator.formatDurationMinutes(60))
        assertEquals("2h 15min", BlockerStatsCalculator.formatDurationMinutes(135))
    }

    @Test
    fun findPeakHour_returnsNullWhenEmptyAndEarliestMaxWhenPopulated() {
        assertNull(BlockerStatsCalculator.findPeakHour(IntArray(24)))

        val counts = IntArray(24)
        counts[14] = 3
        counts[22] = 5
        counts[23] = 5
        assertEquals(22, BlockerStatsCalculator.findPeakHour(counts))
        assertEquals("22h–23h", BlockerStatsCalculator.formatPeakHourRange(22))
        assertEquals("23h–00h", BlockerStatsCalculator.formatPeakHourRange(23))
        assertEquals("—", BlockerStatsCalculator.formatPeakHourRange(null))
    }

    @Test
    fun formatRelativeLastBlock_formatsElapsedMinutesHoursAndDays() {
        val now = 1_700_000_000_000L
        assertEquals("—", BlockerStatsCalculator.formatRelativeLastBlock(null, now))
        assertEquals("à l'instant", BlockerStatsCalculator.formatRelativeLastBlock(now - 20_000L, now))
        assertEquals("il y a 12 min", BlockerStatsCalculator.formatRelativeLastBlock(now - 12 * 60_000L, now))
        assertEquals("il y a 3 h", BlockerStatsCalculator.formatRelativeLastBlock(now - 3 * 3_600_000L, now))
        assertEquals("il y a 2 j", BlockerStatsCalculator.formatRelativeLastBlock(now - 48 * 3_600_000L, now))
    }

    @Test
    fun dayRollover_resetsTodayCountsWhilePreservingAllTimeTotals() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val day1 = LocalDate.of(2026, 11, 28)
        val day2 = LocalDate.of(2026, 11, 29)

        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = day1, hourOfDay = 21, nowEpochMs = 1_000L)
        stats.recordBlock(BlockTarget.BRAWL_STARS, date = day1, hourOfDay = 22, nowEpochMs = 2_000L)

        val day1Snap = stats.getSnapshot(today = day1)
        assertEquals(2, day1Snap.todayTotal)
        assertEquals(2, day1Snap.allTimeTotal)
        assertEquals(25, day1Snap.todaySavedMinutes)
        assertEquals(25, day1Snap.allTimeSavedMinutes)

        // Reading on a new day resets today counters immediately without writing
        val day2ReadBeforeWrite = stats.getSnapshot(today = day2)
        assertEquals(0, day2ReadBeforeWrite.todayTotal)
        assertEquals(2, day2ReadBeforeWrite.allTimeTotal)
        assertEquals(0, day2ReadBeforeWrite.todaySavedMinutes)
        assertEquals(25, day2ReadBeforeWrite.allTimeSavedMinutes)
        assertEquals(TargetStats(today = 0, total = 1), day2ReadBeforeWrite.byTarget[BlockTarget.INSTAGRAM_REELS])

        // Recording on day2 starts today's count at 1 while preserving all-time
        stats.recordBlock(BlockTarget.YOUTUBE_SHORTS, date = day2, hourOfDay = 22, nowEpochMs = 5_000L)
        val day2Snap = stats.getSnapshot(today = day2)
        assertEquals(1, day2Snap.todayTotal)
        assertEquals(3, day2Snap.allTimeTotal)
        assertEquals(10, day2Snap.todaySavedMinutes)
        assertEquals(35, day2Snap.allTimeSavedMinutes)
        assertEquals(TargetStats(today = 0, total = 1), day2Snap.byTarget[BlockTarget.INSTAGRAM_REELS])
        assertEquals(TargetStats(today = 1, total = 1), day2Snap.byTarget[BlockTarget.YOUTUBE_SHORTS])
        assertEquals(22, day2Snap.peakHour)
        assertEquals(5_000L, day2Snap.lastBlockedEpochMs)
    }

    @Test
    fun sevenDayAggregation_includesOnlyReelsAndShortsAndPrunesOldDays() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 11, 29)
        val tenDaysAgo = today.minusDays(10)
        val threeDaysAgo = today.minusDays(3)

        // Old entry beyond 7-day window
        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = tenDaysAgo, hourOfDay = 9, nowEpochMs = 100L)

        // Within 7-day window: 2 short-video blocks and 2 game blocks on threeDaysAgo
        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = threeDaysAgo, hourOfDay = 18, nowEpochMs = 200L)
        stats.recordBlock(BlockTarget.YOUTUBE_SHORTS, date = threeDaysAgo, hourOfDay = 18, nowEpochMs = 300L)
        stats.recordBlock(BlockTarget.CLASH_OF_CLANS, date = threeDaysAgo, hourOfDay = 18, nowEpochMs = 400L)
        stats.recordBlock(BlockTarget.CLASH_ROYALE, date = threeDaysAgo, hourOfDay = 18, nowEpochMs = 500L)

        // Today: 1 game block + 1 Reel block
        stats.recordBlock(BlockTarget.BRAWL_STARS, date = today, hourOfDay = 20, nowEpochMs = 600L)
        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = today, hourOfDay = 20, nowEpochMs = 700L)

        val snap = stats.getSnapshot(today = today)
        assertEquals(7, snap.last7DaysShorts.size)
        assertEquals(today.minusDays(6), snap.last7DaysShorts.first().date)
        assertEquals(today, snap.last7DaysShorts.last().date)

        val countsByDate = snap.last7DaysShorts.associate { it.date to it.count }
        assertEquals(2, countsByDate[threeDaysAgo]) // Games excluded from 7-day chart
        assertEquals(1, countsByDate[today])        // Brawl Stars excluded from 7-day chart
        assertEquals(0, countsByDate[today.minusDays(1)])

        // Old daily key pruned when today's block was recorded
        assertEquals(false, store.allKeys().contains("daily_shorts_$tenDaysAgo"))
    }

    @Test
    fun resetStats_clearsAllCountersAndHistory() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 11, 29)

        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = today, hourOfDay = 21, nowEpochMs = 9_000L)
        stats.resetStats()

        val snap = stats.getSnapshot(today = today)
        assertEquals(0, snap.todayTotal)
        assertEquals(0, snap.allTimeTotal)
        assertEquals(0, snap.todaySavedMinutes)
        assertEquals(0, snap.allTimeSavedMinutes)
        assertNull(snap.peakHour)
        assertNull(snap.lastBlockedEpochMs)
        assertEquals(0, snap.last7DaysShorts.sumOf { it.count })
    }

    @Test
    fun frenchDayInitial_mapsEveryDayCorrectly() {
        assertEquals("L", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.MONDAY))
        assertEquals("M", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.TUESDAY))
        assertEquals("M", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.WEDNESDAY))
        assertEquals("J", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.THURSDAY))
        assertEquals("V", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.FRIDAY))
        assertEquals("S", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.SATURDAY))
        assertEquals("D", BlockerStatsCalculator.frenchDayInitial(DayOfWeek.SUNDAY))
    }
}
