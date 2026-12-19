package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BulkToggleEngine
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import com.shortblocker.app.data.TargetCardStatusKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkToggleTest {

    private class InMemoryStore : StatsStore {
        private val data = LinkedHashMap<String, Any>()

        override fun getInt(key: String, defaultValue: Int): Int =
            (data[key] as? Int) ?: defaultValue

        override fun getLong(key: String, defaultValue: Long): Long =
            (data[key] as? Long) ?: defaultValue

        override fun getString(key: String, defaultValue: String?): String? =
            (data[key] as? String) ?: defaultValue

        override fun allKeys(): Set<String> = data.keys.toSet()

        override fun edit(block: StatsStoreEditor.() -> Unit) {
            val editor = object : StatsStoreEditor {
                override fun putInt(key: String, value: Int) {
                    data[key] = value
                }

                override fun putLong(key: String, value: Long) {
                    data[key] = value
                }

                override fun putString(key: String, value: String) {
                    data[key] = value
                }

                override fun remove(key: String) {
                    data.remove(key)
                }

                override fun clear() {
                    data.clear()
                }
            }
            editor.block()
        }
    }

    @Test
    fun disableAll_neverUnlocksPomodoroRoutineOrQuotaLockedTargets() {
        val game = BlockTarget.forAppPackage("com.supercell.brawlstars")!!
        val targets = listOf(
            BlockTarget.InstagramReels,
            BlockTarget.YoutubeShorts,
            BlockTarget.YoutubeVideos,
            BlockTarget.TikTok,
            game
        )
        val manualStates = mapOf(
            BlockTarget.InstagramReels to true,
            BlockTarget.YoutubeShorts to true,
            BlockTarget.YoutubeVideos to true,
            BlockTarget.TikTok to true,
            game to true
        )
        val statusKinds = mapOf(
            BlockTarget.InstagramReels to TargetCardStatusKind.LOCKED_POMODORO,
            BlockTarget.YoutubeShorts to TargetCardStatusKind.LOCKED_ROUTINE,
            BlockTarget.YoutubeVideos to TargetCardStatusKind.LOCKED_QUOTA,
            BlockTarget.TikTok to TargetCardStatusKind.MANUAL_ON,
            game to TargetCardStatusKind.MANUAL_ON
        )

        val plan = BulkToggleEngine.plan(
            enable = false,
            includedTargets = targets,
            manualStates = manualStates,
            statusKinds = statusKinds
        )

        assertFalse(plan.enable)
        assertEquals(
            mapOf(BlockTarget.TikTok to false, game to false),
            plan.changes
        )
        assertEquals(
            listOf(
                BlockTarget.InstagramReels,
                BlockTarget.YoutubeShorts,
                BlockTarget.YoutubeVideos
            ),
            plan.lockedSkipped
        )
    }

    @Test
    fun enableAll_enablesOnlyUncheckedIncludedTargetsAndSkipsAlreadyEnabled() {
        val targets = listOf(
            BlockTarget.InstagramReels,
            BlockTarget.YoutubeShorts,
            BlockTarget.YoutubeVideos
        )
        val manualStates = mapOf(
            BlockTarget.InstagramReels to true,
            BlockTarget.YoutubeShorts to false,
            BlockTarget.YoutubeVideos to false
        )
        val statusKinds = mapOf(
            BlockTarget.InstagramReels to TargetCardStatusKind.MANUAL_ON,
            BlockTarget.YoutubeShorts to TargetCardStatusKind.OFF_IDLE,
            BlockTarget.YoutubeVideos to TargetCardStatusKind.OFF_QUOTA_REMAINING
        )

        assertTrue(BulkToggleEngine.shouldOfferEnableAll(targets, statusKinds, manualStates))

        val plan = BulkToggleEngine.plan(
            enable = true,
            includedTargets = targets,
            manualStates = manualStates,
            statusKinds = statusKinds
        )

        assertTrue(plan.enable)
        assertEquals(
            mapOf(
                BlockTarget.YoutubeShorts to true,
                BlockTarget.YoutubeVideos to true
            ),
            plan.changes
        )
        assertTrue(plan.lockedSkipped.isEmpty())
    }

    @Test
    fun shouldOfferEnableAll_returnsFalseWhenEveryIncludedTargetIsActiveOrLocked() {
        val targets = listOf(BlockTarget.InstagramReels, BlockTarget.TikTok)
        val manualStates = mapOf(
            BlockTarget.InstagramReels to true,
            BlockTarget.TikTok to false
        )
        val statusKinds = mapOf(
            BlockTarget.InstagramReels to TargetCardStatusKind.MANUAL_ON,
            BlockTarget.TikTok to TargetCardStatusKind.LOCKED_ROUTINE
        )

        assertFalse(BulkToggleEngine.shouldOfferEnableAll(targets, statusKinds, manualStates))
    }

    @Test
    fun blockerPreferences_persistsBulkExclusionsAndAppliesBatchedToggles() {
        val prefs = BlockerPreferences(InMemoryStore())
        val customApp = BlockTarget.forAppPackage("com.example.game")!!
        prefs.addSelectedApp(customApp.packageName, "Example Game")

        // Default: every active target is included
        assertTrue(prefs.getBulkToggleExcludedKeys().isEmpty())
        assertTrue(prefs.isIncludedInBulkToggle(BlockTarget.InstagramReels))
        assertTrue(prefs.isIncludedInBulkToggle(customApp))

        // Exclude YouTube Videos and custom app (invalid keys are ignored)
        prefs.setBulkToggleExcludedKeys(
            listOf(BlockTarget.YoutubeVideos.key, customApp.key, "invalid_key")
        )
        assertEquals(
            setOf(BlockTarget.YoutubeVideos.key, customApp.key),
            prefs.getBulkToggleExcludedKeys()
        )
        assertFalse(prefs.isIncludedInBulkToggle(BlockTarget.YoutubeVideos))
        assertFalse(prefs.isIncludedInBulkToggle(customApp))
        assertTrue(prefs.isIncludedInBulkToggle(BlockTarget.TikTok))

        val included = prefs.getBulkToggleTargets()
        assertFalse(BlockTarget.YoutubeVideos in included)
        assertFalse(customApp in included)
        assertTrue(BlockTarget.InstagramReels in included)

        // Batched toggle write
        prefs.setTargetsBlocked(
            mapOf(
                BlockTarget.InstagramReels to false,
                BlockTarget.YoutubeShorts to false,
                customApp to false
            )
        )
        assertFalse(prefs.isTargetBlocked(BlockTarget.InstagramReels))
        assertFalse(prefs.isTargetBlocked(BlockTarget.YoutubeShorts))
        assertFalse(prefs.isTargetBlocked(customApp))
        assertTrue(prefs.isTargetBlocked(BlockTarget.TikTok))
    }
}
