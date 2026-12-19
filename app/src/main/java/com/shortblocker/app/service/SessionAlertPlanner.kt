package com.shortblocker.app.service

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Pure Kotlin logic (no Android dependency) behind the session mini notifications:
 * - opening announcement (nearest deadline between remaining quota and next routine lock today),
 * - 75 / 50 / 25 % remaining quota milestones for scroll feeds, announced once per day and target,
 * - T-1 min warning before the quota runs out or a blocking routine starts,
 * - anti-spam cooldowns and collision guards.
 *
 * The accessibility service owns the Handler and the Toast rendering; this class only decides
 * what to show and when, which keeps every rule testable with plain JUnit.
 */
class SessionAlertPlanner(
    private val openingCooldownMs: Long = DEFAULT_OPENING_COOLDOWN_MS,
    private val collisionGapMs: Long = DEFAULT_COLLISION_GAP_MS
) {

    enum class DeadlineKind {
        QUOTA,
        ROUTINE
    }

    data class Deadline(
        val kind: DeadlineKind,
        val remainingMs: Long
    )

    data class Milestone(
        val percent: Int,
        val thresholdRemainingMs: Long
    )

    data class ScheduledMilestone(
        val milestone: Milestone,
        val delayMs: Long
    )

    data class PreWarning(
        val kind: DeadlineKind,
        val delayMs: Long,
        val deadlineRemainingMs: Long
    )

    private val lastToastElapsedByTarget = HashMap<String, Long>()
    private val lastOpeningElapsedByTarget = HashMap<String, Long>()
    private val announcedMilestones = HashMap<String, MutableSet<Int>>()
    private val firedPreWarnings = HashMap<String, Pair<DeadlineKind, Long>>()
    private var ledgerDate: LocalDate? = null

    /** True when no opening announcement was shown for [targetKey] within the cooldown window. */
    @Synchronized
    fun canAnnounceOpening(targetKey: String, nowElapsedMs: Long): Boolean {
        val last = lastOpeningElapsedByTarget[targetKey] ?: return true
        val elapsed = nowElapsedMs - last
        return elapsed < 0L || elapsed >= openingCooldownMs
    }

    @Synchronized
    fun recordOpeningShown(targetKey: String, nowElapsedMs: Long) {
        lastOpeningElapsedByTarget[targetKey] = nowElapsedMs
        lastToastElapsedByTarget[targetKey] = nowElapsedMs
    }

    @Synchronized
    fun recordToastShown(targetKey: String, nowElapsedMs: Long) {
        lastToastElapsedByTarget[targetKey] = nowElapsedMs
    }

    @Synchronized
    fun isCollidingWithRecentToast(targetKey: String, nowElapsedMs: Long): Boolean {
        val last = lastToastElapsedByTarget[targetKey] ?: return false
        val elapsed = nowElapsedMs - last
        return elapsed in 0L until collisionGapMs
    }

    /**
     * Marks as already announced every milestone crossed before the session starts: the opening
     * announcement already states the remaining time, so they must not pop up afterwards.
     */
    @Synchronized
    fun primeMilestones(date: LocalDate, targetKey: String, limitMs: Long, remainingMs: Long) {
        val announced = announcedFor(date, targetKey)
        for (milestone in computeMilestones(limitMs)) {
            if (remainingMs <= milestone.thresholdRemainingMs) {
                announced.add(milestone.percent)
            }
        }
    }

    /** Next milestone still to announce today, with the delay until it is crossed. */
    @Synchronized
    fun nextMilestone(
        date: LocalDate,
        targetKey: String,
        limitMs: Long,
        remainingMs: Long
    ): ScheduledMilestone? {
        if (remainingMs <= 0L) return null
        val announced = announcedFor(date, targetKey)
        val next = computeMilestones(limitMs)
            .filter { it.percent !in announced }
            .filter { it.thresholdRemainingMs < remainingMs + DUE_TOLERANCE_MS }
            .maxByOrNull { it.thresholdRemainingMs }
            ?: return null
        return ScheduledMilestone(next, (remainingMs - next.thresholdRemainingMs).coerceAtLeast(0L))
    }

    /**
     * Called when a milestone timer fires. Returns the milestone to display, or null when nothing
     * is due, when it was already announced today, or when it would collide with a toast that was
     * just shown (in that case it is consumed silently).
     */
    @Synchronized
    fun consumeDueMilestone(
        date: LocalDate,
        targetKey: String,
        limitMs: Long,
        remainingMs: Long,
        nowElapsedMs: Long
    ): Milestone? {
        val announced = announcedFor(date, targetKey)
        val due = computeMilestones(limitMs)
            .filter { it.percent !in announced && remainingMs <= it.thresholdRemainingMs + DUE_TOLERANCE_MS }
        if (due.isEmpty()) return null
        for (milestone in due) {
            announced.add(milestone.percent)
        }
        if (remainingMs <= 0L) return null
        if (isCollidingWithRecentToast(targetKey, nowElapsedMs)) return null
        // Several milestones crossed at once: only the most urgent one is worth showing.
        return due.minByOrNull { it.thresholdRemainingMs }
    }

    @Synchronized
    fun isMilestoneAnnounced(date: LocalDate, targetKey: String, percent: Int): Boolean =
        percent in announcedFor(date, targetKey)

    /** True if this warning (same cause and same deadline) was not displayed yet. */
    @Synchronized
    fun shouldFirePreWarning(targetKey: String, kind: DeadlineKind, deadlineEpochMs: Long): Boolean {
        val previous = firedPreWarnings[targetKey] ?: return true
        return previous.first != kind ||
            kotlin.math.abs(previous.second - deadlineEpochMs) > PRE_WARNING_DEDUP_WINDOW_MS
    }

    @Synchronized
    fun recordPreWarningFired(
        targetKey: String,
        kind: DeadlineKind,
        deadlineEpochMs: Long,
        nowElapsedMs: Long
    ) {
        firedPreWarnings[targetKey] = kind to deadlineEpochMs
        lastToastElapsedByTarget[targetKey] = nowElapsedMs
    }

    @Synchronized
    fun reset() {
        lastToastElapsedByTarget.clear()
        lastOpeningElapsedByTarget.clear()
        announcedMilestones.clear()
        firedPreWarnings.clear()
        ledgerDate = null
    }

    private fun announcedFor(date: LocalDate, targetKey: String): MutableSet<Int> {
        if (ledgerDate != date) {
            announcedMilestones.clear()
            ledgerDate = date
        }
        return announcedMilestones.getOrPut(targetKey) { HashSet() }
    }

    companion object {
        const val DEFAULT_OPENING_COOLDOWN_MS = 50_000L
        const val DEFAULT_COLLISION_GAP_MS = 30_000L
        const val PRE_WARNING_LEAD_MS = 60_000L
        const val MIN_LIMIT_FOR_MILESTONES_MS = 4L * 60_000L
        const val DUE_TOLERANCE_MS = 1_500L
        private const val PRE_WARNING_DEDUP_WINDOW_MS = 90_000L

        val MILESTONE_PERCENTS: List<Int> = listOf(75, 50, 25)

        /**
         * 75 / 50 / 25 % of the daily limit, expressed as remaining time thresholds.
         * Empty for very short quotas (under 4 minutes) to avoid toast spam.
         */
        fun computeMilestones(limitMs: Long): List<Milestone> {
            if (limitMs < MIN_LIMIT_FOR_MILESTONES_MS) return emptyList()
            return MILESTONE_PERCENTS.map { percent ->
                val thresholdMs = (limitMs * percent / 100L) / 1_000L * 1_000L
                Milestone(percent, thresholdMs)
            }
        }

        /**
         * Delay until the next routine lock if it happens later today (before midnight),
         * otherwise null.
         */
        fun msUntilRoutineLockToday(nowDateTime: LocalDateTime, nextLock: LocalDateTime?): Long? {
            if (nextLock == null || !nextLock.isAfter(nowDateTime)) return null
            if (nextLock.toLocalDate() != nowDateTime.toLocalDate()) return null
            return ChronoUnit.MILLIS.between(nowDateTime, nextLock).coerceAtLeast(1L)
        }

        /** Nearest deadline between the remaining quota and the next routine lock. */
        fun nearestDeadline(remainingQuotaMs: Long?, msUntilRoutineLock: Long?): Deadline? {
            val quota = remainingQuotaMs?.takeIf { it > 0L }
            val routine = msUntilRoutineLock?.takeIf { it > 0L }
            return when {
                quota == null && routine == null -> null
                routine == null -> Deadline(DeadlineKind.QUOTA, quota!!)
                quota == null -> Deadline(DeadlineKind.ROUTINE, routine)
                routine < quota -> Deadline(DeadlineKind.ROUTINE, routine)
                else -> Deadline(DeadlineKind.QUOTA, quota)
            }
        }

        /**
         * Schedules a warning 1 minute before [deadline]. Returns null when the deadline is
         * already less than (or exactly) one minute away.
         */
        fun computePreWarning(deadline: Deadline?): PreWarning? {
            if (deadline == null) return null
            val delayMs = deadline.remainingMs - PRE_WARNING_LEAD_MS
            if (delayMs < 0L) return null
            return PreWarning(deadline.kind, delayMs, deadline.remainingMs)
        }

        /** True when a fired pre-warning timer is really within the last minute of [deadline]. */
        fun isPreWarningDue(deadline: Deadline?): Boolean {
            if (deadline == null) return false
            return deadline.remainingMs > 0L &&
                deadline.remainingMs <= PRE_WARNING_LEAD_MS + DUE_TOLERANCE_MS
        }
    }
}
