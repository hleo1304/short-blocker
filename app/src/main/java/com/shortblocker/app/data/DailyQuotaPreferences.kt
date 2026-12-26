package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Stores per-target daily time limits (in minutes) and today's consumed seconds
 * across built-in special targets and dynamic user-selected apps (`app:<packageName>`).
 *
 * A limit is either uniform (legacy `daily_limit_<key>` integer, unchanged format) or
 * differentiated by day of week (`weekly_limit_<key>` string, which takes precedence).
 */
class DailyQuotaPreferences internal constructor(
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

    /** Effective limit (minutes) of [target] for [day]; defaults to the current day of week. */
    @Synchronized
    fun getDailyLimitMinutes(
        target: BlockTarget,
        day: DayOfWeek = LocalDate.now().dayOfWeek
    ): Int {
        migrateLegacyGamesIfNeeded()
        return readSchedule(target).minutesFor(day)
    }

    /** Sets a uniform limit valid every day and drops any per-day configuration. */
    @Synchronized
    fun setDailyLimitMinutes(
        target: BlockTarget,
        minutes: Int,
        today: LocalDate = LocalDate.now()
    ) {
        setLimitSchedule(target, DailyLimitSchedule.uniform(minutes), today)
    }

    @Synchronized
    fun getLimitSchedule(target: BlockTarget): DailyLimitSchedule {
        migrateLegacyGamesIfNeeded()
        return readSchedule(target)
    }

    @Synchronized
    fun setLimitSchedule(
        target: BlockTarget,
        schedule: DailyLimitSchedule,
        today: LocalDate = LocalDate.now()
    ) {
        migrateLegacyGamesIfNeeded()
        val hadLimitBefore = readSchedule(target).hasAnyLimit
        val normalized = schedule.normalized()
        val perDay = normalized.perDayMinutes
        store.edit {
            if (perDay != null) {
                remove(limitKey(target))
                putString(weeklyLimitKey(target), DailyLimitSchedule.serializePerDay(perDay))
                if (!hadLimitBefore) {
                    putString(limitSinceKey(target), today.toString())
                }
            } else {
                remove(weeklyLimitKey(target))
                if (normalized.uniformMinutes == 0) {
                    remove(limitKey(target))
                    remove(limitSinceKey(target))
                } else {
                    putInt(limitKey(target), normalized.uniformMinutes)
                    if (!hadLimitBefore) {
                        putString(limitSinceKey(target), today.toString())
                    }
                }
            }
        }
    }

    @Synchronized
    fun getLimitConfiguredDate(target: BlockTarget): LocalDate? {
        migrateLegacyGamesIfNeeded()
        if (!readSchedule(target).hasAnyLimit) return null
        return store.getString(limitSinceKey(target))
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }

    @Synchronized
    fun getAllLimitConfiguredDates(
        targets: Collection<BlockTarget> = BlockTarget.builtInSpecialTargets
    ): Map<BlockTarget, LocalDate> {
        migrateLegacyGamesIfNeeded()
        val effective = resolveEffectiveTargets(targets)
        val result = LinkedHashMap<BlockTarget, LocalDate>()
        for (target in effective) {
            if (!readSchedule(target).hasAnyLimit) continue
            val parsed = store.getString(limitSinceKey(target))
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (parsed != null) {
                result[target] = parsed
            }
        }
        return result
    }

    @Synchronized
    fun getAllLimitSchedules(
        targets: Collection<BlockTarget> = BlockTarget.builtInSpecialTargets
    ): Map<BlockTarget, DailyLimitSchedule> {
        migrateLegacyGamesIfNeeded()
        val effective = resolveEffectiveTargets(targets)
        val result = LinkedHashMap<BlockTarget, DailyLimitSchedule>(effective.size)
        for (target in effective) {
            result[target] = readSchedule(target)
        }
        return result
    }

    /** Effective limits (minutes) for [day]; defaults to the current day of week. */
    @Synchronized
    fun getAllDailyLimitsMinutes(
        targets: Collection<BlockTarget> = BlockTarget.builtInSpecialTargets,
        day: DayOfWeek = LocalDate.now().dayOfWeek
    ): Map<BlockTarget, Int> =
        getAllLimitSchedules(targets).mapValuesTo(LinkedHashMap()) { (_, schedule) ->
            schedule.minutesFor(day)
        }

    @Synchronized
    fun getConsumedSecondsToday(
        target: BlockTarget,
        today: LocalDate = LocalDate.now()
    ): Int {
        migrateLegacyGamesIfNeeded()
        if (store.getString(KEY_USAGE_DATE) != today.toString()) return 0
        return store.getInt(consumedKey(target), 0).coerceAtLeast(0)
    }

    @Synchronized
    fun getAllConsumedSecondsToday(
        today: LocalDate = LocalDate.now(),
        targets: Collection<BlockTarget> = BlockTarget.builtInSpecialTargets
    ): Map<BlockTarget, Int> {
        migrateLegacyGamesIfNeeded()
        val effective = resolveEffectiveTargets(targets)
        val result = LinkedHashMap<BlockTarget, Int>(effective.size)
        val sameDay = store.getString(KEY_USAGE_DATE) == today.toString()
        for (target in effective) {
            result[target] = if (sameDay) {
                store.getInt(consumedKey(target), 0).coerceAtLeast(0)
            } else {
                0
            }
        }
        return result
    }

    @Synchronized
    fun addConsumedSeconds(
        target: BlockTarget,
        deltaSeconds: Int,
        today: LocalDate = LocalDate.now()
    ): Int {
        migrateLegacyGamesIfNeeded()
        if (deltaSeconds <= 0) {
            return getConsumedSecondsToday(target, today)
        }
        val todayIso = today.toString()
        val isNewDay = store.getString(KEY_USAGE_DATE) != todayIso
        val targetConsumedKey = consumedKey(target)
        val existingSeconds = if (isNewDay) {
            0L
        } else {
            store.getInt(targetConsumedKey, 0).coerceAtLeast(0).toLong()
        }
        val updatedValue = (existingSeconds + deltaSeconds.toLong())
            .coerceIn(0L, Int.MAX_VALUE.toLong())
            .toInt()

        val staleConsumedKeys = if (isNewDay) {
            store.allKeys().filter { it.startsWith(PREFIX_CONSUMED_SECONDS) && it != targetConsumedKey }
        } else {
            emptyList()
        }

        store.edit {
            if (isNewDay) {
                putString(KEY_USAGE_DATE, todayIso)
                for (staleKey in staleConsumedKeys) {
                    remove(staleKey)
                }
            }
            putInt(targetConsumedKey, updatedValue)
        }
        return updatedValue
    }

    @Synchronized
    fun getRemainingQuotaMs(
        target: BlockTarget,
        today: LocalDate = LocalDate.now()
    ): Long? {
        val limitMinutes = getDailyLimitMinutes(target, today.dayOfWeek)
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
        migrateLegacyGamesIfNeeded()
        val consumedKeys = store.allKeys().filter { it.startsWith(PREFIX_CONSUMED_SECONDS) }
        store.edit {
            putString(KEY_USAGE_DATE, today.toString())
            for (key in consumedKeys) {
                remove(key)
            }
        }
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun readSchedule(target: BlockTarget): DailyLimitSchedule {
        val perDay = DailyLimitSchedule.parsePerDay(store.getString(weeklyLimitKey(target)))
        if (perDay != null) {
            return DailyLimitSchedule(uniformMinutes = 0, perDayMinutes = perDay).normalized()
        }
        return DailyLimitSchedule.uniform(store.getInt(limitKey(target), 0))
    }

    private fun resolveEffectiveTargets(configuredTargets: Collection<BlockTarget>): List<BlockTarget> {
        val ordered = LinkedHashSet<BlockTarget>()
        ordered.addAll(BlockTarget.builtInSpecialTargets)
        ordered.addAll(configuredTargets)
        val discovered = ArrayList<BlockTarget>()
        for (key in store.allKeys()) {
            val rawTargetKey = when {
                key.startsWith(PREFIX_DAILY_LIMIT) -> key.removePrefix(PREFIX_DAILY_LIMIT)
                key.startsWith(PREFIX_WEEKLY_LIMIT) -> key.removePrefix(PREFIX_WEEKLY_LIMIT)
                key.startsWith(PREFIX_CONSUMED_SECONDS) -> key.removePrefix(PREFIX_CONSUMED_SECONDS)
                else -> null
            }
            if (!rawTargetKey.isNullOrBlank()) {
                BlockTarget.fromKey(rawTargetKey)?.let { discovered.add(it) }
            }
        }
        discovered.sort()
        ordered.addAll(discovered)
        return ordered.toList()
    }

    @Synchronized
    private fun migrateLegacyGamesIfNeeded() {
        if (store.getInt(KEY_LEGACY_GAMES_MIGRATED_V1, 0) == 1) return

        val allKeys = store.allKeys()
        if (allKeys.isEmpty()) {
            store.edit { putInt(KEY_LEGACY_GAMES_MIGRATED_V1, 1) }
            return
        }

        val updates = LinkedHashMap<String, Int>()
        val removals = ArrayList<String>()

        for ((legacyKey, pkg) in BlockTarget.LEGACY_GAME_KEYS_TO_PACKAGES) {
            val canonicalKey = "${BlockTarget.APP_KEY_PREFIX}$pkg"

            val oldLimitKey = "$PREFIX_DAILY_LIMIT$legacyKey"
            val newLimitKey = "$PREFIX_DAILY_LIMIT$canonicalKey"
            if (oldLimitKey in allKeys) {
                val oldLimit = store.getInt(oldLimitKey, 0).coerceAtLeast(0)
                val currentLimit = store.getInt(newLimitKey, 0).coerceAtLeast(0)
                val mergedLimit = maxOf(currentLimit, oldLimit)
                if (mergedLimit > 0) {
                    updates[newLimitKey] = mergedLimit
                }
                removals.add(oldLimitKey)
            }

            val oldConsumedKey = "$PREFIX_CONSUMED_SECONDS$legacyKey"
            val newConsumedKey = "$PREFIX_CONSUMED_SECONDS$canonicalKey"
            if (oldConsumedKey in allKeys) {
                val oldConsumed = store.getInt(oldConsumedKey, 0).coerceAtLeast(0)
                val currentConsumed = store.getInt(newConsumedKey, 0).coerceAtLeast(0)
                val mergedConsumed = (currentConsumed.toLong() + oldConsumed.toLong())
                    .coerceIn(0L, Int.MAX_VALUE.toLong())
                    .toInt()
                if (mergedConsumed > 0) {
                    updates[newConsumedKey] = mergedConsumed
                }
                removals.add(oldConsumedKey)
            }
        }

        store.edit {
            for ((k, v) in updates) {
                putInt(k, v)
            }
            for (k in removals) {
                remove(k)
            }
            putInt(KEY_LEGACY_GAMES_MIGRATED_V1, 1)
        }
    }

    companion object {
        const val PREFS_NAME = "short_blocker_quota_prefs"
        val PRESET_MINUTES = listOf(0, 5, 10, 15, 30, 45, 60)

        private const val KEY_LEGACY_GAMES_MIGRATED_V1 = "legacy_games_migrated_v1"
        private const val KEY_USAGE_DATE = "usage_date"
        private const val PREFIX_DAILY_LIMIT = "daily_limit_"
        const val PREFIX_CONSUMED_SECONDS = "consumed_seconds_"
        private const val PREFIX_WEEKLY_LIMIT = "weekly_limit_"
        private const val PREFIX_LIMIT_SINCE = "limit_since_"

        private fun limitKey(target: BlockTarget): String = "$PREFIX_DAILY_LIMIT${target.key}"
        private fun weeklyLimitKey(target: BlockTarget): String = "$PREFIX_WEEKLY_LIMIT${target.key}"
        private fun consumedKey(target: BlockTarget): String = "$PREFIX_CONSUMED_SECONDS${target.key}"
        private fun limitSinceKey(target: BlockTarget): String = "$PREFIX_LIMIT_SINCE${target.key}"
    }
}
