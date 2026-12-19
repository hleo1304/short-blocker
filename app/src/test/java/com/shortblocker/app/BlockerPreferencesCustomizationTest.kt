package com.shortblocker.app

import com.shortblocker.app.data.AppThemeMode
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BlockerSectionId
import com.shortblocker.app.data.MainTabId
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.TargetCardStatusKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockerPreferencesCustomizationTest {

    private class InMemoryStore : StatsStore {
        private val map = LinkedHashMap<String, Any>()

        override fun getInt(key: String, defaultValue: Int): Int =
            (map[key] as? Int) ?: defaultValue

        override fun getLong(key: String, defaultValue: Long): Long =
            (map[key] as? Long) ?: defaultValue

        override fun getString(key: String, defaultValue: String?): String? =
            (map[key] as? String) ?: defaultValue

        override fun allKeys(): Set<String> = map.keys.toSet()

        override fun edit(block: StatsStoreEditor.() -> Unit) {
            val editor = object : StatsStoreEditor {
                override fun putInt(key: String, value: Int) {
                    map[key] = value
                }

                override fun putLong(key: String, value: Long) {
                    map[key] = value
                }

                override fun putString(key: String, value: String) {
                    map[key] = value
                }

                override fun remove(key: String) {
                    map.remove(key)
                }

                override fun clear() {
                    map.clear()
                }
            }
            editor.block()
        }
    }

    private fun newPrefs(): BlockerPreferences =
        BlockerPreferences(store = InMemoryStore(), ownPackageName = "com.shortblocker.app")

    @Test
    fun themeMode_defaultsToPureLightAndPersistsAllFourThemes() {
        val prefs = newPrefs()
        assertEquals(AppThemeMode.PURE_LIGHT, prefs.getThemeMode())
        assertFalse(AppThemeMode.PURE_LIGHT.isDark)
        assertTrue(AppThemeMode.OLED_DARK.isDark)
        assertFalse(AppThemeMode.E_INK_PAPER.isDark)
        assertTrue(AppThemeMode.MINIMAL_SLATE.isDark)

        for (mode in AppThemeMode.entries) {
            prefs.setThemeMode(mode)
            assertEquals(mode, prefs.getThemeMode())
        }
        assertEquals(AppThemeMode.PURE_LIGHT, AppThemeMode.fromKey("unknown_theme"))
    }

    @Test
    fun hideSpecialTarget_disablesManualBlockingAndRefusesGenericApps() {
        val prefs = newPrefs()
        prefs.setTargetBlocked(BlockTarget.TikTok, true)
        assertTrue(prefs.isTargetBlocked(BlockTarget.TikTok))

        val hidden = prefs.setSpecialTargetHidden(
            target = BlockTarget.TikTok,
            hidden = true,
            currentStatusKind = TargetCardStatusKind.MANUAL_ON
        )
        assertTrue(hidden)
        assertTrue(prefs.isSpecialTargetHidden(BlockTarget.TikTok))
        assertFalse(prefs.isTargetBlocked(BlockTarget.TikTok))
        assertFalse(BlockTarget.TikTok in prefs.getVisibleBuiltInSpecialTargets())

        // Showing it again restores visibility cleanly
        assertTrue(prefs.setSpecialTargetHidden(BlockTarget.TikTok, hidden = false))
        assertFalse(prefs.isSpecialTargetHidden(BlockTarget.TikTok))
        assertTrue(BlockTarget.TikTok in prefs.getVisibleBuiltInSpecialTargets())

        // Generic apps cannot be hidden through the built-in special target toggle
        val reddit = BlockTarget.GenericApp("com.reddit.frontpage")
        assertFalse(prefs.setSpecialTargetHidden(reddit, hidden = true))
    }

    @Test
    fun antiBypass_refusesHidingSpecialTargetWhileForcedLocked() {
        val prefs = newPrefs()
        val forcedStatuses = listOf(
            TargetCardStatusKind.LOCKED_POMODORO,
            TargetCardStatusKind.LOCKED_ROUTINE,
            TargetCardStatusKind.LOCKED_QUOTA
        )

        for (status in forcedStatuses) {
            prefs.setTargetBlocked(BlockTarget.InstagramReels, true)
            val result = prefs.setSpecialTargetHidden(
                target = BlockTarget.InstagramReels,
                hidden = true,
                currentStatusKind = status
            )
            assertFalse("Must refuse hiding under $status", result)
            assertFalse(prefs.isSpecialTargetHidden(BlockTarget.InstagramReels))
            assertTrue("Manual state must stay intact when hide is refused", prefs.isTargetBlocked(BlockTarget.InstagramReels))
        }

        // Non-locked states allow hiding
        assertTrue(
            prefs.setSpecialTargetHidden(
                target = BlockTarget.InstagramReels,
                hidden = true,
                currentStatusKind = TargetCardStatusKind.OFF_NEXT_LOCK
            )
        )
        assertTrue(prefs.isSpecialTargetHidden(BlockTarget.InstagramReels))
        assertFalse(prefs.isTargetBlocked(BlockTarget.InstagramReels))
    }

    @Test
    fun statsVisibilityFilters_excludeAndRestoreTargets() {
        val prefs = newPrefs()
        val reddit = BlockTarget.GenericApp("com.reddit.frontpage")
        val all = BlockTarget.builtInSpecialTargets + reddit

        assertTrue(prefs.getStatsHiddenTargetKeys().isEmpty())
        assertEquals(all, prefs.getVisibleStatsTargets(all))

        prefs.setTargetVisibleInStats(BlockTarget.TikTok, false)
        prefs.setTargetVisibleInStats(reddit, false)

        assertFalse(prefs.isTargetVisibleInStats(BlockTarget.TikTok))
        assertFalse(prefs.isTargetVisibleInStats(reddit))
        assertTrue(prefs.isTargetVisibleInStats(BlockTarget.InstagramReels))
        assertEquals(
            listOf(BlockTarget.InstagramReels, BlockTarget.YoutubeShorts, BlockTarget.YoutubeVideos),
            prefs.getVisibleStatsTargets(all)
        )

        prefs.setTargetVisibleInStats(BlockTarget.TikTok, true)
        assertTrue(prefs.isTargetVisibleInStats(BlockTarget.TikTok))
    }

    @Test
    fun customOrdering_persistsTabsSectionsSpecialsAndApps_andResetRestoresDefaults() {
        val prefs = newPrefs()
        val appA = BlockTarget.GenericApp("com.example.alpha")
        val appB = BlockTarget.GenericApp("com.example.beta")
        val appC = BlockTarget.GenericApp("com.example.gamma")

        prefs.setLanguageOverride(BlockerPreferences.LANG_FR)
        prefs.setSelectedAppPackages(listOf(appA.packageName, appB.packageName))

        // Reorder tabs, sections, specials, and apps
        val customTabs = listOf(MainTabId.FOCUS, MainTabId.BLOCKER, MainTabId.STATS)
        val customSections = listOf(BlockerSectionId.APPS, BlockerSectionId.SPECIAL_TARGETS)
        val customSpecials = listOf(
            BlockTarget.TikTok,
            BlockTarget.YoutubeVideos,
            BlockTarget.InstagramReels,
            BlockTarget.YoutubeShorts
        )
        prefs.setMainTabOrder(customTabs)
        prefs.setBlockerSectionOrder(customSections)
        prefs.setSpecialTargetOrder(customSpecials)
        prefs.setAppCardOrder(listOf(appB, appA))

        assertEquals(customTabs, prefs.getMainTabOrder())
        assertEquals(customSections, prefs.getBlockerSectionOrder())
        assertEquals(customSpecials, prefs.getOrderedSpecialTargets(includeHidden = true))
        assertEquals(listOf(appB, appA), prefs.getOrderedSelectedAppTargets())

        // Adding a new app appends it at the end while preserving custom order of existing apps
        prefs.addSelectedApp(appC.packageName)
        assertEquals(listOf(appB, appA, appC), prefs.getOrderedSelectedAppTargets())

        // Hide a target, switch theme, hide a stats target, then reset display customization
        prefs.setThemeMode(AppThemeMode.MINIMAL_SLATE)
        prefs.setSpecialTargetHidden(BlockTarget.YoutubeVideos, true)
        prefs.setTargetVisibleInStats(BlockTarget.TikTok, false)

        prefs.resetDisplayCustomization()

        assertEquals(AppThemeMode.PURE_LIGHT, prefs.getThemeMode())
        assertTrue(prefs.getHiddenSpecialTargetKeys().isEmpty())
        assertTrue(prefs.getStatsHiddenTargetKeys().isEmpty())
        assertEquals(MainTabId.DEFAULT_ORDER, prefs.getMainTabOrder())
        assertEquals(BlockerSectionId.DEFAULT_ORDER, prefs.getBlockerSectionOrder())
        assertEquals(BlockTarget.builtInSpecialTargets, prefs.getOrderedSpecialTargets(includeHidden = true))
        assertEquals(listOf(appA, appB, appC), prefs.getOrderedSelectedAppTargets())

        // Language and selected apps are preserved across display reset
        assertEquals(BlockerPreferences.LANG_FR, prefs.getLanguageOverride())
        assertEquals(listOf(appA.packageName, appB.packageName, appC.packageName), prefs.getSelectedAppPackages())
    }
}
