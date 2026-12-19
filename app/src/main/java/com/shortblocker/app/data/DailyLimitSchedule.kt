package com.shortblocker.app.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Daily time limit of a target, either identical for every day ([uniformMinutes])
 * or differentiated by [DayOfWeek] ([perDayMinutes]). A value of 0 means "no limit".
 *
 * Pure Kotlin model (no Android dependency) so it can be unit tested on the JVM.
 */
data class DailyLimitSchedule(
    val uniformMinutes: Int = 0,
    val perDayMinutes: Map<DayOfWeek, Int>? = null
) {

    val isPerDay: Boolean
        get() = perDayMinutes != null

    val hasAnyLimit: Boolean
        get() = DayOfWeek.entries.any { minutesFor(it) > 0 }

    fun minutesFor(day: DayOfWeek): Int {
        val perDay = perDayMinutes
        val raw = if (perDay != null) perDay[day] ?: 0 else uniformMinutes
        return raw.coerceAtLeast(0)
    }

    fun minutesFor(date: LocalDate): Int = minutesFor(date.dayOfWeek)

    /**
     * Canonical form: a per-day schedule whose 7 values are identical collapses to a uniform one,
     * and negative values are clamped to 0.
     */
    fun normalized(): DailyLimitSchedule {
        val perDay = perDayMinutes ?: return DailyLimitSchedule(uniformMinutes.coerceAtLeast(0))
        val values = DayOfWeek.entries.map { day -> (perDay[day] ?: 0).coerceAtLeast(0) }
        if (values.distinct().size == 1) {
            return DailyLimitSchedule(values.first())
        }
        return DailyLimitSchedule(
            uniformMinutes = 0,
            perDayMinutes = DayOfWeek.entries.zip(values).toMap()
        )
    }

    companion object {
        val NONE = DailyLimitSchedule()

        val WEEKDAYS: Set<DayOfWeek> = setOf(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY
        )

        val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

        fun uniform(minutes: Int): DailyLimitSchedule =
            DailyLimitSchedule(uniformMinutes = minutes.coerceAtLeast(0))

        fun perDay(minutesByDay: Map<DayOfWeek, Int>): DailyLimitSchedule =
            DailyLimitSchedule(uniformMinutes = 0, perDayMinutes = minutesByDay).normalized()

        fun weekdaysWeekend(weekdayMinutes: Int, weekendMinutes: Int): DailyLimitSchedule =
            perDay(
                DayOfWeek.entries.associateWith { day ->
                    if (day in WEEKEND) weekendMinutes else weekdayMinutes
                }
            )

        /** Serializes per-day values as `1:30,2:30,...,7:60` (ISO day number to minutes). */
        fun serializePerDay(minutesByDay: Map<DayOfWeek, Int>): String =
            DayOfWeek.entries.joinToString(",") { day ->
                "${day.value}:${(minutesByDay[day] ?: 0).coerceAtLeast(0)}"
            }

        /** Parses [serializePerDay] output. Returns null when the payload is blank or corrupted. */
        fun parsePerDay(raw: String?): Map<DayOfWeek, Int>? {
            if (raw.isNullOrBlank()) return null
            val result = LinkedHashMap<DayOfWeek, Int>(7)
            for (token in raw.split(',')) {
                val parts = token.trim().split(':')
                if (parts.size != 2) return null
                val dayValue = parts[0].trim().toIntOrNull() ?: return null
                val minutes = parts[1].trim().toIntOrNull() ?: return null
                if (dayValue !in 1..7) return null
                result[DayOfWeek.of(dayValue)] = minutes.coerceAtLeast(0)
            }
            if (result.isEmpty()) return null
            return DayOfWeek.entries.associateWith { result[it] ?: 0 }
        }
    }
}
