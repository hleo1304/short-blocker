package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import java.util.UUID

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
        "%02d:%02d - %02d:%02d".format(Locale.ROOT, startHour, startMinute, endHour, endMinute)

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

data class Routine(
    val id: String,
    val name: String,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysOfWeek: Set<DayOfWeek>,
    val targets: Set<BlockTarget>,
    val enabled: Boolean = true
) {
    val startHour: Int get() = startMinuteOfDay / 60
    val startMinute: Int get() = startMinuteOfDay % 60
    val endHour: Int get() = endMinuteOfDay / 60
    val endMinute: Int get() = endMinuteOfDay % 60
    val crossesMidnight: Boolean get() = startMinuteOfDay > endMinuteOfDay

    fun isValid(): Boolean =
        startMinuteOfDay in 0 until TimeSlot.MINUTES_PER_DAY &&
            endMinuteOfDay in 0 until TimeSlot.MINUTES_PER_DAY &&
            startMinuteOfDay != endMinuteOfDay &&
            daysOfWeek.isNotEmpty() &&
            targets.isNotEmpty()

    fun formatTimeRange(): String =
        "%02d:%02d - %02d:%02d".format(Locale.ROOT, startHour, startMinute, endHour, endMinute)
}

enum class BlockReasonType {
    POMODORO,
    ROUTINE,
    QUOTA_EXHAUSTED,
    MANUAL
}

data class ActiveBlockDecision(
    val isBlocked: Boolean,
    val reason: BlockReasonType? = null,
    val remainingMs: Long? = null
)

enum class TargetCardStatusKind {
    LOCKED_POMODORO,
    LOCKED_ROUTINE,
    LOCKED_QUOTA,
    MANUAL_ON,
    OFF_QUOTA_REMAINING,
    OFF_NEXT_LOCK,
    OFF_IDLE
}

data class TargetCardDisplayState(
    val isChecked: Boolean,
    val isSwitchEnabled: Boolean,
    val isLocked: Boolean,
    val statusKind: TargetCardStatusKind,
    val subtitle: String?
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

    fun isRoutineActive(routine: Routine, nowDateTime: LocalDateTime): Boolean {
        if (!routine.enabled || !routine.isValid()) return false
        val nowMinute = nowDateTime.hour * 60 + nowDateTime.minute
        val inWindow = if (!routine.crossesMidnight) {
            nowMinute in routine.startMinuteOfDay until routine.endMinuteOfDay
        } else {
            nowMinute >= routine.startMinuteOfDay || nowMinute < routine.endMinuteOfDay
        }
        if (!inWindow) return false
        val relevantDay = if (routine.crossesMidnight && nowMinute < routine.endMinuteOfDay) {
            nowDateTime.toLocalDate().minusDays(1).dayOfWeek
        } else {
            nowDateTime.dayOfWeek
        }
        return relevantDay in routine.daysOfWeek
    }

    fun remainingMsInRoutine(routine: Routine, nowDateTime: LocalDateTime): Long? {
        if (!isRoutineActive(routine, nowDateTime)) return null
        val nowSec = nowDateTime.toLocalTime().toSecondOfDay()
        val endSec = routine.endMinuteOfDay * 60
        val nowMinute = nowDateTime.hour * 60 + nowDateTime.minute
        val remainingSec = if (routine.crossesMidnight && nowMinute >= routine.startMinuteOfDay) {
            (SECONDS_PER_DAY - nowSec) + endSec
        } else {
            endSec - nowSec
        }
        return (remainingSec * 1_000L).coerceAtLeast(1_000L)
    }

    fun findNextLockTime(
        target: BlockTarget,
        routines: List<Routine>,
        nowDateTime: LocalDateTime = LocalDateTime.now()
    ): LocalDateTime? {
        val matching = routines.filter { it.enabled && it.isValid() && target in it.targets }
        if (matching.isEmpty()) return null

        val today = nowDateTime.toLocalDate()
        var earliest: LocalDateTime? = null
        for (dayOffset in 0L..7L) {
            val candidateDate = today.plusDays(dayOffset)
            val dayOfWeek = candidateDate.dayOfWeek
            for (routine in matching) {
                if (dayOfWeek !in routine.daysOfWeek) continue
                val candidateStart = LocalDateTime.of(
                    candidateDate,
                    LocalTime.of(routine.startHour, routine.startMinute)
                )
                if (candidateStart.isAfter(nowDateTime)) {
                    if (earliest == null || candidateStart.isBefore(earliest)) {
                        earliest = candidateStart
                    }
                }
            }
        }
        return earliest
    }

    fun evaluateBlock(
        target: BlockTarget,
        isManualEnabled: Boolean,
        focusEndEpochMs: Long,
        routines: List<Routine>,
        isQuotaExhausted: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowDateTime: LocalDateTime = LocalDateTime.now()
    ): ActiveBlockDecision {
        if (focusEndEpochMs > nowEpochMs) {
            return ActiveBlockDecision(
                isBlocked = true,
                reason = BlockReasonType.POMODORO,
                remainingMs = focusEndEpochMs - nowEpochMs
            )
        }

        var maxRoutineRemainingMs: Long? = null
        for (routine in routines) {
            if (target !in routine.targets) continue
            val rem = remainingMsInRoutine(routine, nowDateTime)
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

        if (isQuotaExhausted) {
            return ActiveBlockDecision(
                isBlocked = true,
                reason = BlockReasonType.QUOTA_EXHAUSTED,
                remainingMs = null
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

    fun computeTargetCardState(
        target: BlockTarget,
        isManualEnabled: Boolean,
        focusEndEpochMs: Long,
        routines: List<Routine>,
        dailyLimitMinutes: Int,
        consumedSecondsToday: Int,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowDateTime: LocalDateTime = LocalDateTime.now()
    ): TargetCardDisplayState {
        val remainingQuotaMs: Long? = if (dailyLimitMinutes > 0) {
            ((dailyLimitMinutes * 60L - consumedSecondsToday.coerceAtLeast(0).toLong())
                .coerceAtLeast(0L)) * 1_000L
        } else {
            null
        }
        val isQuotaExhausted = remainingQuotaMs != null && remainingQuotaMs <= 0L

        val decision = evaluateBlock(
            target = target,
            isManualEnabled = isManualEnabled,
            focusEndEpochMs = focusEndEpochMs,
            routines = routines,
            isQuotaExhausted = isQuotaExhausted,
            nowEpochMs = nowEpochMs,
            nowDateTime = nowDateTime
        )

        if (decision.isBlocked) {
            return when (decision.reason) {
                BlockReasonType.POMODORO -> TargetCardDisplayState(
                    isChecked = true,
                    isSwitchEnabled = false,
                    isLocked = true,
                    statusKind = TargetCardStatusKind.LOCKED_POMODORO,
                    subtitle = "Déblocage dans ${formatRemainingDuration(decision.remainingMs ?: 1_000L)}"
                )

                BlockReasonType.ROUTINE -> TargetCardDisplayState(
                    isChecked = true,
                    isSwitchEnabled = false,
                    isLocked = true,
                    statusKind = TargetCardStatusKind.LOCKED_ROUTINE,
                    subtitle = "Déblocage dans ${formatRemainingDuration(decision.remainingMs ?: 1_000L)}"
                )

                BlockReasonType.QUOTA_EXHAUSTED -> TargetCardDisplayState(
                    isChecked = true,
                    isSwitchEnabled = false,
                    isLocked = true,
                    statusKind = TargetCardStatusKind.LOCKED_QUOTA,
                    subtitle = "Temps écoulé"
                )

                BlockReasonType.MANUAL, null -> TargetCardDisplayState(
                    isChecked = true,
                    isSwitchEnabled = true,
                    isLocked = false,
                    statusKind = TargetCardStatusKind.MANUAL_ON,
                    subtitle = null
                )
            }
        }

        if (remainingQuotaMs != null && remainingQuotaMs > 0L) {
            return TargetCardDisplayState(
                isChecked = false,
                isSwitchEnabled = true,
                isLocked = false,
                statusKind = TargetCardStatusKind.OFF_QUOTA_REMAINING,
                subtitle = "Il reste ${formatQuotaRemaining(remainingQuotaMs)}"
            )
        }

        val nextLock = findNextLockTime(target, routines, nowDateTime)
        if (nextLock != null) {
            return TargetCardDisplayState(
                isChecked = false,
                isSwitchEnabled = true,
                isLocked = false,
                statusKind = TargetCardStatusKind.OFF_NEXT_LOCK,
                subtitle = formatNextLockSubtitle(nextLock, nowDateTime)
            )
        }

        return TargetCardDisplayState(
            isChecked = false,
            isSwitchEnabled = true,
            isLocked = false,
            statusKind = TargetCardStatusKind.OFF_IDLE,
            subtitle = null
        )
    }

    fun computeNextRefreshDelayMs(
        routines: List<Routine>,
        focusEndEpochMs: Long,
        dailyLimitsMinutes: Map<BlockTarget, Int>,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowDateTime: LocalDateTime = LocalDateTime.now()
    ): Long? {
        var bestDelayMs: Long? = null
        fun consider(delayMs: Long) {
            val safe = delayMs.coerceAtLeast(1L)
            if (bestDelayMs == null || safe < bestDelayMs!!) {
                bestDelayMs = safe
            }
        }

        if (focusEndEpochMs > nowEpochMs) {
            consider(minOf(1_000L, focusEndEpochMs - nowEpochMs))
        }

        val millisToNextMinute = ((60 - nowDateTime.second) * 1_000L) -
            (nowDateTime.nano / 1_000_000L)

        for (routine in routines) {
            if (!routine.enabled || !routine.isValid()) continue
            val activeRem = remainingMsInRoutine(routine, nowDateTime)
            if (activeRem != null) {
                if (activeRem <= 60_000L) {
                    consider(minOf(1_000L, activeRem))
                } else {
                    consider(minOf(millisToNextMinute.coerceAtLeast(1_000L), activeRem))
                }
            }
        }

        for (target in BlockTarget.entries) {
            val nextLock = findNextLockTime(target, routines, nowDateTime)
            if (nextLock != null) {
                val untilStartMs = Duration.between(nowDateTime, nextLock).toMillis()
                if (untilStartMs > 0L) {
                    consider(untilStartMs)
                }
            }
        }

        if (dailyLimitsMinutes.values.any { it > 0 }) {
            val nextMidnight = nowDateTime.toLocalDate().plusDays(1).atStartOfDay()
            val untilMidnightMs = Duration.between(nowDateTime, nextMidnight).toMillis()
            if (untilMidnightMs > 0L) {
                consider(untilMidnightMs)
            }
        }

        return bestDelayMs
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

    fun formatQuotaRemaining(remainingMs: Long): String {
        if (remainingMs <= 0L) return "0 min"
        return formatRemainingDuration(remainingMs)
    }

    fun formatNextLockSubtitle(nextLock: LocalDateTime, nowDateTime: LocalDateTime): String {
        val diffMs = Duration.between(nowDateTime, nextLock).toMillis()
        return if (diffMs <= 24L * 3_600_000L) {
            "Verrouillage à %02d:%02d".format(Locale.ROOT, nextLock.hour, nextLock.minute)
        } else {
            "Verrouillage %s à %02d:%02d".format(
                Locale.ROOT,
                BlockerStatsCalculator.frenchDayShort(nextLock.dayOfWeek),
                nextLock.hour,
                nextLock.minute
            )
        }
    }

    fun formatDaysSummary(days: Set<DayOfWeek>): String {
        if (days.size == DayOfWeek.entries.size) return "Tous les jours"
        val weekdays = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY
        )
        if (days == weekdays) return "Lun - Ven"
        val weekend = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
        if (days == weekend) return "Week-end"
        return DayOfWeek.entries
            .filter { it in days }
            .joinToString(", ") { BlockerStatsCalculator.frenchDayShort(it) }
    }

    fun formatBlockToastMessage(targetLabel: String, decision: ActiveBlockDecision): String {
        if (decision.reason == BlockReasonType.QUOTA_EXHAUSTED) {
            return "$targetLabel bloqué - Temps écoulé"
        }
        val rem = decision.remainingMs
        return if (rem != null) {
            "Bloqueur $targetLabel activé - fin dans ${formatRemainingDuration(rem)}"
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
 * Lightweight, zero-background-timer persistence for Pomodoro focus mode and multi-app routines.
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
    fun getRoutines(): List<Routine> {
        migrateV1IfNeeded()
        val raw = store.getString(KEY_ROUTINES_V2, "") ?: ""
        return parseRoutines(raw)
    }

    @Synchronized
    fun getRoutinesForTarget(target: BlockTarget): List<Routine> =
        getRoutines().filter { target in it.targets }

    @Synchronized
    fun upsertRoutine(routine: Routine): List<Routine> {
        migrateV1IfNeeded()
        val current = getRoutines()
        if (!routine.isValid()) return current

        val effectiveRoutine = if (routine.id.isBlank()) {
            routine.copy(id = UUID.randomUUID().toString())
        } else {
            routine
        }

        val updated = (current.filterNot { it.id == effectiveRoutine.id } + effectiveRoutine)
            .sortedWith(ROUTINE_ORDER)
        saveRoutines(updated)
        return updated
    }

    @Synchronized
    fun setRoutineEnabled(routineId: String, enabled: Boolean): List<Routine> {
        migrateV1IfNeeded()
        val current = getRoutines()
        var changed = false
        val updated = current.map { routine ->
            if (routine.id == routineId && routine.enabled != enabled) {
                changed = true
                routine.copy(enabled = enabled)
            } else {
                routine
            }
        }
        if (changed) {
            saveRoutines(updated)
        }
        return updated
    }

    @Synchronized
    fun deleteRoutine(routineId: String): List<Routine> {
        migrateV1IfNeeded()
        val current = getRoutines()
        val updated = current.filterNot { it.id == routineId }
        if (updated.size != current.size) {
            saveRoutines(updated)
        }
        return updated
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun migrateV1IfNeeded() {
        if (store.getInt(KEY_ROUTINES_MIGRATED_V2, 0) == 1) return

        val grouped = LinkedHashMap<TimeSlot, MutableSet<BlockTarget>>()
        val legacyKeys = ArrayList<String>(BlockTarget.entries.size)
        for (target in BlockTarget.entries) {
            val key = legacyRoutinesKey(target)
            legacyKeys.add(key)
            val raw = store.getString(key, "") ?: ""
            if (raw.isBlank()) continue
            for (token in raw.split(',')) {
                val slot = TimeSlot.parse(token) ?: continue
                grouped.getOrPut(slot) { LinkedHashSet() }.add(target)
            }
        }

        val existingV2 = parseRoutines(store.getString(KEY_ROUTINES_V2, "") ?: "")
        val allDays = DayOfWeek.entries.toSet()
        val migrated = grouped.entries.map { (slot, targets) ->
            Routine(
                id = "migrated_${slot.startMinuteOfDay}_${slot.endMinuteOfDay}",
                name = "",
                startMinuteOfDay = slot.startMinuteOfDay,
                endMinuteOfDay = slot.endMinuteOfDay,
                daysOfWeek = allDays,
                targets = targets.toSet(),
                enabled = true
            )
        }

        val combined = (existingV2 + migrated)
            .distinctBy { it.id }
            .sortedWith(ROUTINE_ORDER)

        store.edit {
            putString(KEY_ROUTINES_V2, serializeRoutines(combined))
            putInt(KEY_ROUTINES_MIGRATED_V2, 1)
            for (key in legacyKeys) {
                remove(key)
            }
        }
    }

    private fun saveRoutines(routines: List<Routine>) {
        store.edit {
            putString(KEY_ROUTINES_V2, serializeRoutines(routines))
        }
    }

    private fun serializeRoutines(routines: List<Routine>): String =
        routines.sortedWith(ROUTINE_ORDER).joinToString("\n") { routine ->
            val days = DayOfWeek.entries
                .filter { it in routine.daysOfWeek }
                .joinToString(",") { it.value.toString() }
            val targets = BlockTarget.entries
                .filter { it in routine.targets }
                .joinToString(",") { it.key }
            val enabledFlag = if (routine.enabled) "1" else "0"
            listOf(
                encodeField(routine.id),
                encodeField(routine.name),
                routine.startMinuteOfDay.toString(),
                routine.endMinuteOfDay.toString(),
                days,
                targets,
                enabledFlag
            ).joinToString("|")
        }

    private fun parseRoutines(raw: String): List<Routine> {
        if (raw.isBlank()) return emptyList()
        val parsed = ArrayList<Routine>()
        for (line in raw.split('\n')) {
            if (line.isBlank()) continue
            val fields = line.split('|')
            if (fields.size != 7) continue

            val id = decodeField(fields[0])
            if (id.isBlank()) continue
            val name = decodeField(fields[1])
            val start = fields[2].toIntOrNull() ?: continue
            val end = fields[3].toIntOrNull() ?: continue

            val days = fields[4].split(',')
                .mapNotNull { token ->
                    val value = token.trim().toIntOrNull()
                    if (value != null && value in 1..7) DayOfWeek.of(value) else null
                }
                .toSet()

            val targets = fields[5].split(',')
                .mapNotNull { token -> BlockTarget.fromKey(token.trim()) }
                .toSet()

            val enabled = when (fields[6].trim()) {
                "1", "true" -> true
                "0", "false" -> false
                else -> continue
            }

            val routine = Routine(
                id = id,
                name = name,
                startMinuteOfDay = start,
                endMinuteOfDay = end,
                daysOfWeek = days,
                targets = targets,
                enabled = enabled
            )
            if (routine.isValid()) {
                parsed.add(routine)
            }
        }
        return parsed.distinctBy { it.id }.sortedWith(ROUTINE_ORDER)
    }

    companion object {
        const val PREFS_NAME = "short_blocker_focus_prefs"
        const val KEY_ROUTINES_V2 = "routines_v2"
        private const val KEY_ROUTINES_MIGRATED_V2 = "routines_migrated_v2"
        private const val KEY_FOCUS_END_EPOCH_MS = "focus_end_epoch_ms"
        private const val PREFIX_ROUTINES = "routines_"

        private val ROUTINE_ORDER: Comparator<Routine> =
            compareBy<Routine> { it.startMinuteOfDay }
                .thenBy { it.endMinuteOfDay }
                .thenBy { it.name }
                .thenBy { it.id }

        private fun legacyRoutinesKey(target: BlockTarget): String = "$PREFIX_ROUTINES${target.key}"

        private fun encodeField(raw: String): String {
            val sb = StringBuilder(raw.length)
            for (ch in raw) {
                when (ch) {
                    '%' -> sb.append("%25")
                    '|' -> sb.append("%7C")
                    '\n' -> sb.append("%0A")
                    '\r' -> sb.append("%0D")
                    else -> sb.append(ch)
                }
            }
            return sb.toString()
        }

        private fun decodeField(encoded: String): String {
            val sb = StringBuilder(encoded.length)
            var i = 0
            while (i < encoded.length) {
                if (encoded[i] == '%' && i + 2 < encoded.length) {
                    when (encoded.substring(i + 1, i + 3)) {
                        "25" -> {
                            sb.append('%')
                            i += 3
                            continue
                        }

                        "7C" -> {
                            sb.append('|')
                            i += 3
                            continue
                        }

                        "0A" -> {
                            sb.append('\n')
                            i += 3
                            continue
                        }

                        "0D" -> {
                            sb.append('\r')
                            i += 3
                            continue
                        }
                    }
                }
                sb.append(encoded[i])
                i++
            }
            return sb.toString()
        }
    }
}
