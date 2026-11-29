package com.shortblocker.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.shortblocker.app.data.BlockerPreferences

/**
 * Battery-conscious [AccessibilityService] scoped strictly to Instagram and YouTube.
 * Detects active Reels / Shorts playback and redirects the user back to the app's Home screen.
 */
class ShortBlockerAccessibilityService : AccessibilityService() {

    private lateinit var preferences: BlockerPreferences

    @Volatile
    private var blockInstagramReels = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockYoutubeShorts = BlockerPreferences.DEFAULT_ENABLED

    private var lastRedirectElapsedMs = 0L
    private var lastInstagramActivityClass: String? = null
    private var sawInstagramNonReelsScreen = false
    private var consecutiveInstagramBackAttempts = 0

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            when (key) {
                BlockerPreferences.KEY_BLOCK_INSTAGRAM_REELS ->
                    blockInstagramReels = preferences.isInstagramReelsBlocked()

                BlockerPreferences.KEY_BLOCK_YOUTUBE_SHORTS ->
                    blockYoutubeShorts = preferences.isYoutubeShortsBlocked()
            }
        }

    override fun onServiceConnected() {
        super.onServiceConnected()
        preferences = BlockerPreferences(this)
        blockInstagramReels = preferences.isInstagramReelsBlocked()
        blockYoutubeShorts = preferences.isYoutubeShortsBlocked()
        preferences.registerListener(preferenceListener)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        unregisterPrefListener()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        unregisterPrefListener()
        super.onDestroy()
    }

    private fun unregisterPrefListener() {
        if (::preferences.isInitialized) {
            preferences.unregisterListener(preferenceListener)
        }
    }

    override fun onInterrupt() {
        // No ongoing speech or feedback state to tear down.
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
        val isInstagram = packageName == BlockerSelectors.PACKAGE_INSTAGRAM
        val isYoutube = packageName == BlockerSelectors.PACKAGE_YOUTUBE
        if (!isInstagram && !isYoutube) return

        // Immediate short-circuit before touching the window hierarchy.
        if (isInstagram && !blockInstagramReels) return
        if (isYoutube && !blockYoutubeShorts) return

        if (isInstagram && eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val className = event.className?.toString()
            if (!className.isNullOrEmpty() &&
                !className.startsWith("android.widget.") &&
                !className.startsWith("android.view.")
            ) {
                lastInstagramActivityClass = className
            }
        }

        val now = SystemClock.elapsedRealtime()
        if (BlockerSelectors.isInCooldown(now, lastRedirectElapsedMs)) return

        val root = rootInActiveWindow ?: return
        try {
            if (root.packageName?.toString() != packageName) return

            if (isInstagram) {
                handleInstagram(root, now)
            } else {
                handleYoutube(root, now)
            }
        } finally {
            root.safeRecycle()
        }
    }

    private fun handleInstagram(root: AccessibilityNodeInfo, now: Long) {
        if (!isInstagramReelsActive(root)) {
            sawInstagramNonReelsScreen = true
            consecutiveInstagramBackAttempts = 0
            if (hasVisibleInstagramHomeTab(root)) {
                lastInstagramActivityClass = null
            }
            return
        }

        lastRedirectElapsedMs = now

        if (tryClickInstagramHomeTab(root)) {
            consecutiveInstagramBackAttempts = 0
            return
        }

        val shouldRelaunchHome =
            BlockerSelectors.isExternalLinkActivity(lastInstagramActivityClass) ||
                !sawInstagramNonReelsScreen ||
                consecutiveInstagramBackAttempts >= 1

        if (shouldRelaunchHome && tryRelaunchInstagramHome()) {
            consecutiveInstagramBackAttempts = 0
            return
        }

        consecutiveInstagramBackAttempts++
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    private fun isInstagramReelsActive(root: AccessibilityNodeInfo): Boolean {
        for (viewId in BlockerSelectors.INSTAGRAM_REELS_VIEW_IDS) {
            if (hasVisibleNodeWithId(root, viewId)) return true
        }
        return isNodeSelectedAndVisible(root, BlockerSelectors.INSTAGRAM_REELS_TAB_ID)
    }

    private fun hasVisibleInstagramHomeTab(root: AccessibilityNodeInfo): Boolean {
        for (homeId in BlockerSelectors.INSTAGRAM_HOME_TAB_IDS) {
            if (hasVisibleNodeWithId(root, homeId)) return true
        }
        return false
    }

    private fun tryClickInstagramHomeTab(root: AccessibilityNodeInfo): Boolean {
        for (homeId in BlockerSelectors.INSTAGRAM_HOME_TAB_IDS) {
            val nodes = root.findAccessibilityNodeInfosByViewId(homeId)
            try {
                for (node in nodes) {
                    if (node.isVisibleToUser && !node.isSelected && clickSelfOrClickableAncestor(node)) {
                        return true
                    }
                }
            } finally {
                nodes.recycleAll()
            }
        }

        val tabBars = root.findAccessibilityNodeInfosByViewId(BlockerSelectors.INSTAGRAM_TAB_BAR_ID)
        try {
            for (tabBar in tabBars) {
                if (clickMatchingTabInSubtree(tabBar, BlockerSelectors.INSTAGRAM_HOME_DESCRIPTIONS, maxDepth = 4)) {
                    return true
                }
            }
        } finally {
            tabBars.recycleAll()
        }
        return false
    }

    private fun tryRelaunchInstagramHome(): Boolean {
        val launchIntent = packageManager.getLaunchIntentForPackage(BlockerSelectors.PACKAGE_INSTAGRAM)
            ?: return false
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        )
        return try {
            startActivity(launchIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun handleYoutube(root: AccessibilityNodeInfo, now: Long) {
        if (!isYoutubeShortsActive(root)) return

        lastRedirectElapsedMs = now

        if (!tryClickYoutubeHomeTab(root)) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun isYoutubeShortsActive(root: AccessibilityNodeInfo): Boolean {
        for (viewId in BlockerSelectors.YOUTUBE_SHORTS_VIEW_IDS) {
            if (hasVisibleNodeWithId(root, viewId)) return true
        }

        val pivotBars = root.findAccessibilityNodeInfosByViewId(BlockerSelectors.YOUTUBE_PIVOT_BAR_ID)
        try {
            for (pivotBar in pivotBars) {
                if (hasSelectedTabInSubtree(pivotBar, BlockerSelectors.YOUTUBE_SHORTS_DESCRIPTIONS, maxDepth = 4)) {
                    return true
                }
            }
        } finally {
            pivotBars.recycleAll()
        }
        return false
    }

    private fun tryClickYoutubeHomeTab(root: AccessibilityNodeInfo): Boolean {
        val pivotBars = root.findAccessibilityNodeInfosByViewId(BlockerSelectors.YOUTUBE_PIVOT_BAR_ID)
        try {
            for (pivotBar in pivotBars) {
                if (clickMatchingTabInSubtree(pivotBar, BlockerSelectors.YOUTUBE_HOME_DESCRIPTIONS, maxDepth = 4)) {
                    return true
                }
            }
        } finally {
            pivotBars.recycleAll()
        }
        return false
    }

    private fun hasVisibleNodeWithId(root: AccessibilityNodeInfo, viewId: String): Boolean {
        val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
        try {
            return nodes.any { it.isVisibleToUser }
        } finally {
            nodes.recycleAll()
        }
    }

    private fun isNodeSelectedAndVisible(root: AccessibilityNodeInfo, viewId: String): Boolean {
        val nodes = root.findAccessibilityNodeInfosByViewId(viewId)
        try {
            return nodes.any { it.isVisibleToUser && it.isSelected }
        } finally {
            nodes.recycleAll()
        }
    }

    private fun hasSelectedTabInSubtree(
        container: AccessibilityNodeInfo,
        targets: Set<String>,
        maxDepth: Int
    ): Boolean {
        return traverseDirectChildren(container, maxDepth) { node ->
            node.isVisibleToUser &&
                node.isSelected &&
                (BlockerSelectors.matchesTabLabel(node.contentDescription, targets) ||
                    BlockerSelectors.matchesTabLabel(node.text, targets))
        }
    }

    private fun clickMatchingTabInSubtree(
        container: AccessibilityNodeInfo,
        targets: Set<String>,
        maxDepth: Int
    ): Boolean {
        return traverseDirectChildren(container, maxDepth) { node ->
            if (!node.isVisibleToUser || node.isSelected) {
                false
            } else {
                val matches = BlockerSelectors.matchesTabLabel(node.contentDescription, targets) ||
                    BlockerSelectors.matchesTabLabel(node.text, targets)
                matches && clickSelfOrClickableAncestor(node)
            }
        }
    }

    /**
     * Breadth-first traversal over [container]'s children up to [maxDepth].
     * Never recycles [container] (owned by caller) and safely recycles every child fetched.
     */
    private fun traverseDirectChildren(
        container: AccessibilityNodeInfo,
        maxDepth: Int,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): Boolean {
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        val ownedNodes = mutableListOf<AccessibilityNodeInfo>()

        try {
            for (i in 0 until container.childCount) {
                val child = container.getChild(i) ?: continue
                ownedNodes.add(child)
                queue.add(child to 1)
            }

            while (queue.isNotEmpty()) {
                val (current, depth) = queue.removeFirst()
                if (predicate(current)) {
                    return true
                }
                if (depth < maxDepth) {
                    for (i in 0 until current.childCount) {
                        val grandChild = current.getChild(i) ?: continue
                        ownedNodes.add(grandChild)
                        queue.add(grandChild to (depth + 1))
                    }
                }
            }
            return false
        } finally {
            ownedNodes.recycleAll()
        }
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
        for (node in this) {
            node.safeRecycle()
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
        const val MAX_ANCESTOR_DEPTH = 4
    }
}
