package com.shortblocker.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Color as AndroidColor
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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.FocusSchedulePreferences
import com.shortblocker.app.data.UpdateChecker
import com.shortblocker.app.data.UpdateNotificationManager
import com.shortblocker.app.data.UpdateStatus
import com.shortblocker.app.service.AccessibilityServiceUtils
import com.shortblocker.app.service.ShortBlockerAccessibilityService
import com.shortblocker.app.ui.BlockerTabContent
import com.shortblocker.app.ui.FocusTabContent
import com.shortblocker.app.ui.OnboardingScreen
import com.shortblocker.app.ui.StatsTabContent
import com.shortblocker.app.ui.theme.PureBlack
import com.shortblocker.app.ui.theme.PureWhite
import com.shortblocker.app.ui.theme.ShortBlockerTheme
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.LocalDateTime
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class MainTab {
    BLOCKER,
    STATS,
    FOCUS
}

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )

        setContent {
            ShortBlockerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ShortBlockerRoot(
                        onLanguageChanged = { recreate() }
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortBlockerRoot(
    onLanguageChanged: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) { BlockerPreferences(context) }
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
            onLanguageChanged = onLanguageChanged
        )
    }
}

@Composable
private fun ShortBlockerScreen(
    preferences: BlockerPreferences,
    onLanguageChanged: () -> Unit
) {
    val context = LocalContext.current
    val statsPreferences = remember(context) { BlockerStatsPreferences(context) }
    val focusPreferences = remember(context) { FocusSchedulePreferences(context) }
    val quotaPreferences = remember(context) { DailyQuotaPreferences(context) }

    var selectedTab by remember { mutableStateOf(MainTab.BLOCKER) }
    var isServiceEnabled by remember {
        mutableStateOf(AccessibilityServiceUtils.isShortBlockerServiceEnabled(context))
    }
    var showRestrictedHelp by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    val currentLanguage = remember(preferences) {
        preferences.resolveEffectiveLanguage()
    }
    val onSelectLanguage: (String) -> Unit = { targetLang ->
        if (targetLang != currentLanguage) {
            preferences.setLanguageOverride(targetLang)
            onLanguageChanged()
        }
    }

    var manualStates by remember { mutableStateOf(preferences.getAllManualStates()) }
    var routines by remember { mutableStateOf(focusPreferences.getRoutines()) }
    var dailyLimitsMinutes by remember { mutableStateOf(quotaPreferences.getAllDailyLimitsMinutes()) }
    var consumedSecondsToday by remember { mutableStateOf(quotaPreferences.getAllConsumedSecondsToday()) }
    var statsSnapshot by remember { mutableStateOf(statsPreferences.getSnapshot()) }

    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var nowDateTime by remember { mutableStateOf(LocalDateTime.now()) }
    var focusEndEpochMs by remember { mutableLongStateOf(focusPreferences.getFocusEndEpochMs()) }
    var selectedPomodoroMinutes by remember { mutableIntStateOf(25) }
    var updateStatus by remember { mutableStateOf<UpdateStatus>(UpdateStatus.Unknown) }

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
        updateStatus = UpdateChecker.checkForUpdate(BuildConfig.VERSION_CODE)
    }

    DisposableEffect(preferences, statsPreferences, focusPreferences, quotaPreferences) {
        val blockerListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            manualStates = preferences.getAllManualStates()
        }
        val statsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            val currentDateTime = LocalDateTime.now()
            nowEpochMs = System.currentTimeMillis()
            nowDateTime = currentDateTime
            statsSnapshot = statsPreferences.getSnapshot(currentDateTime.toLocalDate())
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
            nowEpochMs = System.currentTimeMillis()
            nowDateTime = currentDateTime
            dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes()
            consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(currentDateTime.toLocalDate())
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

    LaunchedEffect(focusEndEpochMs, routines, dailyLimitsMinutes, selectedTab) {
        var lastObservedDate = nowDateTime.toLocalDate()
        while (true) {
            val now = System.currentTimeMillis()
            val currentDateTime = LocalDateTime.now()
            val currentDate = currentDateTime.toLocalDate()
            nowEpochMs = now
            nowDateTime = currentDateTime

            if (currentDate != lastObservedDate) {
                lastObservedDate = currentDate
                consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(currentDate)
                statsSnapshot = statsPreferences.getSnapshot(currentDate)
            }

            if (focusEndEpochMs > 0L && now >= focusEndEpochMs) {
                focusPreferences.stopPomodoro()
                focusEndEpochMs = 0L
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
                if (selectedTab == MainTab.STATS) {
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

        isServiceEnabled = AccessibilityServiceUtils.isShortBlockerServiceEnabled(context)
        manualStates = preferences.getAllManualStates()
        routines = focusPreferences.getRoutines()
        dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes()
        consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today)
        statsSnapshot = statsPreferences.getSnapshot(today)
        nowEpochMs = now
        nowDateTime = currentDateTime

        val storedEnd = focusPreferences.getFocusEndEpochMs()
        if (storedEnd > 0L && now >= storedEnd) {
            focusPreferences.stopPomodoro()
            focusEndEpochMs = 0L
        } else {
            focusEndEpochMs = storedEnd
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AccessibilityStatusBanner(
            isEnabled = isServiceEnabled,
            onOpenSettings = {
                AccessibilityServiceUtils.openAccessibilitySettings(context)
            }
        )

        if (!isServiceEnabled) {
            RestrictedSettingsHelpSection(
                expanded = showRestrictedHelp,
                onToggle = { showRestrictedHelp = !showRestrictedHelp },
                onOpenAppDetails = {
                    AccessibilityServiceUtils.openAppDetailsSettings(context)
                }
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                color = PureBlack,
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            SettingsGearButton(
                onClick = { showSettingsDialog = true }
            )
        }

        TabSelector(
            selectedTab = selectedTab,
            onSelectTab = { tab ->
                selectedTab = tab
                val now = System.currentTimeMillis()
                val currentDateTime = LocalDateTime.now()
                val today = currentDateTime.toLocalDate()
                nowEpochMs = now
                nowDateTime = currentDateTime
                when (tab) {
                    MainTab.BLOCKER -> {
                        manualStates = preferences.getAllManualStates()
                        dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes()
                        consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today)
                        routines = focusPreferences.getRoutines()
                        val storedEnd = focusPreferences.getFocusEndEpochMs()
                        focusEndEpochMs = if (storedEnd > now) storedEnd else 0L
                    }

                    MainTab.STATS -> {
                        ShortBlockerAccessibilityService.flushActiveSessionIfRunning()
                        statsSnapshot = statsPreferences.getSnapshot(today)
                    }

                    MainTab.FOCUS -> {
                        val storedEnd = focusPreferences.getFocusEndEpochMs()
                        focusEndEpochMs = if (storedEnd > now) storedEnd else 0L
                        routines = focusPreferences.getRoutines()
                        dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes()
                        consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(today)
                    }
                }
            }
        )

        when (selectedTab) {
            MainTab.BLOCKER -> {
                BlockerTabContent(
                    manualStates = manualStates,
                    routines = routines,
                    focusEndEpochMs = focusEndEpochMs,
                    dailyLimitsMinutes = dailyLimitsMinutes,
                    consumedSecondsToday = consumedSecondsToday,
                    nowEpochMs = nowEpochMs,
                    nowDateTime = nowDateTime,
                    updateStatus = updateStatus,
                    currentVersionName = BuildConfig.VERSION_NAME,
                    currentLanguage = currentLanguage,
                    onSelectLanguage = onSelectLanguage,
                    onToggleTarget = { target, enabled ->
                        preferences.setTargetBlocked(target, enabled)
                        manualStates = preferences.getAllManualStates()
                    },
                    onDownloadUpdate = { showUpdateDialog = true }
                )
            }

            MainTab.STATS -> {
                StatsTabContent(
                    snapshot = statsSnapshot,
                    nowEpochMs = nowEpochMs,
                    onRequestReset = { showResetDialog = true }
                )
            }

            MainTab.FOCUS -> {
                FocusTabContent(
                    routines = routines,
                    dailyLimitsMinutes = dailyLimitsMinutes,
                    consumedSecondsToday = consumedSecondsToday,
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
                    },
                    onStopPomodoro = {
                        focusPreferences.stopPomodoro()
                        focusEndEpochMs = 0L
                    },
                    onSaveRoutine = { routine ->
                        routines = focusPreferences.upsertRoutine(routine)
                    },
                    onToggleRoutineEnabled = { routineId, enabled ->
                        routines = focusPreferences.setRoutineEnabled(routineId, enabled)
                    },
                    onDeleteRoutine = { routineId ->
                        routines = focusPreferences.deleteRoutine(routineId)
                    },
                    onSetDailyLimitMinutes = { target, minutes ->
                        val now = System.currentTimeMillis()
                        val currentDateTime = LocalDateTime.now()
                        nowEpochMs = now
                        nowDateTime = currentDateTime
                        quotaPreferences.setDailyLimitMinutes(target, minutes)
                        dailyLimitsMinutes = quotaPreferences.getAllDailyLimitsMinutes()
                        consumedSecondsToday = quotaPreferences.getAllConsumedSecondsToday(
                            currentDateTime.toLocalDate()
                        )
                    }
                )
            }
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
                statsSnapshot = statsPreferences.getSnapshot(currentDateTime.toLocalDate())
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }

    if (showSettingsDialog) {
        SettingsDialog(
            isServiceEnabled = isServiceEnabled,
            currentLanguage = currentLanguage,
            updateStatus = updateStatus,
            currentVersionName = BuildConfig.VERSION_NAME,
            onOpenAccessibilitySettings = {
                showSettingsDialog = false
                AccessibilityServiceUtils.openAccessibilitySettings(context)
            },
            onSelectLanguage = { targetLang ->
                showSettingsDialog = false
                onSelectLanguage(targetLang)
            },
            onDownloadUpdate = {
                showSettingsDialog = false
                showUpdateDialog = true
            },
            onDismiss = { showSettingsDialog = false }
        )
    }
}

@Composable
private fun TabSelector(
    selectedTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            TabSelectorItem(
                label = stringResource(R.string.tab_blocker),
                selected = selectedTab == MainTab.BLOCKER,
                onClick = { onSelectTab(MainTab.BLOCKER) },
                modifier = Modifier.weight(1f)
            )
            TabSelectorItem(
                label = stringResource(R.string.tab_stats),
                selected = selectedTab == MainTab.STATS,
                onClick = { onSelectTab(MainTab.STATS) },
                modifier = Modifier.weight(1f)
            )
            TabSelectorItem(
                label = stringResource(R.string.tab_focus),
                selected = selectedTab == MainTab.FOCUS,
                onClick = { onSelectTab(MainTab.FOCUS) },
                modifier = Modifier.weight(1f)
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
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(7.dp),
        color = if (selected) PureBlack else Color.Transparent
    ) {
        Box(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) PureWhite else PureBlack,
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        titleContentColor = PureBlack,
        textContentColor = PureBlack,
        shape = RoundedCornerShape(14.dp),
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
                    containerColor = PureBlack,
                    contentColor = PureWhite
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
                    contentColor = PureBlack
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
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        titleContentColor = PureBlack,
        textContentColor = PureBlack,
        shape = RoundedCornerShape(14.dp),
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
                    containerColor = PureBlack,
                    contentColor = PureWhite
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
                    contentColor = PureBlack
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
private fun AccessibilityStatusBanner(
    isEnabled: Boolean,
    onOpenSettings: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .then(
                            if (isEnabled) {
                                Modifier.background(PureBlack)
                            } else {
                                Modifier.border(1.5.dp, PureBlack, CircleShape)
                            }
                        )
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.service_status_label),
                        color = PureBlack,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(
                            if (isEnabled) R.string.status_active else R.string.status_inactive
                        ),
                        color = PureBlack,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isEnabled) Color.Transparent else PureBlack,
                    contentColor = if (isEnabled) PureBlack else PureWhite
                ),
                border = BorderStroke(1.dp, PureBlack),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                elevation = null
            ) {
                Text(
                    text = stringResource(
                        if (isEnabled) R.string.action_settings else R.string.action_activate
                    ),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RestrictedSettingsHelpSection(
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenAppDetails: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        TextButton(
            onClick = onToggle,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Text(
                text = stringResource(
                    if (expanded) R.string.restricted_help_hide else R.string.restricted_help_toggle
                ),
                color = PureBlack,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textDecoration = TextDecoration.Underline
            )
        }

        AnimatedVisibility(visible = expanded) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, PureBlack)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.restricted_help_steps),
                        color = PureBlack,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )

                    Button(
                        onClick = onOpenAppDetails,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = PureBlack
                        ),
                        border = BorderStroke(1.dp, PureBlack),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(R.string.action_open_app_details),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsGearButton(
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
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
                    color = PureBlack,
                    radius = outerR,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                drawCircle(
                    color = PureBlack,
                    radius = innerR,
                    center = center,
                    style = Stroke(width = strokeWidth)
                )
                for (i in 0 until 8) {
                    val angle = i * (PI / 4.0)
                    val dx = cos(angle).toFloat()
                    val dy = sin(angle).toFloat()
                    drawLine(
                        color = PureBlack,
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
    currentLanguage: String,
    updateStatus: UpdateStatus,
    currentVersionName: String,
    onOpenAccessibilitySettings: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onDownloadUpdate: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        titleContentColor = PureBlack,
        textContentColor = PureBlack,
        shape = RoundedCornerShape(16.dp),
        title = {
            Text(
                text = stringResource(R.string.settings_dialog_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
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
                            color = PureBlack,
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
                                    .background(if (isServiceEnabled) PureBlack else Color.Transparent)
                                    .border(1.2.dp, PureBlack, CircleShape)
                            )
                            Text(
                                text = stringResource(
                                    if (isServiceEnabled) R.string.status_active else R.string.status_inactive
                                ),
                                color = PureBlack.copy(alpha = 0.7f),
                                fontSize = 12.sp
                            )
                        }
                    }
                    Button(
                        onClick = onOpenAccessibilitySettings,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isServiceEnabled) Color.Transparent else PureBlack,
                            contentColor = if (isServiceEnabled) PureBlack else PureWhite
                        ),
                        border = BorderStroke(1.dp, PureBlack),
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

                HorizontalDivider(color = PureBlack.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_language_label),
                        color = PureBlack,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LanguageTogglePill(
                        currentLanguage = currentLanguage,
                        onSelectLanguage = onSelectLanguage
                    )
                }

                HorizontalDivider(color = PureBlack.copy(alpha = 0.12f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_version_label),
                            color = PureBlack,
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
                            color = PureBlack.copy(alpha = 0.7f),
                            fontSize = 12.sp
                        )
                    }
                    if (updateStatus is UpdateStatus.UpdateAvailable) {
                        Button(
                            onClick = onDownloadUpdate,
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PureBlack,
                                contentColor = PureWhite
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = PureBlack)
            ) {
                Text(
                    text = stringResource(R.string.action_close),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}

@Composable
private fun LanguageTogglePill(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                BlockerPreferences.LANG_FR to "FR",
                BlockerPreferences.LANG_EN to "EN"
            ).forEach { (code, label) ->
                val isSelected = currentLanguage == code
                Surface(
                    onClick = { onSelectLanguage(code) },
                    shape = RoundedCornerShape(7.dp),
                    color = if (isSelected) PureBlack else Color.Transparent
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) PureWhite else PureBlack,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}
