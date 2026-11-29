package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalTime
import java.util.Locale

data class TimeSlot(
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int
) {
    val startHour: Int get() = startMinuteOfDay / 60
    val startMinute: Int get() = startMinuteOfDay % 60
    val endHour: Int get() = endMinuteOfDay / 60
    val endMinute: Int get() = endMinuteOfDay % 60

    fun isValid(): Boolean =
        startMinuteOfDay in 0 until MINUTES_PER_DAY &&
            endMinuteOfDay in 0 until MINUTES_PER_DAY &&
            startMinuteOfDay != endMinuteOfDay

    fun formatRange(): String =
        "%02d:%02d – %02d:%02d".format(Locale.ROOT, startHour, startMinute, endHour, endMinute)

    fun serialize(): String =
        "%02d:%02d-%02d:%02d".format(Locale.ROOT, startHour, startMinute, endHour, endMinute)

    companion object {
        const val MINUTES_PER_DAY = 1_440

        fun fromHoursAndMinutes(
            startHour: Int,
            startMinute: Int,
            endHour: Int,
            endMinute: Int
        ): TimeSlot = TimeSlot(
            startMinuteOfDay = startHour * 60 + startMinute,
            endMinuteOfDay = endHour * 60 + endMinute
        )

        fun parse(raw: String): TimeSlot? {
            val parts = raw.trim().split('-')
            if (parts.size != 2) return null
            val start = parseClock(parts[0]) ?: return null
            val end = parseClock(parts[1]) ?: return null
            val slot = TimeSlot(start, end)
            return if (slot.isValid()) slot else null
        }

        private fun parseClock(raw: String): Int? {
            val parts = raw.trim().split(':')
            if (parts.size != 2) return null
            val hour = parts[0].toIntOrNull() ?: return null
            val minute = parts[1].toIntOrNull() ?: return null
            if (hour !in 0..23 || minute !in 0..59) return null
            return hour * 60 + minute
        }
    }
}

enum class BlockReasonType {
    POMODORO,
    ROUTINE,
    MANUAL
}

data class ActiveBlockDecision(
    val isBlocked: Boolean,
    val reason: BlockReasonType? = null,
    val remainingMs: Long? = null
)

object FocusScheduleEngine {

    private const val SECONDS_PER_DAY = 86_400

    fun isTimeInSlot(minuteOfDay: Int, slot: TimeSlot): Boolean {
        if (!slot.isValid() || minuteOfDay !in 0 until TimeSlot.MINUTES_PER_DAY) return false
        return if (slot.startMinuteOfDay < slot.endMinuteOfDay) {
            minuteOfDay in slot.startMinuteOfDay until slot.endMinuteOfDay
        } else {
            minuteOfDay >= slot.startMinuteOfDay || minuteOfDay < slot.endMinuteOfDay
        }
    }

    fun remainingMsInSlot(nowTime: LocalTime, slot: TimeSlot): Long? {
        val nowMinute = nowTime.hour * 60 + nowTime.minute
        if (!isTimeInSlot(nowMinute, slot)) return null
        val nowSec = nowTime.toSecondOfDay()
        val endSec = slot.endMinuteOfDay * 60
        val remainingSec = if (slot.startMinuteOfDay < slot.endMinuteOfDay) {
            endSec - nowSec
        } else if (nowMinute >= slot.startMinuteOfDay) {
            (SECONDS_PER_DAY - nowSec) + endSec
        } else {
            endSec - nowSec
        }
        return (remainingSec * 1_000L).coerceAtLeast(1_000L)
    }

    fun evaluateBlock(
        isManualEnabled: Boolean,
        focusEndEpochMs: Long,
        routines: List<TimeSlot>,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowTime: LocalTime = LocalTime.now()
    ): ActiveBlockDecision {
        if (focusEndEpochMs > nowEpochMs) {
            return ActiveBlockDecision(
                isBlocked = true,
                reason = BlockReasonType.POMODORO,
                remainingMs = focusEndEpochMs - nowEpochMs
            )
        }

        var maxRoutineRemainingMs: Long? = null
        for (slot in routines) {
            val rem = remainingMsInSlot(nowTime, slot)
            if (rem != null && (maxRoutineRemainingMs == null || rem > maxRoutineRemainingMs)) {
                maxRoutineRemainingMs = rem
            }
        }
        if (maxRoutineRemainingMs != null) {
            return ActiveBlockDecision(
                isBlocked = true,
                reason = BlockReasonType.ROUTINE,
                remainingMs = maxRoutineRemainingMs
            )
        }

        if (isManualEnabled) {
            return ActiveBlockDecision(
                isBlocked = true,
                reason = BlockReasonType.MANUAL,
                remainingMs = null
            )
        }

        return ActiveBlockDecision(isBlocked = false)
    }

    fun formatRemainingDuration(remainingMs: Long): String {
        if (remainingMs < 60_000L) {
            val secs = ((remainingMs.coerceAtLeast(1L) + 999L) / 1_000L).coerceIn(1L, 59L)
            return "$secs s"
        }
        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return when {
            hours == 0L -> "$mins min"
            mins == 0L -> "${hours}h"
            else -> "%dh%02d".format(Locale.ROOT, hours, mins)
        }
    }

    fun formatBlockToastMessage(targetLabel: String, decision: ActiveBlockDecision): String {
        val rem = decision.remainingMs
        return if (rem != null) {
            "Bloqueur $targetLabel activé · fin dans ${formatRemainingDuration(rem)}"
        } else {
            "Bloqueur $targetLabel activé"
        }
    }

    fun formatPomodoroCountdown(remainingMs: Long): String {
        val totalSecs = (remainingMs.coerceAtLeast(0L) + 999L) / 1_000L
        val hours = totalSecs / 3_600L
        val mins = (totalSecs % 3_600L) / 60L
        val secs = totalSecs % 60L
        return if (hours > 0L) {
            "%d:%02d:%02d".format(Locale.ROOT, hours, mins, secs)
        } else {
            "%02d:%02d".format(Locale.ROOT, mins, secs)
        }
    }
}

/**
 * Lightweight, zero-background-timer persistence for Pomodoro focus mode and per-app routines.
 */
class FocusSchedulePreferences internal constructor(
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
    fun getFocusEndEpochMs(): Long = store.getLong(KEY_FOCUS_END_EPOCH_MS, 0L)

    @Synchronized
    fun isPomodoroActive(nowEpochMs: Long = System.currentTimeMillis()): Boolean =
        getFocusEndEpochMs() > nowEpochMs

    @Synchronized
    fun startPomodoro(
        durationMinutes: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val safeMinutes = durationMinutes.coerceAtLeast(1)
        val endEpochMs = nowEpochMs + safeMinutes * 60_000L
        store.edit {
            putLong(KEY_FOCUS_END_EPOCH_MS, endEpochMs)
        }
        return endEpochMs
    }

    @Synchronized
    fun stopPomodoro() {
        store.edit {
            putLong(KEY_FOCUS_END_EPOCH_MS, 0L)
        }
    }

    @Synchronized
    fun getRoutines(target: BlockTarget): List<TimeSlot> {
        val raw = store.getString(routinesKey(target), "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split(',')
            .mapNotNull { TimeSlot.parse(it) }
            .distinct()
            .sortedWith(compareBy<TimeSlot> { it.startMinuteOfDay }.thenBy { it.endMinuteOfDay })
    }

    @Synchronized
    fun getAllRoutines(): Map<BlockTarget, List<TimeSlot>> {
        val result = LinkedHashMap<BlockTarget, List<TimeSlot>>(BlockTarget.entries.size)
        for (target in BlockTarget.entries) {
            result[target] = getRoutines(target)
        }
        return result
    }

    @Synchronized
    fun addRoutine(target: BlockTarget, slot: TimeSlot): List<TimeSlot> {
        if (!slot.isValid()) return getRoutines(target)
        val updated = (getRoutines(target) + slot)
            .distinct()
            .sortedWith(compareBy<TimeSlot> { it.startMinuteOfDay }.thenBy { it.endMinuteOfDay })
        saveRoutines(target, updated)
        return updated
    }

    @Synchronized
    fun removeRoutine(target: BlockTarget, slot: TimeSlot): List<TimeSlot> {
        val updated = getRoutines(target).filterNot { it == slot }
        saveRoutines(target, updated)
        return updated
    }

    private fun saveRoutines(target: BlockTarget, slots: List<TimeSlot>) {
        val serialized = slots.joinToString(",") { it.serialize() }
        store.edit {
            putString(routinesKey(target), serialized)
        }
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "short_blocker_focus_prefs"
        private const val KEY_FOCUS_END_EPOCH_MS = "focus_end_epoch_ms"
        private const val PREFIX_ROUTINES = "routines_"

        private fun routinesKey(target: BlockTarget): String = "$PREFIX_ROUTINES${target.key}"
    }
}
