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
        const val DEFAULT_ENABLED = true
    }
}
