package app.reelvocab.ui

import android.content.Context
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.core.common.DiagLog
import app.reelvocab.core.data.db.ReminderHistoryDao
import app.reelvocab.core.data.reminders.AdaptiveBackoff
import app.reelvocab.core.data.reminders.DEFAULT_REMINDER_TIME
import app.reelvocab.core.data.reminders.NothingDuePolicy
import app.reelvocab.core.data.reminders.NextReminderExplanation
import app.reelvocab.core.data.reminders.ReminderHistory
import app.reelvocab.core.data.reminders.ReminderHistoryType
import app.reelvocab.core.data.reminders.ReminderStats
import app.reelvocab.core.data.reminders.ReminderSettings
import app.reelvocab.core.data.reminders.ReminderTimeFormat
import app.reelvocab.core.data.reminders.explainNextReminder
import app.reelvocab.core.data.reminders.lateTip
import app.reelvocab.core.data.reminders.nextReminderTime
import app.reelvocab.core.data.reminders.reminderRuntimeState
import app.reelvocab.core.data.reminders.toReminderDelivery
import app.reelvocab.core.data.reminders.validated
import app.reelvocab.core.data.stats.StudyStatsRepository
import app.reelvocab.reminders.EnableDailyReminder
import app.reelvocab.reminders.EnableDailyReminderResult
import app.reelvocab.reminders.ReminderCoordinator
import app.reelvocab.reminders.ReminderNotifier
import app.reelvocab.reminders.ReminderPermissionStatus
import app.reelvocab.reminders.ReminderPrefs
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RemindersNotice {
    PermissionDenied,
    EnableFailed,
    TestReminderSent,
    TestDueAlertSent,
    TestFailed,
    TimeTooClose,
    DayRequired,
    AdaptiveRestored,
    QuickReminderScheduled,
}

data class RemindersUiState(
    val loading: Boolean = true,
    val settings: ReminderSettings = ReminderSettings(),
    val effectiveIs24Hour: Boolean = false,
    val nextReminderAtMs: Long? = null,
    val explanation: NextReminderExplanation? = null,
    val slowedDown: Boolean = false,
    val showLateTip: Boolean = false,
    val permissionStatus: ReminderPermissionStatus = ReminderPermissionStatus.NeedsPermission,
    val showPermissionHelp: Boolean = false,
    val fullScreen: Boolean = true,
    val overlayAllowed: Boolean = true,
    val notice: RemindersNotice? = null,
    val testing: Boolean = false,
)

@HiltViewModel
class RemindersViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: ReminderCoordinator,
    private val enableDailyReminder: EnableDailyReminder,
    private val historyDao: ReminderHistoryDao,
    private val statsRepository: StudyStatsRepository,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(RemindersUiState())
    val state: StateFlow<RemindersUiState> = _state.asStateFlow()

    private var forcePermissionHelp = false

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch { refreshInternal() }
    }

    fun onResume() {
        viewModelScope.launch {
            val settings = ReminderPrefs.settings(context).validated()
            if (
                settings.enabled &&
                ReminderNotifier.permissionStatus(context) == ReminderPermissionStatus.Allowed
            ) {
                runCatching { coordinator.arm() }.onFailure {
                    DiagLog.log("REMINDER resume arm failed ${it.javaClass.simpleName}")
                }
            }
            refreshInternal()
        }
    }

    fun enableReminders() {
        viewModelScope.launch {
            val result = runCatching {
                val current = ReminderPrefs.settings(context).validated()
                val useDefaultTime = !ReminderPrefs.hasExplicitTime(context) &&
                    current.times == listOf(DEFAULT_REMINDER_TIME)
                val defaultTime = if (useDefaultTime) DEFAULT_REMINDER_TIME else null
                enableDailyReminder(defaultTime)
            }
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        EnableDailyReminderResult.Enabled -> {
                            runCatching { coordinator.resetAdaptiveTracking() }.onFailure {
                                DiagLog.log("REMINDER adaptive reset failed ${it.javaClass.simpleName}")
                            }
                            forcePermissionHelp = false
                            _state.update { it.copy(notice = null) }
                        }
                        EnableDailyReminderResult.NeedsPermission -> {
                            forcePermissionHelp = true
                            _state.update { it.copy(notice = RemindersNotice.PermissionDenied) }
                        }
                        is EnableDailyReminderResult.Denied -> {
                            forcePermissionHelp = true
                            _state.update { it.copy(notice = RemindersNotice.PermissionDenied) }
                        }
                    }
                },
                onFailure = { error ->
                    DiagLog.log("REMINDER enable failed ${error.javaClass.simpleName}")
                    _state.update { it.copy(notice = RemindersNotice.EnableFailed) }
                },
            )
            refreshInternal()
        }
    }

    fun disableReminders() {
        viewModelScope.launch {
            val current = ReminderPrefs.settings(context).validated()
            ReminderPrefs.saveSettings(context, current.copy(enabled = false))
            runCatching { coordinator.cancelAll() }.onFailure {
                DiagLog.log("REMINDER disable failed ${it.javaClass.simpleName}")
            }
            forcePermissionHelp = false
            _state.update { it.copy(notice = null, showPermissionHelp = false) }
            refreshInternal()
        }
    }

    fun onPermissionDenied() {
        forcePermissionHelp = true
        _state.update {
            it.copy(
                notice = RemindersNotice.PermissionDenied,
                showPermissionHelp = true,
            )
        }
    }

    private suspend fun refreshInternal() {
        val settings = ReminderPrefs.settings(context).validated()
        val permission = ReminderNotifier.permissionStatus(context)
        if (permission == ReminderPermissionStatus.Allowed) {
            forcePermissionHelp = false
        }
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val rows = historyDao.recentExcludingType(ReminderHistoryType.TEST, HISTORY_READ_LIMIT)
        val runtime = reminderRuntimeState(now, zone, rows)
        val nextMs = if (settings.enabled) {
            nextReminderTime(
                now,
                zone,
                settings,
                runtime.todaysCount,
                runtime.adaptiveState,
            )?.toInstant()?.toEpochMilli()
        } else {
            null
        }
        val stats = runCatching { statsRepository.currentStats() }.getOrNull()
        val explanation = explainNextReminder(
            now = now,
            zone = zone,
            settings = settings,
            stats = ReminderStats(
                deckWords = stats?.totalWords ?: 0,
                due = stats?.dueCount ?: 0,
                reviewedToday = (stats?.reviewedToday ?: 0) > 0,
                streak = stats?.streak ?: 0,
            ),
            history = ReminderHistory(
                sentToday = runtime.todaysCount,
                adaptiveState = runtime.adaptiveState,
            ),
        )
        val slowed = settings.adaptive &&
            runtime.adaptiveState.backoff != AdaptiveBackoff.Normal
        val showLateTip = lateTip(
            history = rows.map { it.toReminderDelivery() },
            dismissed = ReminderPrefs.lateTipDismissed(context),
        )
        _state.update { current ->
            current.copy(
                loading = false,
                settings = settings,
                effectiveIs24Hour = ReminderPrefs.is24Hour(context),
                nextReminderAtMs = nextMs,
                explanation = explanation,
                slowedDown = slowed,
                showLateTip = showLateTip,
                permissionStatus = permission,
                showPermissionHelp = forcePermissionHelp ||
                    (settings.enabled && permission != ReminderPermissionStatus.Allowed),
                fullScreen = ReminderPrefs.fullScreen(context),
                overlayAllowed = Settings.canDrawOverlays(context),
            )
        }
    }

    private fun updateSettings(
        resetAdaptive: Boolean = false,
        transform: (ReminderSettings) -> ReminderSettings,
    ) {
        viewModelScope.launch {
            val current = ReminderPrefs.settings(context).validated()
            val updated = transform(current).validated()
            ReminderPrefs.saveSettings(context, updated)
            if (resetAdaptive) {
                runCatching { coordinator.resetAdaptiveTracking() }.onFailure {
                    DiagLog.log("REMINDER adaptive reset failed ${it.javaClass.simpleName}")
                }
            }
            if (updated.enabled) {
                runCatching { coordinator.arm() }.onFailure {
                    DiagLog.log("REMINDER arm failed ${it.javaClass.simpleName}")
                }
            }
            _state.update { it.copy(notice = null) }
            refreshInternal()
        }
    }

    fun setTimeFormat(format: ReminderTimeFormat) {
        updateSettings { it.copy(timeFormat = format) }
    }

    fun addTime(time: LocalTime) {
        val current = ReminderPrefs.settings(context).validated()
        if (current.times.size >= MAX_REMINDER_TIMES) return
        val candidate = current.copy(times = current.times + time).validated()
        if (candidate.times.size != current.times.size + 1 || !candidate.times.contains(time)) {
            _state.update { it.copy(notice = RemindersNotice.TimeTooClose) }
            return
        }
        updateSettings(resetAdaptive = true) { it.copy(times = it.times + time) }
    }

    fun replaceTime(index: Int, time: LocalTime) {
        val current = ReminderPrefs.settings(context).validated()
        if (index !in current.times.indices) return
        val replacement = current.times.toMutableList().also { it[index] = time }
        val candidate = current.copy(times = replacement).validated()
        if (candidate.times.size != current.times.size || !candidate.times.contains(time)) {
            _state.update { it.copy(notice = RemindersNotice.TimeTooClose) }
            return
        }
        updateSettings(resetAdaptive = true) { it.copy(times = replacement) }
    }

    fun removeTime(index: Int) {
        val current = ReminderPrefs.settings(context).validated()
        if (current.times.size <= 1 || index !in current.times.indices) return
        val remaining = current.times.toMutableList().also { it.removeAt(index) }
        updateSettings(resetAdaptive = true) { it.copy(times = remaining) }
    }

    fun toggleDay(day: DayOfWeek) {
        val current = ReminderPrefs.settings(context).validated()
        val next = if (day in current.days) current.days - day else current.days + day
        if (next.isEmpty()) {
            _state.update { it.copy(notice = RemindersNotice.DayRequired) }
            return
        }
        updateSettings { it.copy(days = next) }
    }

    fun setQuietStart(time: LocalTime) {
        updateSettings { it.copy(quietStart = time) }
    }

    fun setQuietEnd(time: LocalTime) {
        updateSettings { it.copy(quietEnd = time) }
    }

    fun setQuietHours(start: LocalTime, end: LocalTime) {
        updateSettings { it.copy(quietStart = start, quietEnd = end) }
    }

    fun setMinDue(value: Int) {
        updateSettings { it.copy(minDue = value.coerceIn(1, 50)) }
    }

    fun setWhenNothingDue(policy: NothingDuePolicy) {
        updateSettings { it.copy(whenNothingDue = policy) }
    }

    fun setSkipIfReviewedToday(enabled: Boolean) {
        updateSettings { it.copy(skipIfReviewedToday = enabled) }
    }

    fun setStreakProtection(enabled: Boolean) {
        updateSettings { it.copy(streakProtection = enabled) }
    }

    fun setAdaptive(enabled: Boolean) {
        updateSettings { it.copy(adaptive = enabled) }
    }

    fun setDueAlerts(enabled: Boolean) {
        updateSettings { it.copy(dueAlerts = enabled) }
    }

    fun setDueAlertMin(value: Int) {
        updateSettings { it.copy(dueAlertMin = value.coerceIn(1, 50)) }
    }

    fun setFullScreen(enabled: Boolean) {
        ReminderPrefs.setFullScreen(context, enabled)
        _state.update {
            it.copy(
                fullScreen = enabled,
                overlayAllowed = Settings.canDrawOverlays(context),
            )
        }
    }

    fun dismissLateTip() {
        ReminderPrefs.dismissLateTip(context)
        _state.update { it.copy(showLateTip = false) }
    }

    fun scheduleQuickReminder(minutes: Int) {
        viewModelScope.launch {
            val settings = ReminderPrefs.settings(context).validated()
            if (!settings.enabled) return@launch
            runCatching { coordinator.scheduleQuickReminder(minutes) }.onFailure {
                DiagLog.log("REMINDER quick schedule failed ${it.javaClass.simpleName}")
            }
            _state.update { it.copy(notice = RemindersNotice.QuickReminderScheduled) }
        }
    }

    fun restoreAdaptive() {
        viewModelScope.launch {
            runCatching { coordinator.resetAdaptiveTracking() }.onFailure {
                DiagLog.log("REMINDER adaptive reset failed ${it.javaClass.simpleName}")
            }
            _state.update { it.copy(notice = RemindersNotice.AdaptiveRestored) }
            refreshInternal()
        }
    }

    fun sendTestReminder() {
        viewModelScope.launch {
            _state.update { it.copy(testing = true, notice = null) }
            val result = runCatching { coordinator.sendTestReminder() }
            val sent = result.getOrNull() == true
            if (result.isSuccess && !sent) forcePermissionHelp = true
            _state.update {
                it.copy(
                    testing = false,
                    notice = when {
                        result.isFailure -> RemindersNotice.TestFailed
                        sent -> RemindersNotice.TestReminderSent
                        else -> RemindersNotice.PermissionDenied
                    },
                )
            }
            refreshInternal()
        }
    }

    fun sendTestDueAlert() {
        viewModelScope.launch {
            _state.update { it.copy(testing = true, notice = null) }
            val result = runCatching { coordinator.sendTestDueAlert() }
            val sent = result.getOrNull() == true
            if (result.isSuccess && !sent) forcePermissionHelp = true
            _state.update {
                it.copy(
                    testing = false,
                    notice = when {
                        result.isFailure -> RemindersNotice.TestFailed
                        sent -> RemindersNotice.TestDueAlertSent
                        else -> RemindersNotice.PermissionDenied
                    },
                )
            }
            refreshInternal()
        }
    }

    private companion object {
        const val HISTORY_READ_LIMIT = 100
        const val MAX_REMINDER_TIMES = 3
    }
}
