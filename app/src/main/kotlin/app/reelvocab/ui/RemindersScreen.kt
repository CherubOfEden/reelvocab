package app.reelvocab.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.R
import app.reelvocab.core.data.reminders.DEFAULT_REMINDER_TIME
import app.reelvocab.core.data.reminders.NothingDuePolicy
import app.reelvocab.core.data.reminders.NextReminderExplanation
import app.reelvocab.core.data.reminders.QuietHoursConflict
import app.reelvocab.core.data.reminders.ReminderTimeFormat
import app.reelvocab.core.data.reminders.quietHoursConflict
import app.reelvocab.core.data.reminders.formatTime
import app.reelvocab.core.designsystem.component.CardSurface
import app.reelvocab.core.designsystem.component.LoadingState
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelChip
import app.reelvocab.core.designsystem.component.ReelListRow
import app.reelvocab.core.designsystem.component.ReelRule
import app.reelvocab.core.designsystem.component.ReelSectionLabel
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.reminders.ReminderPermissionStatus
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
data object RemindersRoute

private sealed interface TimePickerTarget {
    val initial: LocalTime
    data class Add(override val initial: LocalTime) : TimePickerTarget
    data class Edit(val index: Int, override val initial: LocalTime) : TimePickerTarget
    data class QuietStart(override val initial: LocalTime) : TimePickerTarget
    data class QuietEnd(override val initial: LocalTime) : TimePickerTarget
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersScreen(
    onBack: () -> Unit,
    onOpenReminderDiagnostics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val viewModel: RemindersViewModel = hiltViewModel()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val colors = ReelTheme.colors
    var showRationale by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }
    var pendingTimeChange by remember { mutableStateOf<Pair<TimePickerTarget, LocalTime>?>(null) }
    var quietConflict by remember { mutableStateOf<QuietHoursConflict?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) viewModel.enableReminders() else viewModel.onPermissionDenied()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = ReelTheme.spacing.screenH,
                end = ReelTheme.spacing.screenH,
                top = ReelTheme.spacing.l,
                bottom = ReelTheme.spacing.screenBottom,
            ),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = ReelIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.common_back),
                    tint = colors.textSecondary,
                )
            }
            Text(
                text = stringResource(R.string.reminders_title),
                style = ReelTheme.type.titleL,
                color = colors.textPrimary,
                modifier = Modifier.padding(start = ReelTheme.spacing.xs),
            )
        }

        if (state.loading) {
            LoadingState()
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                SwitchSetting(
                    label = stringResource(R.string.reminders_master_label),
                    checked = state.settings.enabled,
                    onCheckedChange = { checked ->
                        if (checked) showRationale = true else viewModel.disableReminders()
                    },
                )

                CardSurface {
                    Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                        Text(
                            text = statusLine(state),
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                        )
                        val reason = explanationLine(state.explanation)
                        if (reason != null) {
                            Text(
                                text = reason,
                                style = ReelTheme.type.bodyM,
                                color = colors.textSecondary,
                            )
                        }
                        if (state.explanation is NextReminderExplanation.SlowedDown) {
                            ReelButton(
                                text = "Restore",
                                onClick = viewModel::restoreAdaptive,
                                style = ReelButtonStyle.Secondary,
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                    Text(
                        text = stringResource(R.string.reminders_quick_label),
                        style = ReelTheme.type.bodyL,
                        color = colors.textPrimary,
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                    ) {
                        listOf(
                            30 to R.string.reminders_quick_30,
                            60 to R.string.reminders_quick_60,
                            180 to R.string.reminders_quick_180,
                        ).forEach { (minutes, label) ->
                            ReelChip(
                                text = stringResource(label),
                                selected = false,
                                onClick = { viewModel.scheduleQuickReminder(minutes) },
                                enabled = state.settings.enabled,
                            )
                        }
                    }
                }

                if (state.showLateTip) {
                    CardSurface {
                        Text(
                            text = stringResource(R.string.reminder_late_tip),
                            style = ReelTheme.type.bodyM,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(ReelTheme.spacing.s))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                        ) {
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS,
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                        )
                                    }
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.reminder_late_tip_open_settings),
                                    style = ReelTheme.type.label,
                                    color = colors.accent,
                                )
                            }
                            TextButton(onClick = viewModel::dismissLateTip) {
                                Text(
                                    text = stringResource(R.string.reminder_late_tip_dismiss),
                                    style = ReelTheme.type.label,
                                    color = colors.textSecondary,
                                )
                            }
                        }
                    }
                }

                if (state.showPermissionHelp) {
                    CardSurface {
                        Text(
                            text = stringResource(R.string.reminder_permission_denied),
                            style = ReelTheme.type.bodyM,
                            color = colors.error,
                        )
                        Spacer(Modifier.height(ReelTheme.spacing.m))
                        ReelButton(
                            text = stringResource(R.string.reminder_open_settings),
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            },
                            style = ReelButtonStyle.Secondary,
                        )
                    }
                }

            }

            ReminderSection(stringResource(R.string.reminders_section_schedule)) {
                Text(
                    text = stringResource(R.string.reminders_time_format_label),
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                    TimeFormatChip(
                        label = stringResource(R.string.reminders_time_format_system),
                        selected = state.settings.timeFormat == ReminderTimeFormat.System,
                        onClick = { viewModel.setTimeFormat(ReminderTimeFormat.System) },
                    )
                    TimeFormatChip(
                        label = stringResource(R.string.reminders_time_format_12),
                        selected = state.settings.timeFormat == ReminderTimeFormat.H12,
                        onClick = { viewModel.setTimeFormat(ReminderTimeFormat.H12) },
                    )
                    TimeFormatChip(
                        label = stringResource(R.string.reminders_time_format_24),
                        selected = state.settings.timeFormat == ReminderTimeFormat.H24,
                        onClick = { viewModel.setTimeFormat(ReminderTimeFormat.H24) },
                    )
                }
                CardSurface(contentPadding = PaddingValues(0.dp)) {
                    Column(
                        modifier = Modifier.padding(
                            start = ReelTheme.spacing.l,
                            end = ReelTheme.spacing.l,
                            bottom = ReelTheme.spacing.xs,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_times_label),
                            style = ReelTheme.type.titleM,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(top = ReelTheme.spacing.l),
                        )
                        state.settings.times.forEachIndexed { index, time ->
                            TimeRow(
                                label = formatTime(time, state.effectiveIs24Hour),
                                canRemove = state.settings.times.size > 1,
                                onEdit = {
                                    pickerTarget = TimePickerTarget.Edit(index, time)
                                },
                                onRemove = { viewModel.removeTime(index) },
                            )
                        }
                        if (state.settings.times.size < 3) {
                            val initial = state.settings.times.lastOrNull()
                                ?.plusHours(2)
                                ?: DEFAULT_REMINDER_TIME
                            TextButton(
                                onClick = { pickerTarget = TimePickerTarget.Add(initial) },
                                modifier = Modifier.heightIn(min = ReelTheme.spacing.minTouchTarget),
                            ) {
                                Text(
                                    text = stringResource(R.string.reminders_add_time),
                                    style = ReelTheme.type.label,
                                    color = colors.accent,
                                )
                            }
                        }
                    }
                }
            }

            ReminderSection(stringResource(R.string.reminders_days_label)) {
                Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                    listOf(
                        DayOfWeek.MONDAY,
                        DayOfWeek.TUESDAY,
                        DayOfWeek.WEDNESDAY,
                        DayOfWeek.THURSDAY,
                        DayOfWeek.FRIDAY,
                        DayOfWeek.SATURDAY,
                        DayOfWeek.SUNDAY,
                    ).chunked(4).forEach { rowDays ->
                        Row(horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                            rowDays.forEach { day ->
                                ReelChip(
                                    text = day.getDisplayName(
                                        java.time.format.TextStyle.SHORT,
                                        Locale.getDefault(),
                                    ),
                                    selected = day in state.settings.days,
                                    onClick = { viewModel.toggleDay(day) },
                                )
                            }
                        }
                    }
                }
            }

            ReminderSection(stringResource(R.string.reminders_quiet_hours_label)) {
                CardSurface(contentPadding = PaddingValues(horizontal = ReelTheme.spacing.l)) {
                    ReelListRow(
                        label = stringResource(R.string.reminders_quiet_start),
                        value = formatTime(state.settings.quietStart, state.effectiveIs24Hour),
                        onClick = {
                            pickerTarget = TimePickerTarget.QuietStart(state.settings.quietStart)
                        },
                    )
                    ReelListRow(
                        label = stringResource(R.string.reminders_quiet_end),
                        value = formatTime(state.settings.quietEnd, state.effectiveIs24Hour),
                        onClick = {
                            pickerTarget = TimePickerTarget.QuietEnd(state.settings.quietEnd)
                        },
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                StepperSetting(
                    label = stringResource(
                        R.string.reminders_min_due_label,
                        state.settings.minDue,
                    ),
                    value = state.settings.minDue,
                    onDecrease = { viewModel.setMinDue(state.settings.minDue - 1) },
                    onIncrease = { viewModel.setMinDue(state.settings.minDue + 1) },
                )

                Text(
                    text = stringResource(R.string.reminders_when_nothing_due_label),
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
                    ReelChip(
                        text = stringResource(R.string.reminders_when_nothing_quiet),
                        selected = state.settings.whenNothingDue == NothingDuePolicy.Quiet,
                        onClick = { viewModel.setWhenNothingDue(NothingDuePolicy.Quiet) },
                    )
                    ReelChip(
                        text = stringResource(R.string.reminders_when_nothing_suggest),
                        selected = state.settings.whenNothingDue == NothingDuePolicy.SuggestWord,
                        onClick = { viewModel.setWhenNothingDue(NothingDuePolicy.SuggestWord) },
                    )
                }

                Column {
                    SwitchSetting(
                        label = stringResource(R.string.reminders_skip_reviewed_label),
                        checked = state.settings.skipIfReviewedToday,
                        onCheckedChange = viewModel::setSkipIfReviewedToday,
                    )
                    SwitchSetting(
                        label = stringResource(R.string.reminders_streak_protection_label),
                        checked = state.settings.streakProtection,
                        onCheckedChange = viewModel::setStreakProtection,
                    )
                    SwitchSetting(
                        label = stringResource(R.string.reminders_adaptive_label),
                        checked = state.settings.adaptive,
                        onCheckedChange = viewModel::setAdaptive,
                    )
                }
            }

            ReminderSection(stringResource(R.string.reminders_section_due_alerts)) {
                SwitchSetting(
                    label = stringResource(R.string.reminders_due_alerts_label),
                    checked = state.settings.dueAlerts,
                    onCheckedChange = viewModel::setDueAlerts,
                )
                if (state.settings.dueAlerts) {
                    StepperSetting(
                        label = stringResource(
                            R.string.reminders_due_min_label,
                            state.settings.dueAlertMin,
                        ),
                        value = state.settings.dueAlertMin,
                        onDecrease = { viewModel.setDueAlertMin(state.settings.dueAlertMin - 1) },
                        onIncrease = { viewModel.setDueAlertMin(state.settings.dueAlertMin + 1) },
                    )
                    Text(
                        text = stringResource(
                            R.string.reminders_due_note,
                            state.settings.dueAlertMaxPerDay,
                            state.settings.dueAlertGapHours,
                        ),
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                    )
                }
            }

            if (app.reelvocab.BuildConfig.DEBUG) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ReelButton(
                        text = stringResource(R.string.reminders_test_reminder),
                        onClick = viewModel::sendTestReminder,
                        enabled = !state.testing,
                        style = ReelButtonStyle.Secondary,
                    )
                    ReelButton(
                        text = stringResource(R.string.reminders_test_due_alert),
                        onClick = viewModel::sendTestDueAlert,
                        enabled = !state.testing,
                        style = ReelButtonStyle.Secondary,
                    )
                }
            }

            val notice = state.notice
            if (notice != null) {
                Text(
                    text = noticeText(notice),
                    style = ReelTheme.type.bodyM,
                    color = if (
                        notice == RemindersNotice.PermissionDenied ||
                        notice == RemindersNotice.EnableFailed ||
                        notice == RemindersNotice.TestFailed
                    ) {
                        colors.error
                    } else {
                        colors.secondary
                    },
                )
            }

            ReminderSection(stringResource(R.string.reminders_section_full_screen)) {
                SwitchSetting(
                    label = stringResource(R.string.reminders_full_screen_label),
                    checked = state.fullScreen,
                    onCheckedChange = viewModel::setFullScreen,
                )
                if (state.fullScreen && !state.overlayAllowed) {
                    ReelListRow(
                        label = stringResource(R.string.reminders_full_screen_allow_label),
                        value = stringResource(R.string.reminders_full_screen_blocked),
                        onClick = {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            )
                            runCatching { context.startActivity(intent) }
                        },
                    )
                }
                if (state.fullScreen) {
                    CardSurface {
                        Text(
                            text = stringResource(R.string.reminders_full_screen_summary),
                            style = ReelTheme.type.bodyM,
                            color = colors.textSecondary,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = stringResource(R.string.reminders_help),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
                if (onOpenReminderDiagnostics != null) {
                    ReelListRow(
                        label = stringResource(R.string.reminder_diagnostics_title),
                        value = null,
                        onClick = onOpenReminderDiagnostics,
                    )
                }
            }
        }
    }

    if (showRationale) {
        AlertDialog(
            onDismissRequest = { showRationale = false },
            containerColor = colors.elevated,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textSecondary,
            title = {
                Text(
                    text = stringResource(R.string.reminder_permission_rationale_title),
                    style = ReelTheme.type.titleM,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.reminder_permission_rationale_body),
                    style = ReelTheme.type.bodyM,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showRationale = false
                        val needsRuntimePermission =
                            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                        if (needsRuntimePermission) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            viewModel.enableReminders()
                        }
                    },
                ) {
                    Text(
                        text = stringResource(R.string.reminder_permission_rationale_continue),
                        style = ReelTheme.type.label,
                        color = colors.accent,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRationale = false }) {
                    Text(
                        text = stringResource(R.string.reminder_permission_later),
                        style = ReelTheme.type.label,
                        color = colors.textSecondary,
                    )
                }
            },
        )
    }

    pickerTarget?.let { target ->
        val title = when (target) {
            is TimePickerTarget.Add -> stringResource(R.string.reminders_add_time)
            is TimePickerTarget.Edit -> stringResource(R.string.reminders_edit_time)
            is TimePickerTarget.QuietStart -> stringResource(R.string.reminders_quiet_start)
            is TimePickerTarget.QuietEnd -> stringResource(R.string.reminders_quiet_end)
        }
        TimePickerDialog(
            title = title,
            initialTime = target.initial,
            is24Hour = state.effectiveIs24Hour,
            onConfirm = { time ->
                when (target) {
                    is TimePickerTarget.Add, is TimePickerTarget.Edit -> {
                        val conflict = quietHoursConflict(state.settings, time)
                        if (conflict != null) {
                            pendingTimeChange = target to time
                            quietConflict = conflict
                        } else {
                            applyTimeChange(viewModel, target, time)
                        }
                    }
                    is TimePickerTarget.QuietStart -> viewModel.setQuietStart(time)
                    is TimePickerTarget.QuietEnd -> viewModel.setQuietEnd(time)
                }
                pickerTarget = null
            },
            onDismiss = { pickerTarget = null },
        )
    }

    quietConflict?.let { conflict ->
        val pending = pendingTimeChange
        AlertDialog(
            onDismissRequest = {
                quietConflict = null
                pendingTimeChange = null
            },
            title = {
                Text(
                    text = stringResource(R.string.reminders_quiet_conflict_title),
                    style = ReelTheme.type.titleM,
                )
            },
            text = {
                Text(
                    text = stringResource(
                        R.string.reminders_quiet_conflict_body,
                        formatTime(conflict.time, state.effectiveIs24Hour),
                        formatTime(state.settings.quietStart, state.effectiveIs24Hour),
                        formatTime(conflict.quietEnd, state.effectiveIs24Hour),
                        formatTime(conflict.suggestedQuietEnd, state.effectiveIs24Hour),
                    ),
                    style = ReelTheme.type.bodyM,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pending?.let { (target, time) ->
                            applyTimeChange(viewModel, target, time)
                        }
                        viewModel.setQuietEnd(conflict.suggestedQuietEnd)
                        quietConflict = null
                        pendingTimeChange = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.reminders_quiet_conflict_change),
                        style = ReelTheme.type.label,
                        color = colors.accent,
                    )
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            pending?.let { (target, time) ->
                                applyTimeChange(viewModel, target, time)
                            }
                            quietConflict = null
                            pendingTimeChange = null
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_quiet_conflict_keep),
                            style = ReelTheme.type.label,
                            color = colors.textSecondary,
                        )
                    }
                    TextButton(
                        onClick = {
                            quietConflict = null
                            pendingTimeChange = null
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.reminders_quiet_conflict_cancel),
                            style = ReelTheme.type.label,
                            color = colors.textSecondary,
                        )
                    }
                }
            },
        )
    }
}

private fun applyTimeChange(
    viewModel: RemindersViewModel,
    target: TimePickerTarget,
    time: LocalTime,
) {
    when (target) {
        is TimePickerTarget.Add -> viewModel.addTime(time)
        is TimePickerTarget.Edit -> viewModel.replaceTime(target.index, time)
        is TimePickerTarget.QuietStart -> viewModel.setQuietStart(time)
        is TimePickerTarget.QuietEnd -> viewModel.setQuietEnd(time)
    }
}

@Composable
private fun statusLine(state: RemindersUiState): String {
    val nextMs = state.nextReminderAtMs
    if (nextMs != null) {
        val zoned = Instant.ofEpochMilli(nextMs).atZone(ZoneId.systemDefault())
        val day = zoned.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        val time = formatTime(zoned.toLocalTime(), state.effectiveIs24Hour)
        return stringResource(R.string.reminders_status_next, "$day $time")
    }
    return when {
        !state.settings.enabled -> stringResource(R.string.reminders_status_off)
        state.slowedDown -> stringResource(R.string.reminders_status_slowed)
        else -> stringResource(R.string.reminders_status_none)
    }
}

@Composable
private fun explanationLine(explanation: NextReminderExplanation?): String? = when (explanation) {
    is NextReminderExplanation.SlowedDown -> stringResource(R.string.reminders_explain_slowed)
    is NextReminderExplanation.ReviewedToday -> stringResource(R.string.reminders_explain_reviewed)
    is NextReminderExplanation.QuietHours -> stringResource(R.string.reminders_explain_quiet)
    is NextReminderExplanation.BelowMinDue -> stringResource(
        R.string.reminders_explain_below_min,
        explanation.due,
        explanation.minDue,
    )
    else -> null
}

@Composable
private fun noticeText(notice: RemindersNotice): String = when (notice) {
    RemindersNotice.PermissionDenied -> stringResource(R.string.reminder_permission_denied)
    RemindersNotice.EnableFailed -> stringResource(R.string.reminders_enable_failed)
    RemindersNotice.TestReminderSent -> stringResource(R.string.reminders_test_reminder_sent)
    RemindersNotice.TestDueAlertSent -> stringResource(R.string.reminders_test_due_sent)
    RemindersNotice.TestFailed -> stringResource(R.string.reminders_test_failed)
    RemindersNotice.TimeTooClose -> stringResource(R.string.reminders_time_too_close)
    RemindersNotice.DayRequired -> stringResource(R.string.reminders_days_required)
    RemindersNotice.AdaptiveRestored -> stringResource(R.string.reminders_adaptive_restored)
    RemindersNotice.QuickReminderScheduled -> stringResource(R.string.reminders_quick_scheduled)
}

@Composable
private fun TimeFormatChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ReelChip(
        text = label,
        selected = selected,
        onClick = onClick,
    )
}

@Composable
private fun ReminderSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ReelSectionLabel(text = title)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            content = content,
        )
    }
}

@Composable
private fun TimeRow(
    label: String,
    canRemove: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
) {
    val colors = ReelTheme.colors
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ReelTheme.spacing.minTouchTarget),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = onEdit,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = label,
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                )
            }
            if (canRemove) {
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = ReelIcons.X,
                        contentDescription = stringResource(R.string.reminders_remove_time),
                        tint = colors.textSecondary,
                    )
                }
            }
        }
        ReelRule()
    }
}

@Composable
private fun SwitchSetting(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = ReelTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = ReelTheme.spacing.minTouchTarget)
                .clickable { onCheckedChange(!checked) }
                .padding(vertical = ReelTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
        ) {
            Text(
                text = label,
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = checked,
                onCheckedChange = null,
            )
        }
        ReelRule()
    }
}

@Composable
private fun StepperSetting(
    label: String,
    value: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val colors = ReelTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = ReelTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDecrease) {
                Text(
                    text = "−",
                    style = ReelTheme.type.titleM,
                    color = colors.accent,
                )
            }
            Text(
                text = value.toString(),
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
            )
            IconButton(onClick = onIncrease) {
                Text(
                    text = "+",
                    style = ReelTheme.type.titleM,
                    color = colors.accent,
                )
            }
        }
        ReelRule()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickerDialog(
    title: String,
    initialTime: LocalTime,
    is24Hour: Boolean,
    onConfirm: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val picker = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = is24Hour,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = title,
                style = ReelTheme.type.titleM,
            )
        },
        text = {
            TimePicker(state = picker)
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(LocalTime.of(picker.hour.coerceIn(0, 23), picker.minute.coerceIn(0, 59)))
                },
            ) {
                Text(
                    text = stringResource(R.string.quick_alarm_save),
                    style = ReelTheme.type.label,
                    color = colors.accent,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.quick_alarm_cancel),
                    style = ReelTheme.type.label,
                    color = colors.textSecondary,
                )
            }
        },
    )
}
