package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsCalculator
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.DailyTargetMetrics
import com.shortblocker.app.data.SessionTimeAccumulator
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

        fun seedLong(key: String, value: Long) {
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
        assertEquals("1 s", BlockerStatsCalculator.formatDurationReadable(1))
        assertEquals("42 s", BlockerStatsCalculator.formatDurationReadable(42))
        assertEquals("45 s", BlockerStatsCalculator.formatDurationReadable(45))
        assertEquals("59 s", BlockerStatsCalculator.formatDurationReadable(59))
        assertEquals("1 min", BlockerStatsCalculator.formatDurationReadable(60))
        assertEquals("14 min", BlockerStatsCalculator.formatDurationReadable(840))
        assertEquals("12 min", BlockerStatsCalculator.formatDurationReadable(12 * 60))
        assertEquals("1h", BlockerStatsCalculator.formatDurationReadable(3_600))
        assertEquals("1h25", BlockerStatsCalculator.formatDurationReadable(85 * 60))
    }

    @Test
    fun sessionTimeAccumulator_preservesSubSecondRemaindersAcrossShortSessions() {
        val accumulator = SessionTimeAccumulator()
        var totalFlushedSeconds = 0
        repeat(19) {
            totalFlushedSeconds += accumulator.addElapsedMs(BlockTarget.INSTAGRAM_REELS, 400L)
        }
        assertEquals(7, totalFlushedSeconds)
        assertEquals(600L, accumulator.pendingMs(BlockTarget.INSTAGRAM_REELS))
        assertEquals(0L, accumulator.pendingMs(BlockTarget.YOUTUBE_SHORTS))

        // Non-positive deltas are ignored
        assertEquals(0, accumulator.addElapsedMs(BlockTarget.INSTAGRAM_REELS, 0L))
        assertEquals(0, accumulator.addElapsedMs(BlockTarget.INSTAGRAM_REELS, -250L))
        assertEquals(600L, accumulator.pendingMs(BlockTarget.INSTAGRAM_REELS))

        // Next 400 ms completes the 8th second cleanly
        assertEquals(1, accumulator.addElapsedMs(BlockTarget.INSTAGRAM_REELS, 400L))
        assertEquals(0L, accumulator.pendingMs(BlockTarget.INSTAGRAM_REELS))

        // Per-target isolation and clear
        assertEquals(1, accumulator.addElapsedMs(BlockTarget.YOUTUBE_SHORTS, 1_500L))
        assertEquals(500L, accumulator.pendingMs(BlockTarget.YOUTUBE_SHORTS))
        accumulator.clear(BlockTarget.YOUTUBE_SHORTS)
        assertEquals(0L, accumulator.pendingMs(BlockTarget.YOUTUBE_SHORTS))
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
    fun perMetricAndPerTarget_tracksPeakHoursLastActivityAndHelpers() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val day1 = LocalDate.of(2026, 11, 28)
        val day2 = LocalDate.of(2026, 11, 29)

        // Blocks: TikTok peaks at hour 10 (2 blocks), Insta Reels at hour 20 (1 block)
        stats.recordBlock(BlockTarget.TIKTOK, date = day1, hourOfDay = 10, nowEpochMs = 5_000L)
        stats.recordBlock(BlockTarget.TIKTOK, date = day2, hourOfDay = 10, nowEpochMs = 9_000L)
        // Out-of-order / smaller or non-positive timestamps must not regress last activity
        stats.recordBlock(BlockTarget.INSTAGRAM_REELS, date = day1, hourOfDay = 20, nowEpochMs = 4_000L)
        stats.recordBlock(BlockTarget.TIKTOK, date = day1, hourOfDay = 11, nowEpochMs = 3_000L)
        stats.recordBlock(BlockTarget.TIKTOK, date = day1, hourOfDay = 11, nowEpochMs = 0L)

        // Time seconds: Insta Reels peaks at hour 14 (600s), TikTok at hour 15 (300s)
        stats.recordTimeSeconds(BlockTarget.INSTAGRAM_REELS, deltaSeconds = 600, date = day1, hourOfDay = 14, nowEpochMs = 12_000L)
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 300, date = day2, hourOfDay = 15, nowEpochMs = 15_000L)
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 50, date = day1, hourOfDay = 15, nowEpochMs = 7_000L)

        // Scrolls: TikTok peaks at hour 22 (40 scrolls), YouTube Shorts at hour 8 (15 scrolls)
        stats.recordScroll(BlockTarget.TIKTOK, count = 40, date = day2, hourOfDay = 22, nowEpochMs = 25_000L)
        stats.recordScroll(BlockTarget.YOUTUBE_SHORTS, count = 15, date = day1, hourOfDay = 8, nowEpochMs = 18_000L)

        val snap = stats.getSnapshot(today = day2)

        // Global per-metric peak hours and last activity (tie at hours 10 and 11 picks earliest hour 10)
        assertEquals(10, snap.peakHourFor(StatsMetric.BLOCKS))
        assertEquals(14, snap.peakHourFor(StatsMetric.TIME_SECONDS))
        assertEquals(22, snap.peakHourFor(StatsMetric.SCROLLS))
        assertEquals(9_000L, snap.lastActivityEpochMsFor(StatsMetric.BLOCKS))
        assertEquals(15_000L, snap.lastActivityEpochMsFor(StatsMetric.TIME_SECONDS))
        assertEquals(25_000L, snap.lastActivityEpochMsFor(StatsMetric.SCROLLS))

        // Per-target peak hours and last activity (TikTok ties at hours 10 and 11 -> earliest hour 10)
        assertEquals(10, snap.peakHourFor(StatsMetric.BLOCKS, BlockTarget.TIKTOK))
        assertEquals(20, snap.peakHourFor(StatsMetric.BLOCKS, BlockTarget.INSTAGRAM_REELS))
        assertEquals(14, snap.peakHourFor(StatsMetric.TIME_SECONDS, BlockTarget.INSTAGRAM_REELS))
        assertEquals(15, snap.peakHourFor(StatsMetric.TIME_SECONDS, BlockTarget.TIKTOK))
        assertEquals(8, snap.peakHourFor(StatsMetric.SCROLLS, BlockTarget.YOUTUBE_SHORTS))
        assertNull(snap.peakHourFor(StatsMetric.SCROLLS, BlockTarget.BRAWL_STARS))

        assertEquals(9_000L, snap.lastActivityEpochMsFor(StatsMetric.BLOCKS, BlockTarget.TIKTOK))
        assertEquals(4_000L, snap.lastActivityEpochMsFor(StatsMetric.BLOCKS, BlockTarget.INSTAGRAM_REELS))
        assertEquals(15_000L, snap.lastActivityEpochMsFor(StatsMetric.TIME_SECONDS, BlockTarget.TIKTOK))
        assertEquals(12_000L, snap.lastActivityEpochMsFor(StatsMetric.TIME_SECONDS, BlockTarget.INSTAGRAM_REELS))
        assertEquals(25_000L, snap.lastActivityEpochMsFor(StatsMetric.SCROLLS, BlockTarget.TIKTOK))
        assertEquals(18_000L, snap.lastActivityEpochMsFor(StatsMetric.SCROLLS, BlockTarget.YOUTUBE_SHORTS))
        assertNull(snap.lastActivityEpochMsFor(StatsMetric.SCROLLS, BlockTarget.BRAWL_STARS))

        // todayTotalFor & weekTotalFor helpers (both global and filtered)
        assertEquals(1, snap.todayTotalFor(StatsMetric.BLOCKS))
        assertEquals(5, snap.weekTotalFor(StatsMetric.BLOCKS))
        assertEquals(1, snap.todayTotalFor(StatsMetric.BLOCKS, BlockTarget.TIKTOK))
        assertEquals(4, snap.weekTotalFor(StatsMetric.BLOCKS, BlockTarget.TIKTOK))
        assertEquals(300, snap.todayTotalFor(StatsMetric.TIME_SECONDS, BlockTarget.TIKTOK))
        assertEquals(350, snap.weekTotalFor(StatsMetric.TIME_SECONDS, BlockTarget.TIKTOK))
        assertEquals(950, snap.weekTotalFor(StatsMetric.TIME_SECONDS))
        assertEquals(40, snap.todayTotalFor(StatsMetric.SCROLLS, BlockTarget.TIKTOK))
        assertEquals(55, snap.weekTotalFor(StatsMetric.SCROLLS))
    }

    @Test
    fun historicalWrite_doesNotRollPruneDateBackwardsAndOverflowSaturatesSafely() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val day1 = LocalDate.of(2026, 11, 20)
        val day2 = LocalDate.of(2026, 11, 29)
        val sixDaysBeforeDay2 = day2.minusDays(6) // 2026-11-23

        // Write on day2 sets last_prune_date = 2026-11-29
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 100, date = day2, hourOfDay = 12, nowEpochMs = 2_000L)
        assertEquals(day2.toString(), store.getString("last_prune_date"))

        // Backdated write on day1 must NOT roll last_prune_date backwards
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 50, date = day1, hourOfDay = 12, nowEpochMs = 1_000L)
        assertEquals(day2.toString(), store.getString("last_prune_date"))

        // Saturating addition prevents Int overflow
        store.seedInt("daily_time_${sixDaysBeforeDay2}_${BlockTarget.TIKTOK.key}", Int.MAX_VALUE - 10)
        stats.recordTimeSeconds(BlockTarget.TIKTOK, deltaSeconds = 50, date = sixDaysBeforeDay2, hourOfDay = 12, nowEpochMs = 3_000L)
        val snap = stats.getSnapshot(today = day2)
        assertEquals(Int.MAX_VALUE, snap.weekTimeSecondsTotal)
        assertEquals(Int.MAX_VALUE, snap.weekTotalFor(StatsMetric.TIME_SECONDS, BlockTarget.TIKTOK))
    }

    @Test
    fun calculatorEdgeCases_handleOutOfBoundsHoursAndFutureTimestamps() {
        assertEquals("-", BlockerStatsCalculator.formatPeakHourRange(-1))
        assertEquals("-", BlockerStatsCalculator.formatPeakHourRange(24))
        assertEquals("00h-01h", BlockerStatsCalculator.formatPeakHourRange(0))

        val now = 1_700_000_000_000L
        assertEquals("-", BlockerStatsCalculator.formatRelativeLastBlock(0L, now))
        assertEquals("-", BlockerStatsCalculator.formatRelativeLastBlock(-5L, now))
        assertEquals("à l'instant", BlockerStatsCalculator.formatRelativeLastBlock(now + 10_000L, now))
        assertEquals("0", BlockerStatsCalculator.formatDurationCompact(-10))
        assertEquals("0 min", BlockerStatsCalculator.formatDurationReadable(-10))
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

    @Test
    fun legacyGameStats_migrateTransparentlyToCanonicalGenericAppKeysAndRejectScrollsOnNonShortTargets() {
        val store = InMemoryStatsStore()
        val today = LocalDate.of(2026, 12, 18)
        val yesterday = today.minusDays(1)

        // Seed legacy v1.1.0 stats keys for brawl_stars and clash_royale
        store.seedInt("daily_blocks_${yesterday}_brawl_stars", 4)
        store.seedInt("daily_time_${yesterday}_brawl_stars", 900)
        store.seedInt("daily_blocks_${today}_clash_royale", 2)
        store.seedInt("daily_time_${today}_clash_royale", 300)
        store.seedInt("hour_blocks_brawl_stars_21", 4)
        store.seedInt("hour_time_brawl_stars_21", 900)
        store.seedLong("last_blocked_brawl_stars_epoch_ms", 123_456L)
        store.seedLong("last_time_brawl_stars_epoch_ms", 234_567L)

        val stats = BlockerStatsPreferences(store)
        val customApp = BlockTarget.forAppPackage("com.discord")!!

        // Record activity on YouTube Videos and a dynamic custom app
        stats.recordBlock(BlockTarget.YOUTUBE_VIDEOS, date = today, hourOfDay = 15, nowEpochMs = 300_000L)
        stats.recordTimeSeconds(BlockTarget.YOUTUBE_VIDEOS, deltaSeconds = 600, date = today, hourOfDay = 15, nowEpochMs = 300_000L)
        stats.recordScroll(BlockTarget.YOUTUBE_VIDEOS, count = 50, date = today) // must be ignored!

        stats.recordBlock(customApp, date = today, hourOfDay = 16, nowEpochMs = 400_000L)
        stats.recordTimeSeconds(customApp, deltaSeconds = 120, date = today, hourOfDay = 16, nowEpochMs = 400_000L)
        stats.recordScroll(customApp, count = 25, date = today) // must be ignored!

        val snap = stats.getSnapshot(today = today)

        // Legacy keys are deleted and data is preserved under BlockTarget.BRAWL_STARS ("app:com.supercell.brawlstars")
        assertFalse(store.allKeys().contains("daily_blocks_${yesterday}_brawl_stars"))
        assertFalse(store.allKeys().contains("hour_blocks_brawl_stars_21"))
        assertEquals(4, snap.weekTotalFor(StatsMetric.BLOCKS, BlockTarget.BRAWL_STARS))
        assertEquals(900, snap.weekTotalFor(StatsMetric.TIME_SECONDS, BlockTarget.BRAWL_STARS))
        assertEquals(21, snap.peakHourFor(StatsMetric.BLOCKS, BlockTarget.BRAWL_STARS))
        assertEquals(123_456L, snap.lastActivityEpochMsFor(StatsMetric.BLOCKS, BlockTarget.BRAWL_STARS))
        assertEquals(2, snap.todayTotalFor(StatsMetric.BLOCKS, BlockTarget.CLASH_ROYALE))
        assertEquals(300, snap.todayTotalFor(StatsMetric.TIME_SECONDS, BlockTarget.CLASH_ROYALE))

        // YouTube Videos & custom app tracked blocks/time, zero scrolls
        assertEquals(1, snap.todayTotalFor(StatsMetric.BLOCKS, BlockTarget.YOUTUBE_VIDEOS))
        assertEquals(600, snap.todayTotalFor(StatsMetric.TIME_SECONDS, BlockTarget.YOUTUBE_VIDEOS))
        assertEquals(0, snap.todayTotalFor(StatsMetric.SCROLLS, BlockTarget.YOUTUBE_VIDEOS))
        assertEquals(1, snap.todayTotalFor(StatsMetric.BLOCKS, customApp))
        assertEquals(120, snap.todayTotalFor(StatsMetric.TIME_SECONDS, customApp))
        assertEquals(0, snap.todayScrollsTotal)
        assertEquals(0, snap.weekScrollsTotal)
    }

    @Test
    fun hourlyBucketsAndRapidBursts_enforceRolling7DayWindowAndFilterHiddenTargets() {
        val store = InMemoryStatsStore()
        val stats = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 12, 20)
        val eightDaysBack = today.minusDays(7) // outside 7-day rolling window
        val yesterday = today.minusDays(1)
        val tOld = 1_700_000_000_000L
        val tYesterday = tOld + 6L * 86_400_000L
        val tToday = tOld + 7L * 86_400_000L

        // Old data (outside 7d): hour 9, 1 rapid burst (30s apart), 100 scrolls
        stats.recordBlock(BlockTarget.InstagramReels, date = eightDaysBack, hourOfDay = 9, nowEpochMs = tOld)
        stats.recordBlock(BlockTarget.InstagramReels, date = eightDaysBack, hourOfDay = 9, nowEpochMs = tOld + 30_000L)
        stats.recordScroll(BlockTarget.InstagramReels, count = 100, date = eightDaysBack, hourOfDay = 9, nowEpochMs = tOld + 40_000L)
        stats.recordTimeSeconds(BlockTarget.InstagramReels, deltaSeconds = 500, date = eightDaysBack, hourOfDay = 9, nowEpochMs = tOld + 50_000L)

        // Recent data (inside 7d):
        // InstagramReels peaks at hour 10 (3 blocks: 1 rapid burst yesterday + 1 standalone block today at tToday + 50_000L)
        stats.recordBlock(BlockTarget.InstagramReels, date = yesterday, hourOfDay = 10, nowEpochMs = tYesterday)
        stats.recordBlock(BlockTarget.InstagramReels, date = yesterday, hourOfDay = 10, nowEpochMs = tYesterday + 20_000L) // rapid burst!
        stats.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 10, nowEpochMs = tToday + 50_000L)
        stats.recordScroll(BlockTarget.InstagramReels, count = 25, date = today, hourOfDay = 10, nowEpochMs = tToday + 50_000L)

        // TikTok and YouTube Shorts peak together at hour 21 (2 + 2 = 4 blocks at 21h, > 10 min apart -> not rapid)
        stats.recordBlock(BlockTarget.TikTok, date = yesterday, hourOfDay = 21, nowEpochMs = tYesterday + 10_000L)
        stats.recordBlock(BlockTarget.TikTok, date = today, hourOfDay = 21, nowEpochMs = tToday + 15_000L)
        stats.recordBlock(BlockTarget.YoutubeShorts, date = today, hourOfDay = 21, nowEpochMs = tToday - 600_000L)
        stats.recordBlock(BlockTarget.YoutubeShorts, date = today, hourOfDay = 21, nowEpochMs = tToday + 35_000L)

        val raw = stats.getNerdStatsRawData(today = today)
        val snap = raw.snapshot

        // Old hour 9 data and old rapid burst MUST be excluded & pruned; hourly totals MUST match 7-day totals!
        assertEquals(0, raw.globalHourlyByMetric.getValue(StatsMetric.BLOCKS)[9])
        assertEquals(0, raw.globalHourlyByMetric.getValue(StatsMetric.SCROLLS)[9])
        assertEquals(0, raw.globalHourlyByMetric.getValue(StatsMetric.TIME_SECONDS)[9])
        assertEquals(snap.weekBlocksTotal, raw.globalHourlyByMetric.getValue(StatsMetric.BLOCKS).sum())
        assertEquals(snap.weekScrollsTotal, raw.globalHourlyByMetric.getValue(StatsMetric.SCROLLS).sum())
        assertEquals(1, raw.rapidBlockCountGlobal)
        assertFalse(store.allKeys().any { it.contains(eightDaysBack.toString()) })

        // Filtered peakHourFor / lastActivityEpochMsFor exclude hidden targets cleanly
        val onlyInsta = listOf(BlockTarget.InstagramReels)
        val withoutInsta = listOf(BlockTarget.TikTok, BlockTarget.YoutubeShorts)
        assertEquals(10, snap.peakHourFor(StatsMetric.BLOCKS, onlyInsta))
        assertEquals(tToday + 50_000L, snap.lastActivityEpochMsFor(StatsMetric.BLOCKS, onlyInsta))

        assertEquals(21, snap.peakHourFor(StatsMetric.BLOCKS, withoutInsta))
        assertEquals(tToday + 35_000L, snap.lastActivityEpochMsFor(StatsMetric.BLOCKS, withoutInsta))

        assertNull(snap.peakHourFor(StatsMetric.BLOCKS, emptyList()))
        assertNull(snap.lastActivityEpochMsFor(StatsMetric.BLOCKS, emptyList()))
    }

    @Test
    fun legacyAllTimeRapidBlocksAndSessionCounts_doNotLeakOnceRollingDataExists() {
        val store = InMemoryStatsStore()
        val today = LocalDate.of(2026, 12, 20)
        val eightDaysBack = today.minusDays(7)
        val tOld = 1_700_000_000_000L
        val tToday = tOld + 7L * 86_400_000L

        // Pre-seed legacy all-time counters from an older app version
        store.edit {
            putInt("legacy_games_migrated_v1", 1)
            putInt("rapid_blocks_total", 45)
            putInt("rapid_blocks_instagram_reels", 45)
            putInt("session_count_instagram_reels", 120)
        }

        val stats = BlockerStatsPreferences(store)
        // Record 3 calm (non-rapid, 20 min apart) blocks today -> creates daily_hour_blocks_* but NO daily_rapid_blocks_*
        stats.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 10, nowEpochMs = tToday)
        stats.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 11, nowEpochMs = tToday + 1_200_000L)
        stats.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 12, nowEpochMs = tToday + 2_400_000L)

        // Simulate a session that started 7 days ago and continued past midnight into 6 days ago (within 7d window)
        stats.recordTimeSeconds(BlockTarget.InstagramReels, deltaSeconds = 120, date = eightDaysBack, hourOfDay = 23, nowEpochMs = tOld)
        stats.recordTimeSeconds(BlockTarget.InstagramReels, deltaSeconds = 300, date = eightDaysBack.plusDays(1), hourOfDay = 0, nowEpochMs = tOld + 10_000L)

        val raw = stats.getNerdStatsRawData(today = today)
        // Legacy all-time rapid_blocks_total=45 MUST NOT leak into rolling 7d window with 0 rapid bursts
        assertEquals(0, raw.rapidBlockCountGlobal)
        assertEquals(0, raw.rapidBlockCountsByTarget[BlockTarget.InstagramReels])
        // Legacy all-time session_count=120 MUST NOT leak when rolling day has time without day-local session start
        assertEquals(1, raw.sessionCountsByTarget[BlockTarget.InstagramReels])
    }
}
