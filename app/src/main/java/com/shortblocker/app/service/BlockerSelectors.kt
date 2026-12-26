package com.shortblocker.app.service

import android.view.accessibility.AccessibilityEvent
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.DailyLimitSchedule
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.Routine
import java.util.Locale

data class ServiceSubscriptionSpec(
    val packageNames: Array<String>,
    val eventTypes: Int,
    val subscribedTargets: Set<BlockTarget>,
    val hasAnyActiveProtection: Boolean
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ServiceSubscriptionSpec) return false
        return packageNames.contentEquals(other.packageNames) &&
            eventTypes == other.eventTypes &&
            subscribedTargets == other.subscribedTargets &&
            hasAnyActiveProtection == other.hasAnyActiveProtection
    }

    override fun hashCode(): Int {
        var result = packageNames.contentHashCode()
        result = 31 * result + eventTypes
        result = 31 * result + subscribedTargets.hashCode()
        result = 31 * result + hasAnyActiveProtection.hashCode()
        return result
    }
}

/**
 * Centralized UI selectors, package identifiers, and pure matching helpers.
 */
object BlockerSelectors {

    const val PACKAGE_INSTAGRAM = "com.instagram.android"
    const val PACKAGE_YOUTUBE = "com.google.android.youtube"
    const val PACKAGE_TIKTOK_MUSICAL = "com.zhiliaoapp.musically"
    const val PACKAGE_TIKTOK_TRILL = "com.ss.android.ugc.trill"
    const val PACKAGE_TIKTOK_GO = "com.zhiliaoapp.musically.go"
    val TIKTOK_PACKAGES: Set<String> = setOf(
        PACKAGE_TIKTOK_MUSICAL,
        PACKAGE_TIKTOK_TRILL,
        PACKAGE_TIKTOK_GO
    )
    const val PACKAGE_BRAWL_STARS = "com.supercell.brawlstars"
    const val PACKAGE_CLASH_OF_CLANS = "com.supercell.clashofclans"
    const val PACKAGE_CLASH_ROYALE = "com.supercell.clashroyale"

    /**
     * Non-existent sentinel package used when all switches are disabled.
     * Passing `null` or an empty array to `AccessibilityServiceInfo.packageNames`
     * causes Android's `AbstractAccessibilityServiceConnection` (`mPackageNames.isEmpty()`)
     * to listen to ALL packages on the device. Using a sentinel keeps system filtering strict.
     */
    const val IDLE_SENTINEL_PACKAGE = "com.shortblocker.app.idle"

    const val REDIRECT_COOLDOWN_MS = 550L
    const val SCROLL_DEBOUNCE_MS = 700L

    /**
     * Root container IDs present exclusively inside Instagram's vertical Reels player.
     * Kept minimal (root containers only) to minimize Binder IPC lookups per event.
     * Deliberately excludes `reels_tray` (the Stories bar on the Home feed).
     */
    val INSTAGRAM_REELS_VIEW_IDS = arrayOf(
        "$PACKAGE_INSTAGRAM:id/clips_viewer_view_pager",
        "$PACKAGE_INSTAGRAM:id/clips_viewer_view_pager2",
        "$PACKAGE_INSTAGRAM:id/clips_video_container",
        "$PACKAGE_INSTAGRAM:id/clips_swipe_refresh_container"
    )

    val INSTAGRAM_REELS_SCROLL_VIEW_IDS = setOf(
        "$PACKAGE_INSTAGRAM:id/clips_viewer_view_pager",
        "$PACKAGE_INSTAGRAM:id/clips_viewer_view_pager2",
        "$PACKAGE_INSTAGRAM:id/clips_video_container"
    )

    const val INSTAGRAM_REELS_TAB_ID = "$PACKAGE_INSTAGRAM:id/clips_tab"
    const val INSTAGRAM_TAB_BAR_ID = "$PACKAGE_INSTAGRAM:id/tab_bar"

    val INSTAGRAM_HOME_TAB_IDS = arrayOf(
        "$PACKAGE_INSTAGRAM:id/feed_tab"
    )

    val INSTAGRAM_HOME_DESCRIPTIONS = setOf(
        "home",
        "accueil",
        "startseite",
        "inicio",
        "página inicial"
    )

    private val INSTAGRAM_EXTERNAL_LINK_KEYWORDS = arrayOf(
        "urlhandler",
        "deeplink",
        "shorturl",
        "clipsviewer"
    )

    /**
     * Root container IDs present exclusively inside YouTube's vertical Shorts player.
     */
    val YOUTUBE_SHORTS_VIEW_IDS = arrayOf(
        "$PACKAGE_YOUTUBE:id/reel_watch_player",
        "$PACKAGE_YOUTUBE:id/reel_recycler",
        "$PACKAGE_YOUTUBE:id/reel_player_page_container",
        "$PACKAGE_YOUTUBE:id/shorts_player_view_container"
    )

    val YOUTUBE_SHORTS_SCROLL_VIEW_IDS = setOf(
        "$PACKAGE_YOUTUBE:id/reel_recycler",
        "$PACKAGE_YOUTUBE:id/reel_watch_player",
        "$PACKAGE_YOUTUBE:id/reel_player_page_container"
    )

    /**
     * Player container IDs used by YouTube's standard (long-form) video watch player.
     */
    val YOUTUBE_WATCH_PLAYER_VIEW_IDS = arrayOf(
        "$PACKAGE_YOUTUBE:id/watch_player",
        "$PACKAGE_YOUTUBE:id/player_view",
        "$PACKAGE_YOUTUBE:id/watch_mdx_layout",
        "$PACKAGE_YOUTUBE:id/html5_video_player_view"
    )

    /**
     * Watch-page panel/control IDs visible during active standard video playback.
     */
    val YOUTUBE_WATCH_PANEL_VIEW_IDS = arrayOf(
        "$PACKAGE_YOUTUBE:id/watch_list",
        "$PACKAGE_YOUTUBE:id/watch_while_time_bar_view",
        "$PACKAGE_YOUTUBE:id/watch_metadata_panel",
        "$PACKAGE_YOUTUBE:id/player_control_play_pause_replay_button",
        "$PACKAGE_YOUTUBE:id/watch_player_overlay_container",
        "$PACKAGE_YOUTUBE:id/time_bar_current_time"
    )

    /**
     * Miniplayer container/control IDs visible when a YouTube video is minimized at the bottom.
     */
    val YOUTUBE_MINIPLAYER_VIEW_IDS = arrayOf(
        "$PACKAGE_YOUTUBE:id/miniplayer",
        "$PACKAGE_YOUTUBE:id/floaty_bar_controls_view",
        "$PACKAGE_YOUTUBE:id/modern_miniplayer_close",
        "$PACKAGE_YOUTUBE:id/modern_miniplayer_expand",
        "$PACKAGE_YOUTUBE:id/miniplayer_bar"
    )

    /**
     * Inline muted autoplay preview containers shown inside Home, Subscriptions, or Search feeds.
     */
    val YOUTUBE_INLINE_PREVIEW_VIEW_IDS = arrayOf(
        "$PACKAGE_YOUTUBE:id/inline_player_container",
        "$PACKAGE_YOUTUBE:id/inline_muted_controls",
        "$PACKAGE_YOUTUBE:id/inline_player_overlay",
        "$PACKAGE_YOUTUBE:id/inline_autoplay_controls"
    )

    val TIKTOK_SCROLL_VIEW_ID_KEYWORDS = setOf(
        "viewpager",
        "view_pager",
        "feed_pager",
        "vertical_view_pager",
        "pager"
    )

    private val TIKTOK_EXCLUDED_SCROLL_KEYWORDS = arrayOf(
        "comment",
        "reply",
        "chat",
        "search"
    )

    const val YOUTUBE_PIVOT_BAR_ID = "$PACKAGE_YOUTUBE:id/pivot_bar"

    val YOUTUBE_SHORTS_DESCRIPTIONS = setOf("shorts")

    val YOUTUBE_HOME_DESCRIPTIONS = setOf(
        "home",
        "accueil",
        "start",
        "inicio",
        "início",
        "principal"
    )

    fun isTikTokPackage(packageName: String?): Boolean =
        packageName != null && packageName in TIKTOK_PACKAGES

    fun isGamePackage(packageName: String?): Boolean =
        packageName == PACKAGE_BRAWL_STARS ||
            packageName == PACKAGE_CLASH_OF_CLANS ||
            packageName == PACKAGE_CLASH_ROYALE

    /**
     * Resolves a package name to a single unambiguous [BlockTarget].
     * Returns `null` for [PACKAGE_YOUTUBE] because it hosts both [BlockTarget.YoutubeShorts]
     * and [BlockTarget.YoutubeVideos], which require UI hierarchy inspection to disambiguate.
     */
    fun resolveSinglePackageTarget(
        packageName: String?,
        selectedAppPackages: Set<String> = emptySet()
    ): BlockTarget? {
        if (packageName.isNullOrBlank()) return null
        return when {
            packageName == PACKAGE_INSTAGRAM -> BlockTarget.InstagramReels
            packageName == PACKAGE_YOUTUBE -> null
            isTikTokPackage(packageName) -> BlockTarget.TikTok
            packageName in selectedAppPackages -> BlockTarget.forAppPackage(packageName)
            else -> null
        }
    }

    fun doesPackageMatchTarget(packageName: String?, target: BlockTarget): Boolean =
        packageName != null && packageName in target.packageNames

    /**
     * Legacy single-package mapping. For [PACKAGE_YOUTUBE], callers that distinguish Shorts
     * from long videos should use [resolveSinglePackageTarget] plus UI inspection.
     */
    fun targetForPackage(
        packageName: String?,
        selectedAppPackages: Set<String> = emptySet()
    ): BlockTarget? {
        resolveSinglePackageTarget(packageName, selectedAppPackages)?.let { return it }
        return when {
            packageName == PACKAGE_YOUTUBE -> BlockTarget.YoutubeShorts
            isGamePackage(packageName) -> BlockTarget.forAppPackage(packageName)
            else -> null
        }
    }

    /**
     * Returns true when a YouTube watch player node lies in the upper half of the root window
     * (`playerTop < rootHeight / 2`) with width >= 50% and height >= 15% of root bounds.
     * A minimized miniplayer sits in the lower half (`playerTop >= rootHeight / 2`) with `pivot_bar` visible.
     */
    fun isExpandedWatchPlayerBounds(
        playerLeft: Int,
        playerTop: Int,
        playerRight: Int,
        playerBottom: Int,
        rootWidth: Int,
        rootHeight: Int
    ): Boolean {
        if (rootWidth <= 0 || rootHeight <= 0) return false
        if (playerRight <= 0 || playerBottom <= 0) return false
        if (playerLeft >= rootWidth || playerTop >= rootHeight) return false
        val playerWidth = (playerRight - playerLeft).toLong()
        val playerHeight = (playerBottom - playerTop).toLong()
        if (playerWidth <= 0L || playerHeight <= 0L) return false
        if (playerTop >= rootHeight / 2) return false
        return playerWidth * 100L >= rootWidth.toLong() * 50L &&
            playerHeight * 100L >= rootHeight.toLong() * 15L
    }

    /**
     * Pure predicate determining whether YouTube is displaying an expanded standard (long-form) video.
     * Never triggers on Shorts, minimized miniplayers, inline muted feed previews, or pivot-bar feeds.
     */
    fun isYoutubeLongVideoState(
        isShortsActive: Boolean,
        hasMiniplayerVisible: Boolean,
        hasInlinePreviewOnly: Boolean,
        hasWatchPlayerVisible: Boolean,
        hasWatchPanelVisible: Boolean,
        isPivotBarVisible: Boolean,
        isPlayerInUpperScreenWithWatchSize: Boolean
    ): Boolean {
        if (isShortsActive) return false
        if (hasMiniplayerVisible) return false
        if (hasInlinePreviewOnly) return false
        if (!hasWatchPlayerVisible) return false
        return if (isPivotBarVisible) {
            isPlayerInUpperScreenWithWatchSize && hasWatchPanelVisible
        } else {
            isPlayerInUpperScreenWithWatchSize || hasWatchPanelVisible
        }
    }

    fun isVideoFeedScrollEvent(
        target: BlockTarget,
        sourceViewId: String?,
        eventClassName: CharSequence?
    ): Boolean {
        if (!target.supportsScrolls) return false
        return when (target) {
            BlockTarget.InstagramReels -> if (sourceViewId != null) {
                sourceViewId in INSTAGRAM_REELS_SCROLL_VIEW_IDS
            } else {
                isVerticalPagerClassName(eventClassName)
            }

            BlockTarget.YoutubeShorts -> if (sourceViewId != null) {
                sourceViewId in YOUTUBE_SHORTS_SCROLL_VIEW_IDS
            } else {
                isVerticalPagerClassName(eventClassName)
            }

            BlockTarget.TikTok -> {
                val normalizedId = sourceViewId?.lowercase(Locale.ROOT)
                if (normalizedId != null &&
                    TIKTOK_EXCLUDED_SCROLL_KEYWORDS.any { normalizedId.contains(it) }
                ) {
                    return false
                }
                val idMatches = normalizedId != null &&
                    TIKTOK_SCROLL_VIEW_ID_KEYWORDS.any { normalizedId.contains(it) }
                idMatches || isVerticalPagerClassName(eventClassName)
            }

            BlockTarget.YoutubeVideos,
            is BlockTarget.GenericApp -> false
        }
    }

    private fun isVerticalPagerClassName(eventClassName: CharSequence?): Boolean {
        if (eventClassName.isNullOrEmpty()) return false
        val normalized = eventClassName.toString().lowercase(Locale.ROOT)
        return normalized.contains("viewpager") &&
            !normalized.contains("horizontal") &&
            !normalized.contains("tab")
    }

    /**
     * Builds the exact array of packages the `AccessibilityService` should subscribe to.
     * Never returns `null` or an empty array so Android never falls back to wildcard monitoring.
     */
    fun buildActivePackageNames(
        instagramEnabled: Boolean = true,
        youtubeEnabled: Boolean = true,
        tiktokEnabled: Boolean = true,
        customAppPackages: Collection<String> = emptyList()
    ): Array<String> {
        val active = ArrayList<String>(5 + customAppPackages.size)
        val seen = HashSet<String>(5 + customAppPackages.size)
        fun addIfNew(pkg: String) {
            if (seen.add(pkg)) active.add(pkg)
        }
        if (instagramEnabled) addIfNew(PACKAGE_INSTAGRAM)
        if (youtubeEnabled) addIfNew(PACKAGE_YOUTUBE)
        if (tiktokEnabled) {
            for (pkg in TIKTOK_PACKAGES) {
                addIfNew(pkg)
            }
        }
        for (rawPkg in customAppPackages) {
            val clean = rawPkg.trim()
            if (BlockTarget.isValidPackageName(clean) && !BlockTarget.isExcludedPackage(clean)) {
                addIfNew(clean)
            }
        }
        return if (active.isEmpty()) {
            arrayOf(IDLE_SENTINEL_PACKAGE)
        } else {
            active.toTypedArray()
        }
    }

    /**
     * Computes minimal `AccessibilityEvent` mask required for the active toggles:
     * - `0` when all targets are disabled,
     * - `TYPE_WINDOW_STATE_CHANGED` only when solely TikTok or custom apps are active,
     * - `TYPE_WINDOW_STATE_CHANGED | TYPE_WINDOW_CONTENT_CHANGED` when Reels, Shorts, or YouTube videos are active,
     * - adds `TYPE_VIEW_SCROLLED` when scroll tracking is active on at least one short-video app
     *   (never for `YoutubeVideos` alone or generic apps).
     */
    fun buildActiveEventTypes(
        instagramReels: Boolean,
        youtubeShorts: Boolean,
        youtubeVideos: Boolean = false,
        tiktok: Boolean = false,
        anyCustomAppEnabled: Boolean = false,
        trackScrolls: Boolean = false
    ): Int {
        var mask = when {
            instagramReels || youtubeShorts || youtubeVideos ->
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED

            tiktok || anyCustomAppEnabled -> AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            else -> 0
        }
        if (trackScrolls && (instagramReels || youtubeShorts || tiktok)) {
            mask = mask or AccessibilityEvent.TYPE_VIEW_SCROLLED
        }
        return mask
    }

    /**
     * Resolves exact package and event subscriptions from current user configuration.
     * When [passiveStatsTracking] is false, targets with no manual block, no enabled routine,
     * no daily quota, and no active Pomodoro are unsubscribed completely for strict battery standby.
     */
    fun resolveServiceSubscription(
        selectedAppPackages: Collection<String>,
        manualStates: Map<BlockTarget, Boolean>,
        routines: List<Routine>,
        limitSchedules: Map<BlockTarget, DailyLimitSchedule>,
        pomodoroActive: Boolean,
        passiveStatsTracking: Boolean
    ): ServiceSubscriptionSpec {
        val activeRoutineTargets = HashSet<BlockTarget>()
        for (routine in routines) {
            if (routine.enabled && routine.isValid()) {
                activeRoutineTargets.addAll(routine.targets)
            }
        }

        fun isManualOn(target: BlockTarget): Boolean =
            manualStates[target] ?: target.defaultManualBlocked

        fun isFunctionallyActive(target: BlockTarget): Boolean =
            pomodoroActive ||
                isManualOn(target) ||
                target in activeRoutineTargets ||
                (limitSchedules[target]?.hasAnyLimit == true)

        val selectedAppTargets = selectedAppPackages.mapNotNull { BlockTarget.forAppPackage(it) }
        val allConfiguredTargets = BlockTarget.builtInSpecialTargets + selectedAppTargets
        val hasAnyActiveProtection = pomodoroActive ||
            allConfiguredTargets.any { target ->
                isManualOn(target) ||
                    target in activeRoutineTargets ||
                    (limitSchedules[target]?.hasAnyLimit == true)
            }

        val instaSub = passiveStatsTracking || isFunctionallyActive(BlockTarget.InstagramReels)
        val ytShortsSub = passiveStatsTracking || isFunctionallyActive(BlockTarget.YoutubeShorts)
        val ytVideosSub = passiveStatsTracking || isFunctionallyActive(BlockTarget.YoutubeVideos)
        val tiktokSub = passiveStatsTracking || isFunctionallyActive(BlockTarget.TikTok)

        val subscribedCustomPackages = ArrayList<String>()
        val subscribedTargets = LinkedHashSet<BlockTarget>()
        if (instaSub) subscribedTargets.add(BlockTarget.InstagramReels)
        if (ytShortsSub) subscribedTargets.add(BlockTarget.YoutubeShorts)
        if (ytVideosSub) subscribedTargets.add(BlockTarget.YoutubeVideos)
        if (tiktokSub) subscribedTargets.add(BlockTarget.TikTok)

        for (appTarget in selectedAppTargets) {
            if (passiveStatsTracking || isFunctionallyActive(appTarget)) {
                subscribedCustomPackages.add(appTarget.packageName)
                subscribedTargets.add(appTarget)
            }
        }

        val trackScrolls = !pomodoroActive && (
            (instaSub && !isManualOn(BlockTarget.InstagramReels)) ||
                (ytShortsSub && !isManualOn(BlockTarget.YoutubeShorts)) ||
                (tiktokSub && !isManualOn(BlockTarget.TikTok))
            )

        val packageNames = buildActivePackageNames(
            instagramEnabled = instaSub,
            youtubeEnabled = ytShortsSub || ytVideosSub,
            tiktokEnabled = tiktokSub,
            customAppPackages = subscribedCustomPackages
        )
        val eventTypes = buildActiveEventTypes(
            instagramReels = instaSub,
            youtubeShorts = ytShortsSub,
            youtubeVideos = ytVideosSub,
            tiktok = tiktokSub,
            anyCustomAppEnabled = subscribedCustomPackages.isNotEmpty(),
            trackScrolls = trackScrolls
        )

        return ServiceSubscriptionSpec(
            packageNames = packageNames,
            eventTypes = eventTypes,
            subscribedTargets = subscribedTargets,
            hasAnyActiveProtection = hasAnyActiveProtection
        )
    }

    /**
     * Keys written periodically during active sessions or app-picker caching that must NOT
     * trigger full service preference/filter re-syncs.
     */
    fun shouldIgnorePreferenceKey(key: String?): Boolean {
        if (key == null) return false
        return key.startsWith(DailyQuotaPreferences.PREFIX_CONSUMED_SECONDS) ||
            key.startsWith(BlockerPreferences.PREFIX_APP_LABEL)
    }

    fun hasWatchdogGraceExpired(
        graceStartedElapsedMs: Long,
        nowElapsedMs: Long,
        graceDurationMs: Long
    ): Boolean {
        if (graceStartedElapsedMs <= 0L) return false
        return (nowElapsedMs - graceStartedElapsedMs) >= graceDurationMs
    }

    /**
     * Caps the effective session flush timestamp at the earliest active grace marker so ghost
     * time spent in `com.android.systemui`, `rootInActiveWindow == null`, or transient non-target
     * states is never credited if the session ends during the grace window.
     */
    fun resolveEffectiveSessionEndElapsedMs(
        nowElapsedMs: Long,
        inactiveSinceElapsedMs: Long,
        systemUiOrNullSinceElapsedMs: Long
    ): Long {
        var effective = nowElapsedMs
        if (inactiveSinceElapsedMs in 1L until effective) {
            effective = inactiveSinceElapsedMs
        }
        if (systemUiOrNullSinceElapsedMs in 1L until effective) {
            effective = systemUiOrNullSinceElapsedMs
        }
        return effective
    }

    /**
     * Matches localized tab descriptions such as "Home, Tab 1 of 5" or "Accueil, onglet 1 sur 5"
     * while ignoring unrelated video titles such as "Home Alone" or "Shorts compilation".
     */
    fun matchesTabLabel(raw: CharSequence?, targets: Set<String>): Boolean {
        if (raw.isNullOrEmpty()) return false
        val text = raw.toString().trim().lowercase(Locale.ROOT)
        if (text.isEmpty()) return false
        var cutIndex = text.length
        for (i in text.indices) {
            val ch = text[i]
            if (ch == ',' || ch == '\u00B7' || ch == ':' || ch == '\n') {
                cutIndex = i
                break
            }
        }
        val primarySegment = text.substring(0, cutIndex).trim()
        return primarySegment in targets
    }

    fun isExternalLinkActivity(className: CharSequence?): Boolean {
        if (className.isNullOrEmpty()) return false
        val normalized = className.toString().lowercase(Locale.ROOT)
        return INSTAGRAM_EXTERNAL_LINK_KEYWORDS.any { normalized.contains(it) }
    }

    fun isInCooldown(
        nowElapsedMs: Long,
        lastRedirectElapsedMs: Long,
        cooldownMs: Long = REDIRECT_COOLDOWN_MS
    ): Boolean {
        if (lastRedirectElapsedMs <= 0L) return false
        val elapsed = nowElapsedMs - lastRedirectElapsedMs
        return elapsed in 0L until cooldownMs
    }
}
