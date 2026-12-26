package com.shortblocker.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerSectionId
import com.shortblocker.app.data.BulkToggleEngine
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.Routine
import com.shortblocker.app.data.TargetCardDisplayState
import com.shortblocker.app.data.UpdateStatus
import com.shortblocker.app.ui.theme.LocalShortBlockerThemeTokens
import java.time.LocalDateTime

@Composable
fun BlockerTabContent(
    isServiceEnabled: Boolean,
    visibleSpecialTargets: List<BlockTarget>,
    selectedAppTargets: List<BlockTarget.GenericApp>,
    blockerSectionOrder: List<BlockerSectionId>,
    manualStates: Map<BlockTarget, Boolean>,
    bulkToggleExcludedKeys: Set<String>,
    routines: List<Routine>,
    focusEndEpochMs: Long,
    dailyLimitsMinutes: Map<BlockTarget, Int>,
    consumedSecondsToday: Map<BlockTarget, Int>,
    nowEpochMs: Long,
    nowDateTime: LocalDateTime,
    updateStatus: UpdateStatus,
    currentVersionName: String,
    remoteChangelog: String? = null,
    onActivateService: () -> Unit,
    onToggleTarget: (BlockTarget, Boolean) -> Unit,
    onApplyBulkToggle: (Map<BlockTarget, Boolean>) -> Unit,
    onSaveBulkToggleExcludedKeys: (Set<String>) -> Unit,
    onToggleSelectedApp: (packageName: String, selected: Boolean, label: String) -> Unit,
    onDownloadUpdate: () -> Unit
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var showChangelogDialog by remember { mutableStateOf(false) }
    var showAppPickerDialog by remember { mutableStateOf(false) }
    var showBulkSettingsDialog by remember { mutableStateOf(false) }
    var bulkFeedbackMessage by remember { mutableStateOf<String?>(null) }

    val selectedPackages = remember(selectedAppTargets) {
        selectedAppTargets.map { it.packageName }.toSet()
    }
    val allTargets = remember(visibleSpecialTargets, selectedAppTargets) {
        visibleSpecialTargets + selectedAppTargets
    }
    val cardStatesByTarget = remember(
        allTargets,
        manualStates,
        focusEndEpochMs,
        routines,
        dailyLimitsMinutes,
        consumedSecondsToday,
        nowEpochMs,
        nowDateTime
    ) {
        allTargets.associateWith { target ->
            FocusScheduleEngine.computeTargetCardState(
                target = target,
                isManualEnabled = manualStates[target] ?: target.defaultManualBlocked,
                focusEndEpochMs = focusEndEpochMs,
                routines = routines,
                dailyLimitMinutes = dailyLimitsMinutes[target] ?: 0,
                consumedSecondsToday = consumedSecondsToday[target] ?: 0,
                nowEpochMs = nowEpochMs,
                nowDateTime = nowDateTime
            )
        }
    }
    val statusKinds = remember(cardStatesByTarget) {
        cardStatesByTarget.mapValues { it.value.statusKind }
    }
    val includedBulkTargets = remember(allTargets, bulkToggleExcludedKeys) {
        BulkToggleEngine.resolveIncludedTargets(allTargets, bulkToggleExcludedKeys)
    }
    val shouldEnableAll = remember(includedBulkTargets, statusKinds, manualStates) {
        BulkToggleEngine.shouldOfferEnableAll(includedBulkTargets, statusKinds, manualStates)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!isServiceEnabled) {
            AccessibilityInactiveBanner(onActivate = onActivateService)
        }

        val pomodoroRemaining = (focusEndEpochMs - nowEpochMs).takeIf { it > 0L }
        if (pomodoroRemaining != null) {
            FocusActiveBanner(remainingMs = pomodoroRemaining)
        }

        QuickBulkToggleBar(
            shouldEnableAll = shouldEnableAll,
            hasIncludedTargets = includedBulkTargets.isNotEmpty(),
            feedbackMessage = bulkFeedbackMessage,
            onBulkAction = {
                if (includedBulkTargets.isEmpty()) {
                    bulkFeedbackMessage = context.getString(R.string.blocker_bulk_none_selected)
                } else {
                    val plan = BulkToggleEngine.plan(
                        enable = shouldEnableAll,
                        includedTargets = includedBulkTargets,
                        manualStates = manualStates,
                        statusKinds = statusKinds
                    )
                    if (plan.changes.isNotEmpty()) {
                        onApplyBulkToggle(plan.changes)
                    }
                    bulkFeedbackMessage = when (plan.lockedSkipped.size) {
                        0 -> null
                        1 -> context.getString(R.string.blocker_bulk_locked_one)
                        else -> context.getString(
                            R.string.blocker_bulk_locked_many_format,
                            plan.lockedSkipped.size
                        )
                    }
                }
            },
            onOpenSettings = { showBulkSettingsDialog = true }
        )

        blockerSectionOrder.forEachIndexed { sectionIndex, sectionId ->
            if (sectionIndex > 0) {
                Spacer(modifier = Modifier.height(4.dp))
            }
            when (sectionId) {
                BlockerSectionId.SPECIAL_TARGETS -> {
                    if (visibleSpecialTargets.isNotEmpty()) {
                        TargetCardSection(
                            title = stringResource(R.string.section_special_targets),
                            targets = visibleSpecialTargets,
                            cardStatesByTarget = cardStatesByTarget,
                            nowDateTime = nowDateTime,
                            onToggleTarget = { target, enabled ->
                                bulkFeedbackMessage = null
                                onToggleTarget(target, enabled)
                            }
                        )
                    }
                }

                BlockerSectionId.APPS -> {
                    TargetCardSection(
                        title = stringResource(R.string.section_selected_apps),
                        targets = selectedAppTargets,
                        emptyText = stringResource(R.string.blocker_selected_apps_empty),
                        cardStatesByTarget = cardStatesByTarget,
                        nowDateTime = nowDateTime,
                        onToggleTarget = { target, enabled ->
                            bulkFeedbackMessage = null
                            onToggleTarget(target, enabled)
                        }
                    )

                    val tokens = LocalShortBlockerThemeTokens.current
                    Button(
                        onClick = { showAppPickerDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.surface,
                            contentColor = colors.onSurface
                        ),
                        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(R.string.blocker_manage_apps_button),
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        UpdateFooter(
            updateStatus = updateStatus,
            currentVersionName = currentVersionName,
            onDownloadUpdate = onDownloadUpdate,
            onShowChangelog = { showChangelogDialog = true }
        )
    }

    if (showBulkSettingsDialog) {
        BulkToggleSettingsDialog(
            allTargets = allTargets,
            excludedKeys = bulkToggleExcludedKeys,
            onSave = { updatedExcluded ->
                onSaveBulkToggleExcludedKeys(updatedExcluded)
                bulkFeedbackMessage = null
                showBulkSettingsDialog = false
            },
            onDismiss = { showBulkSettingsDialog = false }
        )
    }

    if (showAppPickerDialog) {
        AppPickerDialog(
            selectedPackages = selectedPackages,
            onTogglePackage = onToggleSelectedApp,
            onDismiss = { showAppPickerDialog = false }
        )
    }

    if (showChangelogDialog) {
        ChangelogDialog(
            currentVersionName = currentVersionName,
            changelogText = remoteChangelog?.takeIf { it.isNotBlank() }
                ?: stringResource(R.string.changelog_current_notes),
            onDismiss = { showChangelogDialog = false }
        )
    }
}

@Composable
private fun AccessibilityInactiveBanner(
    onActivate: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = colors.surfaceVariant,
        border = BorderStroke(tokens.cardEmphasisBorderWidth, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Color.Transparent)
                        .border(1.5.dp, colors.outline, CircleShape)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.blocker_service_inactive_title),
                        color = colors.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.blocker_service_inactive_subtitle),
                        color = colors.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                Button(
                    onClick = onActivate,
                    modifier = Modifier.height(34.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.primary,
                        contentColor = colors.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                    elevation = null
                ) {
                    Text(
                        text = stringResource(R.string.action_activate),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickBulkToggleBar(
    shouldEnableAll: Boolean,
    hasIncludedTargets: Boolean,
    feedbackMessage: String?,
    onBulkAction: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    val ink = colors.onSurface
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onBulkAction,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp),
                    shape = RoundedCornerShape(tokens.controlCornerRadius),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (shouldEnableAll && hasIncludedTargets) colors.primary else colors.surface,
                        contentColor = if (shouldEnableAll && hasIncludedTargets) colors.onPrimary else colors.onSurface
                    ),
                    border = BorderStroke(
                        tokens.cardBorderWidth,
                        if (shouldEnableAll && hasIncludedTargets) colors.primary else tokens.cardBorderColor
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    elevation = null
                ) {
                    Text(
                        text = if (shouldEnableAll) {
                            stringResource(R.string.blocker_bulk_enable_all)
                        } else {
                            stringResource(R.string.blocker_bulk_disable_all)
                        },
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val settingsCd = stringResource(R.string.blocker_bulk_settings_cd)
                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(tokens.controlCornerRadius),
                    color = colors.surface,
                    border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor),
                    modifier = Modifier
                        .size(38.dp)
                        .semantics { contentDescription = settingsCd }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FilterSlidersIcon(
                            color = ink,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (!feedbackMessage.isNullOrBlank()) {
            Text(
                text = feedbackMessage,
                color = colors.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
private fun BulkToggleSettingsDialog(
    allTargets: List<BlockTarget>,
    excludedKeys: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val colors = MaterialTheme.colorScheme
    var draftIncludedKeys by remember(allTargets, excludedKeys) {
        mutableStateOf(allTargets.map { it.key }.filter { it !in excludedKeys }.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        titleContentColor = colors.onSurface,
        textContentColor = colors.onSurface,
        shape = RoundedCornerShape(14.dp),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.blocker_bulk_settings_title),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.blocker_bulk_settings_subtitle),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = { draftIncludedKeys = allTargets.map { it.key }.toSet() },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Text(
                            text = stringResource(R.string.focus_apps_select_all),
                            color = colors.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        onClick = { draftIncludedKeys = emptySet() },
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Text(
                            text = stringResource(R.string.focus_apps_deselect_all),
                            color = colors.onSurface,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                allTargets.forEach { target ->
                    key(target.key) {
                        val isIncluded = target.key in draftIncludedKeys
                        val label = remember(target, configuration) {
                            target.getDisplayName(context)
                        }
                        val iconCd = remember(target, configuration) {
                            targetContentDescription(context, target)
                        }
                        Surface(
                            onClick = {
                                draftIncludedKeys = if (isIncluded) {
                                    draftIncludedKeys - target.key
                                } else {
                                    draftIncludedKeys + target.key
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            border = BorderStroke(
                                1.dp,
                                if (isIncluded) colors.outline else colors.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    MonochromeTargetIcon(
                                        target = target,
                                        contentDescription = iconCd,
                                        tintForVector = colors.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = label,
                                        color = colors.onSurface,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = isIncluded,
                                    onCheckedChange = { checked ->
                                        draftIncludedKeys = if (checked) {
                                            draftIncludedKeys + target.key
                                        } else {
                                            draftIncludedKeys - target.key
                                        }
                                    },
                                    colors = monochromeSwitchColors()
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val excluded = allTargets
                        .map { it.key }
                        .filter { it !in draftIncludedKeys }
                        .toSet()
                    onSave(excluded)
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary
                ),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.focus_routine_save),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)
            ) {
                Text(
                    text = stringResource(R.string.focus_picker_cancel),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    )
}

@Composable
private fun TargetCardSection(
    title: String,
    targets: List<BlockTarget>,
    emptyText: String? = null,
    cardStatesByTarget: Map<BlockTarget, TargetCardDisplayState>,
    nowDateTime: LocalDateTime,
    onToggleTarget: (BlockTarget, Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    SectionHeader(title = title)

    if (targets.isEmpty()) {
        if (!emptyText.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(tokens.cardCornerRadius),
                color = colors.surface,
                border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
            ) {
                Text(
                    text = emptyText,
                    color = colors.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val configuration = LocalConfiguration.current

    targets.forEach { target ->
        key(target.key) {
            val label = remember(target, configuration) {
                target.getDisplayName(context)
            }
            val iconCd = remember(target, configuration) {
                targetContentDescription(context, target)
            }
            val cardState = cardStatesByTarget[target] ?: TargetCardDisplayState(
                isChecked = target.defaultManualBlocked,
                isSwitchEnabled = true,
                isLocked = false,
                statusKind = if (target.defaultManualBlocked) {
                    com.shortblocker.app.data.TargetCardStatusKind.MANUAL_ON
                } else {
                    com.shortblocker.app.data.TargetCardStatusKind.OFF_IDLE
                },
                subtitle = null
            )
            val subtitle = remember(cardState, nowDateTime, configuration) {
                FocusScheduleEngine.formatTargetCardSubtitle(context, cardState, nowDateTime)
            }
            val onToggle = remember(target, onToggleTarget) {
                { enabled: Boolean -> onToggleTarget(target, enabled) }
            }
            BlockerTargetCard(
                target = target,
                label = label,
                iconContentDescription = iconCd,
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
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    LocalConfiguration.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.controlCornerRadius),
        color = tokens.accentMuted,
        border = BorderStroke(tokens.cardBorderWidth, colors.outline)
    ) {
        Text(
            text = stringResource(
                R.string.focus_active_banner_format,
                FocusScheduleEngine.formatRemainingDuration(context, remainingMs)
            ),
            color = colors.onSurface,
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
    target: BlockTarget,
    label: String,
    iconContentDescription: String,
    cardState: TargetCardDisplayState,
    subtitle: String?,
    onToggle: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    Surface(
        onClick = {
            if (cardState.isSwitchEnabled) {
                onToggle(!cardState.isChecked)
            }
        },
        enabled = cardState.isSwitchEnabled,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = colors.surface,
        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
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
                MonochromeTargetIcon(
                    target = target,
                    contentDescription = iconContentDescription,
                    tintForVector = colors.onSurface,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        color = colors.onSurface,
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
                                    tint = colors.onSurfaceVariant,
                                    contentDescription = stringResource(R.string.blocker_lock_cd)
                                )
                            }
                            Text(
                                text = subtitle,
                                color = colors.onSurfaceVariant,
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
    onDownloadUpdate: () -> Unit,
    onShowChangelog: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when (updateStatus) {
            is UpdateStatus.UpdateAvailable -> {
                TextButton(
                    onClick = onDownloadUpdate,
                    modifier = Modifier.weight(1f, fill = false),
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = colors.onBackground
                    ),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = stringResource(
                            R.string.update_available_format,
                            updateStatus.versionName
                        ),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = TextDecoration.Underline,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            UpdateStatus.UpToDate -> {
                Text(
                    text = stringResource(R.string.version_up_to_date_format, currentVersionName),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(vertical = 6.dp)
                )
            }

            UpdateStatus.Unknown -> {
                Text(
                    text = stringResource(R.string.version_offline_format, currentVersionName),
                    color = colors.onSurfaceVariant,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .padding(vertical = 6.dp)
                )
            }
        }

        VersionInfoBadge(onClick = onShowChangelog)
    }
}

@Composable
private fun VersionInfoBadge(
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(R.string.changelog_info_cd)
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Transparent,
        border = BorderStroke(1.dp, colors.outlineVariant),
        modifier = Modifier
            .size(18.dp)
            .semantics { contentDescription = label }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "i",
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

private data class ChangelogEntry(
    val title: String,
    val body: String?
)

private fun parseChangelogEntries(raw: String): List<ChangelogEntry> = raw
    .lineSequence()
    .map { it.trim() }
    .filter { it.isNotEmpty() }
    .map { line ->
        val cleaned = line
            .removePrefix("- ")
            .removePrefix("* ")
            .trim()
        val pipeIdx = cleaned.indexOf(" | ")
        if (pipeIdx > 0) {
            val title = cleaned.substring(0, pipeIdx).trim()
            val body = cleaned.substring(pipeIdx + 3).trim().takeIf { it.isNotEmpty() }
            if (title.isNotEmpty()) ChangelogEntry(title, body) else ChangelogEntry(cleaned, null)
        } else {
            val spacedColonIdx = cleaned.indexOf(" : ")
            val colonIdx = if (spacedColonIdx > 0) spacedColonIdx else cleaned.indexOf(": ")
            val sepLen = if (spacedColonIdx > 0) 3 else 2
            if (colonIdx > 0) {
                val title = cleaned.substring(0, colonIdx).trim()
                val body = cleaned.substring(colonIdx + sepLen).trim().takeIf { it.isNotEmpty() }
                if (title.isNotEmpty() && body != null) {
                    ChangelogEntry(title, body)
                } else {
                    ChangelogEntry(cleaned, null)
                }
            } else {
                ChangelogEntry(cleaned, null)
            }
        }
    }
    .toList()

@Composable
private fun ChangelogDialog(
    currentVersionName: String,
    changelogText: String,
    onDismiss: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val tokens = LocalShortBlockerThemeTokens.current
    val closeCd = stringResource(R.string.action_close)
    val entries = remember(changelogText) { parseChangelogEntries(changelogText) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(tokens.cardCornerRadius + 4.dp),
            color = colors.background,
            border = BorderStroke(tokens.cardEmphasisBorderWidth, tokens.cardBorderColor)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.changelog_eyebrow),
                                color = colors.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.2.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.primary)
                                    .padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.version_offline_format, currentVersionName),
                                    color = colors.onPrimary,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(10.dp))

                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            Surface(
                                onClick = onDismiss,
                                shape = RoundedCornerShape(tokens.controlCornerRadius),
                                color = colors.surface,
                                border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor),
                                modifier = Modifier
                                    .size(34.dp)
                                    .semantics { contentDescription = closeCd }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    CloseCrossIcon(
                                        color = colors.onSurface,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.changelog_dialog_title),
                        color = colors.onBackground,
                        fontSize = 22.sp,
                        lineHeight = 27.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )

                    Text(
                        text = stringResource(R.string.changelog_subtitle),
                        color = colors.onSurfaceVariant,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }

                MonochromeDivider()

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(tokens.cardCornerRadius),
                        color = colors.surface,
                        border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorderColor)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            entries.forEachIndexed { index, entry ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 6.dp)
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(colors.primary)
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Text(
                                            text = entry.title,
                                            color = colors.onSurface,
                                            fontSize = 15.sp,
                                            lineHeight = 20.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (!entry.body.isNullOrBlank()) {
                                            Text(
                                                text = entry.body,
                                                color = colors.onSurfaceVariant,
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    }
                                }

                                if (index < entries.lastIndex) {
                                    MonochromeDivider()
                                }
                            }
                        }
                    }
                }

                MonochromeDivider()

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(tokens.controlCornerRadius),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primary,
                            contentColor = colors.onPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 13.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(R.string.action_close),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
