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
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.shortblocker.app.ui.theme.PureWhite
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

        SectionHeader(title = stringResource(R.string.section_short_videos))

        shortVideoTargetUiInfos().forEach { info ->
            val cardState = FocusScheduleEngine.computeTargetCardState(
                target = info.target,
                isManualEnabled = manualStates[info.target] ?: true,
                focusEndEpochMs = focusEndEpochMs,
                routines = routines,
                dailyLimitMinutes = dailyLimitsMinutes[info.target] ?: 0,
                consumedSecondsToday = consumedSecondsToday[info.target] ?: 0,
                nowEpochMs = nowEpochMs,
                nowDateTime = nowDateTime
            )
            BlockerTargetCard(
                info = info,
                cardState = cardState,
                onToggle = { enabled -> onToggleTarget(info.target, enabled) }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        SectionHeader(title = stringResource(R.string.section_games))

        gameTargetUiInfos().forEach { info ->
            val cardState = FocusScheduleEngine.computeTargetCardState(
                target = info.target,
                isManualEnabled = manualStates[info.target] ?: true,
                focusEndEpochMs = focusEndEpochMs,
                routines = routines,
                dailyLimitMinutes = dailyLimitsMinutes[info.target] ?: 0,
                consumedSecondsToday = consumedSecondsToday[info.target] ?: 0,
                nowEpochMs = nowEpochMs,
                nowDateTime = nowDateTime
            )
            BlockerTargetCard(
                info = info,
                cardState = cardState,
                onToggle = { enabled -> onToggleTarget(info.target, enabled) }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        UpdateFooter(
            updateStatus = updateStatus,
            currentVersionName = currentVersionName,
            onDownloadUpdate = onDownloadUpdate
        )
    }
}

@Composable
private fun FocusActiveBanner(remainingMs: Long) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Text(
            text = stringResource(
                R.string.focus_active_banner_format,
                FocusScheduleEngine.formatRemainingDuration(remainingMs)
            ),
            color = PureBlack,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
        )
    }
}

@Composable
private fun BlockerTargetCard(
    info: TargetUiInfo,
    cardState: TargetCardDisplayState,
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
                    val subtitle = cardState.subtitle
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (cardState.isLocked) {
                                LockIcon(
                                    modifier = Modifier.size(12.dp),
                                    tint = PureBlack.copy(alpha = 0.72f)
                                )
                            }
                            Text(
                                text = subtitle,
                                color = PureBlack.copy(alpha = if (cardState.isLocked) 0.72f else 0.6f),
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                                fontWeight = if (cardState.isLocked) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PureWhite,
                    checkedTrackColor = PureBlack,
                    checkedBorderColor = PureBlack,
                    uncheckedThumbColor = PureBlack,
                    uncheckedTrackColor = Color.Transparent,
                    uncheckedBorderColor = PureBlack,
                    disabledCheckedThumbColor = PureWhite,
                    disabledCheckedTrackColor = PureBlack.copy(alpha = 0.55f),
                    disabledCheckedBorderColor = PureBlack.copy(alpha = 0.55f),
                    disabledUncheckedThumbColor = PureBlack.copy(alpha = 0.4f),
                    disabledUncheckedTrackColor = Color.Transparent,
                    disabledUncheckedBorderColor = PureBlack.copy(alpha = 0.4f)
                )
            )
        }
    }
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
