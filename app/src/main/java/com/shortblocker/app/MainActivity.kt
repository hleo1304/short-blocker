package com.shortblocker.app

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BlockerStatsCalculator
import com.shortblocker.app.data.BlockerStatsPreferences
import com.shortblocker.app.data.BlockerStatsSnapshot
import com.shortblocker.app.data.TargetStats
import com.shortblocker.app.data.UpdateChecker
import com.shortblocker.app.data.UpdateStatus
import com.shortblocker.app.service.AccessibilityServiceUtils
import com.shortblocker.app.ui.theme.PureBlack
import com.shortblocker.app.ui.theme.PureWhite
import com.shortblocker.app.ui.theme.ShortBlockerTheme

private enum class MainTab {
    BLOCKER,
    STATS
}

class MainActivity : ComponentActivity() {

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
                    ShortBlockerScreen()
                }
            }
        }
    }
}

@Composable
private fun ShortBlockerScreen() {
    val context = LocalContext.current
    val preferences = remember(context) { BlockerPreferences(context) }
    val statsPreferences = remember(context) { BlockerStatsPreferences(context) }

    var selectedTab by remember { mutableStateOf(MainTab.BLOCKER) }
    var isServiceEnabled by remember {
        mutableStateOf(AccessibilityServiceUtils.isShortBlockerServiceEnabled(context))
    }
    var showRestrictedHelp by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    var blockInstagramReels by remember {
        mutableStateOf(preferences.isInstagramReelsBlocked())
    }
    var blockYoutubeShorts by remember {
        mutableStateOf(preferences.isYoutubeShortsBlocked())
    }
    var blockBrawlStars by remember {
        mutableStateOf(preferences.isBrawlStarsBlocked())
    }
    var blockClashOfClans by remember {
        mutableStateOf(preferences.isClashOfClansBlocked())
    }
    var blockClashRoyale by remember {
        mutableStateOf(preferences.isClashRoyaleBlocked())
    }

    var statsSnapshot by remember { mutableStateOf(statsPreferences.getSnapshot()) }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var updateStatus by remember { mutableStateOf<UpdateStatus>(UpdateStatus.Unknown) }

    LaunchedEffect(Unit) {
        updateStatus = UpdateChecker.checkForUpdate(BuildConfig.VERSION_CODE)
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isServiceEnabled = AccessibilityServiceUtils.isShortBlockerServiceEnabled(context)
        blockInstagramReels = preferences.isInstagramReelsBlocked()
        blockYoutubeShorts = preferences.isYoutubeShortsBlocked()
        blockBrawlStars = preferences.isBrawlStarsBlocked()
        blockClashOfClans = preferences.isClashOfClansBlocked()
        blockClashRoyale = preferences.isClashRoyaleBlocked()
        statsSnapshot = statsPreferences.getSnapshot()
        nowEpochMs = System.currentTimeMillis()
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

        Text(
            text = stringResource(R.string.app_name),
            color = PureBlack,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.5).sp
        )

        TabSelector(
            selectedTab = selectedTab,
            onSelectTab = { tab ->
                selectedTab = tab
                if (tab == MainTab.STATS) {
                    statsSnapshot = statsPreferences.getSnapshot()
                    nowEpochMs = System.currentTimeMillis()
                }
            }
        )

        if (selectedTab == MainTab.BLOCKER) {
            SectionHeader(title = stringResource(R.string.section_short_videos))

            BlockerToggleCard(
                iconRes = R.drawable.ic_instagram_mono,
                iconContentDescription = stringResource(R.string.cd_instagram_logo),
                label = stringResource(R.string.label_insta_reels),
                checked = blockInstagramReels,
                onCheckedChange = { enabled ->
                    blockInstagramReels = enabled
                    preferences.setInstagramReelsBlocked(enabled)
                }
            )

            BlockerToggleCard(
                iconRes = R.drawable.ic_youtube_mono,
                iconContentDescription = stringResource(R.string.cd_youtube_logo),
                label = stringResource(R.string.label_youtube_shorts),
                checked = blockYoutubeShorts,
                onCheckedChange = { enabled ->
                    blockYoutubeShorts = enabled
                    preferences.setYoutubeShortsBlocked(enabled)
                }
            )

            Spacer(modifier = Modifier.height(4.dp))

            SectionHeader(title = stringResource(R.string.section_games))

            BlockerToggleCard(
                iconRes = R.drawable.ic_brawlstars_mono,
                iconContentDescription = stringResource(R.string.cd_brawl_stars_logo),
                label = stringResource(R.string.label_brawl_stars),
                checked = blockBrawlStars,
                onCheckedChange = { enabled ->
                    blockBrawlStars = enabled
                    preferences.setBrawlStarsBlocked(enabled)
                }
            )

            BlockerToggleCard(
                iconRes = R.drawable.ic_clashofclans_mono,
                iconContentDescription = stringResource(R.string.cd_clash_of_clans_logo),
                label = stringResource(R.string.label_clash_of_clans),
                checked = blockClashOfClans,
                onCheckedChange = { enabled ->
                    blockClashOfClans = enabled
                    preferences.setClashOfClansBlocked(enabled)
                }
            )

            BlockerToggleCard(
                iconRes = R.drawable.ic_clashroyale_mono,
                iconContentDescription = stringResource(R.string.cd_clash_royale_logo),
                label = stringResource(R.string.label_clash_royale),
                checked = blockClashRoyale,
                onCheckedChange = { enabled ->
                    blockClashRoyale = enabled
                    preferences.setClashRoyaleBlocked(enabled)
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            UpdateFooter(
                updateStatus = updateStatus,
                currentVersionName = BuildConfig.VERSION_NAME,
                onDownloadUpdate = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.LATEST_APK_URL))
                    runCatching { context.startActivity(intent) }
                }
            )
        } else {
            StatsTabContent(
                snapshot = statsSnapshot,
                nowEpochMs = nowEpochMs,
                onRequestReset = { showResetDialog = true }
            )
        }
    }

    if (showResetDialog) {
        ResetStatsConfirmDialog(
            onConfirm = {
                statsPreferences.resetStats()
                statsSnapshot = statsPreferences.getSnapshot()
                nowEpochMs = System.currentTimeMillis()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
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
            modifier = Modifier.padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) PureWhite else PureBlack,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun StatsTabContent(
    snapshot: BlockerStatsSnapshot,
    nowEpochMs: Long,
    onRequestReset: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatSummaryCard(
                label = stringResource(R.string.stats_blocked_today_label),
                primaryValue = snapshot.todayTotal.toString(),
                secondaryText = stringResource(
                    R.string.stats_total_format,
                    snapshot.allTimeTotal.toString()
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            StatSummaryCard(
                label = stringResource(R.string.stats_time_saved_label),
                primaryValue = BlockerStatsCalculator.formatDurationMinutes(snapshot.todaySavedMinutes),
                secondaryText = stringResource(
                    R.string.stats_total_format,
                    BlockerStatsCalculator.formatDurationMinutes(snapshot.allTimeSavedMinutes)
                ),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }

        SectionHeader(title = stringResource(R.string.stats_section_7_days))

        ShortsSevenDayHistogramCard(snapshot = snapshot)

        NerdStatsRowCard(
            peakHourText = BlockerStatsCalculator.formatPeakHourRange(snapshot.peakHour),
            lastBlockText = BlockerStatsCalculator.formatRelativeLastBlock(
                snapshot.lastBlockedEpochMs,
                nowEpochMs
            )
        )

        SectionHeader(title = stringResource(R.string.stats_section_by_app))

        AppBreakdownCard(byTarget = snapshot.byTarget)

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            TextButton(
                onClick = onRequestReset,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = PureBlack.copy(alpha = 0.6f)
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.stats_reset_action),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textDecoration = TextDecoration.Underline
                )
            }
        }
    }
}

@Composable
private fun StatSummaryCard(
    label: String,
    primaryValue: String,
    secondaryText: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                color = PureBlack,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.9.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = primaryValue,
                color = PureBlack,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = secondaryText,
                color = PureBlack.copy(alpha = 0.65f),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ShortsSevenDayHistogramCard(snapshot: BlockerStatsSnapshot) {
    val maxCount = snapshot.last7DaysShorts.maxOfOrNull { it.count }?.coerceAtLeast(1) ?: 1
    val barAreaMaxHeight = 72.dp

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            snapshot.last7DaysShorts.forEachIndexed { index, dayStat ->
                val isToday = index == snapshot.last7DaysShorts.lastIndex
                val ratio = dayStat.count.toFloat() / maxCount.toFloat()
                val barHeight = if (dayStat.count > 0) {
                    (barAreaMaxHeight * ratio).coerceAtLeast(6.dp)
                } else {
                    2.dp
                }

                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.height(16.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        if (dayStat.count > 0) {
                            Text(
                                text = dayStat.count.toString(),
                                color = PureBlack,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Box(
                        modifier = Modifier
                            .height(barAreaMaxHeight)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .width(10.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                                .background(
                                    if (dayStat.count > 0) {
                                        PureBlack
                                    } else {
                                        PureBlack.copy(alpha = 0.25f)
                                    }
                                )
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = BlockerStatsCalculator.frenchDayInitial(dayStat.date.dayOfWeek),
                        color = if (isToday) PureBlack else PureBlack.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun NerdStatsRowCard(
    peakHourText: String,
    lastBlockText: String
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
                .height(IntrinsicSize.Min)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.stats_peak_hour_label),
                    color = PureBlack.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = peakHourText,
                    color = PureBlack,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(PureBlack.copy(alpha = 0.2f))
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.stats_last_block_label),
                    color = PureBlack.copy(alpha = 0.65f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = lastBlockText,
                    color = PureBlack,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun AppBreakdownCard(byTarget: Map<BlockTarget, TargetStats>) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            val rows = listOf(
                Triple(BlockTarget.INSTAGRAM_REELS, R.drawable.ic_instagram_mono, R.string.label_insta_reels),
                Triple(BlockTarget.YOUTUBE_SHORTS, R.drawable.ic_youtube_mono, R.string.label_youtube_shorts),
                Triple(BlockTarget.BRAWL_STARS, R.drawable.ic_brawlstars_mono, R.string.label_brawl_stars),
                Triple(BlockTarget.CLASH_OF_CLANS, R.drawable.ic_clashofclans_mono, R.string.label_clash_of_clans),
                Triple(BlockTarget.CLASH_ROYALE, R.drawable.ic_clashroyale_mono, R.string.label_clash_royale)
            )

            rows.forEachIndexed { index, (target, iconRes, labelRes) ->
                val stats = byTarget[target] ?: TargetStats(today = 0, total = 0)
                val label = stringResource(labelRes)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = label,
                            tint = PureBlack,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = label,
                            color = PureBlack,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Text(
                        text = stringResource(
                            R.string.stats_app_count_format,
                            stats.today,
                            stats.total
                        ),
                        color = PureBlack,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (index < rows.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(PureBlack.copy(alpha = 0.15f))
                    )
                }
            }
        }
    }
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
private fun UpdateFooter(
    updateStatus: UpdateStatus,
    currentVersionName: String,
    onDownloadUpdate: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        when (updateStatus) {
            is UpdateStatus.UpdateAvailable -> {
                TextButton(
                    onClick = onDownloadUpdate,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = PureBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.update_available_format,
                            updateStatus.versionName
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline
                    )
                }
            }

            UpdateStatus.UpToDate -> {
                Text(
                    text = stringResource(R.string.version_up_to_date_format, currentVersionName),
                    color = PureBlack.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }

            UpdateStatus.Unknown -> {
                Text(
                    text = stringResource(R.string.version_offline_format, currentVersionName),
                    color = PureBlack.copy(alpha = 0.55f),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = PureBlack,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp)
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
                Column {
                    Text(
                        text = stringResource(R.string.service_status_label),
                        color = PureBlack,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = stringResource(
                            if (isEnabled) R.string.status_active else R.string.status_inactive
                        ),
                        color = PureBlack,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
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
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun BlockerToggleCard(
    @DrawableRes iconRes: Int,
    iconContentDescription: String,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    painter = painterResource(id = iconRes),
                    contentDescription = iconContentDescription,
                    tint = PureBlack,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = label,
                    color = PureBlack,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = PureBlack,
                    checkedBorderColor = PureBlack,
                    uncheckedThumbColor = PureBlack,
                    uncheckedTrackColor = Color.Transparent,
                    uncheckedBorderColor = PureBlack
                )
            )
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
