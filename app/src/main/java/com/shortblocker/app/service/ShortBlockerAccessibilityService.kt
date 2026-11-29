package com.shortblocker.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.TextView
import com.shortblocker.app.data.ActiveBlockDecision
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.FocusSchedulePreferences
import com.shortblocker.app.data.TimeSlot
import java.time.LocalTime

/**
 * Ultra-low-overhead [AccessibilityService]:
 * - Dynamically restricts `serviceInfo.packageNames` and `eventTypes` to active switches only.
 * - Blocks enabled games on `TYPE_WINDOW_STATE_CHANGED` via `GLOBAL_ACTION_HOME` without touching `rootInActiveWindow`.
 * - Intercepts Instagram Reels and YouTube Shorts within ~35 ms using context-aware navigation
 *   (in-place Home tab switch on dedicated tabs vs `GLOBAL_ACTION_BACK` on stacked feed/DM players)
 *   to prevent audio bursts, visual flashes, and double jumps.
 */
class ShortBlockerAccessibilityService : AccessibilityService() {

    private lateinit var preferences: BlockerPreferences
    private lateinit var statsPreferences: BlockerStatsPreferences
    private lateinit var focusPreferences: FocusSchedulePreferences

    @Volatile
    private var blockInstagramReels = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockYoutubeShorts = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockBrawlStars = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockClashOfClans = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockClashRoyale = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var focusEndEpochMs = 0L

    @Volatile
    private var routinesByTarget: Map<BlockTarget, List<TimeSlot>> = emptyMap()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeOverlayView: View? = null
    private var cancelOverlayRunnable: Runnable? = null

    private var lastShortRedirectElapsedMs = 0L
    private var lastGameRedirectElapsedMs = 0L

    private var lastInstagramActivityClass: String? = null
    private var sawInstagramNonReelsScreen = false
    private var consecutiveInstagramBackAttempts = 0
    private var consecutiveYoutubeBackAttempts = 0

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            syncPreferencesAndServiceFilter()
        }

    override fun onServiceConnected() {
        super.onServiceConnected()
        preferences = BlockerPreferences(this)
        statsPreferences = BlockerStatsPreferences(this)
        focusPreferences = FocusSchedulePreferences(this)
        preferences.registerListener(preferenceListener)
        focusPreferences.registerListener(preferenceListener)
        syncPreferencesAndServiceFilter()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterPrefListener()
        clearPendingToast()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        unregisterPrefListener()
        clearPendingToast()
        super.onDestroy()
    }

    private fun unregisterPrefListener() {
        if (::preferences.isInitialized) {
            preferences.unregisterListener(preferenceListener)
        }
        if (::focusPreferences.isInitialized) {
            focusPreferences.unregisterListener(preferenceListener)
        }
    }

    override fun onInterrupt() {
        // Nothing to interrupt.
    }

    /**
     * Updates cached flags and pushes the narrowest possible package & event filter
     * to `system_server` so disabled apps generate zero Binder wakeups.
     */
    private fun syncPreferencesAndServiceFilter() {
        if (!::preferences.isInitialized) return

        val insta = preferences.isInstagramReelsBlocked()
        val youtube = preferences.isYoutubeShortsBlocked()
        val brawl = preferences.isBrawlStarsBlocked()
        val coc = preferences.isClashOfClansBlocked()
        val royale = preferences.isClashRoyaleBlocked()

        blockInstagramReels = insta
        blockYoutubeShorts = youtube
        blockBrawlStars = brawl
        blockClashOfClans = coc
        blockClashRoyale = royale

        val loadedRoutines = if (::focusPreferences.isInitialized) {
            focusEndEpochMs = focusPreferences.getFocusEndEpochMs()
            focusPreferences.getAllRoutines()
        } else {
            focusEndEpochMs = 0L
            emptyMap()
        }
        routinesByTarget = loadedRoutines

        val pomodoroActive = focusEndEpochMs > System.currentTimeMillis()
        val listenInsta = pomodoroActive || insta || loadedRoutines[BlockTarget.INSTAGRAM_REELS].orEmpty().isNotEmpty()
        val listenYoutube = pomodoroActive || youtube || loadedRoutines[BlockTarget.YOUTUBE_SHORTS].orEmpty().isNotEmpty()
        val listenBrawl = pomodoroActive || brawl || loadedRoutines[BlockTarget.BRAWL_STARS].orEmpty().isNotEmpty()
        val listenCoc = pomodoroActive || coc || loadedRoutines[BlockTarget.CLASH_OF_CLANS].orEmpty().isNotEmpty()
        val listenRoyale = pomodoroActive || royale || loadedRoutines[BlockTarget.CLASH_ROYALE].orEmpty().isNotEmpty()

        val info = serviceInfo ?: return
        val desiredPackages = BlockerSelectors.buildActivePackageNames(
            instagramReels = listenInsta,
            youtubeShorts = listenYoutube,
            brawlStars = listenBrawl,
            clashOfClans = listenCoc,
            clashRoyale = listenRoyale
        )
        val desiredEventTypes = BlockerSelectors.buildActiveEventTypes(
            instagramReels = listenInsta,
            youtubeShorts = listenYoutube,
            anyGameEnabled = listenBrawl || listenCoc || listenRoyale
        )
        val desiredFlags = if (listenInsta || listenYoutube) {
            AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
        } else {
            0
        }

        val currentPackages = info.packageNames
        if (currentPackages == null ||
            !currentPackages.contentEquals(desiredPackages) ||
            info.eventTypes != desiredEventTypes ||
            info.flags != desiredFlags
        ) {
            info.packageNames = desiredPackages
            info.eventTypes = desiredEventTypes
            info.flags = desiredFlags
            serviceInfo = info
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val packageName = event.packageName?.toString() ?: return

        // 1. Game blockers: act strictly on TYPE_WINDOW_STATE_CHANGED, never touch rootInActiveWindow.
        if (isTrackedGamePackage(packageName)) {
            if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
            if (isTransientWidgetClass(event.className)) return
            val gameTarget = gameTargetForPackage(packageName) ?: return
            val decision = evaluateTargetBlock(gameTarget)
            if (!decision.isBlocked) return

            val now = SystemClock.elapsedRealtime()
            if (BlockerSelectors.isInCooldown(now, lastGameRedirectElapsedMs)) return
            lastGameRedirectElapsedMs = now
            performGlobalAction(GLOBAL_ACTION_HOME)
            recordBlockSafely(gameTarget)
            showBriefBlockToast(gameTarget, decision)
            return
        }

        // 2. Short-video blockers (Instagram Reels & YouTube Shorts).
        val isInstagram = packageName == BlockerSelectors.PACKAGE_INSTAGRAM
        val isYoutube = packageName == BlockerSelectors.PACKAGE_YOUTUBE
        if (!isInstagram && !isYoutube) return

        val shortTarget = if (isInstagram) BlockTarget.INSTAGRAM_REELS else BlockTarget.YOUTUBE_SHORTS
        val decision = evaluateTargetBlock(shortTarget)
        if (!decision.isBlocked) return

        val className = event.className
        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            isIgnorableContentTick(event.contentChangeTypes, className)
        ) {
            return
        }

        if (isInstagram && eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (!className.isNullOrEmpty() && !isTransientWidgetClass(className)) {
                lastInstagramActivityClass = className.toString()
            }
        }

        val now = SystemClock.elapsedRealtime()
        if (BlockerSelectors.isInCooldown(now, lastShortRedirectElapsedMs)) return

        val root = rootInActiveWindow ?: return
        try {
            if (root.packageName?.toString() != packageName) return

            if (isInstagram) {
                handleInstagram(root, now, decision)
            } else {
                handleYoutube(root, now, decision)
            }
        } finally {
            root.safeRecycle()
        }
    }

    private fun isTrackedGamePackage(packageName: String): Boolean =
        packageName == BlockerSelectors.PACKAGE_BRAWL_STARS ||
            packageName == BlockerSelectors.PACKAGE_CLASH_OF_CLANS ||
            packageName == BlockerSelectors.PACKAGE_CLASH_ROYALE

    private fun isManualEnabled(target: BlockTarget): Boolean = when (target) {
        BlockTarget.INSTAGRAM_REELS -> blockInstagramReels
        BlockTarget.YOUTUBE_SHORTS -> blockYoutubeShorts
        BlockTarget.BRAWL_STARS -> blockBrawlStars
        BlockTarget.CLASH_OF_CLANS -> blockClashOfClans
        BlockTarget.CLASH_ROYALE -> blockClashRoyale
    }

    private fun evaluateTargetBlock(target: BlockTarget): ActiveBlockDecision {
        val nowEpochMs = System.currentTimeMillis()
        val endEpochMs = focusEndEpochMs
        if (endEpochMs > 0L && nowEpochMs >= endEpochMs) {
            focusEndEpochMs = 0L
            if (::focusPreferences.isInitialized) {
                focusPreferences.stopPomodoro()
            }
            syncPreferencesAndServiceFilter()
        }
        return FocusScheduleEngine.evaluateBlock(
            isManualEnabled = isManualEnabled(target),
            focusEndEpochMs = focusEndEpochMs,
            routines = routinesByTarget[target].orEmpty(),
            nowEpochMs = nowEpochMs,
            nowTime = LocalTime.now()
        )
    }

    private fun showBriefBlockToast(target: BlockTarget, decision: ActiveBlockDecision) {
        val message = FocusScheduleEngine.formatBlockToastMessage(target.displayName, decision)
        mainHandler.post {
            cancelOverlayRunnable?.let { mainHandler.removeCallbacks(it) }
            removeActiveOverlayLocked()

            val windowManager = getSystemService(WindowManager::class.java) ?: return@post
            val density = resources.displayMetrics.density
            val hPad = (16 * density).toInt()
            val vPad = (9 * density).toInt()

            val pillView = TextView(this).apply {
                text = message
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setPadding(hPad, vPad, hPad, vPad)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 24f * density
                    setColor(Color.BLACK)
                    setStroke((1 * density).toInt().coerceAtLeast(1), 0x4DFFFFFF)
                }
                elevation = 4f * density
            }

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = (76 * density).toInt()
            }

            try {
                windowManager.addView(pillView, params)
                activeOverlayView = pillView
            } catch (_: Exception) {
                activeOverlayView = null
                return@post
            }

            val cancelRunnable = Runnable {
                if (activeOverlayView === pillView) {
                    removeActiveOverlayLocked()
                }
            }
            cancelOverlayRunnable = cancelRunnable
            mainHandler.postDelayed(cancelRunnable, BRIEF_TOAST_DURATION_MS)
        }
    }

    private fun clearPendingToast() {
        mainHandler.post {
            cancelOverlayRunnable?.let { mainHandler.removeCallbacks(it) }
            cancelOverlayRunnable = null
            removeActiveOverlayLocked()
        }
    }

    private fun removeActiveOverlayLocked() {
        val view = activeOverlayView ?: return
        activeOverlayView = null
        try {
            getSystemService(WindowManager::class.java)?.removeViewImmediate(view)
        } catch (_: Exception) {
            // View was already detached or window manager is tearing down.
        }
    }

    private fun gameTargetForPackage(packageName: String): BlockTarget? = when (packageName) {
        BlockerSelectors.PACKAGE_BRAWL_STARS -> BlockTarget.BRAWL_STARS
        BlockerSelectors.PACKAGE_CLASH_OF_CLANS -> BlockTarget.CLASH_OF_CLANS
        BlockerSelectors.PACKAGE_CLASH_ROYALE -> BlockTarget.CLASH_ROYALE
        else -> null
    }

    private fun recordBlockSafely(target: BlockTarget) {
        if (::statsPreferences.isInitialized) {
            statsPreferences.recordBlock(target)
        }
    }

    private fun isTransientWidgetClass(className: CharSequence?): Boolean {
        if (className.isNullOrEmpty()) return false
        val name = className.toString()
        return name.startsWith("android.widget.") || name.startsWith("android.view.")
    }

    /**
     * Skips timeline/caption ticks (SeekBar, ProgressBar, pure text-only mutations)
     * that cannot represent opening a Reels or Shorts player.
     */
    private fun isIgnorableContentTick(contentChangeTypes: Int, className: CharSequence?): Boolean {
        if (className == "android.widget.ProgressBar" || className == "android.widget.SeekBar") {
            return true
        }
        return contentChangeTypes == AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT
    }

    private fun handleInstagram(
        root: AccessibilityNodeInfo,
        now: Long,
        decision: ActiveBlockDecision
    ) {
        val isReelsTabSelected = isNodeSelectedAndVisible(root, BlockerSelectors.INSTAGRAM_REELS_TAB_ID)
        val isReelsActive = isReelsTabSelected ||
            hasAnyVisibleNodeWithId(root, BlockerSelectors.INSTAGRAM_REELS_VIEW_IDS)

        if (!isReelsActive) {
            sawInstagramNonReelsScreen = true
            consecutiveInstagramBackAttempts = 0
            if (hasAnyVisibleNodeWithId(root, BlockerSelectors.INSTAGRAM_HOME_TAB_IDS)) {
                lastInstagramActivityClass = null
            }
            return
        }

        lastShortRedirectElapsedMs = now

        // Case 1: User tapped the dedicated Reels tab -> switch to Home tab in-place (zero flash).
        if (isReelsTabSelected) {
            consecutiveInstagramBackAttempts = 0
            if (!tryClickInstagramHomeTab(root)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            recordBlockSafely(BlockTarget.INSTAGRAM_REELS)
            showBriefBlockToast(BlockTarget.INSTAGRAM_REELS, decision)
            return
        }

        // Case 2: Cold external deep link -> click Home tab if present, else jump to Home with NO_ANIMATION.
        val isExternalEntry =
            BlockerSelectors.isExternalLinkActivity(lastInstagramActivityClass) ||
                !sawInstagramNonReelsScreen
        if (isExternalEntry) {
            consecutiveInstagramBackAttempts = 0
            if (!tryClickInstagramHomeTab(root) && !tryRelaunchInstagramHome()) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            recordBlockSafely(BlockTarget.INSTAGRAM_REELS)
            showBriefBlockToast(BlockTarget.INSTAGRAM_REELS, decision)
            return
        }

        // Case 3: Stacked Reel opened from Feed, Explore, or DM -> pop overlay cleanly via BACK first.
        if (consecutiveInstagramBackAttempts == 0) {
            consecutiveInstagramBackAttempts = 1
            performGlobalAction(GLOBAL_ACTION_BACK)
            recordBlockSafely(BlockTarget.INSTAGRAM_REELS)
            showBriefBlockToast(BlockTarget.INSTAGRAM_REELS, decision)
            return
        }

        consecutiveInstagramBackAttempts = 0
        if (!tryClickInstagramHomeTab(root) && !tryRelaunchInstagramHome()) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun tryClickInstagramHomeTab(root: AccessibilityNodeInfo): Boolean {
        for (homeId in BlockerSelectors.INSTAGRAM_HOME_TAB_IDS) {
            val nodes = root.findAccessibilityNodeInfosByViewId(homeId)
            if (nodes.isNotEmpty()) {
                try {
                    for (i in nodes.indices) {
                        val node = nodes[i]
                        if (node.isVisibleToUser && !node.isSelected && clickSelfOrClickableAncestor(node)) {
                            return true
                        }
                    }
                } finally {
                    nodes.recycleAll()
                }
            }
        }

        val tabBars = root.findAccessibilityNodeInfosByViewId(BlockerSelectors.INSTAGRAM_TAB_BAR_ID)
        if (tabBars.isNotEmpty()) {
            try {
                for (i in tabBars.indices) {
                    if (clickMatchingTabInSubtree(tabBars[i], BlockerSelectors.INSTAGRAM_HOME_DESCRIPTIONS)) {
                        return true
                    }
                }
            } finally {
                tabBars.recycleAll()
            }
        }
        return false
    }

    private fun tryRelaunchInstagramHome(): Boolean {
        val launchIntent = packageManager.getLaunchIntentForPackage(BlockerSelectors.PACKAGE_INSTAGRAM)
            ?: return false
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_NO_ANIMATION
        )
        return try {
            startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun handleYoutube(
        root: AccessibilityNodeInfo,
        now: Long,
        decision: ActiveBlockDecision
    ) {
        val isShortsTabSelected = isYoutubeShortsTabSelected(root)
        val isShortsActive = isShortsTabSelected ||
            hasAnyVisibleNodeWithId(root, BlockerSelectors.YOUTUBE_SHORTS_VIEW_IDS)

        if (!isShortsActive) {
            consecutiveYoutubeBackAttempts = 0
            return
        }

        lastShortRedirectElapsedMs = now

        // Case 1: Dedicated Shorts tab selected in bottom pivot bar -> click Home tab in-place.
        if (isShortsTabSelected) {
            consecutiveYoutubeBackAttempts = 0
            if (!tryClickYoutubeHomeTab(root)) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
            recordBlockSafely(BlockTarget.YOUTUBE_SHORTS)
            showBriefBlockToast(BlockTarget.YOUTUBE_SHORTS, decision)
            return
        }

        // Case 2: Short opened from Feed, Search, or external link -> pop player immediately via BACK.
        if (consecutiveYoutubeBackAttempts == 0) {
            consecutiveYoutubeBackAttempts = 1
            performGlobalAction(GLOBAL_ACTION_BACK)
            recordBlockSafely(BlockTarget.YOUTUBE_SHORTS)
            showBriefBlockToast(BlockTarget.YOUTUBE_SHORTS, decision)
            return
        }

        consecutiveYoutubeBackAttempts = 0
        if (!tryClickYoutubeHomeTab(root)) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun isYoutubeShortsTabSelected(root: AccessibilityNodeInfo): Boolean {
        val pivotBars = root.findAccessibilityNodeInfosByViewId(BlockerSelectors.YOUTUBE_PIVOT_BAR_ID)
        if (pivotBars.isEmpty()) return false
        try {
            for (i in pivotBars.indices) {
                if (hasSelectedTabInSubtree(pivotBars[i], BlockerSelectors.YOUTUBE_SHORTS_DESCRIPTIONS)) {
                    return true
                }
            }
            return false
        } finally {
            pivotBars.recycleAll()
        }
    }

    private fun tryClickYoutubeHomeTab(root: AccessibilityNodeInfo): Boolean {
        val pivotBars = root.findAccessibilityNodeInfosByViewId(BlockerSelectors.YOUTUBE_PIVOT_BAR_ID)
        if (pivotBars.isEmpty()) return false
        try {
            for (i in pivotBars.indices) {
                if (clickMatchingTabInSubtree(pivotBars[i], BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS)) {
                    return true
                }
            }
            return false
        } finally {
            pivotBars.recycleAll()
        }
    }

    private fun hasAnyVisibleNodeWithId(root: AccessibilityNodeInfo, viewIds: Array<String>): Boolean {
        for (viewId in viewIds) {
            val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
            if (nodes.isEmpty()) continue
            try {
                for (i in nodes.indices) {
                    if (nodes[i].isVisibleToUser) return true
                }
            } finally {
                nodes.recycleAll()
            }
        }
        return false
    }

    private fun isNodeSelectedAndVisible(root: AccessibilityNodeInfo, viewId: String): Boolean {
        val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
        if (nodes.isEmpty()) return false
        try {
            for (i in nodes.indices) {
                val node = nodes[i]
                if (node.isVisibleToUser && node.isSelected) return true
            }
            return false
        } finally {
            nodes.recycleAll()
        }
    }

    private fun hasSelectedTabInSubtree(
        container: AccessibilityNodeInfo,
        targets: Set<String>
    ): Boolean = anyDescendant(container, MAX_TAB_TREE_DEPTH) { node ->
        node.isVisibleToUser &&
            node.isSelected &&
            (BlockerSelectors.matchesTabLabel(node.contentDescription, targets) ||
                BlockerSelectors.matchesTabLabel(node.text, targets))
    }

    private fun clickMatchingTabInSubtree(
        container: AccessibilityNodeInfo,
        targets: Set<String>
    ): Boolean = anyDescendant(container, MAX_TAB_TREE_DEPTH) { node ->
        if (!node.isVisibleToUser || node.isSelected) {
            false
        } else {
            val matches = BlockerSelectors.matchesTabLabel(node.contentDescription, targets) ||
                BlockerSelectors.matchesTabLabel(node.text, targets)
            matches && clickSelfOrClickableAncestor(node)
        }
    }

    /**
     * Zero-allocation depth-bounded recursive search.
     * Lazily fetches children (Home tab is typically index 0) and recycles every child in `finally`.
     */
    private fun anyDescendant(
        parent: AccessibilityNodeInfo,
        remainingDepth: Int,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        if (remainingDepth <= 0) return false
        val count = parent.childCount
        for (i in 0 until count) {
            val child = parent.getChild(i) ?: continue
            try {
                if (predicate(child) || anyDescendant(child, remainingDepth - 1, predicate)) {
                    return true
                }
            } finally {
                child.safeRecycle()
            }
        }
        return false
    }

    private fun clickSelfOrClickableAncestor(node: AccessibilityNodeInfo): Boolean {
        if (node.isClickable) {
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }

        var current = node.parent
        var depth = 0
        while (current != null && depth < MAX_ANCESTOR_DEPTH) {
            if (current.isClickable) {
                val clicked = current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                current.safeRecycle()
                return clicked
            }
            val next = current.parent
            current.safeRecycle()
            current = next
            depth++
        }
        current?.safeRecycle()
        return false
    }

    private fun List<AccessibilityNodeInfo>.recycleAll() {
        for (i in indices) {
            this[i].safeRecycle()
        }
    }

    @Suppress("DEPRECATION")
    private fun AccessibilityNodeInfo.safeRecycle() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                recycle()
            } catch (_: IllegalStateException) {
                // Already recycled by framework.
            }
        }
    }

    private companion object {
        const val MAX_TAB_TREE_DEPTH = 4
        const val MAX_ANCESTOR_DEPTH = 4
        const val BRIEF_TOAST_DURATION_MS = 1_000L
    }
}
