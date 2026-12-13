package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale

/**
 * Stores user toggle states and onboarding completion in [SharedPreferences] with immediate persistence.
 */
class BlockerPreferences internal constructor(
    private val store: StatsStore,
    private val rawPrefs: SharedPreferences? = null
) {

    constructor(context: Context) : this(
        (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private constructor(prefs: SharedPreferences) : this(
        store = SharedPreferencesStatsStore(prefs),
        rawPrefs = prefs
    )

    fun hasCompletedOnboarding(): Boolean =
        getBooleanPref(KEY_ONBOARDING_COMPLETED, DEFAULT_ONBOARDING_COMPLETED)

    fun setOnboardingCompleted(completed: Boolean) {
        putBooleanPref(KEY_ONBOARDING_COMPLETED, completed)
    }

    fun getLanguageOverride(): String? {
        val raw = store.getString(KEY_APP_LANGUAGE, null)?.trim()?.lowercase(Locale.ROOT)
        return if (raw == LANG_FR || raw == LANG_EN) raw else null
    }

    fun setLanguageOverride(languageCode: String?) {
        val normalized = languageCode?.trim()?.lowercase(Locale.ROOT)
        store.edit {
            if (normalized == LANG_FR || normalized == LANG_EN) {
                putString(KEY_APP_LANGUAGE, normalized)
            } else {
                remove(KEY_APP_LANGUAGE)
            }
        }
    }

    fun resolveEffectiveLanguage(defaultLocale: Locale = Locale.getDefault()): String {
        getLanguageOverride()?.let { return it }
        return if (defaultLocale.language.equals(LANG_FR, ignoreCase = true)) LANG_FR else LANG_EN
    }

    fun getLastNotifiedUpdateVersionCode(): Int =
        store.getInt(KEY_LAST_NOTIFIED_UPDATE_VERSION_CODE, 0).coerceAtLeast(0)

    fun setLastNotifiedUpdateVersionCode(versionCode: Int) {
        if (versionCode <= 0) return
        store.edit {
            putInt(KEY_LAST_NOTIFIED_UPDATE_VERSION_CODE, versionCode)
        }
    }

    fun hasRequestedNotificationPermission(): Boolean =
        getBooleanPref(KEY_NOTIFICATION_PERMISSION_REQUESTED, false)

    fun setNotificationPermissionRequested(requested: Boolean) {
        putBooleanPref(KEY_NOTIFICATION_PERMISSION_REQUESTED, requested)
    }

    fun isInstagramReelsBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_INSTAGRAM_REELS, DEFAULT_ENABLED)

    fun setInstagramReelsBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_INSTAGRAM_REELS, enabled)
    }

    fun isYoutubeShortsBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_YOUTUBE_SHORTS, DEFAULT_ENABLED)

    fun setYoutubeShortsBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_YOUTUBE_SHORTS, enabled)
    }

    fun isTikTokBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_TIKTOK, DEFAULT_ENABLED)

    fun setTikTokBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_TIKTOK, enabled)
    }

    fun isBrawlStarsBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_BRAWL_STARS, DEFAULT_ENABLED)

    fun setBrawlStarsBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_BRAWL_STARS, enabled)
    }

    fun isClashOfClansBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_CLASH_OF_CLANS, DEFAULT_ENABLED)

    fun setClashOfClansBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_CLASH_OF_CLANS, enabled)
    }

    fun isClashRoyaleBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_CLASH_ROYALE, DEFAULT_ENABLED)

    fun setClashRoyaleBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_CLASH_ROYALE, enabled)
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
        rawPrefs?.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private fun getBooleanPref(key: String, defaultValue: Boolean): Boolean {
        val prefs = rawPrefs
        return if (prefs != null) {
            prefs.getBoolean(key, defaultValue)
        } else {
            store.getInt(key, if (defaultValue) 1 else 0) != 0
        }
    }

    private fun putBooleanPref(key: String, value: Boolean) {
        val prefs = rawPrefs
        if (prefs != null) {
            prefs.edit().putBoolean(key, value).apply()
        } else {
            store.edit {
                putInt(key, if (value) 1 else 0)
            }
        }
    }

    companion object {
        const val PREFS_NAME = "short_blocker_prefs"
        const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        const val KEY_APP_LANGUAGE = "app_language"
        const val KEY_LAST_NOTIFIED_UPDATE_VERSION_CODE = "last_notified_update_version_code"
        const val KEY_NOTIFICATION_PERMISSION_REQUESTED = "notification_permission_requested"
        const val LANG_FR = "fr"
        const val LANG_EN = "en"
        const val KEY_BLOCK_INSTAGRAM_REELS = "block_instagram_reels"
        const val KEY_BLOCK_YOUTUBE_SHORTS = "block_youtube_shorts"
        const val KEY_BLOCK_TIKTOK = "block_tiktok"
        const val KEY_BLOCK_BRAWL_STARS = "block_brawl_stars"
        const val KEY_BLOCK_CLASH_OF_CLANS = "block_clash_of_clans"
        const val KEY_BLOCK_CLASH_ROYALE = "block_clash_royale"
        const val DEFAULT_ENABLED = true
        const val DEFAULT_ONBOARDING_COMPLETED = false
    }
}
