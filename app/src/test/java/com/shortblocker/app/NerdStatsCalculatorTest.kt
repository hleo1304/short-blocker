package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.DailyLimitSchedule
import com.shortblocker.app.data.DailyStats
import com.shortblocker.app.data.DailyTargetMetrics
import com.shortblocker.app.data.NerdStatsCalculator
import com.shortblocker.app.data.ProtectionStreakEngine
import com.shortblocker.app.data.ProtectionStreakState
import com.shortblocker.app.data.StatsMetric
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class NerdStatsCalculatorTest {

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
    fun emptyStore_reportsCollectingStateWithNoFabricatedNumbers() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 12, 19)

        val raw = prefs.getNerdStatsRawData(today = today)
        val report = NerdStatsCalculator.compute(raw, generatedAtIso = "2026-12-19T22:00:00")

        assertFalse(report.hasHourlyData)
        assertFalse(report.hasAnyData)
        assertEquals(0, report.totalWeekBlocks)
        assertEquals(0, report.totalWeekTimeSeconds)
        assertEquals(0, report.totalWeekScrolls)
        assertNull(report.scrollSpeedPerMinute)
        assertNull(report.globalAverageSessionSeconds)
        assertNull(report.impulsivity.indexScore)
        assertNull(report.impulsivity.peakHourConcentrationPercent)
        assertEquals(0, report.impulsivity.rapidRepeatBlocks)
        assertNull(report.quotaStreakDays)
        assertEquals(0, report.estimatedProtectedSeconds)
        assertTrue(report.targetTimeShares.isEmpty())
        assertTrue(report.usageTransfers.isEmpty())
        assertEquals(24, report.globalHourlyByMetric.getValue(StatsMetric.BLOCKS).size)
    }

    @Test
    fun backwardCompatibility_legacyDailyKeysWithoutHourlyOrSessionKeys_doNotCrashOrFabricate() {
        val store = InMemoryStatsStore()
        val today = LocalDate.of(2026, 12, 19)
        store.seedInt("daily_blocks_${today}_${BlockTarget.KEY_INSTAGRAM_REELS}", 4)
        store.seedInt("daily_time_${today}_${BlockTarget.KEY_INSTAGRAM_REELS}", 240)
        store.seedInt("daily_scrolls_${today}_${BlockTarget.KEY_INSTAGRAM_REELS}", 48)

        val prefs = BlockerStatsPreferences(store)
        val raw = prefs.getNerdStatsRawData(today = today)
        val report = NerdStatsCalculator.compute(raw)

        assertFalse(raw.hasHourlyData)
        assertFalse(report.hasHourlyData)
        assertTrue(report.hasAnyData)
        assertEquals(4, report.totalWeekBlocks)
        assertEquals(240, report.totalWeekTimeSeconds)
        assertEquals(48, report.totalWeekScrolls)
        assertEquals(12.0, report.scrollSpeedPerMinute ?: 0.0, 0.01)
        assertNull(report.globalAverageSessionSeconds)
        assertEquals(4 * 180, report.estimatedProtectedSeconds)
    }

    @Test
    fun sessionAndRapidBurstTracking_recordsAccuratelyAndResetsCleanly() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 12, 19)
        val t0 = 1_700_000_000_000L

        // Two rapid blocks within 5 minutes (1 rapid burst), then a 3rd block 10 min later (not rapid)
        prefs.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 21, nowEpochMs = t0)
        prefs.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 21, nowEpochMs = t0 + 90_000L)
        prefs.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 22, nowEpochMs = t0 + 700_000L)

        // Session 1: two slices 10s apart (same session)
        prefs.recordTimeSeconds(BlockTarget.InstagramReels, deltaSeconds = 30, date = today, hourOfDay = 21, nowEpochMs = t0)
        prefs.recordTimeSeconds(BlockTarget.InstagramReels, deltaSeconds = 30, date = today, hourOfDay = 21, nowEpochMs = t0 + 10_000L)
        // Session 2: 2 minutes later (new session)
        prefs.recordTimeSeconds(BlockTarget.InstagramReels, deltaSeconds = 120, date = today, hourOfDay = 21, nowEpochMs = t0 + 130_000L)

        val raw = prefs.getNerdStatsRawData(today = today)
        assertTrue(raw.hasHourlyData)
        assertEquals(1, raw.rapidBlockCountGlobal)
        assertEquals(1, raw.rapidBlockCountsByTarget[BlockTarget.InstagramReels])
        assertEquals(2, raw.sessionCountsByTarget[BlockTarget.InstagramReels])
        assertEquals(2, raw.globalHourlyByMetric.getValue(StatsMetric.BLOCKS)[21])
        assertEquals(1, raw.globalHourlyByMetric.getValue(StatsMetric.BLOCKS)[22])

        val report = NerdStatsCalculator.compute(raw)
        assertEquals(90.0, report.averageSessionSecondsByTarget[BlockTarget.InstagramReels] ?: 0.0, 0.01)
        assertEquals(90.0, report.globalAverageSessionSeconds ?: 0.0, 0.01)
        // Basis rounds 90s (1.5 min) to whole minutes (2 min = 120s) so displayed basis matches total exactly
        assertEquals(120, report.estimatedSecondsPerBlockBasis)
        assertEquals(0, report.estimatedSecondsPerBlockBasis % 60)
        assertEquals(3 * 120, report.estimatedProtectedSeconds)
        assertNotNull(report.impulsivity.indexScore)
        assertTrue((report.impulsivity.indexScore ?: -1) in 0..100)
        assertEquals(21, report.hourlyPeakByMetric[StatsMetric.BLOCKS])

        prefs.resetStats()
        val afterReset = prefs.getNerdStatsRawData(today = today)
        assertFalse(afterReset.hasHourlyData)
        assertEquals(0, afterReset.rapidBlockCountGlobal)
        assertEquals(0, afterReset.sessionCountsByTarget[BlockTarget.InstagramReels] ?: 0)
    }

    @Test
    fun advancedMetrics_weekdayWeekend_rollingTrend_quotaStreak_andUsageTransfer() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        // Sunday Dec 20, 2026 -> 7-day window is Mon Dec 14 .. Sun Dec 20 (5 weekdays + 2 weekend days)
        val sunday = LocalDate.of(2026, 12, 20)
        val reddit = BlockTarget.GenericApp("com.reddit.frontpage")
        var clock = 1_700_000_000_000L

        // Mon-Thu (previous 4 days): low short blocks (1/day), low Reddit time (60s/day)
        for (offset in 6 downTo 3) {
            val day = sunday.minusDays(offset.toLong())
            prefs.recordBlock(BlockTarget.YoutubeShorts, date = day, hourOfDay = 12, nowEpochMs = clock)
            clock += 600_000L
            prefs.recordTimeSeconds(BlockTarget.YoutubeShorts, deltaSeconds = 120, date = day, hourOfDay = 12, nowEpochMs = clock)
            prefs.recordScroll(BlockTarget.YoutubeShorts, count = 20, date = day, hourOfDay = 12, nowEpochMs = clock)
            prefs.recordTimeSeconds(reddit, deltaSeconds = 60, date = day, hourOfDay = 13, nowEpochMs = clock)
            clock += 600_000L
        }

        // Fri (weekday) + Sat + Sun (weekend): high short blocks (6/day) and high Reddit time (600s/day)
        // Note: on Friday we exceed Reddit's 5-min quota (300s) so quota streak should stop at 2 days (Sat + Sun)!
        for (offset in 2 downTo 0) {
            val day = sunday.minusDays(offset.toLong())
            repeat(6) {
                prefs.recordBlock(BlockTarget.YoutubeShorts, date = day, hourOfDay = 20, nowEpochMs = clock)
                clock += 60_000L
            }
            val redditSeconds = if (day.dayOfWeek == DayOfWeek.FRIDAY) 600 else 240
            prefs.recordTimeSeconds(reddit, deltaSeconds = redditSeconds, date = day, hourOfDay = 20, nowEpochMs = clock)
            clock += 600_000L
            prefs.recordTimeSeconds(BlockTarget.YoutubeShorts, deltaSeconds = 180, date = day, hourOfDay = 20, nowEpochMs = clock)
            prefs.recordScroll(BlockTarget.YoutubeShorts, count = 45, date = day, hourOfDay = 20, nowEpochMs = clock)
            clock += 600_000L
        }

        val schedules = mapOf<BlockTarget, DailyLimitSchedule>(
            reddit to DailyLimitSchedule.uniform(5) // 5 minutes = 300s
        )
        val raw = prefs.getNerdStatsRawData(today = sunday, configuredTargets = BlockTarget.builtInSpecialTargets + reddit)
        val report = NerdStatsCalculator.compute(
            raw = raw,
            dailyLimitSchedules = schedules,
            generatedAtIso = "2026-12-20T21:00:00"
        )

        // Quota streak: Sun (today, incomplete) excluded, Sat (240 <= 300) passed, Fri violated (600 > 300) -> 1 completed day
        assertEquals(1, report.quotaStreakDays)

        // Rolling trend: recent 3d (18 blocks -> 6.0/day) vs previous 4d (4 blocks -> 1.0/day) => +500%
        assertEquals(3, report.rollingTrend.recentDaysCount)
        assertEquals(4, report.rollingTrend.previousDaysCount)
        assertEquals(18, report.rollingTrend.recentBlocks)
        assertEquals(4, report.rollingTrend.previousBlocks)
        assertEquals(6.0, report.rollingTrend.recentAvgBlocksPerDay, 0.01)
        assertEquals(1.0, report.rollingTrend.previousAvgBlocksPerDay, 0.01)
        assertEquals(500.0, report.rollingTrend.blocksDeltaPercent ?: 0.0, 0.1)

        // Weekday vs weekend: weekdays have 1+1+1+1+6 = 10 blocks (avg 2.0), weekend has 6+6 = 12 (avg 6.0) -> ratio 3.0x
        assertEquals(2.0, report.weekdayVsWeekend.weekdayAvgBlocks, 0.01)
        assertEquals(6.0, report.weekdayVsWeekend.weekendAvgBlocks, 0.01)
        assertEquals(3.0, report.weekdayVsWeekend.blocksRatioWeekendToWeekday ?: 0.0, 0.01)

        // Time shares sum to 100%
        assertTrue(report.targetTimeShares.isNotEmpty())
        val shareSum = report.targetTimeShares.sumOf { it.sharePercent }
        assertEquals(100.0, shareSum, 0.01)

        // Usage transfer detects Reddit higher on high-block days (avg 360s) vs low-block days (avg 60s)
        val redditTransfer = report.usageTransfers.firstOrNull { it.substituteTarget == reddit }
        assertNotNull(redditTransfer)
        assertEquals(BlockTarget.YoutubeShorts, redditTransfer?.sourceShortVideoTarget)
        assertEquals(6.0, redditTransfer?.liftRatio ?: 0.0, 0.01)
    }

    @Test
    fun computeQuotaStreak_toleratesWatchdogFlushOvershootExcludesIncompleteTodayAndSupportsMultiWeekHistory() {
        val reddit = BlockTarget.GenericApp("com.reddit.frontpage")
        val schedules = mapOf<BlockTarget, DailyLimitSchedule>(
            reddit to DailyLimitSchedule.uniform(15) // 15 min = 900s, tolerance = +10s -> 910s allowed
        )
        val today = LocalDate.of(2026, 12, 20)

        // 14 days history (days 1..13 completed + day 14 = today):
        // Day -1 (yesterday) has 908s (within 10s watchdog flush tolerance -> MUST NOT break streak!)
        val days = (13 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val seconds = when (offset) {
                0 -> 100 // today still in progress -> excluded from count
                1 -> 908 // 8s watchdog overshoot -> tolerated
                2 -> 910 // exact tolerance boundary -> tolerated
                else -> 600
            }
            DailyStats(date = date, byTarget = mapOf(reddit to DailyTargetMetrics(timeSeconds = seconds)))
        }
        assertEquals(13, NerdStatsCalculator.computeQuotaStreak(days, schedules, today = today))

        // 11s overshoot (911s > 910s) on day -3 breaks streak after 2 completed days (day -1 and day -2)
        val daysWithViolation = days.map { d ->
            if (d.date == today.minusDays(3)) {
                d.copy(byTarget = mapOf(reddit to DailyTargetMetrics(timeSeconds = 911)))
            } else {
                d
            }
        }
        assertEquals(2, NerdStatsCalculator.computeQuotaStreak(daysWithViolation, schedules, today = today))

        // Violating today immediately drops streak to 0
        val daysWithTodayViolation = days.map { d ->
            if (d.date == today) {
                d.copy(byTarget = mapOf(reddit to DailyTargetMetrics(timeSeconds = 915)))
            } else {
                d
            }
        }
        assertEquals(0, NerdStatsCalculator.computeQuotaStreak(daysWithTodayViolation, schedules, today = today))
    }

    @Test
    fun quotaStreakBeyondSevenDays_persistsThroughArchiveWhenDailyKeysPrune() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        val reddit = BlockTarget.GenericApp("com.reddit.frontpage")
        val schedules = mapOf<BlockTarget, DailyLimitSchedule>(
            reddit to DailyLimitSchedule.uniform(10) // 600s
        )
        val startDate = LocalDate.of(2026, 12, 1)
        var clock = 1_700_000_000_000L

        // Record 12 consecutive days within quota (days 1..5 will be pruned from daily_time_* and archived)
        for (i in 0 until 12) {
            val day = startDate.plusDays(i.toLong())
            prefs.recordTimeSeconds(reddit, deltaSeconds = 300, date = day, hourOfDay = 19, nowEpochMs = clock)
            clock += 86_400_000L
        }
        val today = startDate.plusDays(11) // Dec 12
        // Confirm older daily_time_* keys were pruned out of the 7-day rolling store
        assertFalse(store.allKeys().contains("daily_time_${startDate}_${reddit.key}"))

        val raw = prefs.getNerdStatsRawData(today = today, configuredTargets = BlockTarget.builtInSpecialTargets + reddit)
        val report = NerdStatsCalculator.compute(raw, dailyLimitSchedules = schedules)
        // 11 completed days (Dec 1..Dec 11), excluding today (Dec 12)
        assertEquals(11, report.quotaStreakDays)

        // Fresh install with quota configured today and 0 prior history returns 0 (never fake 6)
        val freshPrefs = BlockerStatsPreferences(InMemoryStatsStore())
        val freshReport = NerdStatsCalculator.compute(
            raw = freshPrefs.getNerdStatsRawData(today = today, configuredTargets = BlockTarget.builtInSpecialTargets + reddit),
            dailyLimitSchedules = schedules
        )
        assertEquals(0, freshReport.quotaStreakDays)
    }

    @Test
    fun protectionStreak_preservesStreakDuring30MinGracePeriodAndResetsAfter30Min() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        val day1 = LocalDate.of(2026, 12, 1)
        val day5 = LocalDate.of(2026, 12, 5)
        val day6 = LocalDate.of(2026, 12, 6)
        val tDay1 = 1_700_000_000_000L
        val tDay5 = tDay1 + 4L * 86_400_000L

        // Active from day 1 through day 5 -> 5-day protection streak
        val s1 = prefs.recordProtectionState(isProtectionActive = true, today = day1, nowEpochMs = tDay1)
        assertEquals(1, s1.streakDays)
        assertTrue(s1.isProtectionActive)
        assertFalse(s1.isInGracePeriod)

        val s5 = prefs.getProtectionStreakStatus(today = day5, nowEpochMs = tDay5)
        assertEquals(5, s5.streakDays)
        assertTrue(s5.isProtectionActive)

        // User disables accessibility service to open banking app -> starts 30-min grace window
        val paused = prefs.recordProtectionState(isProtectionActive = false, today = day5, nowEpochMs = tDay5)
        assertEquals(5, paused.streakDays)
        assertFalse(paused.isProtectionActive)
        assertTrue(paused.isInGracePeriod)
        assertEquals(ProtectionStreakEngine.GRACE_PERIOD_MS, paused.graceRemainingMs)

        // 15 minutes later (still paused): streak still preserved, 15 min grace left
        val midPause = prefs.getProtectionStreakStatus(today = day5, nowEpochMs = tDay5 + 15L * 60_000L)
        assertEquals(5, midPause.streakDays)
        assertTrue(midPause.isInGracePeriod)
        assertEquals(15L * 60_000L, midPause.graceRemainingMs)

        // Re-enabled at exact 30-minute boundary -> streak is NOT reset!
        val resumedAtBoundary = prefs.recordProtectionState(
            isProtectionActive = true,
            today = day5,
            nowEpochMs = tDay5 + 30L * 60_000L
        )
        assertEquals(5, resumedAtBoundary.streakDays)
        assertTrue(resumedAtBoundary.isProtectionActive)
        assertFalse(resumedAtBoundary.isInGracePeriod)

        // Next day (day 6) continues seamlessly at 6 days
        val s6 = prefs.getProtectionStreakStatus(today = day6, nowEpochMs = tDay5 + 86_400_000L)
        assertEquals(6, s6.streakDays)

        // Pause again on day 6, exceed 30 minutes by 1 ms -> streak resets!
        val tPause2 = tDay5 + 86_400_000L
        prefs.recordProtectionState(isProtectionActive = false, today = day6, nowEpochMs = tPause2)
        val expired = prefs.getProtectionStreakStatus(
            today = day6,
            nowEpochMs = tPause2 + 30L * 60_000L + 1L
        )
        assertEquals(0, expired.streakDays)
        assertFalse(expired.isProtectionActive)
        assertFalse(expired.isInGracePeriod)

        // Reactivating after grace expired restarts streak at 1 day
        val restarted = prefs.recordProtectionState(
            isProtectionActive = true,
            today = day6,
            nowEpochMs = tPause2 + 45L * 60_000L
        )
        assertEquals(1, restarted.streakDays)
        assertTrue(restarted.isProtectionActive)

        // Pure engine: pause crossing midnight within 30 min preserves streak, clock regression stays safe
        val midnightState = ProtectionStreakState(startDate = day1, pauseStartedEpochMs = tDay5, lastActiveEpochMs = tDay5)
        val crossMidnightResumed = ProtectionStreakEngine.transition(
            current = midnightState,
            isProtectionActive = true,
            today = day6,
            nowEpochMs = tDay5 + 20L * 60_000L
        )
        assertEquals(day1, crossMidnightResumed.startDate)
        assertEquals(0L, crossMidnightResumed.pauseStartedEpochMs)

        val regressedClock = ProtectionStreakEngine.evaluate(
            state = midnightState,
            today = day5,
            nowEpochMs = tDay5 - 5_000L
        )
        assertEquals(5, regressedClock.streakDays)
        assertTrue(regressedClock.isInGracePeriod)
    }

    @Test
    fun usageTransfers_filtersNoisyLowSampleOrLowLiftData() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        val reddit = BlockTarget.GenericApp("com.reddit.frontpage")
        val today = LocalDate.of(2026, 12, 20)
        var clock = 1_700_000_000_000L

        // Only 2 active days (below MIN_TRANSFER_ACTIVE_DAYS = 4) -> must NOT emit noisy transfer
        prefs.recordBlock(BlockTarget.InstagramReels, date = today.minusDays(1), hourOfDay = 12, nowEpochMs = clock)
        prefs.recordTimeSeconds(reddit, deltaSeconds = 100, date = today.minusDays(1), hourOfDay = 12, nowEpochMs = clock)
        clock += 600_000L
        repeat(4) {
            prefs.recordBlock(BlockTarget.InstagramReels, date = today, hourOfDay = 20, nowEpochMs = clock)
            clock += 60_000L
        }
        prefs.recordTimeSeconds(reddit, deltaSeconds = 400, date = today, hourOfDay = 20, nowEpochMs = clock)

        val rawFewDays = prefs.getNerdStatsRawData(today = today, configuredTargets = BlockTarget.builtInSpecialTargets + reddit)
        assertTrue(NerdStatsCalculator.compute(rawFewDays).usageTransfers.isEmpty())

        // 4 active days with tiny lift (200s vs 180s -> +20s < 120s delta, 1.11x < 1.25x lift) -> must NOT emit
        val store2 = InMemoryStatsStore()
        val prefs2 = BlockerStatsPreferences(store2)
        for (offset in 3 downTo 0) {
            val d = today.minusDays(offset.toLong())
            val blocks = if (offset < 2) 5 else 1
            repeat(blocks) {
                prefs2.recordBlock(BlockTarget.InstagramReels, date = d, hourOfDay = 18, nowEpochMs = clock)
                clock += 60_000L
            }
            val redditSec = if (offset < 2) 200 else 180
            prefs2.recordTimeSeconds(reddit, deltaSeconds = redditSec, date = d, hourOfDay = 19, nowEpochMs = clock)
            clock += 600_000L
        }
        val rawLowLift = prefs2.getNerdStatsRawData(today = today, configuredTargets = BlockTarget.builtInSpecialTargets + reddit)
        assertTrue(NerdStatsCalculator.compute(rawLowLift).usageTransfers.isEmpty())
    }

    @Test
    fun computeQuotaStreak_doesNotCreditDaysBeforeQuotaConfiguredOrBeforeFirstActivityOnUpgrade() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        val reddit = BlockTarget.GenericApp("com.reddit.frontpage")
        val day1 = LocalDate.of(2026, 12, 1)
        val day16 = LocalDate.of(2026, 12, 16)
        val day17 = LocalDate.of(2026, 12, 17)
        var clock = 1_700_000_000_000L

        // User runs the app for 15 days with Instagram blocked (0s Instagram time) and 20 min/day on Reddit
        for (i in 0 until 15) {
            val d = day1.plusDays(i.toLong())
            prefs.recordBlock(BlockTarget.InstagramReels, date = d, hourOfDay = 12, nowEpochMs = clock)
            prefs.recordTimeSeconds(reddit, deltaSeconds = 1_200, date = d, hourOfDay = 20, nowEpochMs = clock)
            clock += 86_400_000L
        }

        // On Day 16, user creates their FIRST daily limit on Instagram Reels (15 min/day)
        val instaSchedule = mapOf<BlockTarget, DailyLimitSchedule>(
            BlockTarget.InstagramReels to DailyLimitSchedule.uniform(15)
        )
        val rawDay16 = prefs.getNerdStatsRawData(
            today = day16,
            configuredTargets = BlockTarget.builtInSpecialTargets + reddit
        )
        val reportDay16 = NerdStatsCalculator.compute(
            raw = rawDay16,
            dailyLimitSchedules = instaSchedule,
            quotaConfiguredDates = mapOf(BlockTarget.InstagramReels to day16)
        )
        // Must NOT award a fake 15-day streak for days before the quota existed
        assertEquals(0, reportDay16.quotaStreakDays)

        // On Day 17 (Day 16 completed within quota), user adds a second limit on Reddit (10 min/day)
        // even though Reddit had 20 min/day on Days 1..15 -> must NOT break Instagram's 1-day streak!
        val bothSchedules = mapOf<BlockTarget, DailyLimitSchedule>(
            BlockTarget.InstagramReels to DailyLimitSchedule.uniform(15),
            reddit to DailyLimitSchedule.uniform(10)
        )
        val rawDay17 = prefs.getNerdStatsRawData(
            today = day17,
            configuredTargets = BlockTarget.builtInSpecialTargets + reddit
        )
        val reportDay17 = NerdStatsCalculator.compute(
            raw = rawDay17,
            dailyLimitSchedules = bothSchedules,
            quotaConfiguredDates = mapOf(
                BlockTarget.InstagramReels to day16,
                reddit to day17
            )
        )
        assertEquals(1, reportDay17.quotaStreakDays)

        // Upgraded store with no first_activity_date and only 1 block today must return 0 (never fake 6)
        val legacyUpgradeStore = InMemoryStatsStore()
        legacyUpgradeStore.edit {
            putInt("legacy_games_migrated_v1", 1)
            putInt("daily_blocks_${day16}_instagram_reels", 1)
        }
        val upgradedPrefs = BlockerStatsPreferences(legacyUpgradeStore)
        val upgradedRaw = upgradedPrefs.getNerdStatsRawData(today = day16)
        val upgradedReport = NerdStatsCalculator.compute(
            raw = upgradedRaw,
            dailyLimitSchedules = instaSchedule
        )
        assertEquals(0, upgradedReport.quotaStreakDays)
    }
}
