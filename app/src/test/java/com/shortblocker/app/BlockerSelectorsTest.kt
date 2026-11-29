package com.shortblocker.app

import com.shortblocker.app.service.BlockerSelectors
import org.junit.Assert.assertFalse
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
                "Shorts · selected",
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
        assertTrue(BlockerSelectors.isInCooldown(nowElapsedMs = 1699L, lastRedirectElapsedMs = 1000L))
        assertFalse(BlockerSelectors.isInCooldown(nowElapsedMs = 1700L, lastRedirectElapsedMs = 1000L))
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
}
