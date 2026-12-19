package com.shortblocker.app

import com.shortblocker.app.data.ActiveBlockDecision
import com.shortblocker.app.data.BlockReasonType
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.ElapsedTimeSlice
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.FocusSchedulePreferences
import com.shortblocker.app.data.Routine
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.TargetCardStatusKind
import com.shortblocker.app.data.TimeSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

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

        fun seedString(key: String, value: String) {
            data[key] = value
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
    fun routine_respectsWeekdaysMidnightWrapAndFindsNextLockTime() {
        val fridayNightRoutine = Routine(
            id = "r_night",
            name = "Sommeil vendredi",
            startMinuteOfDay = 22 * 60 + 30,
            endMinuteOfDay = 7 * 60,
            daysOfWeek = setOf(DayOfWeek.FRIDAY),
            targets = setOf(BlockTarget.TIKTOK, BlockTarget.INSTAGRAM_REELS),
            enabled = true
        )

        // Friday 2026-11-27 at 23:00 -> active (remaining 8h)
        val friday2300 = LocalDateTime.of(2026, 11, 27, 23, 0, 0)
        assertTrue(FocusScheduleEngine.isRoutineActive(fridayNightRoutine, friday2300))
        assertEquals(
            8 * 3_600_000L,
            FocusScheduleEngine.remainingMsInRoutine(fridayNightRoutine, friday2300)
        )

        // Saturday 2026-11-28 at 06:18 -> still active because relevantDay is Friday (remaining 42 min)
        val saturday0618 = LocalDateTime.of(2026, 11, 28, 6, 18, 0)
        assertTrue(FocusScheduleEngine.isRoutineActive(fridayNightRoutine, saturday0618))
        assertEquals(
            42 * 60_000L,
            FocusScheduleEngine.remainingMsInRoutine(fridayNightRoutine, saturday0618)
        )

        // Saturday 2026-11-28 at 23:00 -> NOT active (Saturday is not in daysOfWeek)
        val saturday2300 = LocalDateTime.of(2026, 11, 28, 23, 0, 0)
        assertFalse(FocusScheduleEngine.isRoutineActive(fridayNightRoutine, saturday2300))

        // Next lock for TIKTOK from Saturday 10:00 -> next Friday 22:30
        val saturday1000 = LocalDateTime.of(2026, 11, 28, 10, 0, 0)
        assertEquals(
            LocalDateTime.of(2026, 12, 4, 22, 30),
            FocusScheduleEngine.findNextLockTime(
                BlockTarget.TIKTOK,
                listOf(fridayNightRoutine),
                saturday1000
            )
        )
        // Disabled or non-matching target returns null
        assertNull(
            FocusScheduleEngine.findNextLockTime(
                BlockTarget.BRAWL_STARS,
                listOf(fridayNightRoutine),
                saturday1000
            )
        )
        assertNull(
            FocusScheduleEngine.findNextLockTime(
                BlockTarget.TIKTOK,
                listOf(fridayNightRoutine.copy(enabled = false)),
                saturday1000
            )
        )
    }

    @Test
    fun evaluateBlock_enforcesPomodoroOverRoutineOverQuotaOverManual() {
        val monday = LocalDateTime.of(2026, 11, 23, 17, 30, 0) // Monday 17:30
        val routines = listOf(
            Routine(
                id = "r1",
                name = "Matin",
                startMinuteOfDay = 8 * 60 + 30,
                endMinuteOfDay = 12 * 60,
                daysOfWeek = setOf(DayOfWeek.MONDAY),
                targets = setOf(BlockTarget.TIKTOK),
                enabled = true
            ),
            Routine(
                id = "r2",
                name = "Aprem",
                startMinuteOfDay = 14 * 60,
                endMinuteOfDay = 18 * 60,
                daysOfWeek = setOf(DayOfWeek.MONDAY),
                targets = setOf(BlockTarget.TIKTOK),
                enabled = true
            ),
            Routine(
                id = "r3",
                name = "Soir",
                startMinuteOfDay = 17 * 60,
                endMinuteOfDay = 19 * 60,
                daysOfWeek = setOf(DayOfWeek.MONDAY),
                targets = setOf(BlockTarget.TIKTOK),
                enabled = true
            )
        )
        val nowMs = 1_000_000L

        // 1. POMODORO > ROUTINE > QUOTA_EXHAUSTED > MANUAL
        val pomodoroDecision = FocusScheduleEngine.evaluateBlock(
            target = BlockTarget.TIKTOK,
            isManualEnabled = true,
            focusEndEpochMs = nowMs + 15 * 60_000L,
            routines = routines,
            isQuotaExhausted = true,
            nowEpochMs = nowMs,
            nowDateTime = monday
        )
        assertEquals(
            ActiveBlockDecision(true, BlockReasonType.POMODORO, 15 * 60_000L),
            pomodoroDecision
        )

        // 2. ROUTINE > QUOTA_EXHAUSTED > MANUAL (picks longest overlapping routine: r3 -> 90 min)
        val routineDecision = FocusScheduleEngine.evaluateBlock(
            target = BlockTarget.TIKTOK,
            isManualEnabled = true,
            focusEndEpochMs = nowMs - 1_000L,
            routines = routines,
            isQuotaExhausted = true,
            nowEpochMs = nowMs,
            nowDateTime = monday
        )
        assertEquals(
            ActiveBlockDecision(true, BlockReasonType.ROUTINE, 90 * 60_000L, LocalTime.of(19, 0)),
            routineDecision
        )

        // 3. QUOTA_EXHAUSTED > MANUAL (outside routine)
        val monday1300 = LocalDateTime.of(2026, 11, 23, 13, 0, 0)
        val quotaDecision = FocusScheduleEngine.evaluateBlock(
            target = BlockTarget.TIKTOK,
            isManualEnabled = true,
            focusEndEpochMs = 0L,
            routines = routines,
            isQuotaExhausted = true,
            nowEpochMs = nowMs,
            nowDateTime = monday1300
        )
        assertEquals(
            ActiveBlockDecision(true, BlockReasonType.QUOTA_EXHAUSTED, null),
            quotaDecision
        )

        // 4. MANUAL when quota not exhausted and no active routine/Pomodoro
        val manualDecision = FocusScheduleEngine.evaluateBlock(
            target = BlockTarget.TIKTOK,
            isManualEnabled = true,
            focusEndEpochMs = 0L,
            routines = routines,
            isQuotaExhausted = false,
            nowEpochMs = nowMs,
            nowDateTime = monday1300
        )
        assertEquals(
            ActiveBlockDecision(true, BlockReasonType.MANUAL, null),
            manualDecision
        )

        // 5. Unblocked when all are off/inactive
        val unblocked = FocusScheduleEngine.evaluateBlock(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = routines,
            isQuotaExhausted = false,
            nowEpochMs = nowMs,
            nowDateTime = monday1300
        )
        assertFalse(unblocked.isBlocked)
        assertNull(unblocked.reason)
    }

    @Test
    fun computeTargetCardState_producesAllSevenStatesAccurately() {
        val monday1000 = LocalDateTime.of(2026, 11, 23, 10, 0, 0)
        val nowMs = 5_000_000L
        val activeRoutine = Routine(
            id = "r_active",
            name = "Cours",
            startMinuteOfDay = 8 * 60 + 30,
            endMinuteOfDay = 12 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            targets = setOf(BlockTarget.TIKTOK),
            enabled = true
        )
        val futureRoutine = Routine(
            id = "r_future",
            name = "Soir",
            startMinuteOfDay = 21 * 60,
            endMinuteOfDay = 23 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            targets = setOf(BlockTarget.TIKTOK),
            enabled = true
        )

        // 1. LOCKED_POMODORO
        val lockedPomodoro = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = nowMs + 25 * 60_000L,
            routines = listOf(activeRoutine),
            dailyLimitMinutes = 10,
            consumedSecondsToday = 600,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(TargetCardStatusKind.LOCKED_POMODORO, lockedPomodoro.statusKind)
        assertTrue(lockedPomodoro.isChecked)
        assertFalse(lockedPomodoro.isSwitchEnabled)
        assertTrue(lockedPomodoro.isLocked)
        assertEquals("Déblocage dans 25 min", lockedPomodoro.subtitle)

        // 2. LOCKED_ROUTINE
        val lockedRoutine = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(activeRoutine),
            dailyLimitMinutes = 10,
            consumedSecondsToday = 600,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(TargetCardStatusKind.LOCKED_ROUTINE, lockedRoutine.statusKind)
        assertTrue(lockedRoutine.isChecked)
        assertFalse(lockedRoutine.isSwitchEnabled)
        assertTrue(lockedRoutine.isLocked)
        assertEquals("Déblocage à 12:00", lockedRoutine.subtitle)
        assertEquals(LocalTime.of(12, 0), lockedRoutine.unlockTime)

        // 3. LOCKED_QUOTA
        val lockedQuota = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(futureRoutine),
            dailyLimitMinutes = 10,
            consumedSecondsToday = 600,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(TargetCardStatusKind.LOCKED_QUOTA, lockedQuota.statusKind)
        assertTrue(lockedQuota.isChecked)
        assertFalse(lockedQuota.isSwitchEnabled)
        assertTrue(lockedQuota.isLocked)
        assertEquals("Temps écoulé", lockedQuota.subtitle)

        // 4. MANUAL_ON
        val manualOn = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = true,
            focusEndEpochMs = 0L,
            routines = listOf(futureRoutine),
            dailyLimitMinutes = 15,
            consumedSecondsToday = 120,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(TargetCardStatusKind.MANUAL_ON, manualOn.statusKind)
        assertTrue(manualOn.isChecked)
        assertTrue(manualOn.isSwitchEnabled)
        assertFalse(manualOn.isLocked)
        assertNull(manualOn.subtitle)

        // 5. OFF_QUOTA_REMAINING
        val offQuotaRemaining = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(futureRoutine),
            dailyLimitMinutes = 15,
            consumedSecondsToday = 300,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(TargetCardStatusKind.OFF_QUOTA_REMAINING, offQuotaRemaining.statusKind)
        assertFalse(offQuotaRemaining.isChecked)
        assertTrue(offQuotaRemaining.isSwitchEnabled)
        assertFalse(offQuotaRemaining.isLocked)
        assertEquals("Il reste 10 min", offQuotaRemaining.subtitle)

        // 6. OFF_NEXT_LOCK
        val offNextLock = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(futureRoutine),
            dailyLimitMinutes = 0,
            consumedSecondsToday = 0,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(TargetCardStatusKind.OFF_NEXT_LOCK, offNextLock.statusKind)
        assertFalse(offNextLock.isChecked)
        assertTrue(offNextLock.isSwitchEnabled)
        assertFalse(offNextLock.isLocked)
        assertEquals("Verrouillage à 21:00", offNextLock.subtitle)

        // 7. OFF_IDLE
        val offIdle = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = emptyList(),
            dailyLimitMinutes = 0,
            consumedSecondsToday = 0,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(TargetCardStatusKind.OFF_IDLE, offIdle.statusKind)
        assertFalse(offIdle.isChecked)
        assertTrue(offIdle.isSwitchEnabled)
        assertFalse(offIdle.isLocked)
        assertNull(offIdle.subtitle)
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
            "Bloqueur Insta Reels activé - fin dans 1h12",
            FocusScheduleEngine.formatBlockToastMessage(
                "Insta Reels",
                ActiveBlockDecision(true, BlockReasonType.POMODORO, 72 * 60_000L)
            )
        )
        assertEquals(
            "Bloqueur Brawl Stars activé - fin dans 42 min",
            FocusScheduleEngine.formatBlockToastMessage(
                "Brawl Stars",
                ActiveBlockDecision(true, BlockReasonType.ROUTINE, 42 * 60_000L)
            )
        )
        assertEquals(
            "TikTok bloqué - Temps écoulé",
            FocusScheduleEngine.formatBlockToastMessage(
                "TikTok",
                ActiveBlockDecision(true, BlockReasonType.QUOTA_EXHAUSTED, null)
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
    fun computeNextRefreshDelayMs_computesDelayForPomodoroRoutineNextLockAndMidnight() {
        val nowDateTime = LocalDateTime.of(2026, 11, 23, 23, 50, 0)
        val nowMs = 1_000_000L

        // Midnight in 10 min when a daily limit is configured
        assertEquals(
            10 * 60_000L,
            FocusScheduleEngine.computeNextRefreshDelayMs(
                routines = emptyList(),
                focusEndEpochMs = 0L,
                dailyLimitsMinutes = mapOf(BlockTarget.TIKTOK to 15),
                nowEpochMs = nowMs,
                nowDateTime = nowDateTime
            )
        )

        // Pomodoro takes priority with <= 1s tick
        assertEquals(
            1_000L,
            FocusScheduleEngine.computeNextRefreshDelayMs(
                routines = emptyList(),
                focusEndEpochMs = nowMs + 30_000L,
                dailyLimitsMinutes = mapOf(BlockTarget.TIKTOK to 15),
                nowEpochMs = nowMs,
                nowDateTime = nowDateTime
            )
        )

        // Idle when no Pomodoro, no routines, and no daily limits
        assertNull(
            FocusScheduleEngine.computeNextRefreshDelayMs(
                routines = emptyList(),
                focusEndEpochMs = 0L,
                dailyLimitsMinutes = emptyMap(),
                nowEpochMs = nowMs,
                nowDateTime = nowDateTime
            )
        )
    }

    @Test
    fun focusPreferences_migratesLegacyV1SlotsToMultiAppV2AndDeletesOldKeys() {
        val store = InMemoryFocusStore()
        store.seedString("routines_instagram_reels", "08:30-12:00,22:30-07:00")
        store.seedString("routines_youtube_shorts", "08:30-12:00")
        store.seedString("routines_brawl_stars", "14:00-18:00")

        val prefs = FocusSchedulePreferences(store)
        val migrated = prefs.getRoutines()

        assertEquals(3, migrated.size)

        val morning = migrated.firstOrNull { it.startMinuteOfDay == 8 * 60 + 30 && it.endMinuteOfDay == 12 * 60 }
        assertNotNull(morning)
        assertEquals(setOf(BlockTarget.INSTAGRAM_REELS, BlockTarget.YOUTUBE_SHORTS), morning!!.targets)
        assertEquals(DayOfWeek.entries.toSet(), morning.daysOfWeek)
        assertTrue(morning.enabled)

        val afternoon = migrated.firstOrNull { it.startMinuteOfDay == 14 * 60 && it.endMinuteOfDay == 18 * 60 }
        assertNotNull(afternoon)
        assertEquals(setOf(BlockTarget.BRAWL_STARS), afternoon!!.targets)

        val night = migrated.firstOrNull { it.startMinuteOfDay == 22 * 60 + 30 && it.endMinuteOfDay == 7 * 60 }
        assertNotNull(night)
        assertEquals(setOf(BlockTarget.INSTAGRAM_REELS), night!!.targets)

        // Legacy keys are deleted and migration flag is recorded
        assertEquals(1, store.getInt("routines_migrated_v2", 0))
        assertFalse(store.allKeys().contains("routines_instagram_reels"))
        assertFalse(store.allKeys().contains("routines_youtube_shorts"))
        assertFalse(store.allKeys().contains("routines_brawl_stars"))
        assertTrue(store.allKeys().contains(FocusSchedulePreferences.KEY_ROUTINES_V2))
    }

    @Test
    fun focusPreferences_persistsPomodoroAndMultiAppRoutinesWithSpecialChars() {
        val store = InMemoryFocusStore()
        val prefs = FocusSchedulePreferences(store)

        val endMs = prefs.startPomodoro(durationMinutes = 25, nowEpochMs = 10_000L)
        assertEquals(10_000L + 25 * 60_000L, endMs)
        assertTrue(prefs.isPomodoroActive(nowEpochMs = 10_500L))
        assertFalse(prefs.isPomodoroActive(nowEpochMs = endMs))

        prefs.stopPomodoro()
        assertFalse(prefs.isPomodoroActive(nowEpochMs = 10_500L))

        val specialRoutine = Routine(
            id = "custom|id%1",
            name = "Cours | Deep%Work\nMatin",
            startMinuteOfDay = 8 * 60 + 30,
            endMinuteOfDay = 12 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY),
            targets = setOf(BlockTarget.TIKTOK, BlockTarget.INSTAGRAM_REELS),
            enabled = true
        )
        val afterUpsert = prefs.upsertRoutine(specialRoutine)
        assertEquals(1, afterUpsert.size)
        assertEquals(specialRoutine, prefs.getRoutines().single())
        assertEquals(1, prefs.getRoutinesForTarget(BlockTarget.TIKTOK).size)
        assertTrue(prefs.getRoutinesForTarget(BlockTarget.BRAWL_STARS).isEmpty())

        prefs.setRoutineEnabled(specialRoutine.id, false)
        assertFalse(prefs.getRoutines().single().enabled)

        prefs.deleteRoutine(specialRoutine.id)
        assertTrue(prefs.getRoutines().isEmpty())
    }

    @Test
    fun overnightRoutine_respectsDaysOfWeekBoundariesAndSubSecondPrecision() {
        val mondayOvernight = Routine(
            id = "r_mon_overnight",
            name = "Nuit lundi",
            startMinuteOfDay = 23 * 60 + 30,
            endMinuteOfDay = 9 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            targets = setOf(BlockTarget.TIKTOK),
            enabled = true
        )

        // Monday 01:00 is inactive because Sunday is NOT selected
        val monday0100 = LocalDateTime.of(2026, 11, 23, 1, 0, 0)
        assertFalse(FocusScheduleEngine.isRoutineActive(mondayOvernight, monday0100))
        assertNull(FocusScheduleEngine.remainingMsInRoutine(mondayOvernight, monday0100))

        // Monday 23:29:59 is inactive (before start)
        val monday232959 = LocalDateTime.of(2026, 11, 23, 23, 29, 59)
        assertFalse(FocusScheduleEngine.isRoutineActive(mondayOvernight, monday232959))

        // Monday 23:30:00 is active -> 9h30 remaining
        val monday233000 = LocalDateTime.of(2026, 11, 23, 23, 30, 0)
        assertTrue(FocusScheduleEngine.isRoutineActive(mondayOvernight, monday233000))
        assertEquals(
            (9 * 60 + 30) * 60_000L,
            FocusScheduleEngine.remainingMsInRoutine(mondayOvernight, monday233000)
        )

        // Tuesday 01:00:00 is active -> 8h remaining
        val tuesday0100 = LocalDateTime.of(2026, 11, 24, 1, 0, 0)
        assertTrue(FocusScheduleEngine.isRoutineActive(mondayOvernight, tuesday0100))
        assertEquals(
            8 * 3_600_000L,
            FocusScheduleEngine.remainingMsInRoutine(mondayOvernight, tuesday0100)
        )

        // Sub-second precision near end (08:59:59.250 -> 750ms; 08:59:59.999_500_000 -> clamped to 1ms)
        val tuesday085959250 = LocalDateTime.of(2026, 11, 24, 8, 59, 59, 250_000_000)
        assertEquals(750L, FocusScheduleEngine.remainingMsInRoutine(mondayOvernight, tuesday085959250))

        val tuesday0859599995 = LocalDateTime.of(2026, 11, 24, 8, 59, 59, 999_500_000)
        assertEquals(1L, FocusScheduleEngine.remainingMsInRoutine(mondayOvernight, tuesday0859599995))

        // Tuesday 09:00:00 (exact end) and Tuesday 23:30:00 (Tuesday not selected) are inactive
        assertFalse(
            FocusScheduleEngine.isRoutineActive(
                mondayOvernight,
                LocalDateTime.of(2026, 11, 24, 9, 0, 0)
            )
        )
        assertFalse(
            FocusScheduleEngine.isRoutineActive(
                mondayOvernight,
                LocalDateTime.of(2026, 11, 24, 23, 30, 0)
            )
        )

        // Adding Sunday makes Monday 01:00 active
        val sundayAndMonday = mondayOvernight.copy(daysOfWeek = setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY))
        assertTrue(FocusScheduleEngine.isRoutineActive(sundayAndMonday, monday0100))
        assertEquals(
            8 * 3_600_000L,
            FocusScheduleEngine.remainingMsInRoutine(sundayAndMonday, monday0100)
        )

        // remainingMsInSlot sub-second precision across midnight
        val overnightSlot = TimeSlot.fromHoursAndMinutes(23, 30, 9, 0)
        assertEquals(750L, FocusScheduleEngine.remainingMsInSlot(LocalTime.of(8, 59, 59, 250_000_000), overnightSlot))
        assertEquals(
            60_000L + 9 * 3_600_000L,
            FocusScheduleEngine.remainingMsInSlot(LocalTime.of(23, 59, 0), overnightSlot)
        )
    }

    @Test
    fun splitElapsedSecondsAcrossBoundaries_splitsAtHourAndMidnightBoundaries() {
        val utc = ZoneId.of("UTC")

        assertTrue(
            FocusScheduleEngine.splitElapsedSecondsAcrossBoundaries(
                endEpochMs = 1_000_000L,
                totalSeconds = 0,
                zoneId = utc
            ).isEmpty()
        )
        assertTrue(
            FocusScheduleEngine.splitElapsedSecondsAcrossBoundaries(
                endEpochMs = 1_000_000L,
                totalSeconds = -10,
                zoneId = utc
            ).isEmpty()
        )

        // Single-hour slice: 14:30:00Z -> 14:30:25Z
        val singleEnd = Instant.parse("2026-11-29T14:30:25Z").toEpochMilli()
        assertEquals(
            listOf(ElapsedTimeSlice(LocalDate.of(2026, 11, 29), 14, 25)),
            FocusScheduleEngine.splitElapsedSecondsAcrossBoundaries(singleEnd, 25, utc)
        )

        // Hour-boundary split: 14:59:30Z -> 15:00:20Z (50s total = 30s + 20s)
        val hourEnd = Instant.parse("2026-11-29T15:00:20Z").toEpochMilli()
        assertEquals(
            listOf(
                ElapsedTimeSlice(LocalDate.of(2026, 11, 29), 14, 30),
                ElapsedTimeSlice(LocalDate.of(2026, 11, 29), 15, 20)
            ),
            FocusScheduleEngine.splitElapsedSecondsAcrossBoundaries(hourEnd, 50, utc)
        )

        // Midnight-boundary split: 2026-11-29T23:59:15Z -> 2026-11-30T00:00:45Z (90s total = 45s + 45s)
        val midnightEnd = Instant.parse("2026-11-30T00:00:45Z").toEpochMilli()
        assertEquals(
            listOf(
                ElapsedTimeSlice(LocalDate.of(2026, 11, 29), 23, 45),
                ElapsedTimeSlice(LocalDate.of(2026, 11, 30), 0, 45)
            ),
            FocusScheduleEngine.splitElapsedSecondsAcrossBoundaries(midnightEnd, 90, utc)
        )

        // Multi-hour span across midnight: 2026-11-29T23:46:40Z -> 2026-11-30T01:10:00Z (5000s = 800s + 3600s + 600s)
        val multiEnd = Instant.parse("2026-11-30T01:10:00Z").toEpochMilli()
        assertEquals(
            listOf(
                ElapsedTimeSlice(LocalDate.of(2026, 11, 29), 23, 800),
                ElapsedTimeSlice(LocalDate.of(2026, 11, 30), 0, 3_600),
                ElapsedTimeSlice(LocalDate.of(2026, 11, 30), 1, 600)
            ),
            FocusScheduleEngine.splitElapsedSecondsAcrossBoundaries(multiEnd, 5_000, utc)
        )
    }

    @Test
    fun computeTargetCardState_populatesStructuredFieldsAndRefreshDelays() {
        val monday1000 = LocalDateTime.of(2026, 11, 23, 10, 0, 0)
        val nowMs = 5_000_000L
        val activeRoutine = Routine(
            id = "r_active",
            name = "Cours",
            startMinuteOfDay = 8 * 60 + 30,
            endMinuteOfDay = 12 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            targets = setOf(BlockTarget.TIKTOK),
            enabled = true
        )
        val futureRoutine = Routine(
            id = "r_future",
            name = "Soir",
            startMinuteOfDay = 21 * 60,
            endMinuteOfDay = 23 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY),
            targets = setOf(BlockTarget.TIKTOK),
            enabled = true
        )

        val lockedPomodoro = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = nowMs + 25 * 60_000L,
            routines = listOf(activeRoutine),
            dailyLimitMinutes = 10,
            consumedSecondsToday = 600,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(25 * 60_000L, lockedPomodoro.remainingMs)
        assertNull(lockedPomodoro.nextLockDateTime)

        val lockedRoutine = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(activeRoutine),
            dailyLimitMinutes = 10,
            consumedSecondsToday = 600,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(2 * 3_600_000L, lockedRoutine.remainingMs)
        assertNull(lockedRoutine.nextLockDateTime)

        val lockedQuota = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(futureRoutine),
            dailyLimitMinutes = 10,
            consumedSecondsToday = 600,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertNull(lockedQuota.remainingMs)
        assertNull(lockedQuota.nextLockDateTime)

        val offQuotaRemaining = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(futureRoutine),
            dailyLimitMinutes = 15,
            consumedSecondsToday = 300,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertEquals(10 * 60_000L, offQuotaRemaining.remainingMs)
        assertNull(offQuotaRemaining.nextLockDateTime)

        val offNextLock = FocusScheduleEngine.computeTargetCardState(
            target = BlockTarget.TIKTOK,
            isManualEnabled = false,
            focusEndEpochMs = 0L,
            routines = listOf(futureRoutine),
            dailyLimitMinutes = 0,
            consumedSecondsToday = 0,
            nowEpochMs = nowMs,
            nowDateTime = monday1000
        )
        assertNull(offNextLock.remainingMs)
        assertEquals(LocalDateTime.of(2026, 11, 23, 21, 0), offNextLock.nextLockDateTime)

        // Refresh delay: active routine >60s ticks on minute boundary; <=60s ticks <=1s; upcoming routine ticks at start
        assertEquals(
            45_000L,
            FocusScheduleEngine.computeNextRefreshDelayMs(
                routines = listOf(activeRoutine),
                focusEndEpochMs = 0L,
                dailyLimitsMinutes = emptyMap(),
                nowEpochMs = nowMs,
                nowDateTime = LocalDateTime.of(2026, 11, 23, 10, 0, 15)
            )
        )
        assertEquals(
            1_000L,
            FocusScheduleEngine.computeNextRefreshDelayMs(
                routines = listOf(activeRoutine),
                focusEndEpochMs = 0L,
                dailyLimitsMinutes = emptyMap(),
                nowEpochMs = nowMs,
                nowDateTime = LocalDateTime.of(2026, 11, 23, 11, 59, 30)
            )
        )
        assertEquals(
            15 * 60_000L,
            FocusScheduleEngine.computeNextRefreshDelayMs(
                routines = listOf(futureRoutine),
                focusEndEpochMs = 0L,
                dailyLimitsMinutes = emptyMap(),
                nowEpochMs = nowMs,
                nowDateTime = LocalDateTime.of(2026, 11, 23, 20, 45, 0)
            )
        )

        // Days summary & Pomodoro countdown helpers
        assertEquals("Tous les jours", FocusScheduleEngine.formatDaysSummary(DayOfWeek.entries.toSet()))
        assertEquals(
            "Lun - Ven",
            FocusScheduleEngine.formatDaysSummary(
                setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY
                )
            )
        )
        assertEquals("Week-end", FocusScheduleEngine.formatDaysSummary(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)))
        assertEquals("Lun, Jeu", FocusScheduleEngine.formatDaysSummary(setOf(DayOfWeek.THURSDAY, DayOfWeek.MONDAY)))
        assertEquals("25:00", FocusScheduleEngine.formatPomodoroCountdown(25 * 60_000L))
        assertEquals("1:05:00", FocusScheduleEngine.formatPomodoroCountdown(65 * 60_000L))
    }

    @Test
    fun focusPreferences_v1MigrationMergesTargetsOnIdCollision() {
        val store = InMemoryFocusStore()
        // Pre-seed an existing V2 entry with the deterministic migrated ID for 08:30-12:00 (510_720)
        store.seedString(
            FocusSchedulePreferences.KEY_ROUTINES_V2,
            "migrated_510_720|Focus matin|510|720|1,2,3,4,5,6,7|tiktok|1"
        )
        store.seedString("routines_instagram_reels", "08:30-12:00")

        val prefs = FocusSchedulePreferences(store)
        val routines = prefs.getRoutines()

        assertEquals(1, routines.size)
        val merged = routines.single()
        assertEquals("migrated_510_720", merged.id)
        assertEquals("Focus matin", merged.name)
        assertEquals(setOf(BlockTarget.TIKTOK, BlockTarget.INSTAGRAM_REELS), merged.targets)
        assertFalse(store.allKeys().contains("routines_instagram_reels"))
    }

    @Test
    fun focusPreferences_migratesLegacyV2GameKeysAndPersistsDynamicGenericAppsAndYoutubeVideos() {
        val store = InMemoryFocusStore()
        store.seedString(
            FocusSchedulePreferences.KEY_ROUTINES_V2,
            "r_legacy|Soir jeux|1260|1380|1,2,3,4,5|brawl_stars,clash_royale,youtube_shorts|1"
        )

        val prefs = FocusSchedulePreferences(store)
        val migrated = prefs.getRoutines()
        assertEquals(1, migrated.size)
        assertEquals(
            setOf(BlockTarget.BRAWL_STARS, BlockTarget.CLASH_ROYALE, BlockTarget.YOUTUBE_SHORTS),
            migrated.single().targets
        )
        // Stored V2 string is rewritten to canonical app:com.supercell.* keys
        val serializedAfterInit = store.getString(FocusSchedulePreferences.KEY_ROUTINES_V2, "") ?: ""
        assertTrue(serializedAfterInit.contains("app:com.supercell.brawlstars"))
        assertTrue(serializedAfterInit.contains("app:com.supercell.clashroyale"))

        val customApp = BlockTarget.forAppPackage("com.discord")!!
        val dynamicRoutine = Routine(
            id = "r_dynamic",
            name = "Deep Focus",
            startMinuteOfDay = 9 * 60,
            endMinuteOfDay = 12 * 60,
            daysOfWeek = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY),
            targets = setOf(BlockTarget.YOUTUBE_VIDEOS, customApp),
            enabled = true
        )
        prefs.upsertRoutine(dynamicRoutine)

        val reloaded = FocusSchedulePreferences(store).getRoutines()
        val loadedDynamic = reloaded.first { it.id == "r_dynamic" }
        assertEquals(setOf(BlockTarget.YOUTUBE_VIDEOS, customApp), loadedDynamic.targets)
    }
}
