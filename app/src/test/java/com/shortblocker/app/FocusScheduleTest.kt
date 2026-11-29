package com.shortblocker.app

import com.shortblocker.app.data.ActiveBlockDecision
import com.shortblocker.app.data.BlockReasonType
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.FocusSchedulePreferences
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.TimeSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

class FocusScheduleTest {

    private class InMemoryFocusStore : StatsStore {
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
    fun timeSlot_daytimeAndMidnightCrossingBoundaries() {
        val morning = TimeSlot.fromHoursAndMinutes(8, 30, 12, 0)
        assertFalse(FocusScheduleEngine.isTimeInSlot(8 * 60 + 29, morning))
        assertTrue(FocusScheduleEngine.isTimeInSlot(8 * 60 + 30, morning))
        assertTrue(FocusScheduleEngine.isTimeInSlot(11 * 60 + 59, morning))
        assertFalse(FocusScheduleEngine.isTimeInSlot(12 * 60, morning))

        val night = TimeSlot.fromHoursAndMinutes(22, 30, 7, 0)
        assertFalse(FocusScheduleEngine.isTimeInSlot(22 * 60 + 29, night))
        assertTrue(FocusScheduleEngine.isTimeInSlot(22 * 60 + 30, night))
        assertTrue(FocusScheduleEngine.isTimeInSlot(23 * 60 + 59, night))
        assertTrue(FocusScheduleEngine.isTimeInSlot(0, night))
        assertTrue(FocusScheduleEngine.isTimeInSlot(6 * 60 + 59, night))
        assertFalse(FocusScheduleEngine.isTimeInSlot(7 * 60, night))

        val invalidSame = TimeSlot.fromHoursAndMinutes(10, 0, 10, 0)
        assertFalse(invalidSame.isValid())
        assertFalse(FocusScheduleEngine.isTimeInSlot(10 * 60, invalidSame))
    }

    @Test
    fun remainingMsInSlot_computesAccurateDurationIncludingMidnightWrap() {
        val night = TimeSlot.fromHoursAndMinutes(22, 30, 7, 0)
        // At 23:00 -> 8h remaining (28_800_000 ms)
        assertEquals(
            8 * 3_600_000L,
            FocusScheduleEngine.remainingMsInSlot(LocalTime.of(23, 0, 0), night)
        )
        // At 06:18 -> 42 min remaining (2_520_000 ms)
        assertEquals(
            42 * 60_000L,
            FocusScheduleEngine.remainingMsInSlot(LocalTime.of(6, 18, 0), night)
        )
        assertNull(FocusScheduleEngine.remainingMsInSlot(LocalTime.of(15, 0, 0), night))
    }

    @Test
    fun evaluateBlock_enforcesPomodoroThenRoutineThenManualPriority() {
        val slots = listOf(
            TimeSlot.fromHoursAndMinutes(8, 30, 12, 0),
            TimeSlot.fromHoursAndMinutes(14, 0, 18, 0),
            TimeSlot.fromHoursAndMinutes(17, 0, 19, 0)
        )
        val nowMs = 1_000_000L
        val at1730 = LocalTime.of(17, 30, 0)

        // 1. Pomodoro active beats Routine & Manual
        val pomodoroDecision = FocusScheduleEngine.evaluateBlock(
            isManualEnabled = true,
            focusEndEpochMs = nowMs + 15 * 60_000L,
            routines = slots,
            nowEpochMs = nowMs,
            nowTime = at1730
        )
        assertEquals(
            ActiveBlockDecision(true, BlockReasonType.POMODORO, 15 * 60_000L),
            pomodoroDecision
        )

        // 2. Expired Pomodoro falls back to overlapping Routines (picks longest remaining: 19:00 -> 1h30)
        val routineDecision = FocusScheduleEngine.evaluateBlock(
            isManualEnabled = true,
            focusEndEpochMs = nowMs - 1_000L,
            routines = slots,
            nowEpochMs = nowMs,
            nowTime = at1730
        )
        assertEquals(
            ActiveBlockDecision(true, BlockReasonType.ROUTINE, 90 * 60_000L),
            routineDecision
        )

        // 3. Outside routine, Manual ON triggers permanent block
        val manualDecision = FocusScheduleEngine.evaluateBlock(
            isManualEnabled = true,
            focusEndEpochMs = 0L,
            routines = slots,
            nowEpochMs = nowMs,
            nowTime = LocalTime.of(13, 0, 0)
        )
        assertEquals(
            ActiveBlockDecision(true, BlockReasonType.MANUAL, null),
            manualDecision
        )

        // 4. Outside routine and Manual OFF -> not blocked
        val unblocked = FocusScheduleEngine.evaluateBlock(
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = slots,
            nowEpochMs = nowMs,
            nowTime = LocalTime.of(13, 0, 0)
        )
        assertFalse(unblocked.isBlocked)
        assertNull(unblocked.reason)
    }

    @Test
    fun formatRemainingDuration_andToastMessages_matchExpectedFormats() {
        assertEquals("1h12", FocusScheduleEngine.formatRemainingDuration(72 * 60_000L))
        assertEquals("1h05", FocusScheduleEngine.formatRemainingDuration(65 * 60_000L))
        assertEquals("1h", FocusScheduleEngine.formatRemainingDuration(60 * 60_000L))
        assertEquals("42 min", FocusScheduleEngine.formatRemainingDuration(42 * 60_000L))
        assertEquals("1 min", FocusScheduleEngine.formatRemainingDuration(60_000L))
        assertEquals("45 s", FocusScheduleEngine.formatRemainingDuration(45_000L))
        assertEquals("1 s", FocusScheduleEngine.formatRemainingDuration(500L))

        assertEquals(
            "Bloqueur Insta Reels activé · fin dans 1h12",
            FocusScheduleEngine.formatBlockToastMessage(
                "Insta Reels",
                ActiveBlockDecision(true, BlockReasonType.POMODORO, 72 * 60_000L)
            )
        )
        assertEquals(
            "Bloqueur Brawl Stars activé · fin dans 42 min",
            FocusScheduleEngine.formatBlockToastMessage(
                "Brawl Stars",
                ActiveBlockDecision(true, BlockReasonType.ROUTINE, 42 * 60_000L)
            )
        )
        assertEquals(
            "Bloqueur YouTube Shorts activé",
            FocusScheduleEngine.formatBlockToastMessage(
                "YouTube Shorts",
                ActiveBlockDecision(true, BlockReasonType.MANUAL, null)
            )
        )
    }

    @Test
    fun focusPreferences_persistsPomodoroAndSortedMultiSlotRoutines() {
        val prefs = FocusSchedulePreferences(InMemoryFocusStore())

        val endMs = prefs.startPomodoro(durationMinutes = 25, nowEpochMs = 10_000L)
        assertEquals(10_000L + 25 * 60_000L, endMs)
        assertTrue(prefs.isPomodoroActive(nowEpochMs = 10_500L))
        assertFalse(prefs.isPomodoroActive(nowEpochMs = endMs))

        prefs.stopPomodoro()
        assertFalse(prefs.isPomodoroActive(nowEpochMs = 10_500L))

        val evening = TimeSlot.fromHoursAndMinutes(22, 30, 7, 0)
        val morning = TimeSlot.fromHoursAndMinutes(8, 30, 12, 0)
        val afternoon = TimeSlot.fromHoursAndMinutes(14, 0, 18, 0)

        prefs.addRoutine(BlockTarget.INSTAGRAM_REELS, evening)
        prefs.addRoutine(BlockTarget.INSTAGRAM_REELS, afternoon)
        prefs.addRoutine(BlockTarget.INSTAGRAM_REELS, morning)
        // Duplicate ignored
        prefs.addRoutine(BlockTarget.INSTAGRAM_REELS, morning)

        assertEquals(
            listOf(morning, afternoon, evening),
            prefs.getRoutines(BlockTarget.INSTAGRAM_REELS)
        )

        prefs.removeRoutine(BlockTarget.INSTAGRAM_REELS, afternoon)
        assertEquals(
            listOf(morning, evening),
            prefs.getRoutines(BlockTarget.INSTAGRAM_REELS)
        )
    }
}
