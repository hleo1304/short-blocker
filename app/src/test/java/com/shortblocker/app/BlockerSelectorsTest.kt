package com.shortblocker.app

import android.view.accessibility.AccessibilityEvent
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.service.BlockerSelectors
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockerSelectorsTest {

    @Test
    fun matchesTabLabel_acceptsExactAndCompoundLabels() {
        assertTrue(BlockerSelectors.matchesTabLabel("Home", BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
        assertTrue(BlockerSelectors.matchesTabLabel("Accueil", BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
        assertTrue(
            BlockerSelectors.matchesTabLabel(
                "Home, Tab 1 of 5",
                BlockerSelectors.INSTAGRAM_HOME_DESCRIPTIONS
            )
        )
        assertTrue(
            BlockerSelectors.matchesTabLabel(
                "Accueil, onglet 1 sur 5",
                BlockerSelectors.INSTAGRAM_HOME_DESCRIPTIONS
            )
        )
        assertTrue(
            BlockerSelectors.matchesTabLabel(
                "Shorts \u00B7 selected",
                BlockerSelectors.YOUTUBE_SHORTS_DESCRIPTIONS
            )
        )
    }

    @Test
    fun matchesTabLabel_rejectsVideoTitlesAndEmptyText() {
        assertFalse(BlockerSelectors.matchesTabLabel("Home Alone", BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
        assertFalse(
            BlockerSelectors.matchesTabLabel(
                "Shorts compilation 2026",
                BlockerSelectors.YOUTUBE_SHORTS_DESCRIPTIONS
            )
        )
        assertFalse(BlockerSelectors.matchesTabLabel("", BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
        assertFalse(BlockerSelectors.matchesTabLabel(null, BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
    }

    @Test
    fun isInCooldown_enforcesCooldownWindow() {
        assertFalse(BlockerSelectors.isInCooldown(nowElapsedMs = 1000L, lastRedirectElapsedMs = 0L))
        assertTrue(BlockerSelectors.isInCooldown(nowElapsedMs = 1000L, lastRedirectElapsedMs = 1000L))
        assertTrue(BlockerSelectors.isInCooldown(nowElapsedMs = 1549L, lastRedirectElapsedMs = 1000L))
        assertFalse(BlockerSelectors.isInCooldown(nowElapsedMs = 1550L, lastRedirectElapsedMs = 1000L))
        assertFalse(BlockerSelectors.isInCooldown(nowElapsedMs = 2000L, lastRedirectElapsedMs = 1000L))
    }

    @Test
    fun isExternalLinkActivity_detectsDeepLinkActivities() {
        assertTrue(BlockerSelectors.isExternalLinkActivity("com.instagram.url.UrlHandlerActivity"))
        assertTrue(BlockerSelectors.isExternalLinkActivity("com.instagram.clips.ClipsViewerActivity"))
        assertFalse(BlockerSelectors.isExternalLinkActivity("com.instagram.mainactivity.InstagramMainActivity"))
        assertFalse(BlockerSelectors.isExternalLinkActivity(null))
    }

    @Test
    fun instagramReelsViewIds_excludesHomeStoriesTray() {
        assertFalse(
            BlockerSelectors.INSTAGRAM_REELS_VIEW_IDS.any { it.endsWith("reels_tray") }
        )
    }

    @Test
    fun packageResolution_handlesSpecialTargetsYoutubeAmbiguityAndDynamicCustomApps() {
        val customSelected = setOf("com.whatsapp", BlockTarget.PACKAGE_BRAWL_STARS)

        assertTrue(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_TIKTOK_MUSICAL))
        assertTrue(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_TIKTOK_TRILL))
        assertTrue(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_TIKTOK_GO))
        assertFalse(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_INSTAGRAM))
        assertFalse(BlockerSelectors.isTikTokPackage(null))

        // resolveSinglePackageTarget returns null for YouTube (needs UI hierarchy to distinguish Shorts vs Videos)
        assertEquals(
            BlockTarget.INSTAGRAM_REELS,
            BlockerSelectors.resolveSinglePackageTarget(BlockerSelectors.PACKAGE_INSTAGRAM, customSelected)
        )
        assertNull(
            BlockerSelectors.resolveSinglePackageTarget(BlockerSelectors.PACKAGE_YOUTUBE, customSelected)
        )
        assertEquals(
            BlockTarget.TIKTOK,
            BlockerSelectors.resolveSinglePackageTarget(BlockerSelectors.PACKAGE_TIKTOK_MUSICAL, customSelected)
        )
        assertEquals(
            BlockTarget.forAppPackage("com.whatsapp"),
            BlockerSelectors.resolveSinglePackageTarget("com.whatsapp", customSelected)
        )
        assertEquals(
            BlockTarget.BRAWL_STARS,
            BlockerSelectors.resolveSinglePackageTarget(BlockTarget.PACKAGE_BRAWL_STARS, customSelected)
        )
        // Unselected generic apps are not matched
        assertNull(
            BlockerSelectors.resolveSinglePackageTarget("com.discord", customSelected)
        )

        // doesPackageMatchTarget works for both YoutubeShorts and YoutubeVideos on PACKAGE_YOUTUBE
        assertTrue(BlockerSelectors.doesPackageMatchTarget(BlockerSelectors.PACKAGE_YOUTUBE, BlockTarget.YOUTUBE_SHORTS))
        assertTrue(BlockerSelectors.doesPackageMatchTarget(BlockerSelectors.PACKAGE_YOUTUBE, BlockTarget.YOUTUBE_VIDEOS))
        assertFalse(BlockerSelectors.doesPackageMatchTarget(BlockerSelectors.PACKAGE_INSTAGRAM, BlockTarget.YOUTUBE_VIDEOS))
        assertTrue(BlockerSelectors.doesPackageMatchTarget(BlockerSelectors.PACKAGE_TIKTOK_TRILL, BlockTarget.TIKTOK))
        assertTrue(BlockerSelectors.doesPackageMatchTarget("com.whatsapp", BlockTarget.forAppPackage("com.whatsapp")!!))
    }

    @Test
    fun buildActivePackageNames_scopesStrictlyToSpecialsAndDynamicAppsWithSentinelFallback() {
        assertArrayEquals(
            arrayOf(
                BlockerSelectors.PACKAGE_INSTAGRAM,
                BlockerSelectors.PACKAGE_YOUTUBE,
                BlockerSelectors.PACKAGE_TIKTOK_MUSICAL,
                BlockerSelectors.PACKAGE_TIKTOK_TRILL,
                BlockerSelectors.PACKAGE_TIKTOK_GO,
                "com.whatsapp",
                "com.discord"
            ),
            BlockerSelectors.buildActivePackageNames(
                instagramEnabled = true,
                youtubeEnabled = true,
                tiktokEnabled = true,
                customAppPackages = listOf(
                    "com.whatsapp",
                    "com.discord",
                    "com.whatsapp", // duplicate deduplicated
                    "com.android.settings", // excluded system package ignored
                    BlockerSelectors.PACKAGE_YOUTUBE // duplicate special ignored
                )
            )
        )

        assertArrayEquals(
            arrayOf("com.supercell.brawlstars"),
            BlockerSelectors.buildActivePackageNames(
                instagramEnabled = false,
                youtubeEnabled = false,
                tiktokEnabled = false,
                customAppPackages = listOf("com.supercell.brawlstars")
            )
        )

        val allOffPackages = BlockerSelectors.buildActivePackageNames(
            instagramEnabled = false,
            youtubeEnabled = false,
            tiktokEnabled = false,
            customAppPackages = emptyList()
        )
        assertArrayEquals(arrayOf(BlockerSelectors.IDLE_SENTINEL_PACKAGE), allOffPackages)
    }

    @Test
    fun buildActiveEventTypes_supportsYoutubeVideosWithoutUnnecessaryScrollEvents() {
        // YouTube Videos alone needs WINDOW_STATE + WINDOW_CONTENT, but NEVER VIEW_SCROLLED
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = false,
                youtubeVideos = true,
                tiktok = false,
                anyCustomAppEnabled = false,
                trackScrolls = true
            )
        )

        // YouTube Shorts with trackScrolls adds TYPE_VIEW_SCROLLED
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = true,
                youtubeVideos = false,
                tiktok = false,
                anyCustomAppEnabled = false,
                trackScrolls = true
            )
        )

        // Custom apps only need TYPE_WINDOW_STATE_CHANGED
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = false,
                youtubeVideos = false,
                tiktok = false,
                anyCustomAppEnabled = true,
                trackScrolls = true
            )
        )

        assertEquals(
            0,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = false,
                youtubeVideos = false,
                tiktok = false,
                anyCustomAppEnabled = false,
                trackScrolls = true
            )
        )
    }

    @Test
    fun youtubeLongVideoSelectors_distinguishExpandedWatchPlayerFromShortsMiniplayerAndInlineFeed() {
        // 1. Portrait expanded watch player (top of 1080x2400 screen: 0, 80, 1080, 688)
        assertTrue(
            BlockerSelectors.isExpandedWatchPlayerBounds(
                playerLeft = 0,
                playerTop = 80,
                playerRight = 1080,
                playerBottom = 688,
                rootWidth = 1080,
                rootHeight = 2400
            )
        )

        // 2. Fullscreen landscape watch player (0, 0, 2400, 1080)
        assertTrue(
            BlockerSelectors.isExpandedWatchPlayerBounds(
                playerLeft = 0,
                playerTop = 0,
                playerRight = 2400,
                playerBottom = 1080,
                rootWidth = 2400,
                rootHeight = 1080
            )
        )

        // 3. Collapsed miniplayer docked near bottom (top = 1980 >= 2400 / 2, height = 180)
        assertFalse(
            BlockerSelectors.isExpandedWatchPlayerBounds(
                playerLeft = 24,
                playerTop = 1980,
                playerRight = 1056,
                playerBottom = 2160,
                rootWidth = 1080,
                rootHeight = 2400
            )
        )

        // 4. Expanded portrait watch page (pivot_bar hidden) -> TRUE
        assertTrue(
            BlockerSelectors.isYoutubeLongVideoState(
                isShortsActive = false,
                hasMiniplayerVisible = false,
                hasInlinePreviewOnly = false,
                hasWatchPlayerVisible = true,
                hasWatchPanelVisible = true,
                isPivotBarVisible = false,
                isPlayerInUpperScreenWithWatchSize = true
            )
        )

        // 5. Fullscreen landscape watch page after overlay controls auto-hide -> TRUE
        assertTrue(
            BlockerSelectors.isYoutubeLongVideoState(
                isShortsActive = false,
                hasMiniplayerVisible = false,
                hasInlinePreviewOnly = false,
                hasWatchPlayerVisible = true,
                hasWatchPanelVisible = false,
                isPivotBarVisible = false,
                isPlayerInUpperScreenWithWatchSize = true
            )
        )

        // 6. Portrait watch page with persistent bottom pivot_bar + active watch panel -> TRUE
        assertTrue(
            BlockerSelectors.isYoutubeLongVideoState(
                isShortsActive = false,
                hasMiniplayerVisible = false,
                hasInlinePreviewOnly = false,
                hasWatchPlayerVisible = true,
                hasWatchPanelVisible = true,
                isPivotBarVisible = true,
                isPlayerInUpperScreenWithWatchSize = true
            )
        )

        // 7. Shorts active -> FALSE (handled by YoutubeShorts, never YoutubeVideos)
        assertFalse(
            BlockerSelectors.isYoutubeLongVideoState(
                isShortsActive = true,
                hasMiniplayerVisible = false,
                hasInlinePreviewOnly = false,
                hasWatchPlayerVisible = true,
                hasWatchPanelVisible = true,
                isPivotBarVisible = false,
                isPlayerInUpperScreenWithWatchSize = true
            )
        )

        // 8. Minimized miniplayer visible -> FALSE (prevents infinite BACK loop)
        assertFalse(
            BlockerSelectors.isYoutubeLongVideoState(
                isShortsActive = false,
                hasMiniplayerVisible = true,
                hasInlinePreviewOnly = false,
                hasWatchPlayerVisible = true,
                hasWatchPanelVisible = false,
                isPivotBarVisible = true,
                isPlayerInUpperScreenWithWatchSize = false
            )
        )

        // 9. Home/Search inline muted preview -> FALSE
        assertFalse(
            BlockerSelectors.isYoutubeLongVideoState(
                isShortsActive = false,
                hasMiniplayerVisible = false,
                hasInlinePreviewOnly = true,
                hasWatchPlayerVisible = true,
                hasWatchPanelVisible = false,
                isPivotBarVisible = true,
                isPlayerInUpperScreenWithWatchSize = true
            )
        )
    }

    @Test
    fun isVideoFeedScrollEvent_acceptsShortFeedsAndRejectsYoutubeVideosAndGenericApps() {
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.INSTAGRAM_REELS,
                sourceViewId = "${BlockerSelectors.PACKAGE_INSTAGRAM}:id/clips_viewer_view_pager2",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.YOUTUBE_SHORTS,
                sourceViewId = "${BlockerSelectors.PACKAGE_YOUTUBE}:id/reel_recycler",
                eventClassName = "android.support.v7.widget.RecyclerView"
            )
        )
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_MUSICAL}:id/feed_pager",
                eventClassName = "com.ss.android.ugc.aweme.common.widget.VerticalViewPager"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_MUSICAL}:id/comment_pager",
                eventClassName = "androidx.viewpager.widget.ViewPager"
            )
        )

        // YouTube Videos and GenericApp targets NEVER count scroll events
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.YOUTUBE_VIDEOS,
                sourceViewId = "${BlockerSelectors.PACKAGE_YOUTUBE}:id/watch_list",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.forAppPackage("com.whatsapp")!!,
                sourceViewId = "viewpager",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.BRAWL_STARS,
                sourceViewId = "viewpager",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
    }
}
