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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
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
import com.shortblocker.app.data.DailyLimitSchedule
import com.shortblocker.app.data.DailyQuotaPreferences
import com.shortblocker.app.data.FocusScheduleEngine
import com.shortblocker.app.data.Routine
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

private const val MAX_ROUTINE_ROW_ICONS = 6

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
    activeTargets: List<BlockTarget>,
    routines: List<Routine>,
    limitSchedules: Map<BlockTarget, DailyLimitSchedule>,
    dailyLimitsMinutes: Map<BlockTarget, Int>,
    consumedSecondsToday: Map<BlockTarget, Int>,
    todayDayOfWeek: DayOfWeek,
    selectedPomodoroMinutes: Int,
    focusEndEpochMs: Long,
    nowEpochMs: Long,
    onSelectPomodoroMinutes: (Int) -> Unit,
    onStartPomodoro: () -> Unit,
    onStopPomodoro: () -> Unit,
    onSaveRoutine: (Routine) -> Unit,
    onToggleRoutineEnabled: (String, Boolean) -> Unit,
    onDeleteRoutine: (String) -> Unit,
    onSetLimitSchedule: (BlockTarget, DailyLimitSchedule) -> Unit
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
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+",
                            color = MaterialTheme.colorScheme.onSurface,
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

        val activeLimitsCount = remember(activeTargets, limitSchedules, dailyLimitsMinutes) {
            activeTargets.count { target ->
                (limitSchedules[target]?.hasAnyLimit == true) || ((dailyLimitsMinutes[target] ?: 0) > 0)
            }
        }
        AccordionSectionCard(
            title = stringResource(R.string.focus_section_limits_title),
            expanded = limitsExpanded,
            onToggleExpanded = { limitsExpanded = !limitsExpanded },
            badgeText = activeLimitsCount.takeIf { it > 0 }?.toString()
        ) {
            DailyLimitsSectionBody(
                activeTargets = activeTargets,
                limitSchedules = limitSchedules,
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
            activeTargets = activeTargets,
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
            currentSchedule = limitSchedules[targetForLimitDialog]
                ?: DailyLimitSchedule.uniform(dailyLimitsMinutes[targetForLimitDialog] ?: 0),
            todayDayOfWeek = todayDayOfWeek,
            onConfirm = { schedule ->
                onSetLimitSchedule(targetForLimitDialog, schedule)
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
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface)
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
                            color = MaterialTheme.colorScheme.onSurface,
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
                                color = if (badgeHighlighted) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
                            ) {
                                Text(
                                    text = badgeText,
                                    color = if (badgeHighlighted) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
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
                            tint = MaterialTheme.colorScheme.onSurface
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
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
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
    val iconAlpha = if (routine.enabled) 0.85f else 0.35f
    val orderedTargets = remember(routine.targets) {
        routine.targets.sorted()
    }
    val visibleTargets = remember(orderedTargets) {
        orderedTargets.take(MAX_ROUTINE_ROW_ICONS)
    }
    val overflowCount = (orderedTargets.size - visibleTargets.size).coerceAtLeast(0)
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
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                    fontSize = 15.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = scheduleSummary,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (routine.enabled) 0.7f else 0.4f),
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (visibleTargets.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        visibleTargets.forEach { target ->
                            val iconCd = remember(target, configuration) {
                                targetContentDescription(context, target)
                            }
                            MonochromeTargetIcon(
                                target = target,
                                contentDescription = iconCd,
                                tintForVector = MaterialTheme.colorScheme.onSurface.copy(alpha = iconAlpha),
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer {
                                        alpha = if (target is BlockTarget.GenericApp) iconAlpha else 1f
                                    }
                            )
                        }
                        if (overflowCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (routine.enabled) 0.1f else 0.06f)
                            ) {
                                Text(
                                    text = stringResource(
                                        R.string.focus_routine_apps_more_format,
                                        overflowCount
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = iconAlpha),
                                    fontSize = 10.sp,
                                    lineHeight = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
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
    activeTargets: List<BlockTarget>,
    limitSchedules: Map<BlockTarget, DailyLimitSchedule>,
    dailyLimitsMinutes: Map<BlockTarget, Int>,
    consumedSecondsToday: Map<BlockTarget, Int>,
    onSelectTarget: (BlockTarget) -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    Column(modifier = Modifier.fillMaxWidth()) {
        activeTargets.forEachIndexed { index, target ->
            key(target.key) {
                val schedule = limitSchedules[target] ?: DailyLimitSchedule.NONE
                val limitMinutes = dailyLimitsMinutes[target] ?: 0
                val consumedSeconds = consumedSecondsToday[target] ?: 0
                val label = remember(target, configuration) {
                    target.getDisplayName(context)
                }
                val iconCd = remember(target, configuration) {
                    targetContentDescription(context, target)
                }
                val onRowClick = remember(target, onSelectTarget) {
                    { onSelectTarget(target) }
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
                        MonochromeTargetIcon(
                            target = target,
                            contentDescription = iconCd,
                            tintForVector = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = label,
                                color = MaterialTheme.colorScheme.onSurface,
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
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else if (schedule.hasAnyLimit) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(R.string.focus_limit_today_off_per_day),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    val hasLimitToday = limitMinutes > 0
                    val hasOtherDayLimit = !hasLimitToday && schedule.hasAnyLimit
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (hasLimitToday) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            when {
                                hasLimitToday -> MaterialTheme.colorScheme.onSurface
                                hasOtherDayLimit -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            }
                        )
                    ) {
                        Text(
                            text = when {
                                hasLimitToday -> stringResource(R.string.focus_limit_minutes_format, limitMinutes)
                                hasOtherDayLimit -> stringResource(R.string.focus_limit_per_day_badge)
                                else -> stringResource(R.string.focus_limit_none)
                            },
                            color = when {
                                hasLimitToday -> MaterialTheme.colorScheme.surface
                                hasOtherDayLimit -> MaterialTheme.colorScheme.onSurface
                                else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                            },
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

            if (index < activeTargets.lastIndex) {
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
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 34.sp,
                lineHeight = 40.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp,
                maxLines = 1
            )

            Text(
                text = stringResource(R.string.focus_pomodoro_active_subtitle),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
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
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface),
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
                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(labelRes),
                                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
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
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface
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
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontSize = 11.sp,
                lineHeight = 15.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RoutineEditorDialog(
    activeTargets: List<BlockTarget>,
    initialRoutine: Routine?,
    onSave: (Routine) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val isEditing = initialRoutine != null
    val availableTargets = remember(activeTargets, initialRoutine) {
        (activeTargets + (initialRoutine?.targets ?: emptySet())).distinct()
    }
    val targetRows = remember(availableTargets) {
        availableTargets.chunked(2)
    }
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
    var selectedTargets by remember(initialRoutine, activeTargets) {
        mutableStateOf(initialRoutine?.targets ?: activeTargets.toSet())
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
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.onSurface)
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
                    color = MaterialTheme.colorScheme.onSurface,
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
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = presetName,
                                                color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = stringResource(preset.subtitleRes),
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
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
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            cursorColor = MaterialTheme.colorScheme.onSurface,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedLabelColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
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
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = stringResource(BlockerStatsCalculator.dayInitialRes(day)),
                                        color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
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
                                color = if (active) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (active) 1f else 0.5f))
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(labelRes),
                                        color = if (active) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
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
                        val allSelected = availableTargets.isNotEmpty() &&
                            availableTargets.all { it in selectedTargets }
                        TextButton(
                            onClick = {
                                selectedTargets = if (allSelected) {
                                    emptySet()
                                } else {
                                    availableTargets.toSet()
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
                                color = MaterialTheme.colorScheme.onSurface,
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
                        targetRows.forEach { rowTargets ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                rowTargets.forEach { target ->
                                    val selected = target in selectedTargets
                                    val label = remember(target, configuration) {
                                        target.getDisplayName(context)
                                    }
                                    val iconCd = remember(target, configuration) {
                                        targetContentDescription(context, target)
                                    }
                                    Surface(
                                        onClick = {
                                            selectedTargets = if (selected) {
                                                selectedTargets - target
                                            } else {
                                                selectedTargets + target
                                            }
                                            errorMessageRes = null
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            MonochromeTargetIcon(
                                                target = target,
                                                contentDescription = iconCd,
                                                tintForVector = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = label,
                                                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (rowTargets.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    errorMessageRes?.let { errRes ->
                        Text(
                            text = stringResource(errRes),
                            color = MaterialTheme.colorScheme.onSurface,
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
                                contentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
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
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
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
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface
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
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "%02d:%02d".format(Locale.ROOT, minuteOfDay / 60, minuteOfDay % 60),
                color = MaterialTheme.colorScheme.onSurface,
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
        clockDialColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
        clockDialSelectedContentColor = MaterialTheme.colorScheme.surface,
        clockDialUnselectedContentColor = MaterialTheme.colorScheme.onSurface,
        selectorColor = MaterialTheme.colorScheme.onSurface,
        containerColor = MaterialTheme.colorScheme.surface,
        periodSelectorBorderColor = MaterialTheme.colorScheme.onSurface,
        periodSelectorSelectedContainerColor = MaterialTheme.colorScheme.onSurface,
        periodSelectorUnselectedContainerColor = MaterialTheme.colorScheme.surface,
        periodSelectorSelectedContentColor = MaterialTheme.colorScheme.surface,
        periodSelectorUnselectedContentColor = MaterialTheme.colorScheme.onSurface,
        timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.onSurface,
        timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
        timeSelectorSelectedContentColor = MaterialTheme.colorScheme.surface,
        timeSelectorUnselectedContentColor = MaterialTheme.colorScheme.onSurface
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .widthIn(max = 400.dp)
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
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
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface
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
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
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
    currentSchedule: DailyLimitSchedule,
    todayDayOfWeek: DayOfWeek,
    onConfirm: (DailyLimitSchedule) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val label = remember(target, configuration) { target.getDisplayName(context) }
    val iconCd = remember(target, configuration) { targetContentDescription(context, target) }
    val presets = DailyQuotaPreferences.PRESET_MINUTES

    var isPerDayMode by remember(target, currentSchedule) {
        mutableStateOf(currentSchedule.isPerDay)
    }
    val initialUniform = remember(target, currentSchedule) {
        if (currentSchedule.isPerDay) {
            currentSchedule.minutesFor(todayDayOfWeek)
        } else {
            currentSchedule.uniformMinutes
        }
    }
    var selectedUniformLimit by remember(target, currentSchedule) {
        mutableIntStateOf(if (initialUniform in presets) initialUniform else 0)
    }
    var uniformCustomInput by remember(target, currentSchedule) {
        mutableStateOf(
            if (initialUniform > 0 && initialUniform !in presets) initialUniform.toString() else ""
        )
    }

    var draftPerDay by remember(target, currentSchedule) {
        mutableStateOf(
            DayOfWeek.entries.associateWith { day -> currentSchedule.minutesFor(day) }
        )
    }
    var selectedDays by remember(target, currentSchedule) {
        mutableStateOf<Set<DayOfWeek>>(setOf(todayDayOfWeek))
    }
    var perDayCustomInput by remember(target, currentSchedule) { mutableStateOf("") }
    var customError by remember(target, currentSchedule) { mutableStateOf(false) }

    val selectedDaysCommonLimit: Int? = remember(draftPerDay, selectedDays) {
        val values = selectedDays.map { draftPerDay[it] ?: 0 }.distinct()
        if (values.size == 1) values.first() else null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(14.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MonochromeTargetIcon(
                    target = target,
                    contentDescription = iconCd,
                    tintForVector = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.focus_limit_dialog_subtitle),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = label,
                        color = MaterialTheme.colorScheme.onSurface,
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DailyLimitModePill(
                        label = stringResource(R.string.focus_limit_mode_uniform),
                        selected = !isPerDayMode,
                        onClick = {
                            if (isPerDayMode) {
                                val fallback = draftPerDay[todayDayOfWeek]
                                    ?.takeIf { it > 0 }
                                    ?: draftPerDay.values.firstOrNull { it > 0 }
                                    ?: 0
                                if (fallback in presets) {
                                    selectedUniformLimit = fallback
                                    uniformCustomInput = ""
                                } else {
                                    selectedUniformLimit = 0
                                    uniformCustomInput = fallback.toString()
                                }
                                customError = false
                                isPerDayMode = false
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                    DailyLimitModePill(
                        label = stringResource(R.string.focus_limit_mode_per_day),
                        selected = isPerDayMode,
                        onClick = {
                            if (!isPerDayMode) {
                                val currentVal = uniformCustomInput.trim().toIntOrNull()
                                    ?.takeIf { it in 1..600 }
                                    ?: selectedUniformLimit
                                draftPerDay = DayOfWeek.entries.associateWith { currentVal }
                                selectedDays = setOf(todayDayOfWeek)
                                perDayCustomInput = ""
                                customError = false
                                isPerDayMode = true
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                if (!isPerDayMode) {
                    SectionHeader(title = stringResource(R.string.focus_limit_presets_label))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { minutes ->
                            val isSelected = uniformCustomInput.isBlank() && selectedUniformLimit == minutes
                            Surface(
                                onClick = {
                                    selectedUniformLimit = minutes
                                    uniformCustomInput = ""
                                    customError = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
                            ) {
                                Text(
                                    text = if (minutes == 0) {
                                        stringResource(R.string.focus_limit_none)
                                    } else {
                                        stringResource(R.string.focus_limit_minutes_format, minutes)
                                    },
                                    color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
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
                        value = uniformCustomInput,
                        onValueChange = { raw ->
                            uniformCustomInput = raw.filter { it.isDigit() }.take(3)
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
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                            cursorColor = MaterialTheme.colorScheme.onSurface,
                            focusedTextColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                            focusedLabelColor = MaterialTheme.colorScheme.onSurface,
                            unfocusedLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    )
                } else {
                    SectionHeader(title = stringResource(R.string.focus_limit_day_selection_label))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val weekdaysSelected = selectedDays == WEEKDAYS_SET
                        val weekendSelected = selectedDays == WEEKEND_SET
                        DailyLimitModePill(
                            label = stringResource(R.string.focus_limit_group_weekdays),
                            selected = weekdaysSelected,
                            onClick = {
                                selectedDays = WEEKDAYS_SET
                                perDayCustomInput = ""
                                customError = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                        DailyLimitModePill(
                            label = stringResource(R.string.focus_limit_group_weekend),
                            selected = weekendSelected,
                            onClick = {
                                selectedDays = WEEKEND_SET
                                perDayCustomInput = ""
                                customError = false
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DayOfWeek.entries.forEach { day ->
                            val isSelected = day in selectedDays
                            val dayMinutes = draftPerDay[day] ?: 0
                            val dayShort = BlockerStatsCalculator.dayShort(context, day)
                            Surface(
                                onClick = {
                                    selectedDays = setOf(day)
                                    perDayCustomInput = ""
                                    customError = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected || dayMinutes > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = dayShort,
                                        color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                    Text(
                                        text = if (dayMinutes > 0) "${dayMinutes}m" else "-",
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                        },
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    SectionHeader(title = stringResource(R.string.focus_limit_presets_label))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { minutes ->
                            val isSelected = perDayCustomInput.isBlank() && selectedDaysCommonLimit == minutes
                            Surface(
                                onClick = {
                                    draftPerDay = draftPerDay.toMutableMap().apply {
                                        for (d in selectedDays) {
                                            this[d] = minutes
                                        }
                                    }
                                    perDayCustomInput = ""
                                    customError = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
                            ) {
                                Text(
                                    text = if (minutes == 0) {
                                        stringResource(R.string.focus_limit_none)
                                    } else {
                                        stringResource(R.string.focus_limit_minutes_format, minutes)
                                    },
                                    color = if (isSelected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 12.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = perDayCustomInput,
                            onValueChange = { raw ->
                                perDayCustomInput = raw.filter { it.isDigit() }.take(3)
                                customError = false
                            },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            label = {
                                Text(
                                    text = stringResource(R.string.focus_limit_custom_label),
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.focus_limit_custom_placeholder),
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                                cursorColor = MaterialTheme.colorScheme.onSurface,
                                focusedTextColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                                focusedLabelColor = MaterialTheme.colorScheme.onSurface,
                                unfocusedLabelColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                            )
                        )
                        Button(
                            onClick = {
                                val parsed = perDayCustomInput.trim().toIntOrNull()
                                if (parsed == null || parsed !in 1..600) {
                                    customError = true
                                    return@Button
                                }
                                draftPerDay = draftPerDay.toMutableMap().apply {
                                    for (d in selectedDays) {
                                        this[d] = parsed
                                    }
                                }
                                perDayCustomInput = ""
                                customError = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.onSurface,
                                contentColor = MaterialTheme.colorScheme.surface
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            elevation = null
                        ) {
                            Text(
                                text = stringResource(R.string.focus_limit_apply_button),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (customError) {
                    Text(
                        text = stringResource(R.string.focus_limit_custom_error),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!isPerDayMode) {
                        val trimmed = uniformCustomInput.trim()
                        if (trimmed.isNotEmpty()) {
                            val parsed = trimmed.toIntOrNull()
                            if (parsed == null || parsed !in 1..600) {
                                customError = true
                                return@Button
                            }
                            onConfirm(DailyLimitSchedule.uniform(parsed))
                        } else {
                            onConfirm(DailyLimitSchedule.uniform(selectedUniformLimit))
                        }
                    } else {
                        val trimmed = perDayCustomInput.trim()
                        val finalMap = if (trimmed.isNotEmpty()) {
                            val parsed = trimmed.toIntOrNull()
                            if (parsed == null || parsed !in 1..600) {
                                customError = true
                                return@Button
                            }
                            draftPerDay.toMutableMap().apply {
                                for (d in selectedDays) {
                                    this[d] = parsed
                                }
                            }
                        } else {
                            draftPerDay
                        }
                        onConfirm(DailyLimitSchedule.perDay(finalMap))
                    }
                },
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface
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
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface)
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
private fun DailyLimitModePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
