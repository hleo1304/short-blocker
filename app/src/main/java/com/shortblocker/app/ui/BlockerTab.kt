package com.shortblocker.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.Routine
import com.shortblocker.app.data.TargetCardDisplayState
import com.shortblocker.app.data.UpdateStatus
import com.shortblocker.app.ui.theme.PureBlack
import java.time.LocalDateTime

@Composable
fun BlockerTabContent(
    manualStates: Map<BlockTarget, Boolean>,
    routines: List<Routine>,
    focusEndEpochMs: Long,
    dailyLimitsMinutes: Map<BlockTarget, Int>,
    consumedSecondsToday: Map<BlockTarget, Int>,
    nowEpochMs: Long,
    nowDateTime: LocalDateTime,
    updateStatus: UpdateStatus,
    currentVersionName: String,
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onToggleTarget: (BlockTarget, Boolean) -> Unit,
    onDownloadUpdate: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val pomodoroRemaining = (focusEndEpochMs - nowEpochMs).takeIf { it > 0L }
        if (pomodoroRemaining != null) {
            FocusActiveBanner(remainingMs = pomodoroRemaining)
        }

        TargetCardSection(
            title = stringResource(R.string.section_short_videos),
            infos = shortVideoTargetUiInfos(),
            manualStates = manualStates,
            routines = routines,
            focusEndEpochMs = focusEndEpochMs,
            dailyLimitsMinutes = dailyLimitsMinutes,
            consumedSecondsToday = consumedSecondsToday,
            nowEpochMs = nowEpochMs,
            nowDateTime = nowDateTime,
            onToggleTarget = onToggleTarget
        )

        Spacer(modifier = Modifier.height(4.dp))

        TargetCardSection(
            title = stringResource(R.string.section_games),
            infos = gameTargetUiInfos(),
            manualStates = manualStates,
            routines = routines,
            focusEndEpochMs = focusEndEpochMs,
            dailyLimitsMinutes = dailyLimitsMinutes,
            consumedSecondsToday = consumedSecondsToday,
            nowEpochMs = nowEpochMs,
            nowDateTime = nowDateTime,
            onToggleTarget = onToggleTarget
        )

        Spacer(modifier = Modifier.height(12.dp))

        UpdateFooter(
            updateStatus = updateStatus,
            currentVersionName = currentVersionName,
            currentLanguage = currentLanguage,
            onSelectLanguage = onSelectLanguage,
            onDownloadUpdate = onDownloadUpdate
        )
    }
}

@Composable
private fun TargetCardSection(
    title: String,
    infos: List<TargetUiInfo>,
    manualStates: Map<BlockTarget, Boolean>,
    routines: List<Routine>,
    focusEndEpochMs: Long,
    dailyLimitsMinutes: Map<BlockTarget, Int>,
    consumedSecondsToday: Map<BlockTarget, Int>,
    nowEpochMs: Long,
    nowDateTime: LocalDateTime,
    onToggleTarget: (BlockTarget, Boolean) -> Unit
) {
    SectionHeader(title = title)

    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    infos.forEach { info ->
        key(info.target) {
            val isManualEnabled = manualStates[info.target] ?: true
            val dailyLimitMinutes = dailyLimitsMinutes[info.target] ?: 0
            val consumedSeconds = consumedSecondsToday[info.target] ?: 0
            val cardState = remember(
                info.target,
                isManualEnabled,
                focusEndEpochMs,
                routines,
                dailyLimitMinutes,
                consumedSeconds,
                nowEpochMs,
                nowDateTime
            ) {
                FocusScheduleEngine.computeTargetCardState(
                    target = info.target,
                    isManualEnabled = isManualEnabled,
                    focusEndEpochMs = focusEndEpochMs,
                    routines = routines,
                    dailyLimitMinutes = dailyLimitMinutes,
                    consumedSecondsToday = consumedSeconds,
                    nowEpochMs = nowEpochMs,
                    nowDateTime = nowDateTime
                )
            }
            val subtitle = remember(cardState, nowDateTime, configuration) {
                FocusScheduleEngine.formatTargetCardSubtitle(context, cardState, nowDateTime)
            }
            val onToggle = remember(info.target, onToggleTarget) {
                { enabled: Boolean -> onToggleTarget(info.target, enabled) }
            }
            BlockerTargetCard(
                info = info,
                cardState = cardState,
                subtitle = subtitle,
                onToggle = onToggle
            )
        }
    }
}

@Composable
private fun FocusActiveBanner(remainingMs: Long) {
    val context = LocalContext.current
    LocalConfiguration.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Text(
            text = stringResource(
                R.string.focus_active_banner_format,
                FocusScheduleEngine.formatRemainingDuration(context, remainingMs)
            ),
            color = PureBlack,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun BlockerTargetCard(
    info: TargetUiInfo,
    cardState: TargetCardDisplayState,
    subtitle: String?,
    onToggle: (Boolean) -> Unit
) {
    Surface(
        onClick = {
            if (cardState.isSwitchEnabled) {
                onToggle(!cardState.isChecked)
            }
        },
        enabled = cardState.isSwitchEnabled,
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
                    painter = painterResource(id = info.iconRes),
                    contentDescription = stringResource(info.contentDescRes),
                    tint = PureBlack,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(info.labelRes),
                        color = PureBlack,
                        fontSize = 17.sp,
                        lineHeight = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (cardState.isLocked) {
                                LockIcon(
                                    modifier = Modifier.size(12.dp),
                                    tint = PureBlack.copy(alpha = 0.72f),
                                    contentDescription = stringResource(R.string.blocker_lock_cd)
                                )
                            }
                            Text(
                                text = subtitle,
                                color = PureBlack.copy(alpha = if (cardState.isLocked) 0.72f else 0.6f),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = if (cardState.isLocked) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Switch(
                checked = cardState.isChecked,
                onCheckedChange = { checked ->
                    if (cardState.isSwitchEnabled) {
                        onToggle(checked)
                    }
                },
                enabled = cardState.isSwitchEnabled,
                colors = monochromeSwitchColors()
            )
        }
    }
}

@Composable
private fun UpdateFooter(
    updateStatus: UpdateStatus,
    currentVersionName: String,
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onDownloadUpdate: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            when (updateStatus) {
                is UpdateStatus.UpdateAvailable -> {
                    TextButton(
                        onClick = onDownloadUpdate,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = PureBlack
                        ),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(
                                R.string.update_available_format,
                                updateStatus.versionName
                            ),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textDecoration = TextDecoration.Underline,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                UpdateStatus.UpToDate -> {
                    Text(
                        text = stringResource(R.string.version_up_to_date_format, currentVersionName),
                        color = PureBlack.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                UpdateStatus.Unknown -> {
                    Text(
                        text = stringResource(R.string.version_offline_format, currentVersionName),
                        color = PureBlack.copy(alpha = 0.55f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("fr" to "FR", "en" to "EN").forEach { (code, label) ->
                val isSelected = currentLanguage == code
                Surface(
                    onClick = { onSelectLanguage(code) },
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) PureBlack.copy(alpha = 0.08f) else Color.Transparent,
                    border = if (isSelected) BorderStroke(1.dp, PureBlack.copy(alpha = 0.35f)) else null
                ) {
                    Text(
                        text = label,
                        color = PureBlack.copy(alpha = if (isSelected) 0.85f else 0.45f),
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}
