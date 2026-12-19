package com.shortblocker.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shortblocker.app.R
import com.shortblocker.app.data.AppThemeMode
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerPreferences
import com.shortblocker.app.data.BlockerSectionId
import com.shortblocker.app.data.MainTabId
import com.shortblocker.app.data.TargetCardStatusKind
import com.shortblocker.app.ui.theme.themePreviewColors

@Composable
fun CustomizationScreen(
    currentTheme: AppThemeMode,
    currentLanguage: String,
    orderedSpecialTargets: List<BlockTarget>,
    hiddenSpecialTargetKeys: Set<String>,
    specialTargetStatusKinds: Map<BlockTarget, TargetCardStatusKind>,
    orderedSelectedAppTargets: List<BlockTarget.GenericApp>,
    statsHiddenTargetKeys: Set<String>,
    blockerSectionOrder: List<BlockerSectionId>,
    mainTabOrder: List<MainTabId>,
    onSelectTheme: (AppThemeMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleSpecialTargetVisibility: (BlockTarget, Boolean) -> Unit,
    onOpenAppPicker: () -> Unit,
    onToggleStatsTargetVisibility: (BlockTarget, Boolean) -> Unit,
    onUpdateMainTabOrder: (List<MainTabId>) -> Unit,
    onUpdateBlockerSectionOrder: (List<BlockerSectionId>) -> Unit,
    onUpdateSpecialTargetOrder: (List<BlockTarget>) -> Unit,
    onUpdateAppCardOrder: (List<BlockTarget.GenericApp>) -> Unit,
    onResetDefaults: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    val allActiveTargets = remember(orderedSpecialTargets, orderedSelectedAppTargets) {
        orderedSpecialTargets + orderedSelectedAppTargets
    }

    Surface(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        color = colors.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            CustomizationTopBar(onClose = onClose)
            CustomizationDivider()

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // 1. Visibility of targets & features
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CustomizationSectionHeader(
                        title = stringResource(R.string.custom_section_visibility)
                    )
                    Text(
                        text = stringResource(R.string.custom_visibility_hide_note),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            orderedSpecialTargets.forEachIndexed { index, target ->
                                val statusKind = specialTargetStatusKinds[target]
                                val isForcedLock = BlockerPreferences.isForcedLockStatus(statusKind)
                                val isVisible = isForcedLock || target.key !in hiddenSpecialTargetKeys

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
                                        MonochromeTargetIcon(
                                            target = target,
                                            contentDescription = targetContentDescription(context, target),
                                            tintForVector = colors.onSurface,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = target.getDisplayName(context),
                                                color = colors.onSurface,
                                                fontSize = 14.sp,
                                                lineHeight = 18.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isForcedLock) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    LockIcon(
                                                        modifier = Modifier.size(12.dp),
                                                        tint = colors.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = stringResource(R.string.custom_visibility_locked_note),
                                                        color = colors.onSurfaceVariant,
                                                        fontSize = 11.sp,
                                                        lineHeight = 14.sp,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = isVisible,
                                        onCheckedChange = { checked ->
                                            if (!isForcedLock) {
                                                onToggleSpecialTargetVisibility(target, checked)
                                            }
                                        },
                                        enabled = !isForcedLock,
                                        colors = themedSwitchColors()
                                    )
                                }

                                if (index < orderedSpecialTargets.lastIndex) {
                                    CustomizationDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onOpenAppPicker,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = colors.onSurface
                        ),
                        border = BorderStroke(1.dp, colors.outline),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        elevation = null
                    ) {
                        Text(
                            text = stringResource(R.string.blocker_manage_apps_button),
                            fontSize = 13.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // 2. Minimalist Themes & Colors
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CustomizationSectionHeader(
                        title = stringResource(R.string.custom_section_themes)
                    )
                    ThemePickerGrid(
                        currentTheme = currentTheme,
                        onSelectTheme = onSelectTheme
                    )
                }

                // 3. Language
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CustomizationSectionHeader(
                        title = stringResource(R.string.settings_language_label).uppercase()
                    )
                    LanguageSegmentedToggle(
                        currentLanguage = currentLanguage,
                        onSelectLanguage = onSelectLanguage
                    )
                }

                // 4. Stats Charts Customization
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CustomizationSectionHeader(
                        title = stringResource(R.string.custom_section_stats)
                    )
                    Text(
                        text = stringResource(R.string.custom_stats_hint),
                        color = colors.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.outline)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            allActiveTargets.forEachIndexed { index, target ->
                                val visibleInStats = target.key !in statsHiddenTargetKeys
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        MonochromeTargetIcon(
                                            target = target,
                                            contentDescription = targetContentDescription(context, target),
                                            tintForVector = colors.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            text = target.getDisplayName(context),
                                            color = colors.onSurface,
                                            fontSize = 14.sp,
                                            lineHeight = 18.sp,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Switch(
                                        checked = visibleInStats,
                                        onCheckedChange = { checked ->
                                            onToggleStatsTargetVisibility(target, checked)
                                        },
                                        colors = themedSwitchColors()
                                    )
                                }
                                if (index < allActiveTargets.lastIndex) {
                                    CustomizationDivider(
                                        modifier = Modifier.padding(horizontal = 14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Custom Layout & Ordering
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CustomizationSectionHeader(
                        title = stringResource(R.string.custom_section_layout)
                    )

                    ReorderableListCard(
                        title = stringResource(R.string.custom_order_main_tabs),
                        items = mainTabOrder,
                        labelFor = { tab ->
                            when (tab) {
                                MainTabId.BLOCKER -> stringResource(R.string.tab_blocker)
                                MainTabId.STATS -> stringResource(R.string.tab_stats)
                                MainTabId.FOCUS -> stringResource(R.string.tab_focus)
                            }
                        },
                        onMove = { from, to ->
                            onUpdateMainTabOrder(moveItem(mainTabOrder, from, to))
                        }
                    )

                    ReorderableListCard(
                        title = stringResource(R.string.custom_order_blocker_sections),
                        items = blockerSectionOrder,
                        labelFor = { section ->
                            when (section) {
                                BlockerSectionId.SPECIAL_TARGETS -> stringResource(R.string.section_special_targets)
                                BlockerSectionId.APPS -> stringResource(R.string.section_selected_apps)
                            }
                        },
                        onMove = { from, to ->
                            onUpdateBlockerSectionOrder(moveItem(blockerSectionOrder, from, to))
                        }
                    )

                    ReorderableListCard(
                        title = stringResource(R.string.custom_order_special_targets),
                        items = orderedSpecialTargets,
                        labelFor = { target -> target.getDisplayName(context) },
                        leadingIcon = { target ->
                            MonochromeTargetIcon(
                                target = target,
                                contentDescription = targetContentDescription(context, target),
                                tintForVector = colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onMove = { from, to ->
                            onUpdateSpecialTargetOrder(moveItem(orderedSpecialTargets, from, to))
                        }
                    )

                    if (orderedSelectedAppTargets.size > 1) {
                        ReorderableListCard(
                            title = stringResource(R.string.custom_order_app_cards),
                            items = orderedSelectedAppTargets,
                            labelFor = { target -> target.getDisplayName(context) },
                            leadingIcon = { target ->
                                MonochromeTargetIcon(
                                    target = target,
                                    contentDescription = targetContentDescription(context, target),
                                    tintForVector = colors.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            onMove = { from, to ->
                                onUpdateAppCardOrder(moveItem(orderedSelectedAppTargets, from, to))
                            }
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = colors.surfaceVariant,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.custom_order_app_cards),
                                    color = colors.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(R.string.custom_order_apps_hint),
                                    color = colors.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }

                // Reset Display Customization
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = { showResetConfirmDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = colors.onSurface
                    ),
                    border = BorderStroke(1.dp, colors.outline),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    elevation = null
                ) {
                    Text(
                        text = stringResource(R.string.custom_reset_button),
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = colors.surface,
            titleContentColor = colors.onSurface,
            textContentColor = colors.onSurfaceVariant,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = stringResource(R.string.custom_reset_dialog_title),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.custom_reset_dialog_message),
                    fontSize = 13.sp,
                    lineHeight = 19.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        onResetDefaults()
                    },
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
                    onClick = { showResetConfirmDialog = false },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.onSurface)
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
}

@Composable
private fun CustomizationTopBar(onClose: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val closeCd = stringResource(R.string.action_close)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Surface(
                onClick = onClose,
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, colors.outline),
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = closeCd }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    BackArrowIcon(
                        tint = colors.onSurface,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = stringResource(R.string.custom_screen_title),
                color = colors.onBackground,
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemePickerGrid(
    currentTheme: AppThemeMode,
    onSelectTheme: (AppThemeMode) -> Unit
) {
    val rows = remember {
        listOf(
            listOf(AppThemeMode.PURE_LIGHT, AppThemeMode.OLED_DARK),
            listOf(AppThemeMode.E_INK_PAPER, AppThemeMode.MINIMAL_SLATE)
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowModes.forEach { mode ->
                    ThemePreviewCard(
                        mode = mode,
                        selected = mode == currentTheme,
                        onClick = { onSelectTheme(mode) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(
    mode: AppThemeMode,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val (swatchBg, swatchInk) = themePreviewColors(mode)
    val label = when (mode) {
        AppThemeMode.PURE_LIGHT -> stringResource(R.string.custom_theme_pure_light)
        AppThemeMode.OLED_DARK -> stringResource(R.string.custom_theme_oled_dark)
        AppThemeMode.E_INK_PAPER -> stringResource(R.string.custom_theme_e_ink_paper)
        AppThemeMode.MINIMAL_SLATE -> stringResource(R.string.custom_theme_minimal_slate)
    }

    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) colors.surfaceVariant else colors.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) colors.primary else colors.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DualToneSwatch(
                    backgroundColor = swatchBg,
                    inkColor = swatchInk,
                    borderColor = colors.outline
                )
                if (selected) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.primary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.custom_theme_selected_badge),
                            color = colors.onPrimary,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Text(
                text = label,
                color = colors.onSurface,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DualToneSwatch(
    backgroundColor: Color,
    inkColor: Color,
    borderColor: Color
) {
    Canvas(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .border(1.dp, borderColor, CircleShape)
    ) {
        drawRect(color = backgroundColor)
        drawRect(
            color = inkColor,
            topLeft = Offset(size.width / 2f, 0f),
            size = Size(size.width / 2f, size.height)
        )
    }
}

@Composable
private fun LanguageSegmentedToggle(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val options = listOf(
        BlockerPreferences.LANG_FR to "FR",
        BlockerPreferences.LANG_EN to "EN"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (code, label) ->
                val selected = currentLanguage.equals(code, ignoreCase = true)
                Surface(
                    onClick = { onSelectLanguage(code) },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(8.dp),
                    color = if (selected) colors.primary else Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (selected) colors.onPrimary else colors.onSurface,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun <T> ReorderableListCard(
    title: String,
    items: List<T>,
    labelFor: @Composable (T) -> String,
    leadingIcon: (@Composable (T) -> Unit)? = null,
    onMove: (fromIndex: Int, toIndex: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val moveUpCd = stringResource(R.string.custom_move_up_cd)
    val moveDownCd = stringResource(R.string.custom_move_down_cd)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = title,
                color = colors.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
            CustomizationDivider()

            items.forEachIndexed { index, item ->
                val canMoveUp = index > 0
                val canMoveDown = index < items.lastIndex

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (leadingIcon != null) {
                            leadingIcon(item)
                            Spacer(modifier = Modifier.width(10.dp))
                        }
                        Text(
                            text = labelFor(item),
                            color = colors.onSurface,
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OrderArrowButton(
                            up = true,
                            enabled = canMoveUp,
                            contentDescription = moveUpCd,
                            onClick = { onMove(index, index - 1) }
                        )
                        OrderArrowButton(
                            up = false,
                            enabled = canMoveDown,
                            contentDescription = moveDownCd,
                            onClick = { onMove(index, index + 1) }
                        )
                    }
                }

                if (index < items.lastIndex) {
                    CustomizationDivider(modifier = Modifier.padding(horizontal = 14.dp))
                }
            }
        }
    }
}

@Composable
private fun OrderArrowButton(
    up: Boolean,
    enabled: Boolean,
    contentDescription: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val borderColor = if (enabled) colors.outline else colors.outlineVariant
    val arrowTint = if (enabled) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.4f)

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(8.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .size(32.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(14.dp)) {
                val strokeWidth = 1.6.dp.toPx()
                val path = Path()
                if (up) {
                    path.moveTo(size.width * 0.2f, size.height * 0.65f)
                    path.lineTo(size.width * 0.5f, size.height * 0.35f)
                    path.lineTo(size.width * 0.8f, size.height * 0.65f)
                } else {
                    path.moveTo(size.width * 0.2f, size.height * 0.35f)
                    path.lineTo(size.width * 0.5f, size.height * 0.65f)
                    path.lineTo(size.width * 0.8f, size.height * 0.35f)
                }
                drawPath(
                    path = path,
                    color = arrowTint,
                    style = Stroke(
                        width = strokeWidth,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
private fun BackArrowIcon(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = 1.8.dp.toPx()
        val midY = size.height / 2f
        val leftX = size.width * 0.2f
        val rightX = size.width * 0.82f

        drawLine(
            color = tint,
            start = Offset(rightX, midY),
            end = Offset(leftX, midY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )

        val headPath = Path().apply {
            moveTo(size.width * 0.48f, size.height * 0.22f)
            lineTo(leftX, midY)
            lineTo(size.width * 0.48f, size.height * 0.78f)
        }
        drawPath(
            path = headPath,
            color = tint,
            style = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun CustomizationSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.onBackground,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.2.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier.padding(top = 2.dp, start = 2.dp)
    )
}

@Composable
private fun CustomizationDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant)
    )
}

@Composable
private fun themedSwitchColors(): SwitchColors {
    val colors = MaterialTheme.colorScheme
    return SwitchDefaults.colors(
        checkedThumbColor = colors.onPrimary,
        checkedTrackColor = colors.primary,
        checkedBorderColor = colors.primary,
        uncheckedThumbColor = colors.onSurface,
        uncheckedTrackColor = Color.Transparent,
        uncheckedBorderColor = colors.outline,
        disabledCheckedThumbColor = colors.onPrimary,
        disabledCheckedTrackColor = colors.primary.copy(alpha = 0.55f),
        disabledCheckedBorderColor = colors.primary.copy(alpha = 0.55f),
        disabledUncheckedThumbColor = colors.onSurfaceVariant.copy(alpha = 0.45f),
        disabledUncheckedTrackColor = Color.Transparent,
        disabledUncheckedBorderColor = colors.outlineVariant
    )
}

private fun <T> moveItem(list: List<T>, fromIndex: Int, toIndex: Int): List<T> {
    if (fromIndex !in list.indices || toIndex !in list.indices || fromIndex == toIndex) {
        return list
    }
    val mutable = list.toMutableList()
    val moved = mutable.removeAt(fromIndex)
    mutable.add(toIndex, moved)
    return mutable
}
