package com.shortblocker.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shortblocker.app.data.AppThemeMode
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BlockerSectionId
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.FocusSchedulePreferences
import com.shortblocker.app.data.MainTabId
import com.shortblocker.app.data.NerdStatsCalculator
import com.shortblocker.app.data.UpdateChecker
import com.shortblocker.app.data.UpdateNotificationManager
import com.shortblocker.app.data.UpdateStatus
import com.shortblocker.app.service.AccessibilityServiceUtils
import com.shortblocker.app.service.BlockerSelectors
import com.shortblocker.app.service.ShortBlockerAccessibilityService
import com.shortblocker.app.ui.AccessibilityDisclosureDialog
import com.shortblocker.app.ui.AppPickerDialog
import com.shortblocker.app.ui.BlockerTabContent
import com.shortblocker.app.ui.CustomizationScreen
import com.shortblocker.app.ui.FocusTabContent
import com.shortblocker.app.ui.NerdStatsScreen
import com.shortblocker.app.ui.OnboardingScreen
import com.shortblocker.app.ui.StatsTabContent
import com.shortblocker.app.ui.theme.LocalShortBlockerThemeTokens
import com.shortblocker.app.ui.theme.ShortBlockerTheme
import com.shortblocker.app.ui.theme.colorSchemeFor
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val FEEDBACK_URL = "https://hleo1304.github.io/short-blocker/feedback.html"
private const val NERD_SECRET_TAP_COUNT = 10
private const val NERD_SECRET_TAP_WINDOW_MS = 800L
private const val NERD_SECRET_HOLD_DURATION_MS = 5_000L

class MainActivity : ComponentActivity() {

    override fun attachBaseContext(newBase: Context) {
        val localizedContext = runCatching {
            val lang = newBase
                .getSharedPreferences(BlockerPreferences.PREFS_NAME, Context.MODE_PRIVATE)
                .getString(BlockerPreferences.KEY_APP_LANGUAGE, null)
                ?.trim()
                ?.lowercase(Locale.ROOT)
            if (lang == BlockerPreferences.LANG_FR || lang == BlockerPreferences.LANG_EN) {
                val locale = Locale.forLanguageTag(lang)
                Locale.setDefault(locale)
                val config = Configuration(newBase.resources.configuration)
                config.setLocale(locale)
                newBase.createConfigurationContext(config)
            } else {
                newBase
            }
        }.getOrDefault(newBase)
        super.attachBaseContext(localizedContext)
    }

    private fun applySystemBarTheme(themeMode: AppThemeMode) {
        val bgArgb = colorSchemeFor(themeMode).background.toArgb()
        window.setBackgroundDrawable(ColorDrawable(bgArgb))
        val barStyle = if (themeMode.isDark) {
            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        } else {
            SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        }
        enableEdgeToEdge(
            statusBarStyle = barStyle,
            navigationBarStyle = barStyle
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val appPreferences = BlockerPreferences(this)
        val initialTheme = appPreferences.getThemeMode()
        super.onCreate(savedInstanceState)
        applySystemBarTheme(initialTheme)

        setContent {
            val preferences = remember { appPreferences }
            var themeMode by remember(preferences) { mutableStateOf(initialTheme) }

            LaunchedEffect(themeMode) {
                applySystemBarTheme(themeMode)
            }

            ShortBlockerTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ShortBlockerRoot(
                        preferences = preferences,
                        themeMode = themeMode,
                        onThemeChanged = { updatedTheme ->
                            themeMode = updatedTheme
                        },
                        onLanguageChanged = { recreate() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortBlockerRoot(
    preferences: BlockerPreferences,
    themeMode: AppThemeMode,
    onThemeChanged: (AppThemeMode) -> Unit,
    onLanguageChanged: () -> Unit
) {
    var showOnboarding by remember(preferences) {
        mutableStateOf(!preferences.hasCompletedOnboarding())
    }

    if (showOnboarding) {
        OnboardingScreen(
            onFinishOnboarding = {
                preferences.setOnboardingCompleted(true)
                showOnboarding = false
            }
        )
    } else {
        ShortBlockerScreen(
            preferences = preferences,
            themeMode = themeMode,
            onThemeChanged = onThemeChanged,
            onLanguageChanged = onLanguageChanged
        )
    }
}

@Composable
private fun ShortBlockerScreen(
    preferences: BlockerPreferences,
    themeMode: AppThemeMode,
    onThemeChanged: (AppThemeMode) -> Unit,
    onLanguageChanged: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val statsPreferences = remember(context) { BlockerStatsPreferences(context) }
    val focusPreferences = remember(context) { FocusSchedulePreferences(context) }
    val quotaPreferences = remember(context) { DailyQuotaPreferences(context) }

    var mainTabOrder by remember { mutableStateOf(preferences.getMainTabOrder()) }
    var blockerSectionOrder by remember { mutableStateOf(preferences.getBlockerSectionOrder()) }
    var orderedAllSpecialTargets by remember {
        mutableStateOf(preferences.getOrderedSpecialTargets(includeHidden = true))
    }
    var hiddenSpecialTargetKeys by remember {
        mutableStateOf(preferences.getHiddenSpecialTargetKeys())
    }
    var statsHiddenTargetKeys by remember {
        mutableStateOf(preferences.getStatsHiddenTargetKeys())
    }
    var passiveStatsTracking by remember {
        mutableStateOf(preferences.isPassiveStatsTrackingEnabled())
    }
    var selectedTab by rememberSaveable {
        mutableStateOf(mainTabOrder.firstOrNull() ?: MainTabId.BLOCKER)
    }

    var isServiceEnabled by remember {
        mutableStateOf(AccessibilityServiceUtils.isShortBlockerServiceEnabled(context))
    }
    var showResetDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showAccessibilityDisclosureDialog by remember { mutableStateOf(false) }
    var showCustomizationScreen by rememberSaveable { mutableStateOf(false) }
    var showCustomizationAppPicker by remember { mutableStateOf(false) }
    var showNerdStatsScreen by rememberSaveable { mutableStateOf(false) }

    val currentLanguage = remember(preferences) {
        preferences.resolveEffectiveLanguage()
    }
    val onSelectLanguage: (String) -> Unit = { targetLang ->
        if (targetLang != currentLanguage) {
            preferences.setLanguageOverride(targetLang)
            onLanguageChanged()
        }
    }

    val initialNowDateTime = remember { LocalDateTime.now() }
    var selectedAppTargets by remember {
        mutableStateOf(preferences.getOrderedSelectedAppTargets())
    }
    val visibleSpecialTargets = remember(orderedAllSpecialTargets, hiddenSpecialTargetKeys) {
        orderedAllSpecialTargets.filter { it.key !in hiddenSpecialTargetKeys }
    }
    var activeTargets by remember {
        mutableStateOf(orderedAllSpecialTargets + selectedAppTargets)
    }
    var manualStates by remember { mutableStateOf(preferences.getAllManualStates(activeTargets)) }
    var bulkToggleExcludedKeys by remember { mutableStateOf(preferences.getBulkToggleExcludedKeys()) }
    var routines by remember { mutableStateOf(focusPreferences.getRoutines()) }
    var limitSchedules by remember {
        mutableStateOf(quotaPreferences.getAllLimitSchedules(activeTargets))
    }
    var limitConfiguredDates by remember {
        mutableStateOf(quotaPreferences.getAllLimitConfiguredDates(activeTargets))
    }
    var dailyLimitsMinutes by remember {
        mutableStateOf(
            quotaPreferences.getAllDailyLimitsMinutes(activeTargets, initialNowDateTime.dayOfWeek)
        )
    }
    var consumedSecondsToday by remember {
        mutableStateOf(
            quotaPreferences.getAllConsumedSecondsToday(initialNowDateTime.toLocalDate(), activeTargets)
        )
    }
    var statsSnapshot by remember {
        mutableStateOf(statsPreferences.getSnapshot(initialNowDateTime.toLocalDate(), activeTargets))
    }
    var nerdStatsVersion by remember { mutableIntStateOf(0) }

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nowDateTime by remember { mutableStateOf(initialNowDateTime) }
    var focusEndEpochMs by remember { mutableLongStateOf(focusPreferences.getFocusEndEpochMs()) }
    var selectedPomodoroMinutes by remember { mutableIntStateOf(25) }
    var updateStatus by remember { mutableStateOf<UpdateStatus>(UpdateStatus.Unknown) }
    var remoteChangelog by remember { mutableStateOf<String?>(null) }

    val syncCustomizationFromPrefs: () -> Unit = {
        val updatedTheme = preferences.getThemeMode()
        onThemeChanged(updatedTheme)
        mainTabOrder = preferences.getMainTabOrder()
        blockerSectionOrder = preferences.getBlockerSectionOrder()
        orderedAllSpecialTargets = preferences.getOrderedSpecialTargets(includeHidden = true)
        hiddenSpecialTargetKeys = preferences.getHiddenSpecialTargetKeys()
        statsHiddenTargetKeys = preferences.getStatsHiddenTargetKeys()
        passiveStatsTracking = preferences.isPassiveStatsTrackingEnabled()
        val updatedSelected = preferences.getOrderedSelectedAppTargets()
        val updatedActive = orderedAllSpecialTargets + updatedSelected
        selectedAppTargets = updatedSelected
        activeTargets = updatedActive
        manualStates = preferences.getAllManualStates(updatedActive)
        bulkToggleExcludedKeys = preferences.getBulkToggleExcludedKeys()
    }

    val recordCurrentProtectionState: (Boolean) -> Unit = { serviceEnabled ->
        val now = System.currentTimeMillis()
        val today = LocalDateTime.now().toLocalDate()
        val sub = BlockerSelectors.resolveServiceSubscription(
            selectedAppPackages = selectedAppTargets.map { it.packageName },
            manualStates = manualStates,
            routines = routines,
            limitSchedules = limitSchedules,
            pomodoroActive = focusEndEpochMs > now,
            passiveStatsTracking = passiveStatsTracking
        )
        statsPreferences.recordProtectionState(
            isProtectionActive = serviceEnabled && sub.hasAnyActiveProtection,
            today = today,
            nowEpochMs = now
        )
    }

    val openNerdStats: () -> Unit = {
        ShortBlockerAccessibilityService.flushActiveSessionIfRunning()
        val currentDateTime = LocalDateTime.now()
        nowEpochMs = System.currentTimeMillis()
        nowDateTime = currentDateTime
        statsSnapshot = statsPreferences.getSnapshot(currentDateTime.toLocalDate(), activeTargets)
        nerdStatsVersion += 1
        showNerdStatsScreen = true
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Silent no-op: in-app update banner continues working if denied
    }

    LaunchedEffect(Unit) {
        UpdateNotificationManager.schedulePeriodicCheck(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !preferences.hasRequestedNotificationPermission() &&
            !UpdateNotificationManager.hasNotificationPermission(context)
        ) {
            preferences.setNotificationPermissionRequested(true)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val remoteInfo = UpdateChecker.fetchVersionInfo()
        updateStatus = UpdateChecker.evaluateUpdate(BuildConfig.VERSION_CODE, remoteInfo)
        remoteChangelog = remoteInfo
            ?.takeIf { it.versionCode == BuildConfig.VERSION_CODE }
            ?.changelog
    }

    DisposableEffect(preferences, statsPreferences, focusPreferences, quotaPreferences) {
        val blockerListener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key != null && key.startsWith(BlockerPreferences.PREFIX_APP_LABEL)) {
                return@OnSharedPreferenceChangeListener
            }
            syncCustomizationFromPrefs()
            if (key == BlockerPreferences.KEY_SELECTED_APP_PACKAGES) {
                val today = LocalDateTime.now().toLocalDate()
                val currentActive = preferences.getOrderedSpecialTargets(includeHidden = true) +
                    preferences.getOrderedSelectedAppTargets()
                limitSchedules = quotaPreferences.getAllLimitSchedules(currentActive)
                limitConfiguredDates = quotaPreferences.getAllLimitConfiguredDates(currentActive)
                dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(currentActive, today.dayOfWeek)
                consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today, currentActive)
                statsSnapshot = statsPreferences.getSnapshot(today, currentActive)
            }
        }
        val statsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            val currentDateTime = LocalDateTime.now()
            val currentActive = preferences.getOrderedSpecialTargets(includeHidden = true) +
                preferences.getOrderedSelectedAppTargets()
            nowEpochMs = System.currentTimeMillis()
            nowDateTime = currentDateTime
            activeTargets = currentActive
            statsSnapshot = statsPreferences.getSnapshot(currentDateTime.toLocalDate(), currentActive)
            nerdStatsVersion += 1
        }
        val focusListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            val now = System.currentTimeMillis()
            nowEpochMs = now
            nowDateTime = LocalDateTime.now()
            val storedEnd = focusPreferences.getFocusEndEpochMs()
            focusEndEpochMs = if (storedEnd > now) storedEnd else 0L
            routines = focusPreferences.getRoutines()
        }
        val quotaListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            val currentDateTime = LocalDateTime.now()
            val currentActive = preferences.getOrderedSpecialTargets(includeHidden = true) +
                preferences.getOrderedSelectedAppTargets()
            nowEpochMs = System.currentTimeMillis()
            nowDateTime = currentDateTime
            activeTargets = currentActive
            limitSchedules = quotaPreferences.getAllLimitSchedules(currentActive)
            limitConfiguredDates = quotaPreferences.getAllLimitConfiguredDates(currentActive)
            dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(
                currentActive,
                currentDateTime.dayOfWeek
            )
            consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(
                currentDateTime.toLocalDate(),
                currentActive
            )
            nerdStatsVersion += 1
        }

        preferences.registerListener(blockerListener)
        statsPreferences.registerListener(statsListener)
        focusPreferences.registerListener(focusListener)
        quotaPreferences.registerListener(quotaListener)

        onDispose {
            preferences.unregisterListener(blockerListener)
            statsPreferences.unregisterListener(statsListener)
            focusPreferences.unregisterListener(focusListener)
            quotaPreferences.unregisterListener(quotaListener)
        }
    }

    LaunchedEffect(focusEndEpochMs, routines, dailyLimitsMinutes, selectedTab, showNerdStatsScreen) {
        var lastObservedDate = nowDateTime.toLocalDate()
        while (true) {
            val now = System.currentTimeMillis()
            val currentDateTime = LocalDateTime.now()
            val currentDate = currentDateTime.toLocalDate()
            nowEpochMs = now
            nowDateTime = currentDateTime

            if (currentDate != lastObservedDate) {
                lastObservedDate = currentDate
                val currentActive = preferences.getOrderedSpecialTargets(includeHidden = true) +
                    preferences.getOrderedSelectedAppTargets()
                activeTargets = currentActive
                limitSchedules = quotaPreferences.getAllLimitSchedules(currentActive)
                limitConfiguredDates = quotaPreferences.getAllLimitConfiguredDates(currentActive)
                dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(
                    currentActive,
                    currentDate.dayOfWeek
                )
                consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(currentDate, currentActive)
                statsSnapshot = statsPreferences.getSnapshot(currentDate, currentActive)
                nerdStatsVersion += 1
            }

            if (focusEndEpochMs > 0L && now >= focusEndEpochMs) {
                focusPreferences.stopPomodoro()
                focusEndEpochMs = 0L
                recordCurrentProtectionState(isServiceEnabled)
            }

            val nextMidnight = currentDate.plusDays(1).atStartOfDay()
            val untilMidnightMs = (Duration.between(currentDateTime, nextMidnight).toMillis() + 50L)
                .coerceAtLeast(50L)

            if (focusEndEpochMs > now) {
                val pomodoroStepMs = minOf(1_000L, focusEndEpochMs - now).coerceAtLeast(1L)
                delay(minOf(pomodoroStepMs, untilMidnightMs))
            } else {
                val scheduleDelayMs = FocusScheduleEngine.computeNextRefreshDelayMs(
                    routines = routines,
                    focusEndEpochMs = 0L,
                    dailyLimitsMinutes = dailyLimitsMinutes,
                    nowEpochMs = now,
                    nowDateTime = currentDateTime
                )
                var nextDelayMs = minOf(scheduleDelayMs ?: untilMidnightMs, untilMidnightMs)
                if (showNerdStatsScreen) {
                    val streakStatus = statsPreferences.getProtectionStreakStatus(currentDate, now)
                    if (streakStatus.isInGracePeriod) {
                        nextDelayMs = minOf(nextDelayMs, 15_000L)
                    }
                }
                if (selectedTab == MainTabId.STATS) {
                    val latestActivityEpochMs =
                        statsSnapshot.lastActivityEpochMsByMetric.values.filterNotNull().maxOrNull() ?: 0L
                    if (latestActivityEpochMs > 0L) {
                        val elapsedMs = (now - latestActivityEpochMs).coerceAtLeast(0L)
                        val tickMs = if (elapsedMs < 3_600_000L) 30_000L else 60_000L
                        nextDelayMs = minOf(nextDelayMs, tickMs)
                    }
                }
                delay(nextDelayMs.coerceAtLeast(1L))
            }
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        ShortBlockerAccessibilityService.flushActiveSessionIfRunning()
        val now = System.currentTimeMillis()
        val currentDateTime = LocalDateTime.now()
        val today = currentDateTime.toLocalDate()

        syncCustomizationFromPrefs()
        val currentActive = preferences.getOrderedSpecialTargets(includeHidden = true) +
            preferences.getOrderedSelectedAppTargets()
        val serviceEnabledNow = AccessibilityServiceUtils.isShortBlockerServiceEnabled(context)
        isServiceEnabled = serviceEnabledNow
        routines = focusPreferences.getRoutines()
        limitSchedules = quotaPreferences.getAllLimitSchedules(currentActive)
        limitConfiguredDates = quotaPreferences.getAllLimitConfiguredDates(currentActive)
        dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(currentActive, today.dayOfWeek)
        consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today, currentActive)
        val storedEnd = focusPreferences.getFocusEndEpochMs()
        if (storedEnd > 0L && now >= storedEnd) {
            focusPreferences.stopPomodoro()
            focusEndEpochMs = 0L
        } else {
            focusEndEpochMs = storedEnd
        }
        val latestSub = BlockerSelectors.resolveServiceSubscription(
            selectedAppPackages = preferences.getSelectedAppPackages(),
            manualStates = preferences.getAllManualStates(currentActive),
            routines = routines,
            limitSchedules = limitSchedules,
            pomodoroActive = focusEndEpochMs > now,
            passiveStatsTracking = preferences.isPassiveStatsTrackingEnabled()
        )
        statsPreferences.recordProtectionState(
            isProtectionActive = serviceEnabledNow && latestSub.hasAnyActiveProtection,
            today = today,
            nowEpochMs = now
        )
        statsSnapshot = statsPreferences.getSnapshot(today, currentActive)
        nerdStatsVersion += 1
        nowEpochMs = now
        nowDateTime = currentDateTime
    }

    val handleToggleSelectedApp: (String, Boolean, String) -> Unit = { packageName, selected, label ->
        preferences.toggleSelectedApp(packageName, selected, label)
        val today = LocalDateTime.now().toLocalDate()
        val updatedSelected = preferences.getOrderedSelectedAppTargets()
        val updatedActive = orderedAllSpecialTargets + updatedSelected
        selectedAppTargets = updatedSelected
        activeTargets = updatedActive
        manualStates = preferences.getAllManualStates(updatedActive)
        limitSchedules = quotaPreferences.getAllLimitSchedules(updatedActive)
        limitConfiguredDates = quotaPreferences.getAllLimitConfiguredDates(updatedActive)
        dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(
            updatedActive,
            today.dayOfWeek
        )
        consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today, updatedActive)
        statsSnapshot = statsPreferences.getSnapshot(today, updatedActive)
        recordCurrentProtectionState(isServiceEnabled)
        nerdStatsVersion += 1
    }

    val specialTargetStatusKinds = remember(
        orderedAllSpecialTargets,
        manualStates,
        focusEndEpochMs,
        routines,
        dailyLimitsMinutes,
        consumedSecondsToday,
        nowEpochMs,
        nowDateTime
    ) {
        orderedAllSpecialTargets.associateWith { target ->
            FocusScheduleEngine.computeTargetCardState(
                target = target,
                isManualEnabled = manualStates[target] ?: target.defaultManualBlocked,
                focusEndEpochMs = focusEndEpochMs,
                routines = routines,
                dailyLimitMinutes = dailyLimitsMinutes[target] ?: 0,
                consumedSecondsToday = consumedSecondsToday[target] ?: 0,
                nowEpochMs = nowEpochMs,
                nowDateTime = nowDateTime
            ).statusKind
        }
    }

    val focusTargets = remember(
        visibleSpecialTargets,
        orderedAllSpecialTargets,
        selectedAppTargets,
        routines,
        limitSchedules
    ) {
        val hiddenWithRules = orderedAllSpecialTargets.filter { target ->
            target !in visibleSpecialTargets && (
                routines.any { it.enabled && target in it.targets } ||
                    (limitSchedules[target]?.hasAnyLimit == true)
                )
        }
        (visibleSpecialTargets + hiddenWithRules + selectedAppTargets).distinct()
    }

    val mainScrollState = rememberScrollState()
    val hasOverlayScreen = showNerdStatsScreen || showCustomizationScreen

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (hasOverlayScreen) {
                        Modifier.semantics { hideFromAccessibility() }
                    } else {
                        Modifier
                    }
                )
                .systemBarsPadding()
                .verticalScroll(mainScrollState)
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    color = colors.onBackground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                SettingsGearButton(
                    onClick = { showSettingsDialog = true }
                )
            }

            TabSelector(
                tabOrder = mainTabOrder,
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    selectedTab = tab
                    val now = System.currentTimeMillis()
                    val currentDateTime = LocalDateTime.now()
                    val today = currentDateTime.toLocalDate()
                    nowEpochMs = now
                    nowDateTime = currentDateTime
                    val currentOrderedSpecials = preferences.getOrderedSpecialTargets(includeHidden = true)
                    val currentSelected = preferences.getOrderedSelectedAppTargets()
                    val currentActive = currentOrderedSpecials + currentSelected
                    orderedAllSpecialTargets = currentOrderedSpecials
                    selectedAppTargets = currentSelected
                    activeTargets = currentActive
                    when (tab) {
                        MainTabId.BLOCKER -> {
                            manualStates = preferences.getAllManualStates(currentActive)
                            bulkToggleExcludedKeys = preferences.getBulkToggleExcludedKeys()
                            limitSchedules = quotaPreferences.getAllLimitSchedules(currentActive)
                            dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(
                                currentActive,
                                today.dayOfWeek
                            )
                            consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today, currentActive)
                            routines = focusPreferences.getRoutines()
                            val storedEnd = focusPreferences.getFocusEndEpochMs()
                            focusEndEpochMs = if (storedEnd > now) storedEnd else 0L
                        }

                        MainTabId.STATS -> {
                            ShortBlockerAccessibilityService.flushActiveSessionIfRunning()
                            statsSnapshot = statsPreferences.getSnapshot(today, currentActive)
                        }

                        MainTabId.FOCUS -> {
                            val storedEnd = focusPreferences.getFocusEndEpochMs()
                            focusEndEpochMs = if (storedEnd > now) storedEnd else 0L
                            routines = focusPreferences.getRoutines()
                            limitSchedules = quotaPreferences.getAllLimitSchedules(currentActive)
                            dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(
                                currentActive,
                                today.dayOfWeek
                            )
                            consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today, currentActive)
                        }
                    }
                },
                onTriggerNerdStats = openNerdStats
            )

            when (selectedTab) {
                MainTabId.BLOCKER -> {
                    BlockerTabContent(
                        isServiceEnabled = isServiceEnabled,
                        visibleSpecialTargets = visibleSpecialTargets,
                        selectedAppTargets = selectedAppTargets,
                        blockerSectionOrder = blockerSectionOrder,
                        manualStates = manualStates,
                        bulkToggleExcludedKeys = bulkToggleExcludedKeys,
                        routines = routines,
                        focusEndEpochMs = focusEndEpochMs,
                        dailyLimitsMinutes = dailyLimitsMinutes,
                        consumedSecondsToday = consumedSecondsToday,
                        nowEpochMs = nowEpochMs,
                        nowDateTime = nowDateTime,
                        updateStatus = updateStatus,
                        currentVersionName = BuildConfig.VERSION_NAME,
                        remoteChangelog = remoteChangelog,
                        onActivateService = { showAccessibilityDisclosureDialog = true },
                        onToggleTarget = { target, enabled ->
                            preferences.setTargetBlocked(target, enabled)
                            manualStates = preferences.getAllManualStates(activeTargets)
                            recordCurrentProtectionState(isServiceEnabled)
                        },
                        onApplyBulkToggle = { changes ->
                            preferences.setTargetsBlocked(changes)
                            manualStates = preferences.getAllManualStates(activeTargets)
                            recordCurrentProtectionState(isServiceEnabled)
                        },
                        onSaveBulkToggleExcludedKeys = { excluded ->
                            preferences.setBulkToggleExcludedKeys(excluded)
                            bulkToggleExcludedKeys = preferences.getBulkToggleExcludedKeys()
                        },
                        onToggleSelectedApp = handleToggleSelectedApp,
                        onDownloadUpdate = { showUpdateDialog = true }
                    )
                }

                MainTabId.STATS -> {
                    StatsTabContent(
                        activeTargets = activeTargets,
                        statsHiddenTargetKeys = statsHiddenTargetKeys,
                        snapshot = statsSnapshot,
                        nowEpochMs = nowEpochMs
                    )
                }

                MainTabId.FOCUS -> {
                    FocusTabContent(
                        activeTargets = focusTargets,
                        routines = routines,
                        limitSchedules = limitSchedules,
                        dailyLimitsMinutes = dailyLimitsMinutes,
                        consumedSecondsToday = consumedSecondsToday,
                        todayDayOfWeek = nowDateTime.dayOfWeek,
                        selectedPomodoroMinutes = selectedPomodoroMinutes,
                        focusEndEpochMs = focusEndEpochMs,
                        nowEpochMs = nowEpochMs,
                        onSelectPomodoroMinutes = { selectedPomodoroMinutes = it },
                        onStartPomodoro = {
                            val now = System.currentTimeMillis()
                            nowEpochMs = now
                            nowDateTime = LocalDateTime.now()
                            focusEndEpochMs = focusPreferences.startPomodoro(
                                durationMinutes = selectedPomodoroMinutes,
                                nowEpochMs = now
                            )
                            recordCurrentProtectionState(isServiceEnabled)
                        },
                        onStopPomodoro = {
                            focusPreferences.stopPomodoro()
                            focusEndEpochMs = 0L
                            recordCurrentProtectionState(isServiceEnabled)
                        },
                        onSaveRoutine = { routine ->
                            routines = focusPreferences.upsertRoutine(routine)
                            recordCurrentProtectionState(isServiceEnabled)
                        },
                        onToggleRoutineEnabled = { routineId, enabled ->
                            routines = focusPreferences.setRoutineEnabled(routineId, enabled)
                            recordCurrentProtectionState(isServiceEnabled)
                        },
                        onDeleteRoutine = { routineId ->
                            routines = focusPreferences.deleteRoutine(routineId)
                            recordCurrentProtectionState(isServiceEnabled)
                        },
                        onSetLimitSchedule = { target, schedule ->
                            val now = System.currentTimeMillis()
                            val currentDateTime = LocalDateTime.now()
                            val currentActive = preferences.getOrderedSpecialTargets(includeHidden = true) +
                                preferences.getOrderedSelectedAppTargets()
                            nowEpochMs = now
                            nowDateTime = currentDateTime
                            activeTargets = currentActive
                            quotaPreferences.setLimitSchedule(target, schedule, currentDateTime.toLocalDate())
                            limitSchedules = quotaPreferences.getAllLimitSchedules(currentActive)
                            limitConfiguredDates = quotaPreferences.getAllLimitConfiguredDates(currentActive)
                            dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes(
                                currentActive,
                                currentDateTime.dayOfWeek
                            )
                            consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(
                                currentDateTime.toLocalDate(),
                                currentActive
                            )
                            recordCurrentProtectionState(isServiceEnabled)
                            nerdStatsVersion += 1
                        }
                    )
                }
            }
        }

        if (showCustomizationScreen) {
            CustomizationScreen(
                currentTheme = themeMode,
                currentLanguage = currentLanguage,
                orderedSpecialTargets = orderedAllSpecialTargets,
                hiddenSpecialTargetKeys = hiddenSpecialTargetKeys,
                specialTargetStatusKinds = specialTargetStatusKinds,
                orderedSelectedAppTargets = selectedAppTargets,
                statsHiddenTargetKeys = statsHiddenTargetKeys,
                passiveStatsTracking = passiveStatsTracking,
                blockerSectionOrder = blockerSectionOrder,
                mainTabOrder = mainTabOrder,
                onSelectTheme = { mode ->
                    preferences.setThemeMode(mode)
                    onThemeChanged(mode)
                },
                onSelectLanguage = onSelectLanguage,
                onToggleSpecialTargetVisibility = { target, visible ->
                    val statusKind = specialTargetStatusKinds[target]
                    val changed = preferences.setSpecialTargetHidden(
                        target = target,
                        hidden = !visible,
                        currentStatusKind = statusKind
                    )
                    if (changed) {
                        hiddenSpecialTargetKeys = preferences.getHiddenSpecialTargetKeys()
                        manualStates = preferences.getAllManualStates(activeTargets)
                        recordCurrentProtectionState(isServiceEnabled)
                    }
                },
                onOpenAppPicker = { showCustomizationAppPicker = true },
                onToggleStatsTargetVisibility = { target, visible ->
                    preferences.setTargetVisibleInStats(target, visible)
                    statsHiddenTargetKeys = preferences.getStatsHiddenTargetKeys()
                },
                onTogglePassiveStatsTracking = { enabled ->
                    preferences.setPassiveStatsTrackingEnabled(enabled)
                    passiveStatsTracking = enabled
                },
                onUpdateMainTabOrder = { updatedOrder ->
                    preferences.setMainTabOrder(updatedOrder)
                    mainTabOrder = preferences.getMainTabOrder()
                },
                onUpdateBlockerSectionOrder = { updatedOrder ->
                    preferences.setBlockerSectionOrder(updatedOrder)
                    blockerSectionOrder = preferences.getBlockerSectionOrder()
                },
                onUpdateSpecialTargetOrder = { updatedOrder ->
                    preferences.setSpecialTargetOrder(updatedOrder)
                    orderedAllSpecialTargets = preferences.getOrderedSpecialTargets(includeHidden = true)
                    activeTargets = orderedAllSpecialTargets + selectedAppTargets
                },
                onUpdateAppCardOrder = { updatedOrder ->
                    preferences.setAppCardOrder(updatedOrder)
                    selectedAppTargets = preferences.getOrderedSelectedAppTargets()
                    activeTargets = orderedAllSpecialTargets + selectedAppTargets
                },
                onResetDefaults = {
                    preferences.resetDisplayCustomization()
                    syncCustomizationFromPrefs()
                    recordCurrentProtectionState(isServiceEnabled)
                },
                onClose = { showCustomizationScreen = false }
            )

            if (showCustomizationAppPicker) {
                AppPickerDialog(
                    selectedPackages = selectedAppTargets.map { it.packageName }.toSet(),
                    onTogglePackage = handleToggleSelectedApp,
                    onDismiss = { showCustomizationAppPicker = false }
                )
            }
        }

        if (showNerdStatsScreen) {
            val nerdReport = remember(
                nerdStatsVersion,
                activeTargets,
                limitSchedules,
                limitConfiguredDates,
                nowDateTime,
                nowEpochMs
            ) {
                val raw = statsPreferences.getNerdStatsRawData(
                    today = nowDateTime.toLocalDate(),
                    configuredTargets = activeTargets,
                    nowEpochMs = nowEpochMs
                )
                NerdStatsCalculator.compute(
                    raw = raw,
                    dailyLimitSchedules = limitSchedules,
                    generatedAtIso = nowDateTime.toString(),
                    quotaConfiguredDates = limitConfiguredDates
                )
            }
            val nerdTargetLabels = remember(activeTargets, nerdReport) {
                val allKnown = (activeTargets + nerdReport.averageSessionSecondsByTarget.keys +
                    nerdReport.targetTimeShares.map { it.target }).distinct()
                allKnown.associateWith { it.getDisplayName(context) }
            }
            NerdStatsScreen(
                report = nerdReport,
                targetLabels = nerdTargetLabels,
                onClose = { showNerdStatsScreen = false }
            )
        }
    }

    if (showUpdateDialog) {
        UpdateReminderDialog(
            onOpenSecuritySettings = {
                val securityIntent = Intent(Settings.ACTION_SECURITY_SETTINGS)
                val opened = runCatching { context.startActivity(securityIntent) }.isSuccess
                if (!opened) {
                    runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
                }
            },
            onDownload = {
                showUpdateDialog = false
                val targetUrl = (updateStatus as? UpdateStatus.UpdateAvailable)?.apkUrl
                    ?: UpdateChecker.LATEST_APK_URL
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                runCatching { context.startActivity(intent) }
            },
            onDismiss = { showUpdateDialog = false }
        )
    }

    if (showResetDialog) {
        ResetStatsConfirmDialog(
            onConfirm = {
                statsPreferences.resetStats()
                val currentDateTime = LocalDateTime.now()
                nowEpochMs = System.currentTimeMillis()
                nowDateTime = currentDateTime
                recordCurrentProtectionState(isServiceEnabled)
                statsSnapshot = statsPreferences.getSnapshot(currentDateTime.toLocalDate(), activeTargets)
                nerdStatsVersion += 1
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            isServiceEnabled = isServiceEnabled,
            updateStatus = updateStatus,
            currentVersionName = BuildConfig.VERSION_NAME,
            onOpenAccessibilitySettings = {
                showSettingsDialog = false
                showAccessibilityDisclosureDialog = true
            },
            onOpenCustomization = {
                showSettingsDialog = false
                showCustomizationScreen = true
            },
            onDownloadUpdate = {
                showSettingsDialog = false
                showUpdateDialog = true
            },
            onRequestResetStats = {
                showSettingsDialog = false
                showResetDialog = true
            },
            onSendFeedback = {
                showSettingsDialog = false
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(FEEDBACK_URL))
                runCatching { context.startActivity(intent) }
            },
            onDismiss = { showSettingsDialog = false }
        )
    }

    if (showAccessibilityDisclosureDialog) {
        AccessibilityDisclosureDialog(
            onAccept = {
                showAccessibilityDisclosureDialog = false
                AccessibilityServiceUtils.openAccessibilitySettings(context)
            },
            onDecline = {
                showAccessibilityDisclosureDialog = false
            }
        )
    }
}

@Composable
private fun TabSelector(
    tabOrder: List<MainTabId>,
    selectedTab: MainTabId,
    onSelectTab: (MainTabId) -> Unit,
    onTriggerNerdStats: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    var statsTapCount by remember { mutableIntStateOf(0) }
    var lastStatsTapMs by remember { mutableLongStateOf(0L) }

    val handleStatsTap: () -> Unit = {
        onSelectTab(MainTabId.STATS)
        val now = System.currentTimeMillis()
        if (now - lastStatsTapMs <= NERD_SECRET_TAP_WINDOW_MS) {
            statsTapCount += 1
        } else {
            statsTapCount = 1
        }
        lastStatsTapMs = now
        if (statsTapCount >= NERD_SECRET_TAP_COUNT) {
            statsTapCount = 0
            lastStatsTapMs = 0L
            onTriggerNerdStats()
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.controlCornerRadius + 2.dp),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabOrder.forEach { tab ->
                    val label = when (tab) {
                        MainTabId.BLOCKER -> stringResource(R.string.tab_blocker)
                        MainTabId.STATS -> stringResource(R.string.tab_stats)
                        MainTabId.FOCUS -> stringResource(R.string.tab_focus)
                    }
                    if (tab == MainTabId.STATS) {
                        StatsSecretTabItem(
                            label = label,
                            selected = selectedTab == tab,
                            onTap = handleStatsTap,
                            onLongHoldTriggered = {
                                statsTapCount = 0
                                lastStatsTapMs = 0L
                                onTriggerNerdStats()
                            },
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        TabSelectorItem(
                            label = label,
                            selected = selectedTab == tab,
                            onClick = {
                                statsTapCount = 0
                                onSelectTab(tab)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsSecretTabItem(
    label: String,
    selected: Boolean,
    onTap: () -> Unit,
    onLongHoldTriggered: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongHold by rememberUpdatedState(onLongHoldTriggered)
    var suppressNextClick by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(7.dp))
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Tab,
                onClick = {
                    if (suppressNextClick) {
                        suppressNextClick = false
                    } else {
                        currentOnTap()
                    }
                }
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    suppressNextClick = false
                    val holdResult: Any? = withTimeoutOrNull(NERD_SECRET_HOLD_DURATION_MS) {
                        waitForUpOrCancellation(PointerEventPass.Initial) ?: Unit
                    }
                    if (holdResult == null) {
                        suppressNextClick = true
                        currentOnLongHold()
                        waitForUpOrCancellation(PointerEventPass.Final)
                        suppressNextClick = false
                    }
                }
            },
        shape = RoundedCornerShape(7.dp),
        color = if (selected) colors.primary else Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) colors.onPrimary else colors.onSurface,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TabSelectorItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(7.dp))
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = ripple(),
                role = Role.Tab,
                onClick = onClick
            ),
        shape = RoundedCornerShape(7.dp),
        color = if (selected) colors.primary else Color.Transparent
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) colors.onPrimary else colors.onSurface,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UpdateReminderDialog(
    onOpenSecuritySettings: () -> Unit,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        title = {
            Text(
                text = stringResource(R.string.update_dialog_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Box(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = stringResource(R.string.update_dialog_message),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDownload,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.update_dialog_download),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onOpenSecuritySettings,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = colors.onSurface
                )
            ) {
                Text(
                    text = stringResource(R.string.update_dialog_security_settings),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    )
}

@Composable
private fun ResetStatsConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        title = {
            Text(
                text = stringResource(R.string.stats_reset_dialog_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = stringResource(R.string.stats_reset_dialog_message),
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.stats_reset_confirm),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = colors.onSurface
                )
            ) {
                Text(
                    text = stringResource(R.string.stats_reset_cancel),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    )
}

@Composable
private fun SettingsGearButton(
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    val ink = colors.onSurface
    val settingsCd = stringResource(R.string.settings_dialog_title)
    Surface(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = settingsCd },
        shape = RoundedCornerShape(tokens.controlCornerRadius),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
    ) {
        Box(
            modifier = Modifier.size(36.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(18.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val strokeWidth = 1.6.dp.toPx()
                val outerR = size.minDimension * 0.34f
                val innerR = size.minDimension * 0.14f
                val toothInner = size.minDimension * 0.34f
                val toothOuter = size.minDimension * 0.48f

                drawCircle(
                    color = ink,
                    radius = outerR,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                drawCircle(
                    color = ink,
                    radius = innerR,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                for (i in 0 until 8) {
                    val angle = i * (PI / 4.0)
                    val dx = cos(angle).toFloat()
                    val dy = sin(angle).toFloat()
                    drawLine(
                        color = ink,
                        start = Offset(center.x + dx * toothInner, center.y + dy * toothInner),
                        end = Offset(center.x + dx * toothOuter, center.y + dy * toothOuter),
                        strokeWidth = strokeWidth,
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    isServiceEnabled: Boolean,
    updateStatus: UpdateStatus,
    currentVersionName: String,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenCustomization: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onRequestResetStats: () -> Unit,
    onSendFeedback: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        title = {
            Text(
                text = stringResource(R.string.settings_dialog_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.service_status_label),
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isServiceEnabled) colors.onSurface else Color.Transparent)
                                    .border(1.2.dp, colors.outline, CircleShape)
                            )
                            Text(
                                text = stringResource(
                                    if (isServiceEnabled) R.string.status_active else R.string.status_inactive
                                ),
                                color = colors.onSurfaceVariant,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Button(
                        onClick = onOpenAccessibilitySettings,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isServiceEnabled) Color.Transparent else colors.primary,
                            contentColor = if (isServiceEnabled) colors.onSurface else colors.onPrimary
                        ),
                        border = BorderStroke(1.dp, colors.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(
                                if (isServiceEnabled) R.string.action_settings else R.string.action_activate
                            ),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_customization_label),
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    )
                    Button(
                        onClick = onOpenCustomization,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(R.string.settings_customization_action),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_version_label),
                            color = colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val statusText = when (updateStatus) {
                            is UpdateStatus.UpdateAvailable -> stringResource(
                                R.string.update_available_format,
                                updateStatus.versionName
                            )
                            UpdateStatus.UpToDate -> stringResource(
                                R.string.version_up_to_date_format,
                                currentVersionName
                            )
                            UpdateStatus.Unknown -> stringResource(
                                R.string.version_offline_format,
                                currentVersionName
                            )
                        }
                        Text(
                            text = statusText,
                            color = colors.onSurfaceVariant,
                            fontSize = 12.sp
                        )
                    }
                    if (updateStatus is UpdateStatus.UpdateAvailable) {
                        Button(
                            onClick = onDownloadUpdate,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.primary,
                                contentColor = colors.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            elevation = null
                        ) {
                            Text(
                                text = stringResource(R.string.action_update),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_stats_label),
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    )
                    Button(
                        onClick = onRequestResetStats,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = colors.onSurface
                        ),
                        border = BorderStroke(1.dp, colors.outline),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(R.string.stats_reset_confirm),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                HorizontalDivider(color = colors.outlineVariant)

                Button(
                    onClick = onSendFeedback,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = colors.onSurface
                    ),
                    border = BorderStroke(1.dp, colors.outline),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    elevation = null
                ) {
                    Text(
                        text = stringResource(R.string.settings_feedback_action),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)
            ) {
                Text(
                    text = stringResource(R.string.action_close),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}
