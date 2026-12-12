package com.shortblocker.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.shortblocker.app.data.ActiveBlockDecision
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.FocusSchedulePreferences
import com.shortblocker.app.data.Routine
import com.shortblocker.app.data.SessionTimeAccumulator
import java.lang.ref.WeakReference
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.EnumMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Low-overhead [AccessibilityService] for blocking, quota enforcement, and session/scroll stats:
 * - Restricts `serviceInfo.packageNames` strictly to target packages (never null or wildcard).
 * - Blocks enabled games and TikTok on `TYPE_WINDOW_STATE_CHANGED` via `GLOBAL_ACTION_HOME`.
 * - Intercepts Instagram Reels and YouTube Shorts using context-aware navigation
 *   (in-place Home tab switch on dedicated tabs vs `GLOBAL_ACTION_BACK` on stacked players).
 * - Tracks unblocked active sessions with an exact quota expiry timer and a 5s watchdog
 *   active only while a session is running.
 */
class ShortBlockerAccessibilityService : AccessibilityService() {

    private data class ActiveSession(
        val target: BlockTarget,
        val packageName: String,
        var lastFlushedElapsedMs: Long,
        var lastObservedDate: LocalDate,
        var inactiveSinceElapsedMs: Long = 0L
    )

    private lateinit var preferences: BlockerPreferences
    private lateinit var statsPreferences: BlockerStatsPreferences
    private lateinit var focusPreferences: FocusSchedulePreferences
    private lateinit var quotaPreferences: DailyQuotaPreferences

    @Volatile
    private var blockInstagramReels = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockYoutubeShorts = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockTikTok = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockBrawlStars = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockClashOfClans = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var blockClashRoyale = BlockerPreferences.DEFAULT_ENABLED

    @Volatile
    private var focusEndEpochMs = 0L

    @Volatile
    private var routines: List<Routine> = emptyList()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeToast: Toast? = null

    private val lastRedirectElapsedByTarget = EnumMap<BlockTarget, Long>(BlockTarget::class.java)
    private val lastScrollElapsedByTarget = EnumMap<BlockTarget, Long>(BlockTarget::class.java)
    private val sessionTimeAccumulator = SessionTimeAccumulator()

    private var lastInstagramActivityClass: String? = null
    private var sawInstagramNonReelsScreen = false
    private var consecutiveInstagramBackAttempts = 0
    private var consecutiveYoutubeBackAttempts = 0

    private var activeSession: ActiveSession? = null
    private var isFlushingOrHandlingExpiry = false
    private var isScreenOffReceiverRegistered = false

    @Volatile
    private var isServiceConnected = false

    private val preferenceListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            if (!isServiceConnected) return@OnSharedPreferenceChangeListener
            if (Looper.myLooper() == Looper.getMainLooper()) {
                syncPreferencesAndServiceFilter()
            } else {
                mainHandler.post {
                    if (isServiceConnected) {
                        syncPreferencesAndServiceFilter()
                    }
                }
            }
        }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (!isServiceConnected) return
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> flushAndEndSession()
                Intent.ACTION_USER_PRESENT -> handleUserPresent()
            }
        }
    }

    private val quotaExpiryRunnable = Runnable {
        if (!isServiceConnected) return@Runnable
        val session = activeSession ?: return@Runnable
        isFlushingOrHandlingExpiry = true
        try {
            val nowElapsedMs = SystemClock.elapsedRealtime()
            val nowDateTime = LocalDateTime.now()
            val today = nowDateTime.toLocalDate()
            flushSessionElapsed(session, nowElapsedMs, nowDateTime)
            if (!::quotaPreferences.isInitialized) {
                clearActiveSessionOnly()
                return@Runnable
            }
            if (!quotaPreferences.isQuotaExhausted(session.target, today)) {
                session.lastObservedDate = today
                scheduleQuotaExpiryForSession(session, nowElapsedMs, nowDateTime)
                return@Runnable
            }

            clearActiveSessionOnly()
            val root = rootInActiveWindow ?: return@Runnable
            try {
                val currentPkg = root.packageName?.toString() ?: return@Runnable
                if (!isStillInTargetSession(session.target, currentPkg, root)) {
                    return@Runnable
                }
                val decision = evaluateTargetBlock(session.target, nowDateTime = nowDateTime)
                if (!decision.isBlocked) return@Runnable
                executeBlockFromForeground(session.target, root, decision)
            } finally {
                root.safeRecycle()
            }
        } finally {
            isFlushingOrHandlingExpiry = false
        }
    }

    private val sessionWatchdogRunnable = Runnable {
        if (!isServiceConnected) return@Runnable
        val session = activeSession ?: return@Runnable
        val nowElapsedMs = SystemClock.elapsedRealtime()
        val nowDateTime = LocalDateTime.now()
        val today = nowDateTime.toLocalDate()
        val dayChanged = today != session.lastObservedDate
        val shouldPeriodicFlush =
            (nowElapsedMs - session.lastFlushedElapsedMs) >= PERIODIC_FLUSH_INTERVAL_MS

        val root = rootInActiveWindow
        if (root == null) {
            val decision = evaluateTargetBlock(session.target, nowDateTime = nowDateTime)
            if (decision.isBlocked) {
                flushAndEndSession()
            } else {
                if (dayChanged || shouldPeriodicFlush) {
                    flushSessionElapsed(session, nowElapsedMs, nowDateTime)
                    if (dayChanged) {
                        session.lastObservedDate = today
                        scheduleQuotaExpiryForSession(session, nowElapsedMs, nowDateTime)
                    }
                }
                scheduleWatchdog()
            }
            return@Runnable
        }

        try {
            val currentPkg = root.packageName?.toString()
            if (currentPkg == SYSTEM_UI_PACKAGE) {
                val decision = evaluateTargetBlock(session.target, nowDateTime = nowDateTime)
                if (decision.isBlocked) {
                    flushAndEndSession()
                } else {
                    if (dayChanged || shouldPeriodicFlush) {
                        flushSessionElapsed(session, nowElapsedMs, nowDateTime)
                        if (dayChanged) {
                            session.lastObservedDate = today
                            scheduleQuotaExpiryForSession(session, nowElapsedMs, nowDateTime)
                        }
                    }
                    scheduleWatchdog()
                }
                return@Runnable
            }

            val stillInTarget =
                currentPkg != null && isStillInTargetSession(session.target, currentPkg, root)
            if (!stillInTarget) {
                val sameShortApp = currentPkg == session.packageName &&
                    (session.target == BlockTarget.INSTAGRAM_REELS ||
                        session.target == BlockTarget.YOUTUBE_SHORTS)
                val confirmedNonShort = sameShortApp &&
                    isConfirmedNonShortScreen(root, session.target == BlockTarget.INSTAGRAM_REELS)
                if (sameShortApp && !confirmedNonShort) {
                    if (session.inactiveSinceElapsedMs == 0L) {
                        session.inactiveSinceElapsedMs = nowElapsedMs
                    }
                    if ((nowElapsedMs - session.inactiveSinceElapsedMs) >= TRANSIENT_INACTIVE_GRACE_MS) {
                        val inactiveSince = session.inactiveSinceElapsedMs
                        val elapsedSinceInactive = (nowElapsedMs - inactiveSince).coerceAtLeast(0L)
                        val endEpochMs = (System.currentTimeMillis() - elapsedSinceInactive).coerceAtLeast(0L)
                        clearActiveSessionOnly()
                        flushSessionElapsed(
                            session = session,
                            nowElapsedMs = inactiveSince,
                            nowDateTime = nowDateTime,
                            nowEpochMs = endEpochMs
                        )
                        return@Runnable
                    }
                    scheduleWatchdog()
                    return@Runnable
                }
                flushAndEndSession()
                return@Runnable
            }
            session.inactiveSinceElapsedMs = 0L

            if (dayChanged || shouldPeriodicFlush) {
                flushSessionElapsed(session, nowElapsedMs, nowDateTime)
                if (dayChanged) {
                    session.lastObservedDate = today
                    scheduleQuotaExpiryForSession(session, nowElapsedMs, nowDateTime)
                }
            }

            val decision = evaluateTargetBlock(session.target, nowDateTime = nowDateTime)
            if (decision.isBlocked) {
                flushAndEndSession()
                executeBlockFromForeground(session.target, root, decision)
                return@Runnable
            }

            scheduleWatchdog()
        } finally {
            root.safeRecycle()
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        unregisterPrefListener()
        unregisterScreenOffReceiver()
        preferences = BlockerPreferences(this)
        statsPreferences = BlockerStatsPreferences(this)
        focusPreferences = FocusSchedulePreferences(this)
        quotaPreferences = DailyQuotaPreferences(this)
        preferences.registerListener(preferenceListener)
        focusPreferences.registerListener(preferenceListener)
        quotaPreferences.registerListener(preferenceListener)
        registerScreenOffReceiver()
        isServiceConnected = true
        activeInstanceRef.set(WeakReference(this))
        syncPreferencesAndServiceFilter()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cleanupOnTeardown()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cleanupOnTeardown()
        super.onDestroy()
    }

    private fun cleanupOnTeardown() {
        isServiceConnected = false
        val currentRef = activeInstanceRef.get()
        if (currentRef?.get() === this) {
            activeInstanceRef.compareAndSet(currentRef, null)
        }
        flushAndEndSession()
        sessionTimeAccumulator.clear()
        unregisterPrefListener()
        unregisterScreenOffReceiver()
        clearPendingToast()
        mainHandler.removeCallbacksAndMessages(null)
        lastInstagramActivityClass = null
        sawInstagramNonReelsScreen = false
        consecutiveInstagramBackAttempts = 0
        consecutiveYoutubeBackAttempts = 0
        lastRedirectElapsedByTarget.clear()
        lastScrollElapsedByTarget.clear()
    }

    private fun registerScreenOffReceiver() {
        if (isScreenOffReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenOffReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        isScreenOffReceiverRegistered = true
    }

    private fun unregisterScreenOffReceiver() {
        if (!isScreenOffReceiverRegistered) return
        try {
            unregisterReceiver(screenOffReceiver)
        } catch (_: IllegalArgumentException) {
            // Receiver already unregistered.
        } finally {
            isScreenOffReceiverRegistered = false
        }
    }

    private fun unregisterPrefListener() {
        if (::preferences.isInitialized) {
            preferences.unregisterListener(preferenceListener)
        }
        if (::focusPreferences.isInitialized) {
            focusPreferences.unregisterListener(preferenceListener)
        }
        if (::quotaPreferences.isInitialized) {
            quotaPreferences.unregisterListener(preferenceListener)
        }
    }

    override fun onInterrupt() {
        // Nothing to interrupt.
    }

    /**
     * Updates cached flags, keeps `serviceInfo.packageNames` strictly bounded to target packages,
     * toggles scroll event delivery, and updates the active quota timer if a session is running.
     */
    private fun syncPreferencesAndServiceFilter() {
        if (!::preferences.isInitialized) return

        val insta = preferences.isInstagramReelsBlocked()
        val youtube = preferences.isYoutubeShortsBlocked()
        val tiktok = preferences.isTikTokBlocked()
        val brawl = preferences.isBrawlStarsBlocked()
        val coc = preferences.isClashOfClansBlocked()
        val royale = preferences.isClashRoyaleBlocked()

        blockInstagramReels = insta
        blockYoutubeShorts = youtube
        blockTikTok = tiktok
        blockBrawlStars = brawl
        blockClashOfClans = coc
        blockClashRoyale = royale

        val loadedRoutines = if (::focusPreferences.isInitialized) {
            focusEndEpochMs = focusPreferences.getFocusEndEpochMs()
            focusPreferences.getRoutines()
        } else {
            focusEndEpochMs = 0L
            emptyList()
        }
        routines = loadedRoutines

        val pomodoroActive = focusEndEpochMs > System.currentTimeMillis()
        val trackScrolls = !pomodoroActive && (!insta || !youtube || !tiktok)

        if (!isFlushingOrHandlingExpiry) {
            val currentSession = activeSession
            if (currentSession != null) {
                scheduleQuotaExpiryForSession(currentSession)
            } else {
                mainHandler.removeCallbacks(quotaExpiryRunnable)
            }
        }

        val info = serviceInfo ?: return
        val desiredPackages = BlockerSelectors.buildActivePackageNames(
            instagramReels = true,
            youtubeShorts = true,
            tiktok = true,
            brawlStars = true,
            clashOfClans = true,
            clashRoyale = true
        )
        val desiredEventTypes = BlockerSelectors.buildActiveEventTypes(
            instagramReels = true,
            youtubeShorts = true,
            tiktok = true,
            anyGameEnabled = true,
            trackScrolls = trackScrolls
        )
        val desiredFlags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS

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
        if (event == null || !isServiceConnected) return

        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            eventType != AccessibilityEvent.TYPE_VIEW_SCROLLED
        ) {
            return
        }

        val packageName = event.packageName?.toString() ?: return

        val currentSession = activeSession
        if (currentSession != null &&
            eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            !isTransientWidgetClass(event.className) &&
            BlockerSelectors.targetForPackage(packageName) != currentSession.target
        ) {
            flushAndEndSession()
        }

        // 1. Game blockers & game session tracking (strictly TYPE_WINDOW_STATE_CHANGED, no root access).
        if (BlockerSelectors.isGamePackage(packageName)) {
            handleGameEvent(eventType, packageName, event.className)
            return
        }

        // 2. TikTok blocker, session tracking, and scroll counting.
        if (BlockerSelectors.isTikTokPackage(packageName)) {
            handleTikTokEvent(event, eventType, packageName)
            return
        }

        // 3. Instagram Reels & YouTube Shorts.
        val isInstagram = packageName == BlockerSelectors.PACKAGE_INSTAGRAM
        val isYoutube = packageName == BlockerSelectors.PACKAGE_YOUTUBE
        if (!isInstagram && !isYoutube) return

        handleShortVideoEvent(event, eventType, packageName, isInstagram)
    }

    private fun handleUserPresent() {
        if (!isServiceConnected) return
        val root = rootInActiveWindow ?: return
        try {
            val currentPkg = root.packageName?.toString() ?: return
            val target = BlockerSelectors.targetForPackage(currentPkg) ?: return
            if (!isStillInTargetSession(target, currentPkg, root)) return
            val decision = evaluateTargetBlock(target)
            if (decision.isBlocked) {
                flushAndEndSession()
                val now = SystemClock.elapsedRealtime()
                if (!isTargetInCooldown(target, now)) {
                    executeBlockFromForeground(target, root, decision)
                }
            } else {
                startOrContinueSession(target, currentPkg)
            }
        } finally {
            root.safeRecycle()
        }
    }

    private fun handleGameEvent(
        eventType: Int,
        packageName: String,
        className: CharSequence?
    ) {
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (isTransientWidgetClass(className)) return
        val gameTarget = BlockerSelectors.targetForPackage(packageName) ?: return
        val decision = evaluateTargetBlock(gameTarget)
        if (!decision.isBlocked) {
            startOrContinueSession(gameTarget, packageName)
            return
        }

        flushAndEndSession()
        val now = SystemClock.elapsedRealtime()
        if (isTargetInCooldown(gameTarget, now)) return
        markTargetRedirect(gameTarget, now)
        performGlobalAction(GLOBAL_ACTION_HOME)
        recordBlockSafely(gameTarget)
        showBriefBlockToast(gameTarget, decision)
    }

    private fun handleTikTokEvent(
        event: AccessibilityEvent,
        eventType: Int,
        packageName: String
    ) {
        if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            val decision = evaluateTargetBlock(BlockTarget.TIKTOK)
            if (!decision.isBlocked) {
                handleVideoScrollEvent(event, BlockTarget.TIKTOK, packageName)
            }
            return
        }

        if (eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
            if (isIgnorableContentTick(event.contentChangeTypes, event.className)) return
            val decision = evaluateTargetBlock(BlockTarget.TIKTOK)
            if (decision.isBlocked) {
                val now = SystemClock.elapsedRealtime()
                if (isTargetInCooldown(BlockTarget.TIKTOK, now)) return
                val root = rootInActiveWindow ?: return
                try {
                    if (!BlockerSelectors.isTikTokPackage(root.packageName?.toString())) return
                    flushAndEndSession()
                    markTargetRedirect(BlockTarget.TIKTOK, now)
                    performGlobalAction(GLOBAL_ACTION_HOME)
                    recordBlockSafely(BlockTarget.TIKTOK)
                    showBriefBlockToast(BlockTarget.TIKTOK, decision)
                } finally {
                    root.safeRecycle()
                }
            } else if (activeSession?.target != BlockTarget.TIKTOK) {
                val root = rootInActiveWindow ?: return
                try {
                    if (BlockerSelectors.isTikTokPackage(root.packageName?.toString())) {
                        startOrContinueSession(BlockTarget.TIKTOK, packageName)
                    }
                } finally {
                    root.safeRecycle()
                }
            }
            return
        }

        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (isTransientWidgetClass(event.className)) return

        val decision = evaluateTargetBlock(BlockTarget.TIKTOK)
        if (!decision.isBlocked) {
            startOrContinueSession(BlockTarget.TIKTOK, packageName)
            return
        }

        flushAndEndSession()
        val now = SystemClock.elapsedRealtime()
        if (isTargetInCooldown(BlockTarget.TIKTOK, now)) return
        markTargetRedirect(BlockTarget.TIKTOK, now)
        performGlobalAction(GLOBAL_ACTION_HOME)
        recordBlockSafely(BlockTarget.TIKTOK)
        showBriefBlockToast(BlockTarget.TIKTOK, decision)
    }

    private fun handleShortVideoEvent(
        event: AccessibilityEvent,
        eventType: Int,
        packageName: String,
        isInstagram: Boolean
    ) {
        val shortTarget = if (isInstagram) BlockTarget.INSTAGRAM_REELS else BlockTarget.YOUTUBE_SHORTS
        val decision = evaluateTargetBlock(shortTarget)

        if (eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            if (!decision.isBlocked) {
                handleVideoScrollEvent(event, shortTarget, packageName)
            }
            return
        }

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

        if (decision.isBlocked) {
            val now = SystemClock.elapsedRealtime()
            if (isTargetInCooldown(shortTarget, now)) return
            val root = rootInActiveWindow ?: return
            try {
                if (root.packageName?.toString() != packageName) return
                if (isInstagram) {
                    handleInstagramBlocked(root, now, decision)
                } else {
                    handleYoutubeBlocked(root, now, decision)
                }
            } finally {
                root.safeRecycle()
            }
        } else {
            val root = rootInActiveWindow ?: return
            try {
                if (root.packageName?.toString() != packageName) return
                val active = if (isInstagram) {
                    isInstagramReelsActive(root)
                } else {
                    isYoutubeShortsActive(root)
                }
                val nowElapsedMs = SystemClock.elapsedRealtime()
                if (active) {
                    startOrContinueSession(shortTarget, packageName)
                    activeSession?.takeIf { it.target == shortTarget }?.inactiveSinceElapsedMs = 0L
                } else {
                    val current = activeSession
                    if (current != null && current.target == shortTarget) {
                        val confirmedLeave =
                            (eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                                !isTransientWidgetClass(className)) ||
                                isConfirmedNonShortScreen(root, isInstagram)
                        if (confirmedLeave) {
                            if (isInstagram) {
                                markInstagramNonReelsScreen(root)
                            } else {
                                consecutiveYoutubeBackAttempts = 0
                            }
                            flushAndEndSession()
                        } else {
                            if (current.inactiveSinceElapsedMs == 0L) {
                                current.inactiveSinceElapsedMs = nowElapsedMs
                            } else if ((nowElapsedMs - current.inactiveSinceElapsedMs) >= TRANSIENT_INACTIVE_GRACE_MS) {
                                val inactiveSince = current.inactiveSinceElapsedMs
                                val elapsedSinceInactive = (nowElapsedMs - inactiveSince).coerceAtLeast(0L)
                                val endEpochMs = (System.currentTimeMillis() - elapsedSinceInactive).coerceAtLeast(0L)
                                clearActiveSessionOnly()
                                flushSessionElapsed(
                                    session = current,
                                    nowElapsedMs = inactiveSince,
                                    nowDateTime = LocalDateTime.now(),
                                    nowEpochMs = endEpochMs
                                )
                            }
                        }
                    } else {
                        if (isInstagram) {
                            markInstagramNonReelsScreen(root)
                        } else {
                            consecutiveYoutubeBackAttempts = 0
                        }
                    }
                }
            } finally {
                root.safeRecycle()
            }
        }
    }

    private fun handleVideoScrollEvent(
        event: AccessibilityEvent,
        target: BlockTarget,
        packageName: String
    ) {
        val sourceViewId = event.source?.let { s ->
            try {
                s.viewIdResourceName
            } finally {
                s.safeRecycle()
            }
        }
        if (!BlockerSelectors.isVideoFeedScrollEvent(target, sourceViewId, event.className)) {
            return
        }
        if (target != BlockTarget.TIKTOK && activeSession?.target != target) {
            if (!isShortPlayerVisibleInRoot(packageName, target == BlockTarget.INSTAGRAM_REELS)) {
                return
            }
        }

        val now = SystemClock.elapsedRealtime()
        val lastScrollElapsed = lastScrollElapsedByTarget[target] ?: 0L
        if (lastScrollElapsed > 0L && (now - lastScrollElapsed) in 0L until BlockerSelectors.SCROLL_DEBOUNCE_MS) {
            return
        }
        lastScrollElapsedByTarget[target] = now

        val nowDateTime = LocalDateTime.now()
        val nowEpochMs = System.currentTimeMillis()
        if (::statsPreferences.isInitialized) {
            statsPreferences.recordScroll(
                target = target,
                count = 1,
                date = nowDateTime.toLocalDate(),
                hourOfDay = nowDateTime.hour,
                nowEpochMs = nowEpochMs
            )
        }
        startOrContinueSession(target, packageName)
        val current = activeSession
        if (current != null && current.target == target) {
            current.inactiveSinceElapsedMs = 0L
            if ((now - current.lastFlushedElapsedMs) >= SCROLL_FLUSH_MIN_INTERVAL_MS) {
                flushSessionElapsed(current, now, nowDateTime, nowEpochMs)
                scheduleQuotaExpiryForSession(current, now, nowDateTime)
            }
        }
    }

    private fun isShortPlayerVisibleInRoot(packageName: String, isInstagram: Boolean): Boolean {
        val root = rootInActiveWindow ?: return false
        try {
            if (root.packageName?.toString() != packageName) return false
            return if (isInstagram) {
                isInstagramReelsActive(root)
            } else {
                isYoutubeShortsActive(root)
            }
        } finally {
            root.safeRecycle()
        }
    }

    private fun startOrContinueSession(target: BlockTarget, packageName: String) {
        val existing = activeSession
        if (existing != null && existing.target == target) {
            return
        }
        if (existing != null) {
            flushAndEndSession()
        }
        val nowElapsedMs = SystemClock.elapsedRealtime()
        val nowDateTime = LocalDateTime.now()
        val newSession = ActiveSession(
            target = target,
            packageName = packageName,
            lastFlushedElapsedMs = nowElapsedMs,
            lastObservedDate = nowDateTime.toLocalDate()
        )
        activeSession = newSession
        scheduleWatchdog()
        scheduleQuotaExpiryForSession(newSession, nowElapsedMs, nowDateTime)
    }

    private fun flushAndEndSession() {
        val session = activeSession ?: run {
            mainHandler.removeCallbacks(quotaExpiryRunnable)
            mainHandler.removeCallbacks(sessionWatchdogRunnable)
            return
        }
        clearActiveSessionOnly()
        flushSessionElapsed(session)
    }

    private fun clearActiveSessionOnly() {
        activeSession = null
        mainHandler.removeCallbacks(quotaExpiryRunnable)
        mainHandler.removeCallbacks(sessionWatchdogRunnable)
    }

    private fun flushSessionElapsed(
        session: ActiveSession,
        nowElapsedMs: Long = SystemClock.elapsedRealtime(),
        nowDateTime: LocalDateTime = LocalDateTime.now(),
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        val deltaMs = (nowElapsedMs - session.lastFlushedElapsedMs).coerceAtLeast(0L)
        session.lastFlushedElapsedMs = nowElapsedMs
        val deltaSeconds = sessionTimeAccumulator.addElapsedMs(session.target, deltaMs)
        if (deltaSeconds <= 0) return

        val remainderMs = sessionTimeAccumulator.pendingMs(session.target)
        val endWallMs = (nowEpochMs - remainderMs).coerceAtLeast(0L)

        val currentToday = nowDateTime.toLocalDate()
        val slices = FocusScheduleEngine.splitElapsedSecondsAcrossBoundaries(
            endEpochMs = endWallMs,
            totalSeconds = deltaSeconds
        )

        val wasFlushing = isFlushingOrHandlingExpiry
        isFlushingOrHandlingExpiry = true
        try {
            for (slice in slices) {
                if (::quotaPreferences.isInitialized && !slice.date.isBefore(currentToday)) {
                    quotaPreferences.addConsumedSeconds(
                        target = session.target,
                        deltaSeconds = slice.seconds,
                        today = slice.date
                    )
                }
                if (::statsPreferences.isInitialized) {
                    statsPreferences.recordTimeSeconds(
                        target = session.target,
                        deltaSeconds = slice.seconds,
                        date = slice.date,
                        hourOfDay = slice.hourOfDay,
                        nowEpochMs = nowEpochMs
                    )
                }
            }
            session.lastObservedDate = currentToday
        } finally {
            isFlushingOrHandlingExpiry = wasFlushing
        }
    }

    private fun scheduleQuotaExpiryForSession(
        session: ActiveSession,
        nowElapsedMs: Long = SystemClock.elapsedRealtime(),
        nowDateTime: LocalDateTime = LocalDateTime.now()
    ) {
        mainHandler.removeCallbacks(quotaExpiryRunnable)
        if (!::quotaPreferences.isInitialized) return
        val today = nowDateTime.toLocalDate()
        val remainingQuotaMs = quotaPreferences.getRemainingQuotaMs(session.target, today) ?: return
        val unflushedMs = ((nowElapsedMs - session.lastFlushedElapsedMs).coerceAtLeast(0L)) +
            sessionTimeAccumulator.pendingMs(session.target)
        val quotaDelayMs = (remainingQuotaMs - unflushedMs).coerceAtLeast(0L)
        val nextMidnight = today.plusDays(1).atStartOfDay()
        val untilMidnightMs = Duration.between(nowDateTime, nextMidnight).toMillis().coerceAtLeast(1L)
        val delayMs = minOf(quotaDelayMs, untilMidnightMs)
        mainHandler.postDelayed(quotaExpiryRunnable, delayMs)
    }

    private fun scheduleWatchdog() {
        mainHandler.removeCallbacks(sessionWatchdogRunnable)
        if (activeSession != null) {
            mainHandler.postDelayed(sessionWatchdogRunnable, WATCHDOG_INTERVAL_MS)
        }
    }

    private fun isStillInTargetSession(
        target: BlockTarget,
        currentPackage: String,
        root: AccessibilityNodeInfo
    ): Boolean = when (target) {
        BlockTarget.INSTAGRAM_REELS ->
            currentPackage == BlockerSelectors.PACKAGE_INSTAGRAM && isInstagramReelsActive(root)

        BlockTarget.YOUTUBE_SHORTS ->
            currentPackage == BlockerSelectors.PACKAGE_YOUTUBE && isYoutubeShortsActive(root)

        BlockTarget.TIKTOK ->
            BlockerSelectors.isTikTokPackage(currentPackage)

        BlockTarget.BRAWL_STARS,
        BlockTarget.CLASH_OF_CLANS,
        BlockTarget.CLASH_ROYALE ->
            BlockerSelectors.targetForPackage(currentPackage) == target
    }

    private fun executeBlockFromForeground(
        target: BlockTarget,
        root: AccessibilityNodeInfo,
        decision: ActiveBlockDecision
    ) {
        val now = SystemClock.elapsedRealtime()
        markTargetRedirect(target, now)
        when (target) {
            BlockTarget.INSTAGRAM_REELS -> {
                val isReelsTabSelected = isNodeSelectedAndVisible(root, BlockerSelectors.INSTAGRAM_REELS_TAB_ID)
                performInstagramBlock(root, isReelsTabSelected, decision)
            }

            BlockTarget.YOUTUBE_SHORTS -> {
                val isShortsTabSelected = isYoutubeShortsTabSelected(root)
                performYoutubeBlock(root, isShortsTabSelected, decision)
            }

            BlockTarget.TIKTOK -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
                recordBlockSafely(BlockTarget.TIKTOK)
                showBriefBlockToast(BlockTarget.TIKTOK, decision)
            }

            BlockTarget.BRAWL_STARS,
            BlockTarget.CLASH_OF_CLANS,
            BlockTarget.CLASH_ROYALE -> {
                performGlobalAction(GLOBAL_ACTION_HOME)
                recordBlockSafely(target)
                showBriefBlockToast(target, decision)
            }
        }
    }

    private fun isTargetInCooldown(target: BlockTarget, nowElapsedMs: Long): Boolean =
        BlockerSelectors.isInCooldown(nowElapsedMs, lastRedirectElapsedByTarget[target] ?: 0L)

    private fun markTargetRedirect(target: BlockTarget, nowElapsedMs: Long) {
        lastRedirectElapsedByTarget[target] = nowElapsedMs
    }

    private fun isManualEnabled(target: BlockTarget): Boolean = when (target) {
        BlockTarget.INSTAGRAM_REELS -> blockInstagramReels
        BlockTarget.YOUTUBE_SHORTS -> blockYoutubeShorts
        BlockTarget.TIKTOK -> blockTikTok
        BlockTarget.BRAWL_STARS -> blockBrawlStars
        BlockTarget.CLASH_OF_CLANS -> blockClashOfClans
        BlockTarget.CLASH_ROYALE -> blockClashRoyale
    }

    private fun evaluateTargetBlock(
        target: BlockTarget,
        nowEpochMs: Long = System.currentTimeMillis(),
        nowDateTime: LocalDateTime = LocalDateTime.now()
    ): ActiveBlockDecision {
        val endEpochMs = focusEndEpochMs
        if (endEpochMs > 0L && nowEpochMs >= endEpochMs) {
            focusEndEpochMs = 0L
            if (::focusPreferences.isInitialized) {
                focusPreferences.stopPomodoro()
            }
            syncPreferencesAndServiceFilter()
        }
        val quotaExhausted = if (::quotaPreferences.isInitialized) {
            quotaPreferences.isQuotaExhausted(target, nowDateTime.toLocalDate())
        } else {
            false
        }
        return FocusScheduleEngine.evaluateBlock(
            target = target,
            isManualEnabled = isManualEnabled(target),
            focusEndEpochMs = focusEndEpochMs,
            routines = routines,
            isQuotaExhausted = quotaExhausted,
            nowEpochMs = nowEpochMs,
            nowDateTime = nowDateTime
        )
    }

    private fun showBriefBlockToast(target: BlockTarget, decision: ActiveBlockDecision) {
        if (!isServiceConnected) return
        val message = FocusScheduleEngine.formatBlockToastMessage(
            context = this,
            targetLabel = target.getDisplayName(this),
            decision = decision
        )
        if (Looper.myLooper() == Looper.getMainLooper()) {
            activeToast?.cancel()
            activeToast = Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).also {
                it.show()
            }
        } else {
            mainHandler.post {
                if (!isServiceConnected) return@post
                activeToast?.cancel()
                activeToast = Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).also {
                    it.show()
                }
            }
        }
    }

    private fun clearPendingToast() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            activeToast?.cancel()
            activeToast = null
        } else {
            val done = CountDownLatch(1)
            val posted = mainHandler.post {
                try {
                    activeToast?.cancel()
                    activeToast = null
                } finally {
                    done.countDown()
                }
            }
            if (posted) {
                try {
                    done.await(200L, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
    }

    private fun recordBlockSafely(
        target: BlockTarget,
        nowDateTime: LocalDateTime = LocalDateTime.now(),
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        if (::statsPreferences.isInitialized) {
            statsPreferences.recordBlock(
                target = target,
                date = nowDateTime.toLocalDate(),
                hourOfDay = nowDateTime.hour,
                nowEpochMs = nowEpochMs
            )
        }
    }

    private fun isTransientWidgetClass(className: CharSequence?): Boolean {
        if (className.isNullOrEmpty()) return false
        val name = className.toString()
        return name.startsWith("android.widget.") || name.startsWith("android.view.")
    }

    /**
     * Skips timeline/caption ticks (SeekBar, ProgressBar, pure text-only mutations)
     * that cannot represent opening or leaving a Reels or Shorts player.
     */
    private fun isIgnorableContentTick(contentChangeTypes: Int, className: CharSequence?): Boolean {
        if (className == "android.widget.ProgressBar" || className == "android.widget.SeekBar") {
            return true
        }
        return contentChangeTypes == AccessibilityEvent.CONTENT_CHANGE_TYPE_TEXT
    }

    private fun isInstagramReelsActive(root: AccessibilityNodeInfo): Boolean =
        isNodeSelectedAndVisible(root, BlockerSelectors.INSTAGRAM_REELS_TAB_ID) ||
            hasAnyVisibleNodeWithId(root, BlockerSelectors.INSTAGRAM_REELS_VIEW_IDS)

    private fun isConfirmedNonShortScreen(root: AccessibilityNodeInfo, isInstagram: Boolean): Boolean =
        if (isInstagram) {
            BlockerSelectors.INSTAGRAM_HOME_TAB_IDS.any { isNodeSelectedAndVisible(root, it) } ||
                (hasAnyVisibleNodeWithId(root, arrayOf(BlockerSelectors.INSTAGRAM_REELS_TAB_ID)) &&
                    !isNodeSelectedAndVisible(root, BlockerSelectors.INSTAGRAM_REELS_TAB_ID))
        } else {
            hasAnyVisibleNodeWithId(root, arrayOf(BlockerSelectors.YOUTUBE_PIVOT_BAR_ID)) &&
                !isYoutubeShortsTabSelected(root)
        }

    private fun markInstagramNonReelsScreen(root: AccessibilityNodeInfo) {
        sawInstagramNonReelsScreen = true
        consecutiveInstagramBackAttempts = 0
        if (hasAnyVisibleNodeWithId(root, BlockerSelectors.INSTAGRAM_HOME_TAB_IDS)) {
            lastInstagramActivityClass = null
        }
    }

    private fun handleInstagramBlocked(
        root: AccessibilityNodeInfo,
        now: Long,
        decision: ActiveBlockDecision
    ) {
        val isReelsTabSelected = isNodeSelectedAndVisible(root, BlockerSelectors.INSTAGRAM_REELS_TAB_ID)
        val isReelsActive = isReelsTabSelected ||
            hasAnyVisibleNodeWithId(root, BlockerSelectors.INSTAGRAM_REELS_VIEW_IDS)

        if (!isReelsActive) {
            markInstagramNonReelsScreen(root)
            if (activeSession?.target == BlockTarget.INSTAGRAM_REELS) {
                flushAndEndSession()
            }
            return
        }

        if (activeSession?.target == BlockTarget.INSTAGRAM_REELS) {
            flushAndEndSession()
        }
        markTargetRedirect(BlockTarget.INSTAGRAM_REELS, now)
        performInstagramBlock(root, isReelsTabSelected, decision)
    }

    private fun performInstagramBlock(
        root: AccessibilityNodeInfo,
        isReelsTabSelected: Boolean,
        decision: ActiveBlockDecision
    ) {
        // Case 1: Dedicated Reels tab selected -> switch to Home tab in-place (zero flash).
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

    private fun isYoutubeShortsActive(root: AccessibilityNodeInfo): Boolean =
        isYoutubeShortsTabSelected(root) ||
            hasAnyVisibleNodeWithId(root, BlockerSelectors.YOUTUBE_SHORTS_VIEW_IDS)

    private fun handleYoutubeBlocked(
        root: AccessibilityNodeInfo,
        now: Long,
        decision: ActiveBlockDecision
    ) {
        val isShortsTabSelected = isYoutubeShortsTabSelected(root)
        val isShortsActive = isShortsTabSelected ||
            hasAnyVisibleNodeWithId(root, BlockerSelectors.YOUTUBE_SHORTS_VIEW_IDS)

        if (!isShortsActive) {
            consecutiveYoutubeBackAttempts = 0
            if (activeSession?.target == BlockTarget.YOUTUBE_SHORTS) {
                flushAndEndSession()
            }
            return
        }

        if (activeSession?.target == BlockTarget.YOUTUBE_SHORTS) {
            flushAndEndSession()
        }
        markTargetRedirect(BlockTarget.YOUTUBE_SHORTS, now)
        performYoutubeBlock(root, isShortsTabSelected, decision)
    }

    private fun performYoutubeBlock(
        root: AccessibilityNodeInfo,
        isShortsTabSelected: Boolean,
        decision: ActiveBlockDecision
    ) {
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
        try {
            while (current != null && depth < MAX_ANCESTOR_DEPTH) {
                if (current.isClickable) {
                    return current.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                val next = current.parent
                current.safeRecycle()
                current = next
                depth++
            }
            return false
        } finally {
            current?.safeRecycle()
        }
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

    private fun flushActiveSessionFromUi() {
        if (!isServiceConnected) return
        flushAndEndSession()
    }

    companion object {
        private const val MAX_TAB_TREE_DEPTH = 4
        private const val MAX_ANCESTOR_DEPTH = 4
        private const val WATCHDOG_INTERVAL_MS = 5_000L
        private const val PERIODIC_FLUSH_INTERVAL_MS = 5_000L
        private const val SCROLL_FLUSH_MIN_INTERVAL_MS = 2_000L
        private const val TRANSIENT_INACTIVE_GRACE_MS = 2_500L
        private const val SYSTEM_UI_PACKAGE = "com.android.systemui"

        private val activeInstanceRef =
            AtomicReference<WeakReference<ShortBlockerAccessibilityService>?>(null)

        fun flushActiveSessionIfRunning() {
            val instance = activeInstanceRef.get()?.get() ?: return
            if (!instance.isServiceConnected) return
            if (Looper.myLooper() == Looper.getMainLooper()) {
                instance.flushActiveSessionFromUi()
                return
            }
            val done = CountDownLatch(1)
            val posted = instance.mainHandler.post {
                try {
                    instance.flushActiveSessionFromUi()
                } finally {
                    done.countDown()
                }
            }
            if (posted) {
                try {
                    done.await(200L, TimeUnit.MILLISECONDS)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            }
        }
    }
}
