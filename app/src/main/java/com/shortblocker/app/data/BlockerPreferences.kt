package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences

/**
 * Stores user toggle states in [SharedPreferences] with immediate persistence.
 */
class BlockerPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isInstagramReelsBlocked(): Boolean =
        prefs.getBoolean(KEY_BLOCK_INSTAGRAM_REELS, DEFAULT_ENABLED)

    fun setInstagramReelsBlocked(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_INSTAGRAM_REELS, enabled).apply()
    }

    fun isYoutubeShortsBlocked(): Boolean =
        prefs.getBoolean(KEY_BLOCK_YOUTUBE_SHORTS, DEFAULT_ENABLED)

    fun setYoutubeShortsBlocked(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_YOUTUBE_SHORTS, enabled).apply()
    }

    fun isTikTokBlocked(): Boolean =
        prefs.getBoolean(KEY_BLOCK_TIKTOK, DEFAULT_ENABLED)

    fun setTikTokBlocked(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_TIKTOK, enabled).apply()
    }

    fun isBrawlStarsBlocked(): Boolean =
        prefs.getBoolean(KEY_BLOCK_BRAWL_STARS, DEFAULT_ENABLED)

    fun setBrawlStarsBlocked(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_BRAWL_STARS, enabled).apply()
    }

    fun isClashOfClansBlocked(): Boolean =
        prefs.getBoolean(KEY_BLOCK_CLASH_OF_CLANS, DEFAULT_ENABLED)

    fun setClashOfClansBlocked(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_CLASH_OF_CLANS, enabled).apply()
    }

    fun isClashRoyaleBlocked(): Boolean =
        prefs.getBoolean(KEY_BLOCK_CLASH_ROYALE, DEFAULT_ENABLED)

    fun setClashRoyaleBlocked(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BLOCK_CLASH_ROYALE, enabled).apply()
    }

    fun isTargetBlocked(target: BlockTarget): Boolean = when (target) {
        BlockTarget.INSTAGRAM_REELS -> isInstagramReelsBlocked()
        BlockTarget.YOUTUBE_SHORTS -> isYoutubeShortsBlocked()
        BlockTarget.TIKTOK -> isTikTokBlocked()
        BlockTarget.BRAWL_STARS -> isBrawlStarsBlocked()
        BlockTarget.CLASH_OF_CLANS -> isClashOfClansBlocked()
        BlockTarget.CLASH_ROYALE -> isClashRoyaleBlocked()
    }

    fun setTargetBlocked(target: BlockTarget, enabled: Boolean) {
        when (target) {
            BlockTarget.INSTAGRAM_REELS -> setInstagramReelsBlocked(enabled)
            BlockTarget.YOUTUBE_SHORTS -> setYoutubeShortsBlocked(enabled)
            BlockTarget.TIKTOK -> setTikTokBlocked(enabled)
            BlockTarget.BRAWL_STARS -> setBrawlStarsBlocked(enabled)
            BlockTarget.CLASH_OF_CLANS -> setClashOfClansBlocked(enabled)
            BlockTarget.CLASH_ROYALE -> setClashRoyaleBlocked(enabled)
        }
    }

    fun getAllManualStates(): Map<BlockTarget, Boolean> {
        val result = LinkedHashMap<BlockTarget, Boolean>(BlockTarget.entries.size)
        for (target in BlockTarget.entries) {
            result[target] = isTargetBlocked(target)
        }
        return result
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "short_blocker_prefs"
        const val KEY_BLOCK_INSTAGRAM_REELS = "block_instagram_reels"
        const val KEY_BLOCK_YOUTUBE_SHORTS = "block_youtube_shorts"
        const val KEY_BLOCK_TIKTOK = "block_tiktok"
        const val KEY_BLOCK_BRAWL_STARS = "block_brawl_stars"
        const val KEY_BLOCK_CLASH_OF_CLANS = "block_clash_of_clans"
        const val KEY_BLOCK_CLASH_ROYALE = "block_clash_royale"
        const val DEFAULT_ENABLED = true
    }
}
