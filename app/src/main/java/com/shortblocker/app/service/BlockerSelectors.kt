package com.shortblocker.app.service

import android.view.accessibility.AccessibilityEvent
import com.shortblocker.app.data.BlockTarget
import java.util.Locale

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

    fun targetForPackage(packageName: String?): BlockTarget? = when {
        packageName == PACKAGE_INSTAGRAM -> BlockTarget.INSTAGRAM_REELS
        packageName == PACKAGE_YOUTUBE -> BlockTarget.YOUTUBE_SHORTS
        isTikTokPackage(packageName) -> BlockTarget.TIKTOK
        packageName == PACKAGE_BRAWL_STARS -> BlockTarget.BRAWL_STARS
        packageName == PACKAGE_CLASH_OF_CLANS -> BlockTarget.CLASH_OF_CLANS
        packageName == PACKAGE_CLASH_ROYALE -> BlockTarget.CLASH_ROYALE
        else -> null
    }

    fun isVideoFeedScrollEvent(
        target: BlockTarget,
        sourceViewId: String?,
        eventClassName: CharSequence?
    ): Boolean {
        if (!target.isShortVideo) return false
        return when (target) {
            BlockTarget.INSTAGRAM_REELS -> if (sourceViewId != null) {
                sourceViewId in INSTAGRAM_REELS_SCROLL_VIEW_IDS
            } else {
                isVerticalPagerClassName(eventClassName)
            }

            BlockTarget.YOUTUBE_SHORTS -> if (sourceViewId != null) {
                sourceViewId in YOUTUBE_SHORTS_SCROLL_VIEW_IDS
            } else {
                isVerticalPagerClassName(eventClassName)
            }

            BlockTarget.TIKTOK -> {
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

            BlockTarget.BRAWL_STARS,
            BlockTarget.CLASH_OF_CLANS,
            BlockTarget.CLASH_ROYALE -> false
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
        instagramReels: Boolean,
        youtubeShorts: Boolean,
        tiktok: Boolean = false,
        brawlStars: Boolean,
        clashOfClans: Boolean,
        clashRoyale: Boolean
    ): Array<String> {
        val active = ArrayList<String>(8)
        if (instagramReels) active.add(PACKAGE_INSTAGRAM)
        if (youtubeShorts) active.add(PACKAGE_YOUTUBE)
        if (tiktok) active.addAll(TIKTOK_PACKAGES)
        if (brawlStars) active.add(PACKAGE_BRAWL_STARS)
        if (clashOfClans) active.add(PACKAGE_CLASH_OF_CLANS)
        if (clashRoyale) active.add(PACKAGE_CLASH_ROYALE)
        return if (active.isEmpty()) {
            arrayOf(IDLE_SENTINEL_PACKAGE)
        } else {
            active.toTypedArray()
        }
    }

    /**
     * Computes minimal `AccessibilityEvent` mask required for the active toggles:
     * - `0` when all blockers are disabled,
     * - `TYPE_WINDOW_STATE_CHANGED` only when solely TikTok or game blockers are active,
     * - `TYPE_WINDOW_STATE_CHANGED | TYPE_WINDOW_CONTENT_CHANGED` when Reels or Shorts are active,
     * - adds `TYPE_VIEW_SCROLLED` when scroll tracking is active on at least one short-video app.
     */
    fun buildActiveEventTypes(
        instagramReels: Boolean,
        youtubeShorts: Boolean,
        tiktok: Boolean = false,
        anyGameEnabled: Boolean,
        trackScrolls: Boolean = false
    ): Int {
        var mask = when {
            instagramReels || youtubeShorts ->
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                    AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED

            tiktok || anyGameEnabled -> AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            else -> 0
        }
        if (trackScrolls && (instagramReels || youtubeShorts || tiktok)) {
            mask = mask or AccessibilityEvent.TYPE_VIEW_SCROLLED
        }
        return mask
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
