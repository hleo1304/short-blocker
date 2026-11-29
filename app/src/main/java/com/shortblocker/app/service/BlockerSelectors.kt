package com.shortblocker.app.service

import java.util.Locale

/**
 * Centralized UI selectors and matching helpers for Instagram Reels and YouTube Shorts.
 */
object BlockerSelectors {

    const val PACKAGE_INSTAGRAM = "com.instagram.android"
    const val PACKAGE_YOUTUBE = "com.google.android.youtube"

    const val REDIRECT_COOLDOWN_MS = 700L

    /**
     * Resource IDs present exclusively inside Instagram's vertical Reels player.
     * Deliberately excludes `reels_tray`, which is the Stories bar on the Home feed.
     */
    val INSTAGRAM_REELS_VIEW_IDS = listOf(
        "$PACKAGE_INSTAGRAM:id/clips_viewer_view_pager",
        "$PACKAGE_INSTAGRAM:id/clips_viewer_view_pager2",
        "$PACKAGE_INSTAGRAM:id/clips_swipe_refresh_container",
        "$PACKAGE_INSTAGRAM:id/clips_video_container",
        "$PACKAGE_INSTAGRAM:id/clips_ufi_component",
        "$PACKAGE_INSTAGRAM:id/clips_author_info_component",
        "$PACKAGE_INSTAGRAM:id/clips_caption_component"
    )

    const val INSTAGRAM_REELS_TAB_ID = "$PACKAGE_INSTAGRAM:id/clips_tab"
    const val INSTAGRAM_TAB_BAR_ID = "$PACKAGE_INSTAGRAM:id/tab_bar"

    val INSTAGRAM_HOME_TAB_IDS = listOf(
        "$PACKAGE_INSTAGRAM:id/feed_tab"
    )

    val INSTAGRAM_HOME_DESCRIPTIONS = setOf(
        "home",
        "accueil",
        "startseite",
        "inicio",
        "página inicial"
    )

    val INSTAGRAM_EXTERNAL_LINK_KEYWORDS = listOf(
        "urlhandler",
        "deeplink",
        "shorturl",
        "clipsviewer"
    )

    /**
     * Resource IDs present exclusively inside YouTube's vertical Shorts player.
     */
    val YOUTUBE_SHORTS_VIEW_IDS = listOf(
        "$PACKAGE_YOUTUBE:id/reel_watch_player",
        "$PACKAGE_YOUTUBE:id/reel_recycler",
        "$PACKAGE_YOUTUBE:id/reel_player_page_container",
        "$PACKAGE_YOUTUBE:id/reel_progress_bar",
        "$PACKAGE_YOUTUBE:id/reel_dyn_like",
        "$PACKAGE_YOUTUBE:id/reel_dyn_comment",
        "$PACKAGE_YOUTUBE:id/reel_dyn_share",
        "$PACKAGE_YOUTUBE:id/reel_dyn_remix",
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
     * Matches localized tab descriptions such as "Home, Tab 1 of 5" or "Accueil, onglet 1 sur 5"
     * while ignoring unrelated video titles such as "Home Alone" or "Shorts compilation".
     */
    fun matchesTabLabel(raw: CharSequence?, targets: Set<String>): Boolean {
        val text = raw?.toString()?.trim()?.lowercase(Locale.ROOT) ?: return false
        if (text.isEmpty()) return false
        val primarySegment = text.split(',', '·', ':', '\n', limit = 2).first().trim()
        return primarySegment in targets
    }

    fun isExternalLinkActivity(className: CharSequence?): Boolean {
        val normalized = className?.toString()?.lowercase(Locale.ROOT) ?: return false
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
