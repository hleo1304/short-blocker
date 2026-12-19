package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.DailyLimitSchedule
import com.shortblocker.app.data.NerdStatsCalculator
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
        assertEquals(90, report.estimatedSecondsPerBlockBasis)
        assertEquals(3 * 90, report.estimatedProtectedSeconds)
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

        // Quota streak: Sun (240 <= 300) + Sat (240 <= 300), Fri violated (600 > 300) -> 2 days
        assertEquals(2, report.quotaStreakDays)

        // Rolling trend: recent 3d (18 blocks -> 6/day) vs previous 4d (4 blocks -> 1/day) => +500%
        assertEquals(3, report.rollingTrend.recentDaysCount)
        assertEquals(4, report.rollingTrend.previousDaysCount)
        assertEquals(18, report.rollingTrend.recentBlocks)
        assertEquals(4, report.rollingTrend.previousBlocks)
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
    fun exporters_produceCleanJsonAndMarkdownWithProperEscapingAndNoForbiddenChars() {
        val store = InMemoryStatsStore()
        val prefs = BlockerStatsPreferences(store)
        val today = LocalDate.of(2026, 12, 19)
        val customApp = BlockTarget.GenericApp("com.example.reader")
        prefs.recordBlock(BlockTarget.TikTok, date = today, hourOfDay = 19, nowEpochMs = 1_700_000_000_000L)
        prefs.recordTimeSeconds(customApp, deltaSeconds = 300, date = today, hourOfDay = 19, nowEpochMs = 1_700_000_000_000L)

        val raw = prefs.getNerdStatsRawData(today = today, configuredTargets = BlockTarget.builtInSpecialTargets + customApp)
        val report = NerdStatsCalculator.compute(raw, generatedAtIso = "2026-12-19T19:30:00")
        val labels = mapOf(
            BlockTarget.TikTok to "TikTok",
            customApp to "Reader \"Pro\" \\ Beta"
        )

        val json = NerdStatsCalculator.exportAsJson(report, labels)
        val markdown = NerdStatsCalculator.exportAsMarkdown(report, labels)

        assertTrue(json.startsWith("{"))
        assertTrue(json.endsWith("}"))
        assertTrue(json.contains("\"generatedAt\": \"2026-12-19T19:30:00\""))
        assertTrue(json.contains("\"Reader \\\"Pro\\\" \\\\ Beta\""))
        assertTrue(json.contains("\"hourly24h\""))

        assertTrue(markdown.contains("# Short Blocker - Stats for nerds"))
        assertTrue(markdown.contains("## 24h Hourly Summary"))
        assertTrue(markdown.contains("## Advanced Metrics"))
        assertTrue(markdown.contains("Reader \"Pro\" \\ Beta"))

        val forbiddenChars = listOf('\u2014', '\u2013', '\u00B7', '\u2022', '\u25E6', '\u25AA', '\u25CF', '\u2023')
        for (ch in forbiddenChars) {
            assertFalse("Forbidden char $ch found in JSON export", json.contains(ch))
            assertFalse("Forbidden char $ch found in Markdown export", markdown.contains(ch))
        }
    }
}
