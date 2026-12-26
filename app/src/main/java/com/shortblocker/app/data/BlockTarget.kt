package com.shortblocker.app.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import com.shortblocker.app.R
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Hybrid blocking target model supporting:
 * - Built-in special targets (surgical feeds/players and multi-package TikTok).
 * - User-selected generic global applications identified by `app:<packageName>`.
 */
sealed class BlockTarget : Comparable<BlockTarget> {

    abstract val key: String
    abstract val supportsScrolls: Boolean
    abstract val isBuiltInSpecial: Boolean
    abstract val isSurgical: Boolean
    abstract val defaultManualBlocked: Boolean
    abstract val fallbackDisplayName: String
    abstract val packageNames: Set<String>

    /**
     * Kept as an alias for [supportsScrolls]: true only for vertical short-video feeds
     * (`instagram_reels`, `youtube_shorts`, `tiktok`), never for `youtube_videos` or `app:<pkg>`.
     */
    val isShortVideo: Boolean
        get() = supportsScrolls

    val displayName: String
        get() = fallbackDisplayName

    @StringRes
    open fun labelResOrNull(): Int? = null

    open fun getDisplayName(context: Context): String {
        labelResOrNull()?.let { return context.getString(it) }
        return fallbackDisplayName
    }

    override fun compareTo(other: BlockTarget): Int {
        val thisOrder = builtInSortIndex(this)
        val otherOrder = builtInSortIndex(other)
        if (thisOrder != otherOrder) {
            return thisOrder.compareTo(otherOrder)
        }
        return this.key.compareTo(other.key)
    }

    data object InstagramReels : BlockTarget() {
        override val key: String = KEY_INSTAGRAM_REELS
        override val supportsScrolls: Boolean = true
        override val isBuiltInSpecial: Boolean = true
        override val isSurgical: Boolean = true
        override val defaultManualBlocked: Boolean = true
        override val fallbackDisplayName: String = "Insta Reels"
        override val packageNames: Set<String> = setOf(PACKAGE_INSTAGRAM)

        @StringRes
        override fun labelResOrNull(): Int = R.string.label_insta_reels
    }

    data object YoutubeShorts : BlockTarget() {
        override val key: String = KEY_YOUTUBE_SHORTS
        override val supportsScrolls: Boolean = true
        override val isBuiltInSpecial: Boolean = true
        override val isSurgical: Boolean = true
        override val defaultManualBlocked: Boolean = true
        override val fallbackDisplayName: String = "YouTube Shorts"
        override val packageNames: Set<String> = setOf(PACKAGE_YOUTUBE)

        @StringRes
        override fun labelResOrNull(): Int = R.string.label_youtube_shorts
    }

    data object YoutubeVideos : BlockTarget() {
        override val key: String = KEY_YOUTUBE_VIDEOS
        override val supportsScrolls: Boolean = false
        override val isBuiltInSpecial: Boolean = true
        override val isSurgical: Boolean = true
        override val defaultManualBlocked: Boolean = false
        override val fallbackDisplayName: String = "YouTube Videos"
        override val packageNames: Set<String> = setOf(PACKAGE_YOUTUBE)

        @StringRes
        override fun labelResOrNull(): Int = R.string.label_youtube_videos
    }

    data object TikTok : BlockTarget() {
        override val key: String = KEY_TIKTOK
        override val supportsScrolls: Boolean = true
        override val isBuiltInSpecial: Boolean = true
        override val isSurgical: Boolean = false
        override val defaultManualBlocked: Boolean = true
        override val fallbackDisplayName: String = "TikTok"
        override val packageNames: Set<String> = TIKTOK_PACKAGES

        @StringRes
        override fun labelResOrNull(): Int = R.string.label_tiktok
    }

    data class GenericApp(val packageName: String) : BlockTarget() {
        init {
            require(isValidPackageName(packageName)) {
                "Invalid Android package name: $packageName"
            }
            require(!isSpecialManagedPackage(packageName)) {
                "Package is managed as a built-in special target: $packageName"
            }
        }

        override val key: String = "$APP_KEY_PREFIX$packageName"
        override val supportsScrolls: Boolean = false
        override val isBuiltInSpecial: Boolean = false
        override val isSurgical: Boolean = false
        override val defaultManualBlocked: Boolean = true
        override val fallbackDisplayName: String =
            LEGACY_GAME_FALLBACK_NAMES[packageName] ?: humanizePackageSegment(packageName)
        override val packageNames: Set<String> = setOf(packageName)

        @StringRes
        override fun labelResOrNull(): Int? = when (packageName) {
            PACKAGE_BRAWL_STARS -> R.string.label_brawl_stars
            PACKAGE_CLASH_OF_CLANS -> R.string.label_clash_of_clans
            PACKAGE_CLASH_ROYALE -> R.string.label_clash_royale
            else -> null
        }

        override fun getDisplayName(context: Context): String {
            getCachedMemoryLabel(packageName)?.let { return it }
            resolveInstalledAppLabel(context, packageName)?.let { liveLabel ->
                putCachedMemoryLabel(packageName, liveLabel)
                return liveLabel
            }
            BlockerPreferences(context).getCachedAppLabel(packageName)?.let { cached ->
                putCachedMemoryLabel(packageName, cached)
                return cached
            }
            labelResOrNull()?.let { return context.getString(it) }
            return fallbackDisplayName
        }
    }

    companion object {
        const val APP_KEY_PREFIX = "app:"

        private val inMemoryAppLabels = ConcurrentHashMap<String, String>()

        fun getCachedMemoryLabel(packageName: String): String? =
            inMemoryAppLabels[packageName.trim()]

        fun putCachedMemoryLabel(packageName: String, label: String) {
            val cleanPkg = packageName.trim()
            val cleanLabel = label.trim()
            if (cleanPkg.isNotEmpty() && cleanLabel.isNotEmpty()) {
                inMemoryAppLabels[cleanPkg] = cleanLabel
            }
        }

        fun clearCachedMemoryLabels() {
            inMemoryAppLabels.clear()
        }

        const val KEY_INSTAGRAM_REELS = "instagram_reels"
        const val KEY_YOUTUBE_SHORTS = "youtube_shorts"
        const val KEY_YOUTUBE_VIDEOS = "youtube_videos"
        const val KEY_TIKTOK = "tiktok"

        const val LEGACY_KEY_BRAWL_STARS = "brawl_stars"
        const val LEGACY_KEY_CLASH_OF_CLANS = "clash_of_clans"
        const val LEGACY_KEY_CLASH_ROYALE = "clash_royale"

        const val PACKAGE_INSTAGRAM = "com.instagram.android"
        const val PACKAGE_YOUTUBE = "com.google.android.youtube"
        const val PACKAGE_TIKTOK_MUSICAL = "com.zhiliaoapp.musically"
        const val PACKAGE_TIKTOK_TRILL = "com.ss.android.ugc.trill"
        const val PACKAGE_TIKTOK_GO = "com.zhiliaoapp.musically.go"

        val TIKTOK_PACKAGES: Set<String> = setOf(
            PACKAGE_TIKTOK_MUSICAL,
            PACKAGE_TIKTOK_TRILL,
            PACKAGE_TIKTOK_GO
        )

        val SPECIAL_MANAGED_PACKAGES: Set<String> = buildSet {
            add(PACKAGE_INSTAGRAM)
            add(PACKAGE_YOUTUBE)
            addAll(TIKTOK_PACKAGES)
        }

        /**
         * Critical system packages that must never be offered or blocked as generic apps.
         */
        val STATIC_EXCLUDED_SYSTEM_PACKAGES: Set<String> = setOf(
            "com.android.settings",
            "com.android.systemui",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.miui.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.samsung.android.permissioncontroller",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.dialer",
            "com.google.android.dialer",
            "com.samsung.android.dialer",
            "com.samsung.android.incallui",
            "com.android.incallui",
            "com.android.emergency",
            "com.google.android.apps.safetyhub",
            "com.sec.android.app.emergencylauncher"
        )

        const val PACKAGE_BRAWL_STARS = "com.supercell.brawlstars"
        const val PACKAGE_CLASH_OF_CLANS = "com.supercell.clashofclans"
        const val PACKAGE_CLASH_ROYALE = "com.supercell.clashroyale"

        val LEGACY_GAME_KEYS_TO_PACKAGES: Map<String, String> = linkedMapOf(
            LEGACY_KEY_BRAWL_STARS to PACKAGE_BRAWL_STARS,
            LEGACY_KEY_CLASH_OF_CLANS to PACKAGE_CLASH_OF_CLANS,
            LEGACY_KEY_CLASH_ROYALE to PACKAGE_CLASH_ROYALE
        )

        val LEGACY_GAME_PACKAGES_TO_KEYS: Map<String, String> = linkedMapOf(
            PACKAGE_BRAWL_STARS to LEGACY_KEY_BRAWL_STARS,
            PACKAGE_CLASH_OF_CLANS to LEGACY_KEY_CLASH_OF_CLANS,
            PACKAGE_CLASH_ROYALE to LEGACY_KEY_CLASH_ROYALE
        )

        private val LEGACY_GAME_FALLBACK_NAMES: Map<String, String> = mapOf(
            PACKAGE_BRAWL_STARS to "Brawl Stars",
            PACKAGE_CLASH_OF_CLANS to "Clash of Clans",
            PACKAGE_CLASH_ROYALE to "Clash Royale"
        )

        val INSTAGRAM_REELS: BlockTarget
            get() = InstagramReels
        val YOUTUBE_SHORTS: BlockTarget
            get() = YoutubeShorts
        val YOUTUBE_VIDEOS: BlockTarget
            get() = YoutubeVideos
        val TIKTOK: BlockTarget
            get() = TikTok

        val BRAWL_STARS: GenericApp by lazy { GenericApp(PACKAGE_BRAWL_STARS) }
        val CLASH_OF_CLANS: GenericApp by lazy { GenericApp(PACKAGE_CLASH_OF_CLANS) }
        val CLASH_ROYALE: GenericApp by lazy { GenericApp(PACKAGE_CLASH_ROYALE) }

        val builtInSpecialTargets: List<BlockTarget> by lazy {
            listOf(
                InstagramReels,
                YoutubeShorts,
                YoutubeVideos,
                TikTok
            )
        }

        val scrollCapableTargets: List<BlockTarget> by lazy {
            listOf(
                InstagramReels,
                YoutubeShorts,
                TikTok
            )
        }

        val shortVideoTargets: List<BlockTarget>
            get() = scrollCapableTargets

        val legacyGameTargets: List<GenericApp> by lazy {
            listOf(
                BRAWL_STARS,
                CLASH_OF_CLANS,
                CLASH_ROYALE
            )
        }

        val gameTargets: List<GenericApp>
            get() = legacyGameTargets

        fun isSpecialManagedPackage(packageName: String?): Boolean =
            packageName != null && packageName.trim() in SPECIAL_MANAGED_PACKAGES

        fun isExcludedPackage(packageName: String?, ownPackageName: String? = null): Boolean {
            val normalized = packageName?.trim() ?: return true
            if (normalized.isEmpty()) return true
            if (ownPackageName != null && normalized == ownPackageName.trim()) return true
            return normalized in SPECIAL_MANAGED_PACKAGES ||
                normalized in STATIC_EXCLUDED_SYSTEM_PACKAGES
        }

        fun isValidPackageName(packageName: String?): Boolean {
            val trimmed = packageName?.trim() ?: return false
            if (trimmed.length < 3 || !trimmed.contains('.')) return false
            val segments = trimmed.split('.')
            if (segments.size < 2 || segments.any { it.isEmpty() }) return false
            for (segment in segments) {
                val first = segment[0]
                if (!first.isLetter() && first != '_') return false
                for (ch in segment) {
                    if (!ch.isLetterOrDigit() && ch != '_') return false
                }
            }
            return true
        }

        fun forAppPackage(packageName: String?): GenericApp? {
            val normalized = packageName?.trim() ?: return null
            if (!isValidPackageName(normalized)) return null
            if (isSpecialManagedPackage(normalized)) return null
            if (normalized in STATIC_EXCLUDED_SYSTEM_PACKAGES) return null
            return when (normalized) {
                PACKAGE_BRAWL_STARS -> BRAWL_STARS
                PACKAGE_CLASH_OF_CLANS -> CLASH_OF_CLANS
                PACKAGE_CLASH_ROYALE -> CLASH_ROYALE
                else -> GenericApp(normalized)
            }
        }

        fun fromKey(rawKey: String?): BlockTarget? {
            val trimmed = rawKey?.trim() ?: return null
            if (trimmed.isEmpty()) return null
            return when (trimmed) {
                KEY_INSTAGRAM_REELS -> InstagramReels
                KEY_YOUTUBE_SHORTS -> YoutubeShorts
                KEY_YOUTUBE_VIDEOS -> YoutubeVideos
                KEY_TIKTOK -> TikTok
                LEGACY_KEY_BRAWL_STARS -> BRAWL_STARS
                LEGACY_KEY_CLASH_OF_CLANS -> CLASH_OF_CLANS
                LEGACY_KEY_CLASH_ROYALE -> CLASH_ROYALE
                else -> if (trimmed.startsWith(APP_KEY_PREFIX)) {
                    forAppPackage(trimmed.removePrefix(APP_KEY_PREFIX))
                } else {
                    null
                }
            }
        }

        fun resolveInstalledAppLabel(context: Context, packageName: String): String? =
            runCatching {
                val pm = context.packageManager
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(
                        packageName,
                        PackageManager.ApplicationInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(packageName, 0)
                }
                pm.getApplicationLabel(appInfo).toString().trim().takeIf { it.isNotEmpty() }
            }.getOrNull()

        fun isPackageInstalled(context: Context, packageName: String): Boolean =
            runCatching {
                val pm = context.packageManager
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(
                        packageName,
                        PackageManager.ApplicationInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(packageName, 0)
                }
                true
            }.getOrDefault(false)

        private fun builtInSortIndex(target: BlockTarget): Int = when (target) {
            InstagramReels -> 0
            YoutubeShorts -> 1
            YoutubeVideos -> 2
            TikTok -> 3
            is GenericApp -> 4
        }

        private fun humanizePackageSegment(packageName: String): String {
            val tail = packageName.substringAfterLast('.').trim()
            if (tail.isEmpty()) return packageName
            return tail.replace('_', ' ')
                .replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.ROOT) else ch.toString()
                }
        }
    }
}
