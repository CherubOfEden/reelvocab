package app.reelvocab.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import androidx.work.WorkManager
import app.reelvocab.R
import app.reelvocab.core.data.db.ReminderHistoryDao
import app.reelvocab.core.data.reminders.AdaptiveState
import app.reelvocab.core.data.reminders.DUE_ALERT_WORK_NAME
import app.reelvocab.core.data.reminders.REMINDER_GUARDIAN_WORK_NAME
import app.reelvocab.core.data.reminders.REMINDER_SNOOZE_WORK_NAME
import app.reelvocab.core.data.reminders.REMINDER_WORK_NAME
import app.reelvocab.core.data.reminders.ReminderDiagnosticDecision
import app.reelvocab.core.data.reminders.ReminderDiagnosticWork
import app.reelvocab.core.data.reminders.ReminderHistoryType
import app.reelvocab.core.data.reminders.reminderRuntimeState
import app.reelvocab.core.data.stats.DebugMutableClock
import app.reelvocab.core.designsystem.component.LoadingState
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.reminders.ReminderDiagnosticsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object ReminderDiagnosticsRoute

data class ReminderDiagnosticsUiState(
    val loading: Boolean = true,
    val simulated: Boolean = false,
    val nowMs: Long = 0L,
    val works: List<ReminderDiagnosticWork> = emptyList(),
    val decisions: List<ReminderDiagnosticDecision> = emptyList(),
    val adaptiveState: AdaptiveState = AdaptiveState(),
)

@HiltViewModel
class ReminderDiagnosticsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val diagnosticsStore: ReminderDiagnosticsStore,
    private val historyDao: ReminderHistoryDao,
    private val debugClock: DebugMutableClock,
) : ViewModel() {

    private val _state = MutableStateFlow(ReminderDiagnosticsUiState())
    val state: StateFlow<ReminderDiagnosticsUiState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val now = debugClock.instant()
            val zone = ZoneId.systemDefault()
            val rows = withContext(Dispatchers.IO) {
                historyDao.recentExcludingType(ReminderHistoryType.TEST, HISTORY_READ_LIMIT)
            }
            val runtime = reminderRuntimeState(now, zone, rows)
            val works = withContext(Dispatchers.IO) { readWorks() }
            val decisions = withContext(Dispatchers.IO) { diagnosticsStore.recent() }
            _state.value = ReminderDiagnosticsUiState(
                loading = false,
                simulated = debugClock.hasOverride(),
                nowMs = now.toEpochMilli(),
                works = works,
                decisions = decisions,
                adaptiveState = runtime.adaptiveState,
            )
        }
    }

    fun simulatePlusHour() {
        debugClock.setOverride(debugClock.instant().plusSeconds(3_600L).toEpochMilli())
        refresh()
    }

    fun simulatePlusDay() {
        debugClock.setOverride(debugClock.instant().plusSeconds(86_400L).toEpochMilli())
        refresh()
    }

    fun clearSimulatedTime() {
        debugClock.clearOverride()
        refresh()
    }

    private fun readWorks(): List<ReminderDiagnosticWork> {
        val workManager = WorkManager.getInstance(context)
        return WORK_NAMES.map { name ->
            val infos = runCatching {
                workManager.getWorkInfosForUniqueWork(name).get()
            }.getOrDefault(emptyList())
            val active = infos.firstOrNull { !it.state.isFinished }
            if (active == null) {
                ReminderDiagnosticWork(name = name, state = "")
            } else {
                val nextRunAtMs = if (active.state == WorkInfo.State.ENQUEUED) {
                    active.nextScheduleTimeMillis.takeIf { it > 0L && it < Long.MAX_VALUE }
                } else {
                    null
                }
                ReminderDiagnosticWork(
                    name = name,
                    state = active.state.name,
                    nextRunAtMs = nextRunAtMs,
                )
            }
        }
    }

    private companion object {
        const val HISTORY_READ_LIMIT = 100
        val WORK_NAMES = listOf(
            REMINDER_WORK_NAME,
            DUE_ALERT_WORK_NAME,
            REMINDER_SNOOZE_WORK_NAME,
            REMINDER_GUARDIAN_WORK_NAME,
        )
    }
}

@Composable
fun ReminderDiagnosticsScreen(
    viewModel: ReminderDiagnosticsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = ReelTheme.colors
    val formatter = DateTimeFormatter.ofPattern("MMM d, HH:mm:ss", Locale.getDefault())
    val zone = ZoneId.systemDefault()

    fun formatTime(ms: Long): String =
        Instant.ofEpochMilli(ms).atZone(zone).format(formatter)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                horizontal = ReelTheme.spacing.screenH,
                vertical = ReelTheme.spacing.l,
            ),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
    ) {
        Text(
            text = stringResource(R.string.reminder_diagnostics_title),
            style = ReelTheme.type.titleL,
            color = colors.textPrimary,
        )
        if (state.loading) {
            LoadingState()
            return@Column
        }

        Text(
            text = stringResource(
                if (state.simulated) {
                    R.string.reminder_diagnostics_clock_simulated
                } else {
                    R.string.reminder_diagnostics_clock_live
                },
            ),
            style = ReelTheme.type.bodyM,
            color = colors.textPrimary,
        )
        Text(
            text = stringResource(R.string.reminder_diagnostics_now, formatTime(state.nowMs)),
            style = ReelTheme.type.bodyM,
            color = colors.textSecondary,
        )

        Text(
            text = stringResource(R.string.reminder_diagnostics_works_title),
            style = ReelTheme.type.titleM,
            color = colors.textPrimary,
        )
        state.works.forEach { work ->
            Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xxs)) {
                Text(
                    text = work.name,
                    style = ReelTheme.type.bodyM,
                    color = colors.textPrimary,
                )
                Text(
                    text = if (work.state.isEmpty()) {
                        stringResource(R.string.reminder_diagnostics_work_none)
                    } else {
                        work.state
                    },
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
                work.nextRunAtMs?.let { nextMs ->
                    Text(
                        text = stringResource(
                            R.string.reminder_diagnostics_work_next,
                            formatTime(nextMs),
                        ),
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.reminder_diagnostics_adaptive_title),
            style = ReelTheme.type.titleM,
            color = colors.textPrimary,
        )
        Text(
            text = stringResource(
                R.string.reminder_diagnostics_adaptive_ignored,
                state.adaptiveState.consecutiveIgnored,
            ),
            style = ReelTheme.type.bodyM,
            color = colors.textSecondary,
        )
        Text(
            text = stringResource(
                R.string.reminder_diagnostics_adaptive_suggestions,
                state.adaptiveState.ignoredSuggestions,
            ),
            style = ReelTheme.type.bodyM,
            color = colors.textSecondary,
        )
        Text(
            text = stringResource(
                R.string.reminder_diagnostics_adaptive_backoff,
                state.adaptiveState.backoff.name,
            ),
            style = ReelTheme.type.bodyM,
            color = colors.textSecondary,
        )
        if (state.adaptiveState.suggestionsStopped) {
            Text(
                text = stringResource(R.string.reminder_diagnostics_suggestions_stopped),
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
        }

        Text(
            text = stringResource(R.string.reminder_diagnostics_decisions_title),
            style = ReelTheme.type.titleM,
            color = colors.textPrimary,
        )
        if (state.decisions.isEmpty()) {
            Text(
                text = stringResource(R.string.reminder_diagnostics_no_decisions),
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
        } else {
            state.decisions.forEach { decision ->
                Text(
                    text = "${formatTime(decision.atMs)} · ${decision.kind} · " +
                        "${decision.outcome} · ${decision.reason}",
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
            }
        }

        Text(
            text = stringResource(R.string.reminder_diagnostics_simulate_title),
            style = ReelTheme.type.titleM,
            color = colors.textPrimary,
        )
        ReelButton(
            text = stringResource(R.string.reminder_diagnostics_simulate_hour),
            onClick = viewModel::simulatePlusHour,
            style = ReelButtonStyle.Secondary,
        )
        ReelButton(
            text = stringResource(R.string.reminder_diagnostics_simulate_day),
            onClick = viewModel::simulatePlusDay,
            style = ReelButtonStyle.Secondary,
        )
        ReelButton(
            text = stringResource(R.string.reminder_diagnostics_clear_clock),
            onClick = viewModel::clearSimulatedTime,
            style = ReelButtonStyle.Secondary,
        )
        ReelButton(
            text = stringResource(R.string.reminder_diagnostics_refresh),
            onClick = viewModel::refresh,
            style = ReelButtonStyle.Secondary,
        )
    }
}
