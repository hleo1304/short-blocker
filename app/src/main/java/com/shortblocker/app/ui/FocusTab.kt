package com.shortblocker.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shortblocker.app.R
import com.shortblocker.app.data.BlockTarget
import com.shortblocker.app.data.BlockerStatsCalculator
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.Routine
import com.shortblocker.app.ui.theme.PureBlack
import com.shortblocker.app.ui.theme.PureWhite
import java.time.DayOfWeek
import java.util.Locale
import java.util.UUID

private val WEEKDAYS_SET: Set<DayOfWeek> = setOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY
)

private val WEEKEND_SET: Set<DayOfWeek> = setOf(
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY
)

private val ALL_DAYS_SET: Set<DayOfWeek> = DayOfWeek.entries.toSet()

private data class RoutinePreset(
    val nameRes: Int,
    val subtitleRes: Int,
    val startMinuteOfDay: Int,
    val endMinuteOfDay: Int,
    val daysOfWeek: Set<DayOfWeek>
)

private val ROUTINE_PRESETS = listOf(
    RoutinePreset(
        nameRes = R.string.focus_preset_work_name,
        subtitleRes = R.string.focus_preset_work_subtitle,
        startMinuteOfDay = 8 * 60 + 30,
        endMinuteOfDay = 12 * 60,
        daysOfWeek = WEEKDAYS_SET
    ),
    RoutinePreset(
        nameRes = R.string.focus_preset_afternoon_name,
        subtitleRes = R.string.focus_preset_afternoon_subtitle,
        startMinuteOfDay = 14 * 60,
        endMinuteOfDay = 18 * 60,
        daysOfWeek = WEEKDAYS_SET
    ),
    RoutinePreset(
        nameRes = R.string.focus_preset_evening_name,
        subtitleRes = R.string.focus_preset_evening_subtitle,
        startMinuteOfDay = 21 * 60,
        endMinuteOfDay = 23 * 60 + 30,
        daysOfWeek = ALL_DAYS_SET
    ),
    RoutinePreset(
        nameRes = R.string.focus_preset_night_name,
        subtitleRes = R.string.focus_preset_night_subtitle,
        startMinuteOfDay = 22 * 60 + 30,
        endMinuteOfDay = 7 * 60,
        daysOfWeek = ALL_DAYS_SET
    )
)

private val ROUTINE_PRESET_ROWS: List<List<RoutinePreset>> = ROUTINE_PRESETS.chunked(2)

private val ALL_TARGET_INFO_ROWS: List<List<TargetUiInfo>> = allTargetUiInfos().chunked(2)

private val POMODORO_DURATIONS: List<Pair<Int, Int>> = listOf(
    25 to R.string.focus_duration_25,
    60 to R.string.focus_duration_60,
    90 to R.string.focus_duration_90
)

private val DAY_SHORTCUTS: List<Pair<Int, Set<DayOfWeek>>> = listOf(
    R.string.focus_days_weekdays to WEEKDAYS_SET,
    R.string.focus_days_weekend to WEEKEND_SET,
    R.string.focus_days_all to ALL_DAYS_SET
)

private enum class TimePickerField {
    START,
    END
}

@Composable
fun FocusTabContent(
    routines: List<Routine>,
    dailyLimitsMinutes: Map<BlockTarget, Int>,
    consumedSecondsToday: Map<BlockTarget, Int>,
    selectedPomodoroMinutes: Int,
    focusEndEpochMs: Long,
    nowEpochMs: Long,
    onSelectPomodoroMinutes: (Int) -> Unit,
    onStartPomodoro: () -> Unit,
    onStopPomodoro: () -> Unit,
    onSaveRoutine: (Routine) -> Unit,
    onToggleRoutineEnabled: (String, Boolean) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onSetDailyLimitMinutes: (BlockTarget, Int) -> Unit
) {
    val isPomodoroActive = focusEndEpochMs > nowEpochMs

    var routinesExpanded by remember { mutableStateOf(true) }
    var limitsExpanded by remember { mutableStateOf(false) }
    var pomodoroExpanded by remember { mutableStateOf(isPomodoroActive) }

    var showRoutineDialog by remember { mutableStateOf(false) }
    var editingRoutine by remember { mutableStateOf<Routine?>(null) }
    var limitDialogTarget by remember { mutableStateOf<BlockTarget?>(null) }

    LaunchedEffect(isPomodoroActive) {
        if (isPomodoroActive) {
            pomodoroExpanded = true
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        AccordionSectionCard(
            title = stringResource(R.string.focus_section_routines_title),
            expanded = routinesExpanded,
            onToggleExpanded = { routinesExpanded = !routinesExpanded },
            badgeText = routines.size.takeIf { it > 0 }?.toString(),
            trailingAction = {
                val addRoutineCd = stringResource(R.string.focus_add_routine_cd)
                Surface(
                    onClick = {
                        editingRoutine = null
                        showRoutineDialog = true
                    },
                    modifier = Modifier
                        .size(30.dp)
                        .semantics { contentDescription = addRoutineCd },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    border = BorderStroke(1.dp, PureBlack)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            color = PureBlack,
                            fontSize = 17.sp,
                            lineHeight = 17.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        ) {
            RoutinesSectionBody(
                routines = routines,
                onEditRoutine = { routine ->
                    editingRoutine = routine
                    showRoutineDialog = true
                },
                onToggleRoutineEnabled = onToggleRoutineEnabled
            )
        }

        val activeLimitsCount = remember(dailyLimitsMinutes) {
            dailyLimitsMinutes.values.count { it > 0 }
        }
        AccordionSectionCard(
            title = stringResource(R.string.focus_section_limits_title),
            expanded = limitsExpanded,
            onToggleExpanded = { limitsExpanded = !limitsExpanded },
            badgeText = activeLimitsCount.takeIf { it > 0 }?.toString()
        ) {
            DailyLimitsSectionBody(
                dailyLimitsMinutes = dailyLimitsMinutes,
                consumedSecondsToday = consumedSecondsToday,
                onSelectTarget = { target -> limitDialogTarget = target }
            )
        }

        AccordionSectionCard(
            title = stringResource(R.string.focus_section_pomodoro_title),
            expanded = pomodoroExpanded,
            onToggleExpanded = { pomodoroExpanded = !pomodoroExpanded },
            badgeText = if (isPomodoroActive) stringResource(R.string.focus_pomodoro_active_badge) else null,
            badgeHighlighted = isPomodoroActive
        ) {
            PomodoroSectionBody(
                selectedMinutes = selectedPomodoroMinutes,
                onSelectMinutes = onSelectPomodoroMinutes,
                focusEndEpochMs = focusEndEpochMs,
                nowEpochMs = nowEpochMs,
                onStart = onStartPomodoro,
                onStop = onStopPomodoro
            )
        }
    }

    if (showRoutineDialog) {
        RoutineEditorDialog(
            initialRoutine = editingRoutine,
            onSave = { routine ->
                onSaveRoutine(routine)
                showRoutineDialog = false
                editingRoutine = null
            },
            onDelete = { routineId ->
                onDeleteRoutine(routineId)
                showRoutineDialog = false
                editingRoutine = null
            },
            onDismiss = {
                showRoutineDialog = false
                editingRoutine = null
            }
        )
    }

    val targetForLimitDialog = limitDialogTarget
    if (targetForLimitDialog != null) {
        DailyLimitDialog(
            target = targetForLimitDialog,
            currentLimitMinutes = dailyLimitsMinutes[targetForLimitDialog] ?: 0,
            onConfirm = { minutes ->
                onSetDailyLimitMinutes(targetForLimitDialog, minutes)
                limitDialogTarget = null
            },
            onDismiss = { limitDialogTarget = null }
        )
    }
}

@Composable
private fun AccordionSectionCard(
    title: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    badgeText: String? = null,
    badgeHighlighted: Boolean = false,
    trailingAction: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        border = BorderStroke(1.5.dp, PureBlack)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggleExpanded,
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = title,
                            color = PureBlack,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (badgeHighlighted) PureBlack else PureBlack.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = badgeText,
                                    color = if (badgeHighlighted) PureWhite else PureBlack,
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (trailingAction != null) {
                            trailingAction()
                        }
                        ChevronIcon(
                            expanded = expanded,
                            modifier = Modifier.size(18.dp),
                            tint = PureBlack
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    MonochromeDivider()
                    content()
                }
            }
        }
    }
}

@Composable
private fun RoutinesSectionBody(
    routines: List<Routine>,
    onEditRoutine: (Routine) -> Unit,
    onToggleRoutineEnabled: (String, Boolean) -> Unit
) {
    if (routines.isEmpty()) {
        Text(
            text = stringResource(R.string.focus_routines_empty),
            color = PureBlack.copy(alpha = 0.55f),
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
        )
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        routines.forEachIndexed { index, routine ->
            key(routine.id) {
                val onEdit = remember(routine, onEditRoutine) {
                    { onEditRoutine(routine) }
                }
                val onToggle = remember(routine.id, onToggleRoutineEnabled) {
                    { enabled: Boolean -> onToggleRoutineEnabled(routine.id, enabled) }
                }
                RoutineRow(
                    routine = routine,
                    onClick = onEdit,
                    onToggleEnabled = onToggle
                )
                if (index < routines.lastIndex) {
                    MonochromeDivider(modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun RoutineRow(
    routine: Routine,
    onClick: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val contentAlpha = if (routine.enabled) 1f else 0.45f
    val targetInfos = remember(routine.targets) {
        allTargetUiInfos().filter { it.target in routine.targets }
    }
    val scheduleSummary = remember(
        routine.startMinuteOfDay,
        routine.endMinuteOfDay,
        routine.daysOfWeek,
        configuration
    ) {
        "${routine.formatTimeRange()}  |  ${
            FocusScheduleEngine.formatDaysSummary(context, routine.daysOfWeek)
        }"
    }

    Surface(
        onClick = onClick,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = routine.name.ifBlank { stringResource(R.string.focus_routine_default_name) },
                    color = PureBlack.copy(alpha = contentAlpha),
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = scheduleSummary,
                    color = PureBlack.copy(alpha = if (routine.enabled) 0.7f else 0.4f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (targetInfos.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        targetInfos.forEach { info ->
                            Icon(
                                painter = painterResource(id = info.iconRes),
                                contentDescription = stringResource(info.labelRes),
                                tint = PureBlack.copy(alpha = if (routine.enabled) 0.85f else 0.35f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Switch(
                checked = routine.enabled,
                onCheckedChange = onToggleEnabled,
                colors = monochromeSwitchColors()
            )
        }
    }
}

@Composable
private fun DailyLimitsSectionBody(
    dailyLimitsMinutes: Map<BlockTarget, Int>,
    consumedSecondsToday: Map<BlockTarget, Int>,
    onSelectTarget: (BlockTarget) -> Unit
) {
    val context = LocalContext.current
    LocalConfiguration.current
    val rows = allTargetUiInfos()
    Column(modifier = Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, info ->
            key(info.target) {
                val limitMinutes = dailyLimitsMinutes[info.target] ?: 0
                val consumedSeconds = consumedSecondsToday[info.target] ?: 0
                val onRowClick = remember(info.target, onSelectTarget) {
                    { onSelectTarget(info.target) }
                }

                Surface(
                    onClick = onRowClick,
                    color = Color.Transparent
                ) {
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
                            painter = painterResource(id = info.iconRes),
                            contentDescription = stringResource(info.contentDescRes),
                            tint = PureBlack,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(info.labelRes),
                                color = PureBlack,
                                fontSize = 15.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (limitMinutes > 0) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(
                                        R.string.focus_limit_consumed_format,
                                        BlockerStatsCalculator.formatDurationReadable(context, consumedSeconds),
                                        limitMinutes
                                    ),
                                    color = PureBlack.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    val hasLimit = limitMinutes > 0
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (hasLimit) PureBlack else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (hasLimit) PureBlack else PureBlack.copy(alpha = 0.45f)
                        )
                    ) {
                        Text(
                            text = if (hasLimit) {
                                stringResource(R.string.focus_limit_minutes_format, limitMinutes)
                            } else {
                                stringResource(R.string.focus_limit_none)
                            },
                            color = if (hasLimit) PureWhite else PureBlack.copy(alpha = 0.7f),
                            fontSize = 12.sp,
                            lineHeight = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            if (index < rows.lastIndex) {
                MonochromeDivider(modifier = Modifier.padding(horizontal = 16.dp))
            }
            }
        }
    }
}

@Composable
private fun PomodoroSectionBody(
    selectedMinutes: Int,
    onSelectMinutes: (Int) -> Unit,
    focusEndEpochMs: Long,
    nowEpochMs: Long,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val remainingMs = (focusEndEpochMs - nowEpochMs).coerceAtLeast(0L)
    val isActive = focusEndEpochMs > nowEpochMs

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isActive) {
            Text(
                text = FocusScheduleEngine.formatPomodoroCountdown(remainingMs),
                color = PureBlack,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1
            )

            Text(
                text = stringResource(R.string.focus_pomodoro_active_subtitle),
                color = PureBlack.copy(alpha = 0.65f),
                fontSize = 12.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )

            Button(
                onClick = onStop,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = PureBlack
                ),
                border = BorderStroke(1.dp, PureBlack),
                contentPadding = PaddingValues(vertical = 10.dp),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.focus_pomodoro_stop),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                POMODORO_DURATIONS.forEach { (minutes, labelRes) ->
                    val selected = selectedMinutes == minutes
                    Surface(
                        onClick = { onSelectMinutes(minutes) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        color = if (selected) PureBlack else Color.Transparent,
                        border = BorderStroke(1.dp, PureBlack)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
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
            }

            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureBlack,
                    contentColor = PureWhite
                ),
                contentPadding = PaddingValues(vertical = 10.dp),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.focus_pomodoro_start),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = stringResource(R.string.focus_pomodoro_hint),
                color = PureBlack.copy(alpha = 0.6f),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RoutineEditorDialog(
    initialRoutine: Routine?,
    onSave: (Routine) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val isEditing = initialRoutine != null
    var name by remember(initialRoutine) {
        mutableStateOf(initialRoutine?.name ?: "")
    }
    var startMinuteOfDay by remember(initialRoutine) {
        mutableIntStateOf(initialRoutine?.startMinuteOfDay ?: (8 * 60 + 30))
    }
    var endMinuteOfDay by remember(initialRoutine) {
        mutableIntStateOf(initialRoutine?.endMinuteOfDay ?: (12 * 60))
    }
    var selectedDays by remember(initialRoutine) {
        mutableStateOf(initialRoutine?.daysOfWeek ?: WEEKDAYS_SET)
    }
    var selectedTargets by remember(initialRoutine) {
        mutableStateOf(initialRoutine?.targets ?: BlockTarget.entries.toSet())
    }
    var errorMessageRes by remember(initialRoutine) { mutableStateOf<Int?>(null) }
    var activeTimePickerField by remember(initialRoutine) { mutableStateOf<TimePickerField?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp),
            shape = RoundedCornerShape(14.dp),
            color = PureWhite,
            border = BorderStroke(1.5.dp, PureBlack)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(
                        if (isEditing) {
                            R.string.focus_routine_dialog_title_edit
                        } else {
                            R.string.focus_routine_dialog_title_add
                        }
                    ),
                    color = PureBlack,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                )

                MonochromeDivider()

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SectionHeader(title = stringResource(R.string.focus_routine_presets_label))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ROUTINE_PRESET_ROWS.forEach { rowPresets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowPresets.forEach { preset ->
                                    val presetName = stringResource(preset.nameRes)
                                    val isSelected = startMinuteOfDay == preset.startMinuteOfDay &&
                                        endMinuteOfDay == preset.endMinuteOfDay &&
                                        selectedDays == preset.daysOfWeek
                                    Surface(
                                        onClick = {
                                            name = presetName
                                            startMinuteOfDay = preset.startMinuteOfDay
                                            endMinuteOfDay = preset.endMinuteOfDay
                                            selectedDays = preset.daysOfWeek
                                            errorMessageRes = null
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isSelected) PureBlack else Color.Transparent,
                                        border = BorderStroke(1.dp, PureBlack)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = presetName,
                                                color = if (isSelected) PureWhite else PureBlack,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = stringResource(preset.subtitleRes),
                                                color = if (isSelected) {
                                                    PureWhite.copy(alpha = 0.8f)
                                                } else {
                                                    PureBlack.copy(alpha = 0.65f)
                                                },
                                                fontSize = 11.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = {
                            Text(
                                text = stringResource(R.string.focus_routine_name_label),
                                fontSize = 12.sp
                            )
                        },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.focus_routine_name_placeholder),
                                fontSize = 13.sp,
                                color = PureBlack.copy(alpha = 0.45f)
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PureBlack,
                            unfocusedBorderColor = PureBlack.copy(alpha = 0.5f),
                            cursorColor = PureBlack,
                            focusedTextColor = PureBlack,
                            unfocusedTextColor = PureBlack,
                            focusedLabelColor = PureBlack,
                            unfocusedLabelColor = PureBlack.copy(alpha = 0.65f)
                        )
                    )

                    SectionHeader(title = stringResource(R.string.focus_routine_schedule_label))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        TimeCardButton(
                            label = stringResource(R.string.focus_routine_start_label),
                            minuteOfDay = startMinuteOfDay,
                            onClick = { activeTimePickerField = TimePickerField.START },
                            modifier = Modifier.weight(1f)
                        )
                        TimeCardButton(
                            label = stringResource(R.string.focus_routine_end_label),
                            minuteOfDay = endMinuteOfDay,
                            onClick = { activeTimePickerField = TimePickerField.END },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    SectionHeader(title = stringResource(R.string.focus_routine_days_label))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            val selected = day in selectedDays
                            Surface(
                                onClick = {
                                    selectedDays = if (selected) {
                                        selectedDays - day
                                    } else {
                                        selectedDays + day
                                    }
                                    errorMessageRes = null
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp),
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) PureBlack else Color.Transparent,
                                border = BorderStroke(1.dp, PureBlack)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(BlockerStatsCalculator.dayInitialRes(day)),
                                        color = if (selected) PureWhite else PureBlack,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DAY_SHORTCUTS.forEach { (labelRes, daySet) ->
                            val active = selectedDays == daySet
                            Surface(
                                onClick = {
                                    selectedDays = daySet
                                    errorMessageRes = null
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                color = if (active) PureBlack else Color.Transparent,
                                border = BorderStroke(1.dp, PureBlack.copy(alpha = if (active) 1f else 0.5f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        color = if (active) PureWhite else PureBlack,
                                        fontSize = 11.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        SectionHeader(
                            title = stringResource(R.string.focus_routine_apps_label),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp)
                        )
                        val allSelected = selectedTargets.size == BlockTarget.entries.size
                        TextButton(
                            onClick = {
                                selectedTargets = if (allSelected) {
                                    emptySet()
                                } else {
                                    BlockTarget.entries.toSet()
                                }
                                errorMessageRes = null
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(
                                    if (allSelected) {
                                        R.string.focus_apps_deselect_all
                                    } else {
                                        R.string.focus_apps_select_all
                                    }
                                ),
                                color = PureBlack,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ALL_TARGET_INFO_ROWS.forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { info ->
                                    val selected = info.target in selectedTargets
                                    Surface(
                                        onClick = {
                                            selectedTargets = if (selected) {
                                                selectedTargets - info.target
                                            } else {
                                                selectedTargets + info.target
                                            }
                                            errorMessageRes = null
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) PureBlack else Color.Transparent,
                                        border = BorderStroke(1.dp, PureBlack)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                painter = painterResource(id = info.iconRes),
                                                contentDescription = stringResource(info.contentDescRes),
                                                tint = if (selected) PureWhite else PureBlack,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = stringResource(info.labelRes),
                                                color = if (selected) PureWhite else PureBlack,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    errorMessageRes?.let { errRes ->
                        Text(
                            text = stringResource(errRes),
                            color = PureBlack,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                MonochromeDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (initialRoutine != null) {
                        TextButton(
                            onClick = { onDelete(initialRoutine.id) },
                            modifier = Modifier.weight(1f, fill = false),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            colors = ButtonDefaults.textButtonColors(
                                contentColor = PureBlack.copy(alpha = 0.7f)
                            )
                        ) {
                            Text(
                                text = stringResource(R.string.focus_routine_delete),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                textDecoration = TextDecoration.Underline,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(1.dp))
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TextButton(
                            onClick = onDismiss,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            colors = ButtonDefaults.textButtonColors(contentColor = PureBlack)
                        ) {
                            Text(
                                text = stringResource(R.string.focus_picker_cancel),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Button(
                            onClick = {
                                when {
                                    startMinuteOfDay == endMinuteOfDay -> {
                                        errorMessageRes = R.string.focus_routine_error_same_time
                                    }

                                    selectedDays.isEmpty() -> {
                                        errorMessageRes = R.string.focus_routine_error_no_days
                                    }

                                    selectedTargets.isEmpty() -> {
                                        errorMessageRes = R.string.focus_routine_error_no_apps
                                    }

                                    else -> {
                                        val routine = Routine(
                                            id = initialRoutine?.id ?: UUID.randomUUID().toString(),
                                            name = name.trim(),
                                            startMinuteOfDay = startMinuteOfDay,
                                            endMinuteOfDay = endMinuteOfDay,
                                            daysOfWeek = selectedDays,
                                            targets = selectedTargets,
                                            enabled = initialRoutine?.enabled ?: true
                                        )
                                        if (routine.isValid()) {
                                            onSave(routine)
                                        } else {
                                            errorMessageRes = R.string.focus_routine_error_same_time
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PureBlack,
                                contentColor = PureWhite
                            ),
                            elevation = null
                        ) {
                            Text(
                                text = stringResource(R.string.focus_routine_save),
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
        }
    }

    val field = activeTimePickerField
    if (field != null) {
        val currentMinuteOfDay = if (field == TimePickerField.START) startMinuteOfDay else endMinuteOfDay
        MonochromeTimePickerDialog(
            title = stringResource(
                if (field == TimePickerField.START) {
                    R.string.focus_picker_start_title
                } else {
                    R.string.focus_picker_end_title
                }
            ),
            initialHour = currentMinuteOfDay / 60,
            initialMinute = currentMinuteOfDay % 60,
            onConfirm = { hour, minute ->
                val newMinuteOfDay = hour * 60 + minute
                if (field == TimePickerField.START) {
                    startMinuteOfDay = newMinuteOfDay
                } else {
                    endMinuteOfDay = newMinuteOfDay
                }
                errorMessageRes = null
                activeTimePickerField = null
            },
            onDismiss = { activeTimePickerField = null }
        )
    }
}

@Composable
private fun TimeCardButton(
    label: String,
    minuteOfDay: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, PureBlack)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = PureBlack.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "%02d:%02d".format(Locale.ROOT, minuteOfDay / 60, minuteOfDay % 60),
                color = PureBlack,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonochromeTimePickerDialog(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    onConfirm: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val pickerState = rememberTimePickerState(
        initialHour = initialHour.coerceIn(0, 23),
        initialMinute = initialMinute.coerceIn(0, 59),
        is24Hour = true
    )

    val pickerColors = TimePickerDefaults.colors(
        clockDialColor = PureBlack.copy(alpha = 0.06f),
        clockDialSelectedContentColor = PureWhite,
        clockDialUnselectedContentColor = PureBlack,
        selectorColor = PureBlack,
        containerColor = PureWhite,
        periodSelectorBorderColor = PureBlack,
        periodSelectorSelectedContainerColor = PureBlack,
        periodSelectorUnselectedContainerColor = PureWhite,
        periodSelectorSelectedContentColor = PureWhite,
        periodSelectorUnselectedContentColor = PureBlack,
        timeSelectorSelectedContainerColor = PureBlack,
        timeSelectorUnselectedContainerColor = PureBlack.copy(alpha = 0.08f),
        timeSelectorSelectedContentColor = PureWhite,
        timeSelectorUnselectedContentColor = PureBlack
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(max = 400.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = PureWhite,
        titleContentColor = PureBlack,
        textContentColor = PureBlack,
        shape = RoundedCornerShape(14.dp),
        title = {
            Text(
                text = title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(
                    state = pickerState,
                    colors = pickerColors
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(pickerState.hour, pickerState.minute) },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureBlack,
                    contentColor = PureWhite
                ),
                elevation = null
            ) {
                Text(
                    text = stringResource(R.string.focus_time_picker_confirm),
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
                colors = ButtonDefaults.textButtonColors(contentColor = PureBlack)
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
private fun DailyLimitDialog(
    target: BlockTarget,
    currentLimitMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val info = remember(target) { targetUiInfoFor(target) }
    val presets = DailyQuotaPreferences.PRESET_MINUTES
    var selectedLimit by remember(target, currentLimitMinutes) {
        mutableIntStateOf(if (currentLimitMinutes in presets) currentLimitMinutes else 0)
    }
    var customInput by remember(target, currentLimitMinutes) {
        mutableStateOf(
            if (currentLimitMinutes > 0 && currentLimitMinutes !in presets) {
                currentLimitMinutes.toString()
            } else {
                ""
            }
        )
    }
    var customError by remember(target, currentLimitMinutes) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PureWhite,
        titleContentColor = PureBlack,
        textContentColor = PureBlack,
        shape = RoundedCornerShape(14.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    painter = painterResource(id = info.iconRes),
                    contentDescription = stringResource(info.contentDescRes),
                    tint = PureBlack,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.focus_limit_dialog_subtitle),
                        color = PureBlack.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(info.labelRes),
                        color = PureBlack,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionHeader(title = stringResource(R.string.focus_limit_presets_label))

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { minutes ->
                        val isSelected = customInput.isBlank() && selectedLimit == minutes
                        Surface(
                            onClick = {
                                selectedLimit = minutes
                                customInput = ""
                                customError = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSelected) PureBlack else Color.Transparent,
                            border = BorderStroke(1.dp, PureBlack)
                        ) {
                            Text(
                                text = if (minutes == 0) {
                                    stringResource(R.string.focus_limit_none)
                                } else {
                                    stringResource(R.string.focus_limit_minutes_format, minutes)
                                },
                                color = if (isSelected) PureWhite else PureBlack,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = customInput,
                    onValueChange = { raw ->
                        val digitsOnly = raw.filter { it.isDigit() }.take(3)
                        customInput = digitsOnly
                        customError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    label = {
                        Text(
                            text = stringResource(R.string.focus_limit_custom_label),
                            fontSize = 12.sp
                        )
                    },
                    placeholder = {
                        Text(
                            text = stringResource(R.string.focus_limit_custom_placeholder),
                            fontSize = 13.sp,
                            color = PureBlack.copy(alpha = 0.45f)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PureBlack,
                        unfocusedBorderColor = PureBlack.copy(alpha = 0.5f),
                        cursorColor = PureBlack,
                        focusedTextColor = PureBlack,
                        unfocusedTextColor = PureBlack,
                        focusedLabelColor = PureBlack,
                        unfocusedLabelColor = PureBlack.copy(alpha = 0.65f)
                    )
                )

                if (customError) {
                    Text(
                        text = stringResource(R.string.focus_limit_custom_error),
                        color = PureBlack,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = customInput.trim()
                    if (trimmed.isNotEmpty()) {
                        val parsed = trimmed.toIntOrNull()
                        if (parsed == null || parsed !in 1..600) {
                            customError = true
                            return@Button
                        }
                        onConfirm(parsed)
                    } else {
                        onConfirm(selectedLimit)
                    }
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PureBlack,
                    contentColor = PureWhite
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
                colors = ButtonDefaults.textButtonColors(contentColor = PureBlack)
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
