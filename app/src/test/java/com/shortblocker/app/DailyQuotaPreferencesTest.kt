package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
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
    fun defaultsAndPresets_startAtZeroForAllTargets() {
        val prefs = DailyQuotaPreferences(InMemoryQuotaStore())

        assertEquals(listOf(0, 5, 10, 15, 30, 45, 60), DailyQuotaPreferences.PRESET_MINUTES)
        val limits = prefs.getAllDailyLimitsMinutes()
        assertEquals(BlockTarget.entries.size, limits.size)
        for (target in BlockTarget.entries) {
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
}
