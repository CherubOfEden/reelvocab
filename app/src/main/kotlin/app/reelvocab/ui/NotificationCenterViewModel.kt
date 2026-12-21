package app.reelvocab.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.R
import app.reelvocab.core.data.notifications.NotificationDayGroup
import app.reelvocab.core.data.notifications.NotificationProducers
import app.reelvocab.core.data.notifications.NotificationRepository
import app.reelvocab.core.data.notifications.NotificationType
import app.reelvocab.core.data.notifications.groupNotificationsByDay
import app.reelvocab.core.data.stats.StudyStats
import app.reelvocab.core.data.stats.StudyStatsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotificationCenterUiState(
    val groups: List<NotificationDayGroup> = emptyList(),
    val unreadCount: Int = 0,
    val loading: Boolean = true,
    val today: LocalDate? = null,
)

@HiltViewModel
class NotificationCenterViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val studyStatsRepository: StudyStatsRepository,
    @ApplicationContext private val context: Context,
    private val clock: Clock,
) : ViewModel() {
    private val zone: ZoneId get() = clock.zone

    private fun today(): LocalDate =
        Instant.ofEpochMilli(clock.millis()).atZone(zone).toLocalDate()

    val state: StateFlow<NotificationCenterUiState> = combine(
        notificationRepository.items,
        notificationRepository.unreadCount,
    ) { items, unreadCount ->
        NotificationCenterUiState(
            groups = groupNotificationsByDay(items, zone),
            unreadCount = unreadCount,
            loading = false,
            today = today(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NotificationCenterUiState(today = today()),
    )

    init {
        viewModelScope.launch {
            studyStatsRepository.flow().collect { stats ->
                try {
                    produceNotifications(stats)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // Notifications are best-effort and must never break the app shell.
                }
            }
        }
    }

    fun markAllRead() {
        viewModelScope.launch {
            runCatching { notificationRepository.markAllRead() }
        }
    }

    fun addSample() {
        viewModelScope.launch {
            runCatching {
                notificationRepository.add(
                    type = NotificationType.WordsDue,
                    title = context.getString(R.string.notification_sample_title),
                    body = context.getString(R.string.notification_sample_body),
                    deepLink = REVIEW_DEEP_LINK,
                )
            }
        }
    }

    private suspend fun produceNotifications(stats: StudyStats) {
        val nowMs = clock.millis()
        val currentHour = Instant.ofEpochMilli(nowMs).atZone(zone).hour
        val triggered = NotificationProducers.triggered(
            dueCount = stats.dueCount,
            streak = stats.streak,
            reviewedToday = stats.reviewedToday,
            currentHourLocal = currentHour,
        )
        for (type in triggered) {
            when (type) {
                NotificationType.WordsDue -> notificationRepository.addOncePerCalendarDay(
                    type = type,
                    title = context.getString(R.string.notifications_words_due_title),
                    body = context.resources.getQuantityString(
                        R.plurals.notifications_words_due_body,
                        stats.dueCount,
                        stats.dueCount,
                    ),
                    deepLink = REVIEW_DEEP_LINK,
                    nowMs = nowMs,
                )
                NotificationType.StreakAtRisk -> notificationRepository.addOncePerCalendarDay(
                    type = type,
                    title = context.getString(R.string.notifications_streak_at_risk_title),
                    body = context.getString(
                        R.string.notifications_streak_at_risk_body,
                        stats.streak,
                    ),
                    deepLink = REVIEW_DEEP_LINK,
                    nowMs = nowMs,
                )
            }
        }
    }

    private companion object {
        const val REVIEW_DEEP_LINK = "reelvocab://review"
    }
}
