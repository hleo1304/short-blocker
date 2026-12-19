package com.shortblocker.app.data

/**
 * Result of a grouped "enable all / disable all" action.
 *
 * @property changes manual toggle values to persist (only targets whose manual state changes).
 * @property lockedSkipped targets left untouched because a forced lock (Pomodoro, routine or
 * exhausted quota) is active: a grouped disable never bypasses them.
 */
data class BulkTogglePlan(
    val enable: Boolean,
    val changes: Map<BlockTarget, Boolean>,
    val lockedSkipped: List<BlockTarget>
)

/**
 * Pure logic (no Android dependency) of the grouped toggle shown on top of the blocker tab.
 */
object BulkToggleEngine {

    private val FORCED_LOCK_KINDS: Set<TargetCardStatusKind> = setOf(
        TargetCardStatusKind.LOCKED_POMODORO,
        TargetCardStatusKind.LOCKED_ROUTINE,
        TargetCardStatusKind.LOCKED_QUOTA
    )

    fun isForcedLock(kind: TargetCardStatusKind?): Boolean = kind != null && kind in FORCED_LOCK_KINDS

    /** Active targets included in the grouped action (every active target by default). */
    fun resolveIncludedTargets(
        activeTargets: List<BlockTarget>,
        excludedKeys: Set<String>
    ): List<BlockTarget> = activeTargets.filter { it.key !in excludedKeys }

    /**
     * True when the control should offer "enable all": at least one included target is
     * currently not blocking (switch unchecked). Otherwise it offers "disable all".
     */
    fun shouldOfferEnableAll(
        includedTargets: List<BlockTarget>,
        statusKinds: Map<BlockTarget, TargetCardStatusKind>,
        manualStates: Map<BlockTarget, Boolean>
    ): Boolean = includedTargets.any { target ->
        val kind = statusKinds[target]
        val checked = isForcedLock(kind) ||
            kind == TargetCardStatusKind.MANUAL_ON ||
            (kind == null && (manualStates[target] ?: target.defaultManualBlocked))
        !checked
    }

    fun plan(
        enable: Boolean,
        includedTargets: List<BlockTarget>,
        manualStates: Map<BlockTarget, Boolean>,
        statusKinds: Map<BlockTarget, TargetCardStatusKind>
    ): BulkTogglePlan {
        val changes = LinkedHashMap<BlockTarget, Boolean>()
        val lockedSkipped = ArrayList<BlockTarget>()
        for (target in includedTargets) {
            if (!enable && isForcedLock(statusKinds[target])) {
                lockedSkipped.add(target)
                continue
            }
            val current = manualStates[target] ?: target.defaultManualBlocked
            if (current != enable) {
                changes[target] = enable
            }
        }
        return BulkTogglePlan(enable = enable, changes = changes, lockedSkipped = lockedSkipped)
    }
}
