package com.shortblocker.app

import com.shortblocker.app.service.SessionAlertPlanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class SessionAlertPlannerTest {

    @Test
    fun computeMilestones_twentyMinuteQuotaProduces15_10_5Minutes() {
        val twentyMinMs = 20L * 60_000L
        val milestones = SessionAlertPlanner.computeMilestones(twentyMinMs)
        assertEquals(3, milestones.size)
        assertEquals(75, milestones[0].percent)
        assertEquals(15L * 60_000L, milestones[0].thresholdRemainingMs)
        assertEquals(50, milestones[1].percent)
        assertEquals(10L * 60_000L, milestones[1].thresholdRemainingMs)
        assertEquals(25, milestones[2].percent)
        assertEquals(5L * 60_000L, milestones[2].thresholdRemainingMs)
    }

    @Test
    fun computeMilestones_shortQuotaUnderFourMinutesProducesNoMilestones() {
        assertTrue(SessionAlertPlanner.computeMilestones(3L * 60_000L).isEmpty())
        assertTrue(SessionAlertPlanner.computeMilestones(3L * 60_000L + 59_000L).isEmpty())
        assertEquals(3, SessionAlertPlanner.computeMilestones(4L * 60_000L).size)
    }

    @Test
    fun milestones_fireOncePerDayPerTargetAndResetNextDay() {
        val planner = SessionAlertPlanner(openingCooldownMs = 50_000L, collisionGapMs = 30_000L)
        val day1 = LocalDate.of(2026, 12, 18)
        val day2 = LocalDate.of(2026, 12, 19)
        val limitMs = 20L * 60_000L
        val key = "instagram_reels"

        // Opening at 20 min remaining -> next milestone is 75% (15 min) in 5 min
        planner.primeMilestones(day1, key, limitMs, 20L * 60_000L)
        val first = planner.nextMilestone(day1, key, limitMs, 20L * 60_000L)
        assertNotNull(first)
        assertEquals(75, first!!.milestone.percent)
        assertEquals(5L * 60_000L, first.delayMs)

        // Reach 15 min remaining -> 75% milestone fires once
        val consumed75 = planner.consumeDueMilestone(day1, key, limitMs, 15L * 60_000L, nowElapsedMs = 300_000L)
        assertEquals(75, consumed75?.percent)
        assertTrue(planner.isMilestoneAnnounced(day1, key, 75))

        // Calling again at 15 min does NOT fire a second time
        assertNull(planner.consumeDueMilestone(day1, key, limitMs, 15L * 60_000L, nowElapsedMs = 400_000L))

        // Next milestone is 50% (10 min)
        val second = planner.nextMilestone(day1, key, limitMs, 15L * 60_000L)
        assertEquals(50, second?.milestone?.percent)

        // Next day resets ledger
        assertFalse(planner.isMilestoneAnnounced(day2, key, 75))
        val day2First = planner.nextMilestone(day2, key, limitMs, 20L * 60_000L)
        assertEquals(75, day2First?.milestone?.percent)
    }

    @Test
    fun milestones_primingSuppressesAlreadyPassedAndCollisionGuardPreventsSpam() {
        val planner = SessionAlertPlanner(openingCooldownMs = 50_000L, collisionGapMs = 30_000L)
        val day = LocalDate.of(2026, 12, 18)
        val limitMs = 20L * 60_000L
        val key = "tiktok"

        // Opening mid-quota with 12 min left -> 75% (15 min) is primed as already passed
        planner.primeMilestones(day, key, limitMs, 12L * 60_000L)
        assertTrue(planner.isMilestoneAnnounced(day, key, 75))
        assertFalse(planner.isMilestoneAnnounced(day, key, 50))

        // Opening toast shown at t = 10_000ms
        planner.recordOpeningShown(key, nowElapsedMs = 10_000L)

        // Milestone crossed only 10s after opening toast -> suppressed to avoid toast collision
        val suppressed = planner.consumeDueMilestone(day, key, limitMs, 10L * 60_000L, nowElapsedMs = 20_000L)
        assertNull(suppressed)
        assertTrue(planner.isMilestoneAnnounced(day, key, 50))

        // 25% milestone crossed well after cooldown -> fires normally
        val fired25 = planner.consumeDueMilestone(day, key, limitMs, 5L * 60_000L, nowElapsedMs = 120_000L)
        assertEquals(25, fired25?.percent)
    }

    @Test
    fun nearestDeadline_picksEarlierOfQuotaAndTodayRoutineAndIgnoresTomorrow() {
        val now = LocalDateTime.of(2026, 12, 18, 20, 0)
        val lockToday = LocalDateTime.of(2026, 12, 18, 20, 10)
        val lockTomorrow = LocalDateTime.of(2026, 12, 19, 8, 30)

        val msToday = SessionAlertPlanner.msUntilRoutineLockToday(now, lockToday)
        assertEquals(10L * 60_000L, msToday)
        assertNull(SessionAlertPlanner.msUntilRoutineLockToday(now, lockTomorrow))

        // Routine (10 min) is sooner than quota (30 min)
        val routineWins = SessionAlertPlanner.nearestDeadline(30L * 60_000L, msToday)
        assertEquals(SessionAlertPlanner.DeadlineKind.ROUTINE, routineWins?.kind)
        assertEquals(10L * 60_000L, routineWins?.remainingMs)

        // Quota (5 min) is sooner than routine (10 min)
        val quotaWins = SessionAlertPlanner.nearestDeadline(5L * 60_000L, msToday)
        assertEquals(SessionAlertPlanner.DeadlineKind.QUOTA, quotaWins?.kind)
        assertEquals(5L * 60_000L, quotaWins?.remainingMs)

        // Only quota or only routine
        assertEquals(
            SessionAlertPlanner.DeadlineKind.QUOTA,
            SessionAlertPlanner.nearestDeadline(5L * 60_000L, null)?.kind
        )
        assertEquals(
            SessionAlertPlanner.DeadlineKind.ROUTINE,
            SessionAlertPlanner.nearestDeadline(null, msToday)?.kind
        )
        assertNull(SessionAlertPlanner.nearestDeadline(null, null))
    }

    @Test
    fun preWarning_computesTMinusOneMinuteForQuotaAndRoutineAndDeduplicates() {
        val quotaDeadline = SessionAlertPlanner.Deadline(
            SessionAlertPlanner.DeadlineKind.QUOTA,
            remainingMs = 5L * 60_000L
        )
        val quotaPre = SessionAlertPlanner.computePreWarning(quotaDeadline)
        assertNotNull(quotaPre)
        assertEquals(SessionAlertPlanner.DeadlineKind.QUOTA, quotaPre!!.kind)
        assertEquals(4L * 60_000L, quotaPre.delayMs)

        val routineDeadline = SessionAlertPlanner.Deadline(
            SessionAlertPlanner.DeadlineKind.ROUTINE,
            remainingMs = 2L * 60_000L
        )
        val routinePre = SessionAlertPlanner.computePreWarning(routineDeadline)
        assertNotNull(routinePre)
        assertEquals(SessionAlertPlanner.DeadlineKind.ROUTINE, routinePre!!.kind)
        assertEquals(60_000L, routinePre.delayMs)

        // Less than 1 minute remaining -> no T-1 min warning scheduled
        val tooShort = SessionAlertPlanner.Deadline(
            SessionAlertPlanner.DeadlineKind.QUOTA,
            remainingMs = 45_000L
        )
        assertNull(SessionAlertPlanner.computePreWarning(tooShort))
        assertTrue(SessionAlertPlanner.isPreWarningDue(tooShort))

        // Dedup of same deadline
        val planner = SessionAlertPlanner()
        val key = "app:com.supercell.brawlstars"
        val deadlineEpoch = 1_700_000_000_000L
        assertTrue(planner.shouldFirePreWarning(key, SessionAlertPlanner.DeadlineKind.QUOTA, deadlineEpoch))
        planner.recordPreWarningFired(key, SessionAlertPlanner.DeadlineKind.QUOTA, deadlineEpoch, nowElapsedMs = 5_000L)
        assertFalse(planner.shouldFirePreWarning(key, SessionAlertPlanner.DeadlineKind.QUOTA, deadlineEpoch + 5_000L))
        // Different cause (routine) or different deadline fires normally
        assertTrue(planner.shouldFirePreWarning(key, SessionAlertPlanner.DeadlineKind.ROUTINE, deadlineEpoch))
        assertTrue(planner.shouldFirePreWarning(key, SessionAlertPlanner.DeadlineKind.QUOTA, deadlineEpoch + 600_000L))
    }

    @Test
    fun openingCooldown_preventsSpamWithinWindowAndAllowsAfter() {
        val planner = SessionAlertPlanner(openingCooldownMs = 50_000L)
        val key = "youtube_shorts"

        assertTrue(planner.canAnnounceOpening(key, nowElapsedMs = 10_000L))
        planner.recordOpeningShown(key, nowElapsedMs = 10_000L)

        assertFalse(planner.canAnnounceOpening(key, nowElapsedMs = 30_000L))
        assertFalse(planner.canAnnounceOpening(key, nowElapsedMs = 59_999L))
        assertTrue(planner.canAnnounceOpening(key, nowElapsedMs = 60_000L))

        // Independent per target
        assertTrue(planner.canAnnounceOpening("tiktok", nowElapsedMs = 20_000L))
    }
}
