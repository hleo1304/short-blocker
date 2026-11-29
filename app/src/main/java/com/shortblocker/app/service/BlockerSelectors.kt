package com.shortblocker.app.service

import android.view.accessibility.AccessibilityEvent
import java.util.Locale

/**
 * Centralized UI selectors, package identifiers, and pure matching helpers.
 */
object BlockerSelectors {

    const val PACKAGE_INSTAGRAM = "com.instagram.android"
    const val PACKAGE_YOUTUBE = "com.google.android.youtube"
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

    /**
     * Builds the exact array of packages the `AccessibilityService` should subscribe to.
     * Never returns `null` or an empty array so Android never falls back to wildcard monitoring.
     */
    fun buildActivePackageNames(
        instagramReels: Boolean,
        youtubeShorts: Boolean,
        brawlStars: Boolean,
        clashOfClans: Boolean,
        clashRoyale: Boolean
    ): Array<String> {
        val active = ArrayList<String>(5)
        if (instagramReels) active.add(PACKAGE_INSTAGRAM)
        if (youtubeShorts) active.add(PACKAGE_YOUTUBE)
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
     * - `TYPE_WINDOW_STATE_CHANGED` only when solely game blockers are active,
     * - `TYPE_WINDOW_STATE_CHANGED | TYPE_WINDOW_CONTENT_CHANGED` when Reels or Shorts are active.
     */
    fun buildActiveEventTypes(
        instagramReels: Boolean,
        youtubeShorts: Boolean,
        anyGameEnabled: Boolean
    ): Int = when {
        instagramReels || youtubeShorts ->
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED

        anyGameEnabled -> AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
        else -> 0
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
            if (ch == ',' || ch == '·' || ch == ':' || ch == '\n') {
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
