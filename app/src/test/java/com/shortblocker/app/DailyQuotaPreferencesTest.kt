package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.DailyLimitSchedule
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.TargetCardStatusKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class DailyQuotaPreferencesTest {

    private class InMemoryQuotaStore : StatsStore {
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
    fun defaultsAndPresets_startAtZeroForAllBuiltInTargets() {
        val prefs = DailyQuotaPreferences(InMemoryQuotaStore())

        assertEquals(listOf(0, 5, 10, 15, 30, 45, 60), DailyQuotaPreferences.PRESET_MINUTES)
        val limits = prefs.getAllDailyLimitsMinutes()
        assertEquals(BlockTarget.builtInSpecialTargets.size, limits.size)
        for (target in BlockTarget.builtInSpecialTargets) {
            assertEquals(0, prefs.getDailyLimitMinutes(target))
            assertEquals(0, limits[target])
            assertNull(prefs.getRemainingQuotaMs(target))
            assertFalse(prefs.isQuotaExhausted(target))
        }
    }

    @Test
    fun setAndGetDailyLimitMinutes_persistsAndClampsNegativeValues() {
        val prefs = DailyQuotaPreferences(InMemoryQuotaStore())

        prefs.setDailyLimitMinutes(BlockTarget.TIKTOK, 15)
        prefs.setDailyLimitMinutes(BlockTarget.BRAWL_STARS, -10)

        assertEquals(15, prefs.getDailyLimitMinutes(BlockTarget.TIKTOK))
        assertEquals(0, prefs.getDailyLimitMinutes(BlockTarget.BRAWL_STARS))
        assertEquals(15, prefs.getAllDailyLimitsMinutes()[BlockTarget.TIKTOK])
    }

    @Test
    fun addConsumedSeconds_accumulatesTracksRemainingAndDetectsExhaustion() {
        val prefs = DailyQuotaPreferences(InMemoryQuotaStore())
        val today = LocalDate.of(2026, 11, 29)

        prefs.setDailyLimitMinutes(BlockTarget.TIKTOK, 5) // 300 seconds
        assertEquals(300_000L, prefs.getRemainingQuotaMs(BlockTarget.TIKTOK, today))
        assertFalse(prefs.isQuotaExhausted(BlockTarget.TIKTOK, today))

        // Accumulate 120s
        assertEquals(120, prefs.addConsumedSeconds(BlockTarget.TIKTOK, 120, today))
        assertEquals(120, prefs.getConsumedSecondsToday(BlockTarget.TIKTOK, today))
        assertEquals(180_000L, prefs.getRemainingQuotaMs(BlockTarget.TIKTOK, today))
        assertFalse(prefs.isQuotaExhausted(BlockTarget.TIKTOK, today))

        // Non-positive delta is ignored
        assertEquals(120, prefs.addConsumedSeconds(BlockTarget.TIKTOK, 0, today))
        assertEquals(120, prefs.addConsumedSeconds(BlockTarget.TIKTOK, -5, today))

        // Reach and exceed 300s
        assertEquals(320, prefs.addConsumedSeconds(BlockTarget.TIKTOK, 200, today))
        assertEquals(0L, prefs.getRemainingQuotaMs(BlockTarget.TIKTOK, today))
        assertTrue(prefs.isQuotaExhausted(BlockTarget.TIKTOK, today))
    }

    @Test
    fun dateRolloverAtMidnight_resetsUsageAutomaticallyAcrossAllTargets() {
        val prefs = DailyQuotaPreferences(InMemoryQuotaStore())
        val day1 = LocalDate.of(2026, 11, 29)
        val day2 = LocalDate.of(2026, 11, 30)

        prefs.setDailyLimitMinutes(BlockTarget.TIKTOK, 10)
        prefs.setDailyLimitMinutes(BlockTarget.INSTAGRAM_REELS, 15)

        prefs.addConsumedSeconds(BlockTarget.TIKTOK, 600, day1)
        prefs.addConsumedSeconds(BlockTarget.INSTAGRAM_REELS, 400, day1)
        assertTrue(prefs.isQuotaExhausted(BlockTarget.TIKTOK, day1))

        // Reading on day2 immediately reflects reset without needing a write
        assertEquals(0, prefs.getConsumedSecondsToday(BlockTarget.TIKTOK, day2))
        assertEquals(0, prefs.getConsumedSecondsToday(BlockTarget.INSTAGRAM_REELS, day2))
        assertEquals(600_000L, prefs.getRemainingQuotaMs(BlockTarget.TIKTOK, day2))
        assertFalse(prefs.isQuotaExhausted(BlockTarget.TIKTOK, day2))
        assertEquals(0, prefs.getAllConsumedSecondsToday(day2)[BlockTarget.INSTAGRAM_REELS])

        // Writing on day2 resets other targets' stored usage to 0 for day2
        assertEquals(45, prefs.addConsumedSeconds(BlockTarget.TIKTOK, 45, day2))
        val day2Consumed = prefs.getAllConsumedSecondsToday(day2)
        assertEquals(45, day2Consumed[BlockTarget.TIKTOK])
        assertEquals(0, day2Consumed[BlockTarget.INSTAGRAM_REELS])

        prefs.resetTodayUsage(day2)
        assertEquals(0, prefs.getConsumedSecondsToday(BlockTarget.TIKTOK, day2))
    }

    @Test
    fun addConsumedSeconds_clampsOverflowAndLargeDailyLimitsUseLongMath() {
        val store = InMemoryQuotaStore()
        val prefs = DailyQuotaPreferences(store)
        val today = LocalDate.of(2026, 11, 29)

        // Large limit that would overflow 32-bit Int if multiplied by 60_000 before widening to Long
        val largeLimitMinutes = 40_000_000
        prefs.setDailyLimitMinutes(BlockTarget.INSTAGRAM_REELS, largeLimitMinutes)
        assertEquals(
            largeLimitMinutes.toLong() * 60_000L,
            prefs.getRemainingQuotaMs(BlockTarget.INSTAGRAM_REELS, today)
        )

        // Overflow saturation in addConsumedSeconds
        prefs.addConsumedSeconds(BlockTarget.TIKTOK, Int.MAX_VALUE - 10, today)
        assertEquals(Int.MAX_VALUE, prefs.addConsumedSeconds(BlockTarget.TIKTOK, 50, today))
        assertEquals(Int.MAX_VALUE, prefs.getConsumedSecondsToday(BlockTarget.TIKTOK, today))
    }

    @Test
    fun negativeCorruptedStoreValues_areCoercedToZero() {
        val store = InMemoryQuotaStore()
        val today = LocalDate.of(2026, 11, 29)
        store.edit {
            putString("usage_date", today.toString())
            putInt("daily_limit_${BlockTarget.TIKTOK.key}", -25)
            putInt("consumed_seconds_${BlockTarget.TIKTOK.key}", -90)
        }
        val prefs = DailyQuotaPreferences(store)

        assertEquals(0, prefs.getDailyLimitMinutes(BlockTarget.TIKTOK))
        assertEquals(0, prefs.getConsumedSecondsToday(BlockTarget.TIKTOK, today))
        assertNull(prefs.getRemainingQuotaMs(BlockTarget.TIKTOK, today))
        assertFalse(prefs.isQuotaExhausted(BlockTarget.TIKTOK, today))
    }

    @Test
    fun addConsumedSeconds_concurrentCallsPreserveExactTotal() {
        val backing = ConcurrentHashMap<String, Any>()
        val threadSafeStore = object : StatsStore {
            override fun getInt(key: String, defaultValue: Int): Int =
                (backing[key] as? Int) ?: defaultValue

            override fun getLong(key: String, defaultValue: Long): Long =
                (backing[key] as? Long) ?: defaultValue

            override fun getString(key: String, defaultValue: String?): String? =
                (backing[key] as? String) ?: defaultValue

            override fun allKeys(): Set<String> = backing.keys.toSet()

            override fun edit(block: StatsStoreEditor.() -> Unit) {
                val editor = object : StatsStoreEditor {
                    override fun putInt(key: String, value: Int) {
                        backing[key] = value
                    }

                    override fun putLong(key: String, value: Long) {
                        backing[key] = value
                    }

                    override fun putString(key: String, value: String) {
                        backing[key] = value
                    }

                    override fun remove(key: String) {
                        backing.remove(key)
                    }

                    override fun clear() {
                        backing.clear()
                    }
                }
                editor.block()
            }
        }

        val prefs = DailyQuotaPreferences(threadSafeStore)
        val today = LocalDate.of(2026, 11, 29)
        val threads = 8
        val incrementsPerThread = 250
        val pool = Executors.newFixedThreadPool(threads)
        val startGate = CountDownLatch(1)
        val doneGate = CountDownLatch(threads)

        try {
            repeat(threads) {
                pool.execute {
                    try {
                        startGate.await(5, TimeUnit.SECONDS)
                        repeat(incrementsPerThread) {
                            prefs.addConsumedSeconds(BlockTarget.TIKTOK, 2, today)
                        }
                    } finally {
                        doneGate.countDown()
                    }
                }
            }
            startGate.countDown()
            assertTrue(doneGate.await(10, TimeUnit.SECONDS))
            assertEquals(threads * incrementsPerThread * 2, prefs.getConsumedSecondsToday(BlockTarget.TIKTOK, today))
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun legacyGameQuotasAndDynamicApps_migrateWithoutLossAndSupportYoutubeVideos() {
        val store = InMemoryQuotaStore()
        val today = LocalDate.of(2026, 12, 18)
        store.edit {
            putString("usage_date", today.toString())
            putInt("daily_limit_brawl_stars", 30)
            putInt("consumed_seconds_brawl_stars", 600)
            putInt("daily_limit_clash_of_clans", 45)
        }

        val prefs = DailyQuotaPreferences(store)
        assertFalse(store.allKeys().contains("daily_limit_brawl_stars"))
        assertFalse(store.allKeys().contains("consumed_seconds_brawl_stars"))
        assertEquals(30, prefs.getDailyLimitMinutes(BlockTarget.BRAWL_STARS))
        assertEquals(600, prefs.getConsumedSecondsToday(BlockTarget.BRAWL_STARS, today))
        assertEquals(20 * 60_000L, prefs.getRemainingQuotaMs(BlockTarget.BRAWL_STARS, today))
        assertEquals(45, prefs.getDailyLimitMinutes(BlockTarget.CLASH_OF_CLANS))

        val customApp = BlockTarget.forAppPackage("com.whatsapp")!!
        prefs.setDailyLimitMinutes(BlockTarget.YOUTUBE_VIDEOS, 20)
        prefs.setDailyLimitMinutes(customApp, 10)
        prefs.addConsumedSeconds(BlockTarget.YOUTUBE_VIDEOS, 1_200, today)
        assertTrue(prefs.isQuotaExhausted(BlockTarget.YOUTUBE_VIDEOS, today))
        assertEquals(10, prefs.getAllDailyLimitsMinutes(listOf(customApp))[customApp])
    }

    @Test
    fun perDayLimitSchedule_evaluatesByDayOfWeekAndNormalizesUniform() {
        val prefs = DailyQuotaPreferences(InMemoryQuotaStore())
        val schedule = DailyLimitSchedule.weekdaysWeekend(weekdayMinutes = 15, weekendMinutes = 60)
        prefs.setLimitSchedule(BlockTarget.INSTAGRAM_REELS, schedule)

        val friday = LocalDate.of(2026, 12, 18) // Friday
        val saturday = LocalDate.of(2026, 12, 19) // Saturday
        assertEquals(DayOfWeek.FRIDAY, friday.dayOfWeek)
        assertEquals(DayOfWeek.SATURDAY, saturday.dayOfWeek)

        assertTrue(prefs.getLimitSchedule(BlockTarget.INSTAGRAM_REELS).isPerDay)
        assertEquals(15, prefs.getDailyLimitMinutes(BlockTarget.INSTAGRAM_REELS, DayOfWeek.FRIDAY))
        assertEquals(60, prefs.getDailyLimitMinutes(BlockTarget.INSTAGRAM_REELS, DayOfWeek.SATURDAY))
        assertEquals(15 * 60_000L, prefs.getRemainingQuotaMs(BlockTarget.INSTAGRAM_REELS, friday))
        assertEquals(60 * 60_000L, prefs.getRemainingQuotaMs(BlockTarget.INSTAGRAM_REELS, saturday))

        // Exhaust Friday quota (15 min), then cross midnight to Saturday (60 min)
        prefs.addConsumedSeconds(BlockTarget.INSTAGRAM_REELS, 900, friday)
        assertTrue(prefs.isQuotaExhausted(BlockTarget.INSTAGRAM_REELS, friday))
        assertFalse(prefs.isQuotaExhausted(BlockTarget.INSTAGRAM_REELS, saturday))
        assertEquals(60 * 60_000L, prefs.getRemainingQuotaMs(BlockTarget.INSTAGRAM_REELS, saturday))

        // Identical values on all 7 days collapse back to a uniform schedule
        val allSame = DailyLimitSchedule.perDay(DayOfWeek.entries.associateWith { 30 })
        assertFalse(allSame.isPerDay)
        assertEquals(30, allSame.uniformMinutes)
        prefs.setLimitSchedule(BlockTarget.INSTAGRAM_REELS, allSame)
        assertFalse(prefs.getLimitSchedule(BlockTarget.INSTAGRAM_REELS).isPerDay)
        assertEquals(30, prefs.getDailyLimitMinutes(BlockTarget.INSTAGRAM_REELS, DayOfWeek.MONDAY))
        assertEquals(30, prefs.getDailyLimitMinutes(BlockTarget.INSTAGRAM_REELS, DayOfWeek.SUNDAY))
    }

    @Test
    fun perDaySchedule_zeroOnOneDayMeansUnlimitedAndCardStateReflectsCurrentDay() {
        val schedule = DailyLimitSchedule.weekdaysWeekend(weekdayMinutes = 20, weekendMinutes = 0)
        val fridayTime = LocalDateTime.of(2026, 12, 18, 14, 0)
        val saturdayTime = LocalDateTime.of(2026, 12, 19, 14, 0)

        assertEquals(20, FocusScheduleEngine.resolveDailyLimitMinutes(schedule, fridayTime))
        assertEquals(0, FocusScheduleEngine.resolveDailyLimitMinutes(schedule, saturdayTime))

        val fridayCard = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = emptyList(),
            limitSchedule = schedule,
            consumedSecondsToday = 600,
            nowDateTime = fridayTime
        )
        assertEquals(TargetCardStatusKind.OFF_QUOTA_REMAINING, fridayCard.statusKind)
        assertEquals(600_000L, fridayCard.remainingMs)

        val saturdayCard = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = emptyList(),
            limitSchedule = schedule,
            consumedSecondsToday = 600,
            nowDateTime = saturdayTime
        )
        assertEquals(TargetCardStatusKind.OFF_IDLE, saturdayCard.statusKind)
        assertNull(saturdayCard.remainingMs)
    }

    @Test
    fun perDaySchedule_corruptedPayloadFallsBackToLegacyUniformLimit() {
        val store = InMemoryQuotaStore()
        store.edit {
            putInt("daily_limit_${BlockTarget.TIKTOK.key}", 25)
            putString("weekly_limit_${BlockTarget.TIKTOK.key}", "corrupted-data")
        }
        val prefs = DailyQuotaPreferences(store)
        val schedule = prefs.getLimitSchedule(BlockTarget.TIKTOK)
        assertFalse(schedule.isPerDay)
        assertEquals(25, schedule.minutesFor(DayOfWeek.WEDNESDAY))
    }

    @Test
    fun limitConfiguredDate_isStampedOnCreationPreservedOnEditAndClearedOnRemoval() {
        val prefs = DailyQuotaPreferences(InMemoryQuotaStore())
        val day1 = LocalDate.of(2026, 12, 10)
        val day5 = LocalDate.of(2026, 12, 14)

        assertNull(prefs.getLimitConfiguredDate(BlockTarget.INSTAGRAM_REELS))
        assertTrue(prefs.getAllLimitConfiguredDates().isEmpty())

        prefs.setLimitSchedule(BlockTarget.INSTAGRAM_REELS, DailyLimitSchedule.uniform(15), today = day1)
        assertEquals(day1, prefs.getLimitConfiguredDate(BlockTarget.INSTAGRAM_REELS))
        assertEquals(day1, prefs.getAllLimitConfiguredDates()[BlockTarget.INSTAGRAM_REELS])

        // Adjusting limit minutes preserves original configured date
        prefs.setLimitSchedule(
            BlockTarget.INSTAGRAM_REELS,
            DailyLimitSchedule.weekdaysWeekend(weekdayMinutes = 10, weekendMinutes = 30),
            today = day5
        )
        assertEquals(day1, prefs.getLimitConfiguredDate(BlockTarget.INSTAGRAM_REELS))

        // Clearing limit removes configured date
        prefs.setLimitSchedule(BlockTarget.INSTAGRAM_REELS, DailyLimitSchedule.NONE, today = day5)
        assertNull(prefs.getLimitConfiguredDate(BlockTarget.INSTAGRAM_REELS))
        assertTrue(prefs.getAllLimitConfiguredDates().isEmpty())
    }
}
