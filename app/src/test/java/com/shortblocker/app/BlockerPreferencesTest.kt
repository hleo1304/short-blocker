package com.shortblocker.app

import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.StatsStore
import com.shortblocker.app.data.StatsStoreEditor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class BlockerPreferencesTest {

    private class InMemoryPrefsStore : StatsStore {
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
    fun onboardingCompleted_defaultsToFalseAndPersistsTrueAndFalse() {
        val store = InMemoryPrefsStore()
        val prefs = BlockerPreferences(store)

        assertFalse(prefs.hasCompletedOnboarding())
        assertFalse(store.allKeys().contains(BlockerPreferences.KEY_ONBOARDING_COMPLETED))

        prefs.setOnboardingCompleted(true)
        assertTrue(prefs.hasCompletedOnboarding())
        assertTrue(BlockerPreferences(store).hasCompletedOnboarding())

        prefs.setOnboardingCompleted(false)
        assertFalse(prefs.hasCompletedOnboarding())
        assertFalse(BlockerPreferences(store).hasCompletedOnboarding())
    }

    @Test
    fun manualBlockToggles_defaultToTrueAndUpdatePerTarget() {
        val store = InMemoryPrefsStore()
        val prefs = BlockerPreferences(store)

        val defaults = prefs.getAllManualStates()
        assertEquals(BlockTarget.entries.size, defaults.size)
        for (target in BlockTarget.entries) {
            assertTrue(defaults.getValue(target))
            assertTrue(prefs.isTargetBlocked(target))
        }

        prefs.setInstagramReelsBlocked(false)
        prefs.setYoutubeShortsBlocked(false)
        prefs.setTikTokBlocked(false)
        prefs.setBrawlStarsBlocked(false)
        prefs.setClashOfClansBlocked(false)
        prefs.setClashRoyaleBlocked(false)

        for (target in BlockTarget.entries) {
            assertFalse(prefs.isTargetBlocked(target))
        }

        prefs.setTargetBlocked(BlockTarget.TIKTOK, true)
        prefs.setTargetBlocked(BlockTarget.CLASH_ROYALE, true)

        val updated = prefs.getAllManualStates()
        assertFalse(updated.getValue(BlockTarget.INSTAGRAM_REELS))
        assertFalse(updated.getValue(BlockTarget.YOUTUBE_SHORTS))
        assertTrue(updated.getValue(BlockTarget.TIKTOK))
        assertFalse(updated.getValue(BlockTarget.BRAWL_STARS))
        assertFalse(updated.getValue(BlockTarget.CLASH_OF_CLANS))
        assertTrue(updated.getValue(BlockTarget.CLASH_ROYALE))
    }

    @Test
    fun languageOverride_defaultsToNullAndPersistsFrAndEn() {
        val store = InMemoryPrefsStore()
        val prefs = BlockerPreferences(store)

        assertNull(prefs.getLanguageOverride())
        assertEquals(BlockerPreferences.LANG_FR, prefs.resolveEffectiveLanguage(Locale.FRENCH))
        assertEquals(BlockerPreferences.LANG_EN, prefs.resolveEffectiveLanguage(Locale.ENGLISH))

        prefs.setLanguageOverride("EN")
        assertEquals(BlockerPreferences.LANG_EN, prefs.getLanguageOverride())
        assertEquals(BlockerPreferences.LANG_EN, BlockerPreferences(store).resolveEffectiveLanguage(Locale.FRENCH))

        prefs.setLanguageOverride("fr")
        assertEquals(BlockerPreferences.LANG_FR, prefs.getLanguageOverride())
        assertEquals(BlockerPreferences.LANG_FR, BlockerPreferences(store).resolveEffectiveLanguage(Locale.ENGLISH))

        prefs.setLanguageOverride(null)
        assertNull(prefs.getLanguageOverride())
    }
}
