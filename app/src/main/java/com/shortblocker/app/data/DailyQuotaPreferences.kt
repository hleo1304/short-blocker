package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

/**
 * Stores per-target daily time limits (in minutes) and today's consumed seconds.
 */
class DailyQuotaPreferences internal constructor(
    private val store: StatsStore,
    private val rawPrefs: SharedPreferences? = null
) {

    constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private constructor(prefs: SharedPreferences) : this(
        store = SharedPreferencesStatsStore(prefs),
        rawPrefs = prefs
    )

    @Synchronized
    fun getDailyLimitMinutes(target: BlockTarget): Int =
        store.getInt(limitKey(target), 0).coerceAtLeast(0)

    @Synchronized
    fun setDailyLimitMinutes(target: BlockTarget, minutes: Int) {
        val safeMinutes = minutes.coerceAtLeast(0)
        store.edit {
            putInt(limitKey(target), safeMinutes)
        }
    }

    @Synchronized
    fun getAllDailyLimitsMinutes(): Map<BlockTarget, Int> {
        val result = LinkedHashMap<BlockTarget, Int>(BlockTarget.entries.size)
        for (target in BlockTarget.entries) {
            result[target] = getDailyLimitMinutes(target)
        }
        return result
    }

    @Synchronized
    fun getConsumedSecondsToday(
        target: BlockTarget,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (store.getString(KEY_USAGE_DATE) != today.toString()) return 0
        return store.getInt(consumedKey(target), 0).coerceAtLeast(0)
    }

    @Synchronized
    fun getAllConsumedSecondsToday(
        today: LocalDate = LocalDate.now()
    ): Map<BlockTarget, Int> {
        val result = LinkedHashMap<BlockTarget, Int>(BlockTarget.entries.size)
        val sameDay = store.getString(KEY_USAGE_DATE) == today.toString()
        for (target in BlockTarget.entries) {
            result[target] = if (sameDay) store.getInt(consumedKey(target), 0).coerceAtLeast(0) else 0
        }
        return result
    }

    @Synchronized
    fun addConsumedSeconds(
        target: BlockTarget,
        deltaSeconds: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        if (deltaSeconds <= 0) {
            return getConsumedSecondsToday(target, today)
        }
        val todayIso = today.toString()
        val isNewDay = store.getString(KEY_USAGE_DATE) != todayIso
        val existingSeconds = if (isNewDay) {
            0L
        } else {
            store.getInt(consumedKey(target), 0).coerceAtLeast(0).toLong()
        }
        val updatedValue = (existingSeconds + deltaSeconds.toLong())
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()

        store.edit {
            if (isNewDay) {
                putString(KEY_USAGE_DATE, todayIso)
                for (entry in BlockTarget.entries) {
                    putInt(consumedKey(entry), if (entry == target) updatedValue else 0)
                }
            } else {
                putInt(consumedKey(target), updatedValue)
            }
        }
        return updatedValue
    }

    @Synchronized
    fun getRemainingQuotaMs(
        target: BlockTarget,
        today: LocalDate = LocalDate.now()
    ): Long? {
        val limitMinutes = getDailyLimitMinutes(target)
        if (limitMinutes <= 0) return null
        val consumedSeconds = getConsumedSecondsToday(target, today).toLong()
        return ((limitMinutes.toLong() * 60L - consumedSeconds).coerceAtLeast(0L)) * 1_000L
    }

    @Synchronized
    fun isQuotaExhausted(
        target: BlockTarget,
        today: LocalDate = LocalDate.now()
    ): Boolean {
        val remaining = getRemainingQuotaMs(target, today) ?: return false
        return remaining <= 0L
    }

    @Synchronized
    fun resetTodayUsage(today: LocalDate = LocalDate.now()) {
        store.edit {
            putString(KEY_USAGE_DATE, today.toString())
            for (entry in BlockTarget.entries) {
                putInt(consumedKey(entry), 0)
            }
        }
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "short_blocker_quota_prefs"
        val PRESET_MINUTES = listOf(0, 5, 10, 15, 30, 45, 60)

        private const val KEY_USAGE_DATE = "usage_date"
        private const val PREFIX_DAILY_LIMIT = "daily_limit_"
        private const val PREFIX_CONSUMED_SECONDS = "consumed_seconds_"

        private fun limitKey(target: BlockTarget): String = "$PREFIX_DAILY_LIMIT${target.key}"
        private fun consumedKey(target: BlockTarget): String = "$PREFIX_CONSUMED_SECONDS${target.key}"
    }
}
