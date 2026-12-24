package app.reelvocab.core.data.reminders

import app.reelvocab.core.data.db.ReminderHistoryEntity
import app.reelvocab.core.data.stats.DEFAULT_STUDY_DAY_START_HOUR
import app.reelvocab.core.data.stats.studyDayOf
import java.time.Instant
import java.time.ZoneId

const val REMINDER_WORK_NAME = "reminder_next"
const val DUE_ALERT_WORK_NAME = "due_alert_next"
const val REMINDER_GUARDIAN_WORK_NAME = "reminder_guardian"
const val REMINDER_SNOOZE_WORK_NAME = "reminder_snooze"

object ReminderHistoryType {
    const val DAILY = "daily"
    const val SUGGESTION = "suggestion"
    const val DUE = "due"
    const val SNOOZE = "snooze"
    const val TEST = "test"
}

data class ReminderRuntimeState(
    val todaysCount: Int,
    val lastReminderAt: Instant?,
    val alertsToday: Int,
    val lastAlertAt: Instant?,
    val adaptiveState: AdaptiveState,
)

fun reminderRuntimeState(
    now: Instant,
    zone: ZoneId,
    rows: List<ReminderHistoryEntity>,
): ReminderRuntimeState {
    val studyDay = studyDayOf(now, zone)
    val startMs = studyDay
        .atTime(DEFAULT_STUDY_DAY_START_HOUR, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()
    val endMs = studyDay
        .plusDays(1)
        .atTime(DEFAULT_STUDY_DAY_START_HOUR, 0)
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

    val dailyRows = rows
        .filter { it.type == ReminderHistoryType.DAILY || it.type == ReminderHistoryType.SUGGESTION }
        .sortedByDescending { it.postedAtMs }
    val dueRows = rows
        .filter { it.type == ReminderHistoryType.DUE }
        .sortedByDescending { it.postedAtMs }

    var consecutiveIgnored = 0
    var ignoredSuggestions = 0
    for (row in dailyRows) {
        val openedAt = row.openedAtMs
        val openedWithinTwelveHours = openedAt != null &&
            openedAt >= row.postedAtMs &&
            openedAt - row.postedAtMs <= TWELVE_HOURS_MS
        if (openedWithinTwelveHours) break
        consecutiveIgnored++
        if (row.wasSuggestion) ignoredSuggestions++
    }

    return ReminderRuntimeState(
        todaysCount = dailyRows.count { it.postedAtMs in startMs until endMs },
        lastReminderAt = dailyRows.firstOrNull()?.postedAtMs?.let(Instant::ofEpochMilli),
        alertsToday = dueRows.count { it.postedAtMs in startMs until endMs },
        lastAlertAt = dueRows.firstOrNull()?.postedAtMs?.let(Instant::ofEpochMilli),
        adaptiveState = AdaptiveState(
            consecutiveIgnored = consecutiveIgnored,
            ignoredSuggestions = ignoredSuggestions,
        ),
    )
}

data class ReminderWorkSpec(
    val name: String,
    val delayMs: Long,
    val plannedAtMs: Long,
)

data class ReminderArmPlan(
    val daily: ReminderWorkSpec?,
    val due: ReminderWorkSpec?,
)

fun reminderArmPlan(
    now: Instant,
    zone: ZoneId,
    settings: ReminderSettings,
    todaysCount: Int,
    adaptiveState: AdaptiveState = AdaptiveState(),
    nextDueAtMs: Long? = null,
): ReminderArmPlan {
    val normalized = settings.validated()
    if (!normalized.enabled) return ReminderArmPlan(daily = null, due = null)

    val nowMs = now.toEpochMilli()
    val dailyAt = nextReminderTime(now, zone, normalized, todaysCount, adaptiveState)
    val dailySpec = dailyAt?.let { target ->
        val plannedAtMs = target.toInstant().toEpochMilli()
        ReminderWorkSpec(
            name = REMINDER_WORK_NAME,
            delayMs = (plannedAtMs - nowMs).coerceAtLeast(0L),
            plannedAtMs = plannedAtMs,
        )
    }

    val dueSpec = if (normalized.dueAlerts && nextDueAtMs != null) {
        val plannedAtMs = nextDueAtMs + normalized.dueAlertBatchMinutes * 60_000L
        ReminderWorkSpec(
            name = DUE_ALERT_WORK_NAME,
            delayMs = (plannedAtMs - nowMs).coerceAtLeast(0L),
            plannedAtMs = plannedAtMs,
        )
    } else {
        null
    }

    return ReminderArmPlan(daily = dailySpec, due = dueSpec)
}

fun applyReminderArmPlan(
    current: Map<String, ReminderWorkSpec>,
    plan: ReminderArmPlan,
): Map<String, ReminderWorkSpec> {
    val next = current.toMutableMap()
    if (plan.daily != null) next[REMINDER_WORK_NAME] = plan.daily else next.remove(REMINDER_WORK_NAME)
    if (plan.due != null) next[DUE_ALERT_WORK_NAME] = plan.due else next.remove(DUE_ALERT_WORK_NAME)
    return next
}

private const val TWELVE_HOURS_MS = 12L * 60L * 60L * 1000L
