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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import app.reelvocab.core.data.reminders.NextReminderExplanation
import app.reelvocab.core.data.reminders.NothingDuePolicy
import app.reelvocab.core.data.reminders.QuietHoursConflict
import app.reelvocab.core.data.reminders.ReminderTimeFormat
import app.reelvocab.core.data.reminders.daysSummary
import app.reelvocab.core.data.reminders.formatTime
import app.reelvocab.core.data.reminders.quietHoursConflict
import app.reelvocab.core.data.reminders.quietHoursSummary
import app.reelvocab.core.designsystem.component.BubbleOrb
import app.reelvocab.core.designsystem.component.CardSurface
import app.reelvocab.core.designsystem.component.ListRow
import app.reelvocab.core.designsystem.component.LoadingState
import app.reelvocab.core.designsystem.component.OrbState
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelChip
import app.reelvocab.core.designsystem.component.ReelMenu
import app.reelvocab.core.designsystem.component.ReelMenuItem
import app.reelvocab.core.designsystem.component.ReelSheet
import app.reelvocab.core.designsystem.component.ReelSwitch
import app.reelvocab.core.designsystem.component.SectionHeader
import app.reelvocab.core.designsystem.component.SettingsGroup
import app.reelvocab.core.designsystem.component.SettingsGroupItem
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
data object RemindersRoute

private sealed interface ScheduleSheetTarget {
    val initial: LocalTime
    data class Add(override val initial: LocalTime) : ScheduleSheetTarget
    data class Edit(val index: Int, override val initial: LocalTime) : ScheduleSheetTarget
}

private val WEEK_DAYS = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY,
)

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
    val spacing = ReelTheme.spacing
    var showRationale by remember { mutableStateOf(false) }
    var scheduleSheetTarget by remember { mutableStateOf<ScheduleSheetTarget?>(null) }
    var showQuietHoursSheet by remember { mutableStateOf(false) }
    var pendingTimeChange by remember { mutableStateOf<Pair<ScheduleSheetTarget, LocalTime>?>(null) }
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

    val openBatterySettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
    val openNotificationSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
    val openOverlaySettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = spacing.screenH,
                end = spacing.screenH,
                top = spacing.l,
                bottom = spacing.xl,
            ),
        verticalArrangement = Arrangement.spacedBy(spacing.sectionGap),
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
                modifier = Modifier.padding(start = spacing.xs),
            )
        }

        if (state.loading) {
            LoadingState()
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.sectionGap)) {
                ReminderHeroCard(
                    state = state,
                    onToggle = { checked ->
                        if (checked) showRationale = true else viewModel.disableReminders()
                    },
                    onRestore = viewModel::restoreAdaptive,
                )

                if (state.showLateTip) {
                    LateTipCard(
                        onOpenSettings = openBatterySettings,
                        onDismiss = viewModel::dismissLateTip,
                    )
                }

                if (state.showPermissionHelp) {
                    PermissionHelpCard(onOpenSettings = openNotificationSettings)
                }

                WhenSection(
                    state = state,
                    viewModel = viewModel,
                    onEditTime = { index, time ->
                        scheduleSheetTarget = ScheduleSheetTarget.Edit(index, time)
                    },
                    onAddTime = { initial ->
                        scheduleSheetTarget = ScheduleSheetTarget.Add(initial)
                    },
                )

                QuietHoursSection(
                    state = state,
                    onOpen = { showQuietHoursSheet = true },
                )

                SmartRemindersSection(
                    state = state,
                    viewModel = viewModel,
                )

                DueAlertsSection(
                    state = state,
                    viewModel = viewModel,
                )

                FullScreenSection(
                    state = state,
                    viewModel = viewModel,
                    onOpenOverlaySettings = openOverlaySettings,
                )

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

                Text(
                    text = stringResource(R.string.reminders_help),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )

                DeveloperSection(
                    state = state,
                    viewModel = viewModel,
                    onOpenReminderDiagnostics = onOpenReminderDiagnostics,
                )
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

    scheduleSheetTarget?.let { target ->
        val title = when (target) {
            is ScheduleSheetTarget.Add -> stringResource(R.string.reminders_add_time)
            is ScheduleSheetTarget.Edit -> stringResource(R.string.reminders_edit_time)
        }
        ScheduleTimeSheet(
            title = title,
            initialTime = target.initial,
            is24Hour = state.effectiveIs24Hour,
            days = state.settings.days,
            onToggleDay = viewModel::toggleDay,
            onDismiss = { scheduleSheetTarget = null },
            onConfirm = { time ->
                val conflict = quietHoursConflict(state.settings, time)
                scheduleSheetTarget = null
                if (conflict != null) {
                    pendingTimeChange = target to time
                    quietConflict = conflict
                } else {
                    applyTimeChange(viewModel, target, time)
                }
            },
        )
    }

    if (showQuietHoursSheet) {
        QuietHoursSheet(
            initialStart = state.settings.quietStart,
            initialEnd = state.settings.quietEnd,
            is24Hour = state.effectiveIs24Hour,
            onDismiss = { showQuietHoursSheet = false },
            onSave = { start, end ->
                viewModel.setQuietHours(start, end)
                showQuietHoursSheet = false
            },
        )
    }

    quietConflict?.let { conflict ->
        val pending = pendingTimeChange
        AlertDialog(
            onDismissRequest = {
                quietConflict = null
                pendingTimeChange = null
            },
            containerColor = colors.elevated,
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
    target: ScheduleSheetTarget,
    time: LocalTime,
) {
    when (target) {
        is ScheduleSheetTarget.Add -> viewModel.addTime(time)
        is ScheduleSheetTarget.Edit -> viewModel.replaceTime(target.index, time)
    }
}

@Composable
private fun ReminderHeroCard(
    state: RemindersUiState,
    onToggle: (Boolean) -> Unit,
    onRestore: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    CardSurface(
        level = 1,
        contentPadding = PaddingValues(spacing.cardPadding),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.m),
            verticalAlignment = Alignment.Top,
        ) {
            BubbleOrb(
                state = if (state.settings.enabled) OrbState.Idle else OrbState.Sleeping,
                size = 56.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggle(!state.settings.enabled) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                ) {
                    Text(
                        text = stringResource(R.string.reminders_master_label),
                        style = ReelTheme.type.label,
                        color = colors.textTertiary,
                        modifier = Modifier.weight(1f),
                    )
                    ReelSwitch(
                        checked = state.settings.enabled,
                        onCheckedChange = onToggle,
                    )
                }
                Text(
                    text = statusLine(state),
                    style = ReelTheme.type.titleL,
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
                        text = stringResource(R.string.reminders_restore),
                        onClick = onRestore,
                        style = ReelButtonStyle.Secondary,
                        fillWidth = false,
                    )
                }
            }
        }
    }
}

@Composable
private fun LateTipCard(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    CardSurface(contentPadding = PaddingValues(spacing.cardPadding)) {
        Text(
            text = stringResource(R.string.reminder_late_tip),
            style = ReelTheme.type.bodyM,
            color = colors.textPrimary,
        )
        Spacer(Modifier.height(spacing.s))
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
            TextButton(onClick = onOpenSettings) {
                Text(
                    text = stringResource(R.string.reminder_late_tip_open_settings),
                    style = ReelTheme.type.label,
                    color = colors.accent,
                )
            }
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.reminder_late_tip_dismiss),
                    style = ReelTheme.type.label,
                    color = colors.textSecondary,
                )
            }
        }
    }
}

@Composable
private fun PermissionHelpCard(onOpenSettings: () -> Unit) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    CardSurface(contentPadding = PaddingValues(spacing.cardPadding)) {
        Text(
            text = stringResource(R.string.reminder_permission_denied),
            style = ReelTheme.type.bodyM,
            color = colors.error,
        )
        Spacer(Modifier.height(spacing.m))
        ReelButton(
            text = stringResource(R.string.reminder_open_settings),
            onClick = onOpenSettings,
            style = ReelButtonStyle.Secondary,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WhenSection(
    state: RemindersUiState,
    viewModel: RemindersViewModel,
    onEditTime: (Int, LocalTime) -> Unit,
    onAddTime: (LocalTime) -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    Column {
        SectionHeader(text = stringResource(R.string.reminders_section_when))
        Column(verticalArrangement = Arrangement.spacedBy(spacing.cardGap)) {
            CardSurface(contentPadding = PaddingValues(0.dp)) {
                val times = state.settings.times
                times.forEachIndexed { index, time ->
                    val canRemove = times.size > 1
                    ListRow(
                        title = formatTime(time, state.effectiveIs24Hour),
                        subtitle = daysSummary(state.settings.days),
                        titleMaxLines = 2,
                        subtitleMaxLines = 2,
                        trailing = if (canRemove) {
                            {
                                IconButton(onClick = { viewModel.removeTime(index) }) {
                                    Icon(
                                        imageVector = ReelIcons.X,
                                        contentDescription = stringResource(
                                            R.string.reminders_remove_time,
                                        ),
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(spacing.iconM),
                                    )
                                }
                            }
                        } else {
                            null
                        },
                        onClick = { onEditTime(index, time) },
                    )
                    if (index < times.lastIndex || times.size < 3) {
                        GroupDivider()
                    }
                }
                if (times.size < 3) {
                    val initial = times.lastOrNull()?.plusHours(2) ?: DEFAULT_REMINDER_TIME
                    ListRow(
                        title = stringResource(R.string.reminders_add_time),
                        titleMaxLines = 2,
                        trailing = {
                            Icon(
                                imageVector = ReelIcons.ChevronRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(spacing.iconS),
                            )
                        },
                        onClick = { onAddTime(initial) },
                    )
                }
                GroupDivider()
                Column(
                    modifier = Modifier.padding(
                        horizontal = spacing.cardPadding,
                        vertical = spacing.m,
                    ),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.reminders_time_format_label),
                        style = ReelTheme.type.bodyL,
                        color = colors.textPrimary,
                    )
                    TimeFormatSegmentedControl(
                        selected = state.settings.timeFormat,
                        onSelect = viewModel::setTimeFormat,
                    )
                }
            }
            CardSurface(contentPadding = PaddingValues(spacing.cardPadding)) {
                Text(
                    text = stringResource(R.string.reminders_quick_label),
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(spacing.s))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                    verticalArrangement = Arrangement.spacedBy(spacing.xs),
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
        }
    }
}

@Composable
private fun QuietHoursSection(
    state: RemindersUiState,
    onOpen: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    Column {
        SectionHeader(text = stringResource(R.string.reminders_quiet_hours_label))
        CardSurface(contentPadding = PaddingValues(0.dp)) {
            ListRow(
                title = quietHoursSummary(
                    state.settings.quietStart,
                    state.settings.quietEnd,
                    state.effectiveIs24Hour,
                ),
                titleMaxLines = 2,
                trailing = {
                    Icon(
                        imageVector = ReelIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(spacing.iconS),
                    )
                },
                onClick = onOpen,
            )
        }
    }
}

@Composable
private fun SmartRemindersSection(
    state: RemindersUiState,
    viewModel: RemindersViewModel,
) {
    Column {
        SectionHeader(text = stringResource(R.string.reminders_section_smart))
        CardSurface(contentPadding = PaddingValues(0.dp)) {
            ListRow(
                title = stringResource(R.string.reminders_min_due_title),
                subtitle = stringResource(R.string.reminders_smart_min_due_help),
                titleMaxLines = 2,
                subtitleMaxLines = 2,
                trailing = {
                    StepperControl(
                        value = state.settings.minDue,
                        onDecrease = { viewModel.setMinDue(state.settings.minDue - 1) },
                        onIncrease = { viewModel.setMinDue(state.settings.minDue + 1) },
                    )
                },
            )
            GroupDivider()
            WhenNothingDueRow(
                selected = state.settings.whenNothingDue,
                onSelect = viewModel::setWhenNothingDue,
            )
            GroupDivider()
            ReminderSwitchRow(
                title = stringResource(R.string.reminders_skip_reviewed_label),
                helper = stringResource(R.string.reminders_smart_skip_help),
                checked = state.settings.skipIfReviewedToday,
                onCheckedChange = viewModel::setSkipIfReviewedToday,
            )
            GroupDivider()
            ReminderSwitchRow(
                title = stringResource(R.string.reminders_streak_protection_label),
                helper = stringResource(R.string.reminders_smart_streak_help),
                checked = state.settings.streakProtection,
                onCheckedChange = viewModel::setStreakProtection,
            )
            GroupDivider()
            ReminderSwitchRow(
                title = stringResource(R.string.reminders_adaptive_label),
                helper = stringResource(R.string.reminders_smart_adaptive_help),
                checked = state.settings.adaptive,
                onCheckedChange = viewModel::setAdaptive,
            )
        }
    }
}

@Composable
private fun WhenNothingDueRow(
    selected: NothingDuePolicy,
    onSelect: (NothingDuePolicy) -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    var menuOpen by remember { mutableStateOf(false) }
    val selectedLabel = stringResource(
        if (selected == NothingDuePolicy.Quiet) {
            R.string.reminders_when_nothing_quiet
        } else {
            R.string.reminders_when_nothing_suggest
        },
    )
    Box {
        ListRow(
            title = stringResource(R.string.reminders_when_nothing_due_label),
            subtitle = stringResource(R.string.reminders_smart_when_nothing_help),
            titleMaxLines = 2,
            subtitleMaxLines = 2,
            trailing = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                ) {
                    Text(
                        text = selectedLabel,
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                        maxLines = 1,
                    )
                    Icon(
                        imageVector = ReelIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.textTertiary,
                        modifier = Modifier.size(spacing.iconS),
                    )
                }
            },
            onClick = { menuOpen = true },
        )
        ReelMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
        ) {
            NothingDueMenuItem(
                label = stringResource(R.string.reminders_when_nothing_quiet),
                selected = selected == NothingDuePolicy.Quiet,
                onClick = {
                    menuOpen = false
                    onSelect(NothingDuePolicy.Quiet)
                },
            )
            NothingDueMenuItem(
                label = stringResource(R.string.reminders_when_nothing_suggest),
                selected = selected == NothingDuePolicy.SuggestWord,
                onClick = {
                    menuOpen = false
                    onSelect(NothingDuePolicy.SuggestWord)
                },
            )
        }
    }
}

@Composable
private fun NothingDueMenuItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val leadingIcon: (@Composable () -> Unit)? = if (selected) {
        {
            Icon(
                imageVector = ReelIcons.Check,
                contentDescription = null,
            )
        }
    } else {
        null
    }
    ReelMenuItem(
        text = { Text(text = label) },
        leadingIcon = leadingIcon,
        onClick = onClick,
    )
}

@Composable
private fun ReminderSwitchRow(
    title: String,
    helper: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    ListRow(
        title = title,
        subtitle = helper,
        titleMaxLines = 2,
        subtitleMaxLines = 2,
        trailing = {
            ReelSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        },
        onClick = { onCheckedChange(!checked) },
    )
}

@Composable
private fun StepperControl(
    value: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
    ) {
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
            modifier = Modifier.padding(horizontal = spacing.xxs),
        )
        IconButton(onClick = onIncrease) {
            Text(
                text = "+",
                style = ReelTheme.type.titleM,
                color = colors.accent,
            )
        }
    }
}

@Composable
private fun DueAlertsSection(
    state: RemindersUiState,
    viewModel: RemindersViewModel,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    Column {
        SectionHeader(text = stringResource(R.string.reminders_section_due_alerts))
        CardSurface(contentPadding = PaddingValues(0.dp)) {
            ListRow(
                title = stringResource(R.string.reminders_due_alerts_label),
                titleMaxLines = 2,
                trailing = {
                    ReelSwitch(
                        checked = state.settings.dueAlerts,
                        onCheckedChange = viewModel::setDueAlerts,
                    )
                },
                onClick = { viewModel.setDueAlerts(!state.settings.dueAlerts) },
            )
            if (state.settings.dueAlerts) {
                GroupDivider()
                ListRow(
                    title = stringResource(R.string.reminders_due_min_title),
                    titleMaxLines = 2,
                    trailing = {
                        StepperControl(
                            value = state.settings.dueAlertMin,
                            onDecrease = {
                                viewModel.setDueAlertMin(state.settings.dueAlertMin - 1)
                            },
                            onIncrease = {
                                viewModel.setDueAlertMin(state.settings.dueAlertMin + 1)
                            },
                        )
                    },
                )
                GroupDivider()
                Text(
                    text = stringResource(
                        R.string.reminders_due_note,
                        state.settings.dueAlertMaxPerDay,
                        state.settings.dueAlertGapHours,
                    ),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(
                        start = spacing.cardPadding,
                        end = spacing.cardPadding,
                        top = spacing.m,
                        bottom = spacing.m,
                    ),
                )
            }
        }
    }
}

@Composable
private fun FullScreenSection(
    state: RemindersUiState,
    viewModel: RemindersViewModel,
    onOpenOverlaySettings: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    Column {
        SectionHeader(text = stringResource(R.string.reminders_section_full_screen))
        CardSurface(contentPadding = PaddingValues(0.dp)) {
            ListRow(
                title = stringResource(R.string.reminders_full_screen_label),
                titleMaxLines = 2,
                trailing = {
                    ReelSwitch(
                        checked = state.fullScreen,
                        onCheckedChange = viewModel::setFullScreen,
                    )
                },
                onClick = { viewModel.setFullScreen(!state.fullScreen) },
            )
            if (state.fullScreen && !state.overlayAllowed) {
                GroupDivider()
                ListRow(
                    title = stringResource(R.string.reminders_full_screen_allow_label),
                    titleMaxLines = 2,
                    trailing = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.xxs),
                        ) {
                            Text(
                                text = stringResource(R.string.reminders_full_screen_blocked),
                                style = ReelTheme.type.bodyM,
                                color = colors.textSecondary,
                                maxLines = 1,
                            )
                            Icon(
                                imageVector = ReelIcons.ChevronRight,
                                contentDescription = null,
                                tint = colors.textTertiary,
                                modifier = Modifier.size(spacing.iconS),
                            )
                        }
                    },
                    onClick = onOpenOverlaySettings,
                )
            }
            if (state.fullScreen) {
                GroupDivider()
                Text(
                    text = stringResource(R.string.reminders_full_screen_summary),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(
                        horizontal = spacing.cardPadding,
                        vertical = spacing.m,
                    ),
                )
            }
        }
    }
}

@Composable
private fun DeveloperSection(
    state: RemindersUiState,
    viewModel: RemindersViewModel,
    onOpenReminderDiagnostics: (() -> Unit)?,
) {
    val isDebug = app.reelvocab.BuildConfig.DEBUG
    if (!isDebug && onOpenReminderDiagnostics == null) return
    val testReminderTitle = stringResource(R.string.reminders_test_reminder)
    val testDueAlertTitle = stringResource(R.string.reminders_test_due_alert)
    val diagnosticsTitle = stringResource(R.string.reminder_diagnostics_title)
    val rows = buildList {
        if (isDebug) {
            add(
                SettingsGroupItem(
                    title = testReminderTitle,
                    onClick = if (!state.testing) viewModel::sendTestReminder else null,
                ),
            )
            add(
                SettingsGroupItem(
                    title = testDueAlertTitle,
                    onClick = if (!state.testing) viewModel::sendTestDueAlert else null,
                ),
            )
        }
        onOpenReminderDiagnostics?.let { callback ->
            add(
                SettingsGroupItem(
                    title = diagnosticsTitle,
                    onClick = callback,
                ),
            )
        }
    }
    if (rows.isEmpty()) return
    Column {
        SectionHeader(text = stringResource(R.string.reminders_section_developer))
        SettingsGroup(rows = rows)
    }
}

@Composable
private fun GroupDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = ReelTheme.spacing.cardPadding),
        thickness = ReelTheme.spacing.hairline,
        color = ReelTheme.colors.divider,
    )
}

@Composable
private fun statusLine(state: RemindersUiState): String {
    val nextMs = state.nextReminderAtMs
    if (nextMs != null) {
        val zone = ZoneId.systemDefault()
        val zoned = Instant.ofEpochMilli(nextMs).atZone(zone)
        val today = LocalDate.now(zone)
        val day = when (zoned.toLocalDate()) {
            today -> stringResource(R.string.reminders_day_today)
            today.plusDays(1) -> stringResource(R.string.reminders_day_tomorrow)
            else -> zoned.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault()))
        }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeFormatSegmentedControl(
    selected: ReminderTimeFormat,
    onSelect: (ReminderTimeFormat) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        ReminderTimeFormat.System to R.string.reminders_time_format_system,
        ReminderTimeFormat.H12 to R.string.reminders_time_format_12,
        ReminderTimeFormat.H24 to R.string.reminders_time_format_24,
    )
    SingleChoiceSegmentedButtonRow(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        options.forEachIndexed { index, (format, labelRes) ->
            SegmentedButton(
                selected = selected == format,
                onClick = { onSelect(format) },
                shape = SegmentedButtonDefaults.itemShape(
                    index = index,
                    count = options.size,
                ),
            ) {
                Text(
                    text = stringResource(labelRes),
                    style = ReelTheme.type.label,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleTimeSheet(
    title: String,
    initialTime: LocalTime,
    is24Hour: Boolean,
    days: Set<DayOfWeek>,
    onToggleDay: (DayOfWeek) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val picker = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = is24Hour,
    )
    ReelSheet(onDismiss = onDismiss, title = title) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            TimePicker(
                state = picker,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                text = stringResource(R.string.reminders_days_label),
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.xs),
                verticalArrangement = Arrangement.spacedBy(spacing.xs),
            ) {
                WEEK_DAYS.forEach { day ->
                    ReelChip(
                        text = day.getDisplayName(
                            java.time.format.TextStyle.SHORT,
                            Locale.getDefault(),
                        ),
                        selected = day in days,
                        onClick = { onToggleDay(day) },
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                ReelButton(
                    text = stringResource(R.string.reminders_cancel),
                    onClick = onDismiss,
                    style = ReelButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                )
                ReelButton(
                    text = stringResource(R.string.reminders_save),
                    onClick = {
                        onConfirm(
                            LocalTime.of(
                                picker.hour.coerceIn(0, 23),
                                picker.minute.coerceIn(0, 59),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuietHoursSheet(
    initialStart: LocalTime,
    initialEnd: LocalTime,
    is24Hour: Boolean,
    onDismiss: () -> Unit,
    onSave: (LocalTime, LocalTime) -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val startPicker = rememberTimePickerState(
        initialHour = initialStart.hour,
        initialMinute = initialStart.minute,
        is24Hour = is24Hour,
    )
    val endPicker = rememberTimePickerState(
        initialHour = initialEnd.hour,
        initialMinute = initialEnd.minute,
        is24Hour = is24Hour,
    )
    ReelSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.reminders_quiet_hours_label),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Text(
                text = stringResource(R.string.reminders_quiet_start),
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
            )
            TimePicker(
                state = startPicker,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Text(
                text = stringResource(R.string.reminders_quiet_end),
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
            )
            TimePicker(
                state = endPicker,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                ReelButton(
                    text = stringResource(R.string.reminders_cancel),
                    onClick = onDismiss,
                    style = ReelButtonStyle.Secondary,
                    modifier = Modifier.weight(1f),
                )
                ReelButton(
                    text = stringResource(R.string.reminders_save),
                    onClick = {
                        onSave(
                            LocalTime.of(
                                startPicker.hour.coerceIn(0, 23),
                                startPicker.minute.coerceIn(0, 59),
                            ),
                            LocalTime.of(
                                endPicker.hour.coerceIn(0, 23),
                                endPicker.minute.coerceIn(0, 59),
                            ),
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}
