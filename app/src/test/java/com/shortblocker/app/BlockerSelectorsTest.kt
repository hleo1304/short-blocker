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
    fun tiktokAndTargetHelpers_identifyAllSupportedPackages() {
        assertTrue(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_TIKTOK_MUSICAL))
        assertTrue(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_TIKTOK_TRILL))
        assertTrue(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_TIKTOK_GO))
        assertFalse(BlockerSelectors.isTikTokPackage(BlockerSelectors.PACKAGE_INSTAGRAM))
        assertFalse(BlockerSelectors.isTikTokPackage(null))

        assertTrue(BlockerSelectors.isGamePackage(BlockerSelectors.PACKAGE_BRAWL_STARS))
        assertTrue(BlockerSelectors.isGamePackage(BlockerSelectors.PACKAGE_CLASH_OF_CLANS))
        assertTrue(BlockerSelectors.isGamePackage(BlockerSelectors.PACKAGE_CLASH_ROYALE))
        assertFalse(BlockerSelectors.isGamePackage(BlockerSelectors.PACKAGE_TIKTOK_MUSICAL))

        assertEquals(
            BlockTarget.INSTAGRAM_REELS,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_INSTAGRAM)
        )
        assertEquals(
            BlockTarget.YOUTUBE_SHORTS,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_YOUTUBE)
        )
        assertEquals(
            BlockTarget.TIKTOK,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_TIKTOK_MUSICAL)
        )
        assertEquals(
            BlockTarget.TIKTOK,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_TIKTOK_TRILL)
        )
        assertEquals(
            BlockTarget.TIKTOK,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_TIKTOK_GO)
        )
        assertEquals(
            BlockTarget.BRAWL_STARS,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_BRAWL_STARS)
        )
        assertEquals(
            BlockTarget.CLASH_OF_CLANS,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_CLASH_OF_CLANS)
        )
        assertEquals(
            BlockTarget.CLASH_ROYALE,
            BlockerSelectors.targetForPackage(BlockerSelectors.PACKAGE_CLASH_ROYALE)
        )
        assertNull(BlockerSelectors.targetForPackage("com.example.unknown"))
        assertNull(BlockerSelectors.targetForPackage(null))
    }

    @Test
    fun buildActivePackageNames_scopesStrictlyToEnabledAppsIncludingTikTok() {
        assertArrayEquals(
            arrayOf(
                BlockerSelectors.PACKAGE_INSTAGRAM,
                BlockerSelectors.PACKAGE_YOUTUBE,
                BlockerSelectors.PACKAGE_TIKTOK_MUSICAL,
                BlockerSelectors.PACKAGE_TIKTOK_TRILL,
                BlockerSelectors.PACKAGE_TIKTOK_GO,
                BlockerSelectors.PACKAGE_BRAWL_STARS,
                BlockerSelectors.PACKAGE_CLASH_OF_CLANS,
                BlockerSelectors.PACKAGE_CLASH_ROYALE
            ),
            BlockerSelectors.buildActivePackageNames(
                instagramReels = true,
                youtubeShorts = true,
                tiktok = true,
                brawlStars = true,
                clashOfClans = true,
                clashRoyale = true
            )
        )

        assertArrayEquals(
            arrayOf(
                BlockerSelectors.PACKAGE_TIKTOK_MUSICAL,
                BlockerSelectors.PACKAGE_TIKTOK_TRILL,
                BlockerSelectors.PACKAGE_TIKTOK_GO
            ),
            BlockerSelectors.buildActivePackageNames(
                instagramReels = false,
                youtubeShorts = false,
                tiktok = true,
                brawlStars = false,
                clashOfClans = false,
                clashRoyale = false
            )
        )

        assertArrayEquals(
            arrayOf(
                BlockerSelectors.PACKAGE_YOUTUBE,
                BlockerSelectors.PACKAGE_BRAWL_STARS
            ),
            BlockerSelectors.buildActivePackageNames(
                instagramReels = false,
                youtubeShorts = true,
                tiktok = false,
                brawlStars = true,
                clashOfClans = false,
                clashRoyale = false
            )
        )

        val allOffPackages = BlockerSelectors.buildActivePackageNames(
            instagramReels = false,
            youtubeShorts = false,
            tiktok = false,
            brawlStars = false,
            clashOfClans = false,
            clashRoyale = false
        )
        assertTrue(allOffPackages.isNotEmpty())
        assertArrayEquals(arrayOf(BlockerSelectors.IDLE_SENTINEL_PACKAGE), allOffPackages)
    }

    @Test
    fun buildActiveEventTypes_minimizesSubscribedEventsAndSupportsScrollTracking() {
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = true,
                youtubeShorts = false,
                tiktok = false,
                anyGameEnabled = false,
                trackScrolls = false
            )
        )
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED or
                AccessibilityEvent.TYPE_VIEW_SCROLLED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = true,
                tiktok = false,
                anyGameEnabled = false,
                trackScrolls = true
            )
        )
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = false,
                tiktok = true,
                anyGameEnabled = false,
                trackScrolls = false
            )
        )
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or AccessibilityEvent.TYPE_VIEW_SCROLLED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = false,
                tiktok = true,
                anyGameEnabled = false,
                trackScrolls = true
            )
        )
        assertEquals(
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = false,
                tiktok = false,
                anyGameEnabled = true,
                trackScrolls = true
            )
        )
        assertEquals(
            0,
            BlockerSelectors.buildActiveEventTypes(
                instagramReels = false,
                youtubeShorts = false,
                tiktok = false,
                anyGameEnabled = false,
                trackScrolls = true
            )
        )
    }

    @Test
    fun isVideoFeedScrollEvent_acceptsVerticalFeedScrollsAndRejectsCommentsSearchHorizontal() {
        // Instagram Reels
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.INSTAGRAM_REELS,
                sourceViewId = "${BlockerSelectors.PACKAGE_INSTAGRAM}:id/clips_viewer_view_pager2",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.INSTAGRAM_REELS,
                sourceViewId = null,
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.INSTAGRAM_REELS,
                sourceViewId = "${BlockerSelectors.PACKAGE_INSTAGRAM}:id/comments_list",
                eventClassName = "androidx.recyclerview.widget.RecyclerView"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.INSTAGRAM_REELS,
                sourceViewId = null,
                eventClassName = "com.example.HorizontalViewPager"
            )
        )

        // YouTube Shorts
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.YOUTUBE_SHORTS,
                sourceViewId = "${BlockerSelectors.PACKAGE_YOUTUBE}:id/reel_recycler",
                eventClassName = "android.support.v7.widget.RecyclerView"
            )
        )
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.YOUTUBE_SHORTS,
                sourceViewId = null,
                eventClassName = "androidx.viewpager.widget.ViewPager"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.YOUTUBE_SHORTS,
                sourceViewId = "${BlockerSelectors.PACKAGE_YOUTUBE}:id/comment_section",
                eventClassName = "androidx.recyclerview.widget.RecyclerView"
            )
        )

        // TikTok
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_MUSICAL}:id/feed_pager",
                eventClassName = "com.ss.android.ugc.aweme.common.widget.VerticalViewPager"
            )
        )
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = null,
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
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_MUSICAL}:id/reply_list",
                eventClassName = "androidx.viewpager.widget.ViewPager"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_MUSICAL}:id/chat_list",
                eventClassName = "androidx.recyclerview.widget.RecyclerView"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_MUSICAL}:id/search_pager",
                eventClassName = "androidx.viewpager.widget.ViewPager"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = null,
                eventClassName = "com.example.TabViewPager"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = null,
                eventClassName = "com.example.HorizontalViewPager"
            )
        )

        // Games never count video feed scroll events
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.BRAWL_STARS,
                sourceViewId = "viewpager",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.CLASH_OF_CLANS,
                sourceViewId = null,
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.CLASH_ROYALE,
                sourceViewId = null,
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
    }

    @Test
    fun isVideoFeedScrollEvent_handlesCaseInsensitiveTikTokAndUnknownIds() {
        assertTrue(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_TRILL}:id/Main_ViewPager",
                eventClassName = null
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.TIKTOK,
                sourceViewId = "${BlockerSelectors.PACKAGE_TIKTOK_GO}:id/COMMENT_INPUT_PAGER",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.INSTAGRAM_REELS,
                sourceViewId = "${BlockerSelectors.PACKAGE_INSTAGRAM}:id/unknown_list",
                eventClassName = "androidx.viewpager2.widget.ViewPager2"
            )
        )
        assertFalse(
            BlockerSelectors.isVideoFeedScrollEvent(
                target = BlockTarget.YOUTUBE_SHORTS,
                sourceViewId = null,
                eventClassName = ""
            )
        )
    }

    @Test
    fun matchesTabLabel_handlesAllDelimitersWhitespaceAndCase() {
        assertTrue(BlockerSelectors.matchesTabLabel("  HOME : tab 1  ", BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
        assertTrue(BlockerSelectors.matchesTabLabel("Shorts\nSelected", BlockerSelectors.YOUTUBE_SHORTS_DESCRIPTIONS))
        assertTrue(BlockerSelectors.matchesTabLabel("Inicio, pestaña 1", BlockerSelectors.INSTAGRAM_HOME_DESCRIPTIONS))
        assertFalse(BlockerSelectors.matchesTabLabel("   ", BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
        assertFalse(BlockerSelectors.matchesTabLabel("Home feed extra", BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS))
    }

    @Test
    fun isInCooldown_handlesNegativeAndZeroTimestampsAndCustomWindows() {
        assertFalse(BlockerSelectors.isInCooldown(nowElapsedMs = 500L, lastRedirectElapsedMs = -10L))
        assertFalse(BlockerSelectors.isInCooldown(nowElapsedMs = 900L, lastRedirectElapsedMs = 1_000L))
        assertTrue(
            BlockerSelectors.isInCooldown(
                nowElapsedMs = 1_199L,
                lastRedirectElapsedMs = 1_000L,
                cooldownMs = 200L
            )
        )
        assertFalse(
            BlockerSelectors.isInCooldown(
                nowElapsedMs = 1_200L,
                lastRedirectElapsedMs = 1_000L,
                cooldownMs = 200L
            )
        )
    }

    @Test
    fun isExternalLinkActivity_handlesDeepLinkVariants() {
        assertTrue(BlockerSelectors.isExternalLinkActivity("com.instagram.DeepLinkActivity"))
        assertTrue(BlockerSelectors.isExternalLinkActivity("com.instagram.ShortUrlActivity"))
        assertFalse(BlockerSelectors.isExternalLinkActivity(""))
    }
}
