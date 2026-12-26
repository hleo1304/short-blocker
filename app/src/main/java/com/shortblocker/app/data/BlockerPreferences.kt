package com.shortblocker.app.data

import android.content.Context
import android.content.SharedPreferences
import java.util.Locale

enum class AppThemeMode(val prefKey: String, val isDark: Boolean) {
    PURE_LIGHT("pure_light", false),
    E_INK_PAPER("e_ink_paper", false),
    OLED_DARK("oled_dark", true),
    MINIMAL_SLATE("minimal_slate", true),
    DEEP_FOREST("deep_forest", true);

    companion object {
        fun fromKey(raw: String?): AppThemeMode {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT) ?: return PURE_LIGHT
            return entries.firstOrNull { it.prefKey == normalized } ?: PURE_LIGHT
        }
    }
}

enum class MainTabId(val prefKey: String) {
    BLOCKER("blocker"),
    STATS("stats"),
    FOCUS("focus");

    companion object {
        val DEFAULT_ORDER: List<MainTabId> = listOf(BLOCKER, STATS, FOCUS)

        fun fromKey(raw: String?): MainTabId? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
            return entries.firstOrNull { it.prefKey == normalized }
        }
    }
}

enum class BlockerSectionId(val prefKey: String) {
    SPECIAL_TARGETS("special_targets"),
    APPS("apps");

    companion object {
        val DEFAULT_ORDER: List<BlockerSectionId> = listOf(SPECIAL_TARGETS, APPS)

        fun fromKey(raw: String?): BlockerSectionId? {
            val normalized = raw?.trim()?.lowercase(Locale.ROOT) ?: return null
            return entries.firstOrNull { it.prefKey == normalized }
        }
    }
}

/**
 * Stores user toggle states, selected generic apps, cached app labels, and onboarding completion
 * in [SharedPreferences] with transparent zero-loss migration of the 3 historical games.
 */
class BlockerPreferences internal constructor(
    private val store: StatsStore,
    private val rawPrefs: SharedPreferences? = null,
    private val ownPackageName: String? = null,
    private val installedLegacyPackagesProvider: () -> Set<String> = { emptySet() },
    private val externalUsedLegacyPackagesProvider: () -> Set<String> = { emptySet() }
) {

    internal constructor(
        store: StatsStore,
        rawPrefs: SharedPreferences? = null,
        ownPackageName: String? = null,
        installedLegacyPackages: Set<String>,
        externalUsedLegacyPackages: Set<String> = emptySet()
    ) : this(
        store = store,
        rawPrefs = rawPrefs,
        ownPackageName = ownPackageName,
        installedLegacyPackagesProvider = { installedLegacyPackages },
        externalUsedLegacyPackagesProvider = { externalUsedLegacyPackages }
    )

    constructor(context: Context) : this(
        appContext = context.applicationContext ?: context,
        prefs = (context.applicationContext ?: context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    )

    private constructor(appContext: Context, prefs: SharedPreferences) : this(
        store = SharedPreferencesStatsStore(prefs),
        rawPrefs = prefs,
        ownPackageName = appContext.packageName,
        installedLegacyPackagesProvider = { detectInstalledLegacyGamePackages(appContext) },
        externalUsedLegacyPackagesProvider = { detectExternalUsedLegacyGamePackages(appContext) }
    )

    init {
        ensureLegacyGamesMigrated()
    }

    fun isPassiveStatsTrackingEnabled(): Boolean =
        getBooleanPref(KEY_PASSIVE_STATS_TRACKING, DEFAULT_PASSIVE_STATS_TRACKING)

    fun setPassiveStatsTrackingEnabled(enabled: Boolean) {
        putBooleanPref(KEY_PASSIVE_STATS_TRACKING, enabled)
    }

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

    fun getThemeMode(): AppThemeMode =
        AppThemeMode.fromKey(store.getString(KEY_APP_THEME, null))

    fun setThemeMode(mode: AppThemeMode) {
        store.edit {
            putString(KEY_APP_THEME, mode.prefKey)
        }
    }

    fun getHiddenSpecialTargetKeys(): Set<String> {
        val raw = store.getString(KEY_HIDDEN_SPECIAL_TARGETS, "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { token ->
                BlockTarget.fromKey(token)?.takeIf { it.isBuiltInSpecial }?.key
            }
            .toSet()
    }

    fun isSpecialTargetHidden(target: BlockTarget): Boolean =
        target.isBuiltInSpecial && target.key in getHiddenSpecialTargetKeys()

    fun isForcedLockStatus(statusKind: TargetCardStatusKind?): Boolean =
        Companion.isForcedLockStatus(statusKind)

    fun setSpecialTargetHidden(
        target: BlockTarget,
        hidden: Boolean,
        currentStatusKind: TargetCardStatusKind? = null
    ): Boolean {
        if (!target.isBuiltInSpecial) return false
        if (hidden && isForcedLockStatus(currentStatusKind)) return false

        val updated = LinkedHashSet(getHiddenSpecialTargetKeys())
        if (hidden) {
            updated.add(target.key)
        } else {
            updated.remove(target.key)
        }
        val clean = updated.sorted()
        store.edit {
            if (clean.isEmpty()) {
                remove(KEY_HIDDEN_SPECIAL_TARGETS)
            } else {
                putString(KEY_HIDDEN_SPECIAL_TARGETS, clean.joinToString(","))
            }
        }
        if (hidden) {
            setTargetBlocked(target, false)
        }
        return true
    }

    fun getVisibleBuiltInSpecialTargets(): List<BlockTarget> =
        getOrderedSpecialTargets(includeHidden = false)

    fun getStatsHiddenTargetKeys(): Set<String> {
        val raw = store.getString(KEY_STATS_HIDDEN_TARGETS, "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .mapNotNull { BlockTarget.fromKey(it)?.key }
            .toSet()
    }

    fun setStatsHiddenTargetKeys(keys: Collection<String>) {
        val clean = keys.mapNotNull { BlockTarget.fromKey(it)?.key }
            .distinct()
            .sorted()
        store.edit {
            if (clean.isEmpty()) {
                remove(KEY_STATS_HIDDEN_TARGETS)
            } else {
                putString(KEY_STATS_HIDDEN_TARGETS, clean.joinToString(","))
            }
        }
    }

    fun isTargetVisibleInStats(target: BlockTarget): Boolean =
        target.key !in getStatsHiddenTargetKeys()

    fun setTargetVisibleInStats(target: BlockTarget, visible: Boolean) {
        val updated = LinkedHashSet(getStatsHiddenTargetKeys())
        if (visible) {
            updated.remove(target.key)
        } else {
            updated.add(target.key)
        }
        setStatsHiddenTargetKeys(updated)
    }

    fun getVisibleStatsTargets(candidates: List<BlockTarget>): List<BlockTarget> {
        val hidden = getStatsHiddenTargetKeys()
        if (hidden.isEmpty()) return candidates
        return candidates.filter { it.key !in hidden }
    }

    fun getOrderedSpecialTargets(includeHidden: Boolean = false): List<BlockTarget> {
        val raw = store.getString(KEY_SPECIAL_TARGET_ORDER, "") ?: ""
        val ordered = ArrayList<BlockTarget>(BlockTarget.builtInSpecialTargets.size)
        val seen = HashSet<BlockTarget>()
        if (raw.isNotBlank()) {
            for (token in raw.split(',')) {
                val target = BlockTarget.fromKey(token) ?: continue
                if (target.isBuiltInSpecial && seen.add(target)) {
                    ordered.add(target)
                }
            }
        }
        for (defaultTarget in BlockTarget.builtInSpecialTargets) {
            if (seen.add(defaultTarget)) {
                ordered.add(defaultTarget)
            }
        }
        if (includeHidden) return ordered
        val hiddenKeys = getHiddenSpecialTargetKeys()
        if (hiddenKeys.isEmpty()) return ordered
        return ordered.filter { it.key !in hiddenKeys }
    }

    fun setSpecialTargetOrder(targets: List<BlockTarget>) {
        val normalized = ArrayList<BlockTarget>(BlockTarget.builtInSpecialTargets.size)
        val seen = HashSet<BlockTarget>()
        for (target in targets) {
            if (target.isBuiltInSpecial && seen.add(target)) {
                normalized.add(target)
            }
        }
        for (defaultTarget in BlockTarget.builtInSpecialTargets) {
            if (seen.add(defaultTarget)) {
                normalized.add(defaultTarget)
            }
        }
        store.edit {
            putString(KEY_SPECIAL_TARGET_ORDER, normalized.joinToString(",") { it.key })
        }
    }

    @Synchronized
    fun getOrderedSelectedAppTargets(): List<BlockTarget.GenericApp> {
        val selected = getSelectedAppTargets()
        if (selected.size <= 1) return selected
        val raw = store.getString(KEY_APP_CARD_ORDER, "") ?: ""
        if (raw.isBlank()) return selected

        val selectedByKey = selected.associateBy { it.key }
        val ordered = ArrayList<BlockTarget.GenericApp>(selected.size)
        val seen = HashSet<String>(selected.size)
        for (token in raw.split(',')) {
            val resolved = (BlockTarget.fromKey(token) as? BlockTarget.GenericApp)
                ?: BlockTarget.forAppPackage(token)
                ?: continue
            val match = selectedByKey[resolved.key] ?: continue
            if (seen.add(match.key)) {
                ordered.add(match)
            }
        }
        for (target in selected) {
            if (seen.add(target.key)) {
                ordered.add(target)
            }
        }
        return ordered
    }

    fun setAppCardOrder(targets: List<BlockTarget.GenericApp>) {
        val cleanKeys = targets.map { it.key }.distinct()
        store.edit {
            if (cleanKeys.isEmpty()) {
                remove(KEY_APP_CARD_ORDER)
            } else {
                putString(KEY_APP_CARD_ORDER, cleanKeys.joinToString(","))
            }
        }
    }

    fun getBlockerSectionOrder(): List<BlockerSectionId> {
        val raw = store.getString(KEY_BLOCKER_SECTION_ORDER, "") ?: ""
        val ordered = ArrayList<BlockerSectionId>(BlockerSectionId.DEFAULT_ORDER.size)
        val seen = HashSet<BlockerSectionId>()
        if (raw.isNotBlank()) {
            for (token in raw.split(',')) {
                val id = BlockerSectionId.fromKey(token) ?: continue
                if (seen.add(id)) {
                    ordered.add(id)
                }
            }
        }
        for (defaultId in BlockerSectionId.DEFAULT_ORDER) {
            if (seen.add(defaultId)) {
                ordered.add(defaultId)
            }
        }
        return ordered
    }

    fun setBlockerSectionOrder(order: List<BlockerSectionId>) {
        val normalized = ArrayList<BlockerSectionId>(BlockerSectionId.DEFAULT_ORDER.size)
        val seen = HashSet<BlockerSectionId>()
        for (id in order) {
            if (seen.add(id)) {
                normalized.add(id)
            }
        }
        for (defaultId in BlockerSectionId.DEFAULT_ORDER) {
            if (seen.add(defaultId)) {
                normalized.add(defaultId)
            }
        }
        store.edit {
            putString(KEY_BLOCKER_SECTION_ORDER, normalized.joinToString(",") { it.prefKey })
        }
    }

    fun getMainTabOrder(): List<MainTabId> {
        val raw = store.getString(KEY_MAIN_TAB_ORDER, "") ?: ""
        val ordered = ArrayList<MainTabId>(MainTabId.DEFAULT_ORDER.size)
        val seen = HashSet<MainTabId>()
        if (raw.isNotBlank()) {
            for (token in raw.split(',')) {
                val id = MainTabId.fromKey(token) ?: continue
                if (seen.add(id)) {
                    ordered.add(id)
                }
            }
        }
        for (defaultId in MainTabId.DEFAULT_ORDER) {
            if (seen.add(defaultId)) {
                ordered.add(defaultId)
            }
        }
        return ordered
    }

    fun setMainTabOrder(order: List<MainTabId>) {
        val normalized = ArrayList<MainTabId>(MainTabId.DEFAULT_ORDER.size)
        val seen = HashSet<MainTabId>()
        for (id in order) {
            if (seen.add(id)) {
                normalized.add(id)
            }
        }
        for (defaultId in MainTabId.DEFAULT_ORDER) {
            if (seen.add(defaultId)) {
                normalized.add(defaultId)
            }
        }
        store.edit {
            putString(KEY_MAIN_TAB_ORDER, normalized.joinToString(",") { it.prefKey })
        }
    }

    fun resetDisplayCustomization() {
        store.edit {
            remove(KEY_APP_THEME)
            remove(KEY_HIDDEN_SPECIAL_TARGETS)
            remove(KEY_STATS_HIDDEN_TARGETS)
            remove(KEY_SPECIAL_TARGET_ORDER)
            remove(KEY_APP_CARD_ORDER)
            remove(KEY_BLOCKER_SECTION_ORDER)
            remove(KEY_MAIN_TAB_ORDER)
        }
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

    fun isYoutubeVideosBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_YOUTUBE_VIDEOS, DEFAULT_YOUTUBE_VIDEOS_ENABLED)

    fun setYoutubeVideosBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_YOUTUBE_VIDEOS, enabled)
    }

    fun isTikTokBlocked(): Boolean =
        getBooleanPref(KEY_BLOCK_TIKTOK, DEFAULT_ENABLED)

    fun setTikTokBlocked(enabled: Boolean) {
        putBooleanPref(KEY_BLOCK_TIKTOK, enabled)
    }

    fun isTargetBlocked(target: BlockTarget): Boolean {
        ensureLegacyGamesMigrated()
        return when (target) {
            BlockTarget.InstagramReels -> isInstagramReelsBlocked()
            BlockTarget.YoutubeShorts -> isYoutubeShortsBlocked()
            BlockTarget.YoutubeVideos -> isYoutubeVideosBlocked()
            BlockTarget.TikTok -> isTikTokBlocked()
            is BlockTarget.GenericApp ->
                getBooleanPref(targetToggleKey(target), target.defaultManualBlocked)
        }
    }

    fun setTargetBlocked(target: BlockTarget, enabled: Boolean) {
        ensureLegacyGamesMigrated()
        when (target) {
            BlockTarget.InstagramReels -> setInstagramReelsBlocked(enabled)
            BlockTarget.YoutubeShorts -> setYoutubeShortsBlocked(enabled)
            BlockTarget.YoutubeVideos -> setYoutubeVideosBlocked(enabled)
            BlockTarget.TikTok -> setTikTokBlocked(enabled)
            is BlockTarget.GenericApp -> putBooleanPref(targetToggleKey(target), enabled)
        }
    }

    /** Persists several manual toggles in a single write (one listener notification). */
    fun setTargetsBlocked(changes: Map<BlockTarget, Boolean>) {
        if (changes.isEmpty()) return
        ensureLegacyGamesMigrated()
        val prefs = rawPrefs
        if (prefs != null) {
            val editor = prefs.edit()
            for ((target, enabled) in changes) {
                editor.putBoolean(targetToggleKey(target), enabled)
            }
            editor.apply()
        } else {
            store.edit {
                for ((target, enabled) in changes) {
                    putInt(targetToggleKey(target), if (enabled) 1 else 0)
                }
            }
        }
    }

    /** Target keys excluded from the grouped toggle. Empty by default: every active target is included. */
    fun getBulkToggleExcludedKeys(): Set<String> {
        val raw = store.getString(KEY_BULK_TOGGLE_EXCLUDED, "") ?: ""
        if (raw.isBlank()) return emptySet()
        return raw.split(',')
            .map { it.trim() }
            .filter { BlockTarget.fromKey(it) != null }
            .toSet()
    }

    fun setBulkToggleExcludedKeys(keys: Collection<String>) {
        val clean = keys.map { it.trim() }
            .filter { BlockTarget.fromKey(it) != null }
            .distinct()
            .sorted()
        store.edit {
            if (clean.isEmpty()) {
                remove(KEY_BULK_TOGGLE_EXCLUDED)
            } else {
                putString(KEY_BULK_TOGGLE_EXCLUDED, clean.joinToString(","))
            }
        }
    }

    fun isIncludedInBulkToggle(target: BlockTarget): Boolean =
        target.key !in getBulkToggleExcludedKeys()

    fun getBulkToggleTargets(activeTargets: List<BlockTarget> = getActiveTargets()): List<BlockTarget> =
        BulkToggleEngine.resolveIncludedTargets(activeTargets, getBulkToggleExcludedKeys())

    @Synchronized
    fun getSelectedAppPackages(): List<String> {
        ensureLegacyGamesMigrated()
        val raw = store.getString(KEY_SELECTED_APP_PACKAGES, "") ?: ""
        return parsePackageList(raw)
    }

    @Synchronized
    fun getSelectedAppTargets(): List<BlockTarget.GenericApp> =
        getSelectedAppPackages().mapNotNull { BlockTarget.forAppPackage(it) }

    @Synchronized
    fun isAppSelected(packageName: String?): Boolean {
        val normalized = sanitizeSelectablePackage(packageName) ?: return false
        return normalized in getSelectedAppPackages()
    }

    @Synchronized
    fun setSelectedAppPackages(packages: Collection<String>) {
        ensureLegacyGamesMigrated()
        val existingSet = getSelectedAppPackages().toSet()
        val sanitized = ArrayList<String>(packages.size)
        val seen = LinkedHashSet<String>(packages.size)
        for (pkg in packages) {
            val clean = sanitizeSelectablePackage(pkg) ?: continue
            if (seen.add(clean)) {
                sanitized.add(clean)
            }
        }
        val allKeys = store.allKeys()
        for (pkg in sanitized) {
            if (pkg !in existingSet) {
                val target = BlockTarget.forAppPackage(pkg) ?: continue
                val toggleKey = targetToggleKey(target)
                if (toggleKey !in allKeys) {
                    putBooleanPref(toggleKey, DEFAULT_ENABLED)
                }
            }
        }
        store.edit {
            putString(KEY_SELECTED_APP_PACKAGES, sanitized.joinToString(","))
        }
    }

    @Synchronized
    fun addSelectedApp(packageName: String, cachedLabel: String? = null): Boolean {
        val clean = sanitizeSelectablePackage(packageName) ?: return false
        if (!cachedLabel.isNullOrBlank()) {
            cacheAppLabel(clean, cachedLabel)
        }
        val current = getSelectedAppPackages()
        if (clean in current) return false
        setSelectedAppPackages(current + clean)
        return true
    }

    @Synchronized
    fun removeSelectedApp(packageName: String): Boolean {
        val clean = packageName.trim()
        if (clean.isEmpty()) return false
        val current = getSelectedAppPackages()
        if (clean !in current) return false
        setSelectedAppPackages(current.filterNot { it == clean })
        return true
    }

    @Synchronized
    fun toggleSelectedApp(
        packageName: String,
        selected: Boolean,
        cachedLabel: String? = null
    ) {
        if (selected) {
            addSelectedApp(packageName, cachedLabel)
        } else {
            removeSelectedApp(packageName)
        }
    }

    @Synchronized
    fun getActiveTargets(): List<BlockTarget> =
        BlockTarget.builtInSpecialTargets + getSelectedAppTargets()

    @Synchronized
    fun getAllManualStates(
        targets: Collection<BlockTarget> = getActiveTargets()
    ): Map<BlockTarget, Boolean> {
        ensureLegacyGamesMigrated()
        val result = LinkedHashMap<BlockTarget, Boolean>(targets.size)
        for (target in targets) {
            result[target] = isTargetBlocked(target)
        }
        return result
    }

    fun cacheAppLabel(packageName: String, label: String) {
        val cleanPkg = packageName.trim()
        val cleanLabel = label.trim()
        if (cleanPkg.isEmpty() || cleanLabel.isEmpty()) return
        BlockTarget.putCachedMemoryLabel(cleanPkg, cleanLabel)
        val key = "$PREFIX_APP_LABEL$cleanPkg"
        if (store.getString(key, null) == cleanLabel) return
        store.edit {
            putString(key, cleanLabel)
        }
    }

    /** Persists multiple app labels in a single batch write, skipping unchanged entries. */
    fun cacheAppLabels(labels: Map<String, String>) {
        if (labels.isEmpty()) return
        val pending = LinkedHashMap<String, String>()
        for ((rawPkg, rawLabel) in labels) {
            val cleanPkg = rawPkg.trim()
            val cleanLabel = rawLabel.trim()
            if (cleanPkg.isEmpty() || cleanLabel.isEmpty()) continue
            BlockTarget.putCachedMemoryLabel(cleanPkg, cleanLabel)
            val key = "$PREFIX_APP_LABEL$cleanPkg"
            if (store.getString(key, null) != cleanLabel) {
                pending[key] = cleanLabel
            }
        }
        if (pending.isEmpty()) return
        store.edit {
            for ((key, value) in pending) {
                putString(key, value)
            }
        }
    }

    fun getCachedAppLabel(packageName: String): String? {
        val cleanPkg = packageName.trim()
        if (cleanPkg.isEmpty()) return null
        return store.getString("$PREFIX_APP_LABEL$cleanPkg", null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }

    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        rawPrefs?.unregisterOnSharedPreferenceChangeListener(listener)
    }

    @Synchronized
    private fun ensureLegacyGamesMigrated() {
        if (store.getInt(KEY_LEGACY_GAMES_MIGRATED_V1, 0) == 1) return

        val installedLegacyPackages = installedLegacyPackagesProvider()
        val externalUsedLegacyPackages = externalUsedLegacyPackagesProvider()

        val allKeys = store.allKeys()
        val existingSelected = parsePackageList(store.getString(KEY_SELECTED_APP_PACKAGES, "") ?: "")
        val selectedSet = LinkedHashSet<String>(existingSelected)
        val legacyKeysToRemove = ArrayList<String>(3)

        for ((legacyKey, pkg) in BlockTarget.LEGACY_GAME_KEYS_TO_PACKAGES) {
            val legacyToggleKey = legacyGameToggleKey(legacyKey)
            val canonicalTarget = BlockTarget.forAppPackage(pkg) ?: continue
            val canonicalToggleKey = targetToggleKey(canonicalTarget)
            val hadLegacyToggle = legacyToggleKey in allKeys
            val hadCanonicalToggle = canonicalToggleKey in allKeys

            if (hadLegacyToggle) {
                val legacyEnabled = getBooleanPref(legacyToggleKey, DEFAULT_ENABLED)
                if (!hadCanonicalToggle) {
                    putBooleanPref(canonicalToggleKey, legacyEnabled)
                }
                legacyKeysToRemove.add(legacyToggleKey)
            }

            val shouldIncludeByDefault = hadLegacyToggle ||
                hadCanonicalToggle ||
                pkg in installedLegacyPackages ||
                pkg in externalUsedLegacyPackages

            if (shouldIncludeByDefault) {
                val clean = sanitizeSelectablePackage(pkg)
                if (clean != null) {
                    selectedSet.add(clean)
                }
            }
        }

        store.edit {
            for (legacyKey in legacyKeysToRemove) {
                remove(legacyKey)
            }
            if (selectedSet.isNotEmpty() || KEY_SELECTED_APP_PACKAGES in allKeys) {
                putString(KEY_SELECTED_APP_PACKAGES, selectedSet.joinToString(","))
            }
            putInt(KEY_LEGACY_GAMES_MIGRATED_V1, 1)
        }
    }

    private fun parsePackageList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val result = ArrayList<String>()
        val seen = HashSet<String>()
        for (token in raw.split(',')) {
            val clean = sanitizeSelectablePackage(token) ?: continue
            if (seen.add(clean)) {
                result.add(clean)
            }
        }
        return result
    }

    private fun sanitizeSelectablePackage(rawPackage: String?): String? {
        val trimmed = rawPackage?.trim() ?: return null
        if (BlockTarget.isExcludedPackage(trimmed, ownPackageName)) return null
        return BlockTarget.forAppPackage(trimmed)?.packageName
    }

    private fun getBooleanPref(key: String, defaultValue: Boolean): Boolean {
        val prefs = rawPrefs
        return if (prefs != null) {
            runCatching { prefs.getBoolean(key, defaultValue) }.getOrElse {
                store.getInt(key, if (defaultValue) 1 else 0) != 0
            }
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
        const val KEY_SELECTED_APP_PACKAGES = "selected_app_packages"
        const val KEY_BULK_TOGGLE_EXCLUDED = "bulk_toggle_excluded_targets"
        const val KEY_LEGACY_GAMES_MIGRATED_V1 = "legacy_games_migrated_v1"

        const val KEY_APP_THEME = "app_theme"
        const val KEY_HIDDEN_SPECIAL_TARGETS = "hidden_special_targets"
        const val KEY_STATS_HIDDEN_TARGETS = "stats_hidden_targets"
        const val KEY_SPECIAL_TARGET_ORDER = "special_target_order"
        const val KEY_APP_CARD_ORDER = "app_card_order"
        const val KEY_BLOCKER_SECTION_ORDER = "blocker_section_order"
        const val KEY_MAIN_TAB_ORDER = "main_tab_order"
        const val KEY_PASSIVE_STATS_TRACKING = "passive_stats_tracking"

        fun isForcedLockStatus(statusKind: TargetCardStatusKind?): Boolean =
            statusKind == TargetCardStatusKind.LOCKED_POMODORO ||
                statusKind == TargetCardStatusKind.LOCKED_ROUTINE ||
                statusKind == TargetCardStatusKind.LOCKED_QUOTA

        const val LANG_FR = "fr"
        const val LANG_EN = "en"

        const val KEY_BLOCK_INSTAGRAM_REELS = "block_instagram_reels"
        const val KEY_BLOCK_YOUTUBE_SHORTS = "block_youtube_shorts"
        const val KEY_BLOCK_YOUTUBE_VIDEOS = "block_youtube_videos"
        const val KEY_BLOCK_TIKTOK = "block_tiktok"

        const val KEY_BLOCK_BRAWL_STARS = "block_brawl_stars"
        const val KEY_BLOCK_CLASH_OF_CLANS = "block_clash_of_clans"
        const val KEY_BLOCK_CLASH_ROYALE = "block_clash_royale"

        private const val PREFIX_BLOCK_TARGET = "block_"
        const val PREFIX_APP_LABEL = "app_label_"

        const val DEFAULT_ENABLED = true
        const val DEFAULT_YOUTUBE_VIDEOS_ENABLED = false
        const val DEFAULT_ONBOARDING_COMPLETED = false
        const val DEFAULT_PASSIVE_STATS_TRACKING = false

        fun targetToggleKey(target: BlockTarget): String = when (target) {
            BlockTarget.InstagramReels -> KEY_BLOCK_INSTAGRAM_REELS
            BlockTarget.YoutubeShorts -> KEY_BLOCK_YOUTUBE_SHORTS
            BlockTarget.YoutubeVideos -> KEY_BLOCK_YOUTUBE_VIDEOS
            BlockTarget.TikTok -> KEY_BLOCK_TIKTOK
            is BlockTarget.GenericApp -> "$PREFIX_BLOCK_TARGET${target.key}"
        }

        private fun legacyGameToggleKey(legacyKey: String): String =
            "$PREFIX_BLOCK_TARGET$legacyKey"

        private fun detectInstalledLegacyGamePackages(context: Context): Set<String> {
            val found = LinkedHashSet<String>(3)
            for (pkg in BlockTarget.LEGACY_GAME_PACKAGES_TO_KEYS.keys) {
                if (BlockTarget.isPackageInstalled(context, pkg)) {
                    found.add(pkg)
                }
            }
            return found
        }

        private fun detectExternalUsedLegacyGamePackages(context: Context): Set<String> {
            val found = LinkedHashSet<String>(3)
            val statsKeys = runCatching {
                context.getSharedPreferences(BlockerStatsPreferences.PREFS_NAME, Context.MODE_PRIVATE)
                    .all.keys
            }.getOrDefault(emptySet())
            val quotaPrefs = runCatching {
                context.getSharedPreferences(DailyQuotaPreferences.PREFS_NAME, Context.MODE_PRIVATE)
            }.getOrNull()
            val focusPrefs = runCatching {
                context.getSharedPreferences(FocusSchedulePreferences.PREFS_NAME, Context.MODE_PRIVATE)
            }.getOrNull()
            val routinesV2Raw = focusPrefs?.getString(FocusSchedulePreferences.KEY_ROUTINES_V2, "") ?: ""

            for ((legacyKey, pkg) in BlockTarget.LEGACY_GAME_KEYS_TO_PACKAGES) {
                val canonicalKey = "${BlockTarget.APP_KEY_PREFIX}$pkg"

                val inStats = statsKeys.any { k ->
                    k.endsWith("_$legacyKey") ||
                        k.endsWith("_$canonicalKey") ||
                        k == "last_blocked_${legacyKey}_epoch_ms" ||
                        k == "last_time_${legacyKey}_epoch_ms" ||
                        k == "last_blocked_${canonicalKey}_epoch_ms" ||
                        k == "last_time_${canonicalKey}_epoch_ms" ||
                        k.startsWith("hour_blocks_${legacyKey}_") ||
                        k.startsWith("hour_time_${legacyKey}_") ||
                        k.startsWith("hour_blocks_${canonicalKey}_") ||
                        k.startsWith("hour_time_${canonicalKey}_")
                }
                if (inStats) {
                    found.add(pkg)
                    continue
                }

                val inQuota = quotaPrefs != null && (
                    runCatching { quotaPrefs.getInt("daily_limit_$legacyKey", 0) > 0 }.getOrDefault(false) ||
                        runCatching { quotaPrefs.getInt("consumed_seconds_$legacyKey", 0) > 0 }.getOrDefault(false) ||
                        runCatching { quotaPrefs.getInt("daily_limit_$canonicalKey", 0) > 0 }.getOrDefault(false) ||
                        runCatching { quotaPrefs.getInt("consumed_seconds_$canonicalKey", 0) > 0 }.getOrDefault(false)
                    )
                if (inQuota) {
                    found.add(pkg)
                    continue
                }

                val inLegacyRoutine = focusPrefs != null &&
                    !focusPrefs.getString("routines_$legacyKey", null).isNullOrBlank()
                val inRoutinesV2 = routinesV2Raw.isNotBlank() &&
                    routinesV2Raw.lineSequence().any { line ->
                        val fields = line.split('|')
                        fields.size == 7 && fields[5].split(',').any { token ->
                            val t = token.trim()
                            t == legacyKey || t == canonicalKey
                        }
                    }
                if (inLegacyRoutine || inRoutinesV2) {
                    found.add(pkg)
                }
            }
            return found
        }
    }
}
