package app.reelvocab.core.data.reminders

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs

enum class ReminderTimeFormat { System, H12, H24 }

enum class NothingDuePolicy { Quiet, SuggestWord }

data class ReminderSettings(
    val enabled: Boolean = false,
    val timeFormat: ReminderTimeFormat = ReminderTimeFormat.System,
    val times: List<LocalTime> = listOf(DEFAULT_REMINDER_TIME),
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val quietStart: LocalTime = LocalTime.of(22, 0),
    val quietEnd: LocalTime = LocalTime.of(8, 0),
    val minDue: Int = 1,
    val maxPerDay: Int = 2,
    val skipIfReviewedToday: Boolean = true,
    val streakProtection: Boolean = true,
    val adaptive: Boolean = true,
    val whenNothingDue: NothingDuePolicy = NothingDuePolicy.Quiet,
    val dueAlerts: Boolean = true,
    val dueAlertMin: Int = 3,
    val dueAlertMaxPerDay: Int = 2,
    val dueAlertGapHours: Int = 3,
    val dueAlertBatchMinutes: Int = 30,
)

val DEFAULT_REMINDER_TIME: LocalTime = LocalTime.of(9, 0)

const val SUGGESTION_IGNORE_LIMIT = 7

fun ReminderSettings.validated(): ReminderSettings = copy(
    times = normalizeTimes(times),
    days = days.ifEmpty { DayOfWeek.entries.toSet() },
    minDue = minDue.coerceIn(1, 50),
    maxPerDay = maxPerDay.coerceIn(1, 10),
    dueAlertMin = dueAlertMin.coerceIn(1, 50),
    dueAlertMaxPerDay = dueAlertMaxPerDay.coerceIn(1, 10),
    dueAlertGapHours = dueAlertGapHours.coerceIn(1, 24),
    dueAlertBatchMinutes = dueAlertBatchMinutes.coerceIn(1, 120),
)

fun validateReminderSettings(settings: ReminderSettings): ReminderSettings = settings.validated()

private fun normalizeTimes(times: List<LocalTime>): List<LocalTime> {
    val sorted = times.distinct().sorted()
    if (sorted.isEmpty()) return listOf(DEFAULT_REMINDER_TIME)
    val accepted = mutableListOf<LocalTime>()
    for (candidate in sorted) {
        if (accepted.size == MAX_REMINDER_TIMES) break
        if (accepted.all { existing -> circularGapSeconds(existing, candidate) >= MIN_GAP_SECONDS }) {
            accepted += candidate
        }
    }
    return accepted.ifEmpty { listOf(DEFAULT_REMINDER_TIME) }
}

private fun circularGapSeconds(first: LocalTime, second: LocalTime): Int {
    val diff = abs(first.toSecondOfDay() - second.toSecondOfDay())
    return minOf(diff, SECONDS_PER_DAY - diff)
}

private const val MAX_REMINDER_TIMES = 3
private const val SECONDS_PER_DAY = 24 * 60 * 60
private const val MIN_GAP_SECONDS = 2 * 60 * 60

fun formatTime(time: LocalTime, is24h: Boolean): String {
    if (is24h) {
        return String.format(Locale.US, "%02d:%02d", time.hour, time.minute)
    }
    val suffix = if (time.hour < 12) "AM" else "PM"
    val displayHour = when (val hour = time.hour % 12) {
        0 -> 12
        else -> hour
    }
    return String.format(Locale.US, "%d:%02d %s", displayHour, time.minute, suffix)
}

private val DAY_ORDER = listOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
    DayOfWeek.SATURDAY,
    DayOfWeek.SUNDAY,
)

private val DAY_SHORT_NAMES = mapOf(
    DayOfWeek.MONDAY to "Mon",
    DayOfWeek.TUESDAY to "Tue",
    DayOfWeek.WEDNESDAY to "Wed",
    DayOfWeek.THURSDAY to "Thu",
    DayOfWeek.FRIDAY to "Fri",
    DayOfWeek.SATURDAY to "Sat",
    DayOfWeek.SUNDAY to "Sun",
)

fun daysSummary(days: Set<DayOfWeek>): String {
    val ordered = DAY_ORDER.filter { it in days }
    return when {
        ordered.size == DAY_ORDER.size -> "Every day"
        ordered == DAY_ORDER.take(5) -> "Weekdays"
        ordered == DAY_ORDER.takeLast(2) -> "Weekends"
        else -> ordered.joinToString(", ") { DAY_SHORT_NAMES.getValue(it) }
    }
}

fun quietHoursSummary(
    quietStart: LocalTime,
    quietEnd: LocalTime,
    is24h: Boolean,
): String = "${formatTime(quietStart, is24h)} to ${formatTime(quietEnd, is24h)}"

enum class AdaptiveBackoff(val factor: Int?) {
    Normal(1),
    EveryOtherDay(2),
    EveryFourthDay(4),
    Paused(null),
}

fun adaptiveBackoff(consecutiveIgnored: Int): AdaptiveBackoff = when {
    consecutiveIgnored >= 10 -> AdaptiveBackoff.Paused
    consecutiveIgnored >= 6 -> AdaptiveBackoff.EveryFourthDay
    consecutiveIgnored >= 3 -> AdaptiveBackoff.EveryOtherDay
    else -> AdaptiveBackoff.Normal
}

data class AdaptiveState(
    val consecutiveIgnored: Int = 0,
    val ignoredSuggestions: Int = 0,
) {
    val backoff: AdaptiveBackoff get() = adaptiveBackoff(consecutiveIgnored)
    val suggestionsStopped: Boolean get() = ignoredSuggestions >= SUGGESTION_IGNORE_LIMIT

    fun recordIgnored(wasSuggestion: Boolean = false): AdaptiveState = AdaptiveState(
        consecutiveIgnored = (consecutiveIgnored + 1).coerceAtLeast(0),
        ignoredSuggestions = if (wasSuggestion) {
            (ignoredSuggestions + 1).coerceAtLeast(0)
        } else {
            ignoredSuggestions.coerceAtLeast(0)
        },
    )

    fun recordOutcome(openedWithin12Hours: Boolean, wasSuggestion: Boolean = false): AdaptiveState =
        if (openedWithin12Hours) AdaptiveState() else recordIgnored(wasSuggestion)

    fun reset(): AdaptiveState = AdaptiveState()
}

fun AdaptiveState.onOpened(): AdaptiveState = AdaptiveState()

fun AdaptiveState.onReviewFinished(): AdaptiveState = AdaptiveState()

fun isQuietHours(
    time: LocalTime,
    quietStart: LocalTime,
    quietEnd: LocalTime,
): Boolean = when {
    quietStart == quietEnd -> false
    quietStart < quietEnd -> !time.isBefore(quietStart) && time.isBefore(quietEnd)
    else -> !time.isBefore(quietStart) || time.isBefore(quietEnd)
}

data class QuietHoursConflict(
    val time: LocalTime,
    val quietEnd: LocalTime,
    val suggestedQuietEnd: LocalTime,
)

fun quietHoursConflict(
    settings: ReminderSettings,
    time: LocalTime,
): QuietHoursConflict? {
    val s = settings.validated()
    if (!isQuietHours(time, s.quietStart, s.quietEnd)) return null
    return QuietHoursConflict(
        time = time,
        quietEnd = s.quietEnd,
        suggestedQuietEnd = time.minusMinutes(1),
    )
}

fun resolveQuietHours(
    date: LocalDate,
    time: LocalTime,
    quietStart: LocalTime,
    quietEnd: LocalTime,
): LocalDateTime {
    if (!isQuietHours(time, quietStart, quietEnd)) return date.atTime(time)
    return if (quietStart < quietEnd || time.isBefore(quietEnd)) {
        date.atTime(quietEnd)
    } else {
        date.plusDays(1).atTime(quietEnd)
    }
}

fun nextReminderTime(
    now: Instant,
    zone: ZoneId,
    settings: ReminderSettings,
    todaysCount: Int,
    adaptiveState: AdaptiveState = AdaptiveState(),
): ZonedDateTime? {
    val s = settings.validated()
    val nowZoned = now.atZone(zone)
    val backoff = if (s.adaptive) adaptiveState.backoff else AdaptiveBackoff.Normal
    val adaptiveDelayDays = when (backoff) {
        AdaptiveBackoff.Normal -> 0L
        AdaptiveBackoff.EveryOtherDay -> 2L
        AdaptiveBackoff.EveryFourthDay -> 4L
        AdaptiveBackoff.Paused -> return null
    }

    val today = nowZoned.toLocalDate()
    var date = today.plusDays(adaptiveDelayDays)
    repeat(MAX_SEARCH_DAYS) {
        if (date.dayOfWeek in s.days) {
            for (time in s.times) {
                val candidate = ZonedDateTime.of(date.atTime(time), zone)
                if (!candidate.toInstant().isBefore(now)) {
                    return candidate
                }
            }
        }
        date = date.plusDays(1)
    }
    return null
}

private const val MAX_SEARCH_DAYS = 3700

sealed interface DailyContent {
    data class DueSummary(val count: Int) : DailyContent
    data class SuggestWord(val word: String?) : DailyContent
    data class Skip(val reason: DailyContentSkipReason) : DailyContent
}

enum class DailyContentSkipReason { NoneDue, BelowMin }

fun quickReminderAt(now: Instant, minutes: Int): Instant =
    now.plus(Duration.ofMinutes(minutes.coerceAtLeast(1).toLong()))

sealed interface NextReminderExplanation {
    data object Disabled : NextReminderExplanation
    data class Scheduled(val at: ZonedDateTime?) : NextReminderExplanation
    data class SlowedDown(val at: ZonedDateTime?) : NextReminderExplanation
    data class ReviewedToday(val at: ZonedDateTime?) : NextReminderExplanation
    data class QuietHours(val at: ZonedDateTime?) : NextReminderExplanation
    data class BelowMinDue(
        val at: ZonedDateTime?,
        val due: Int,
        val minDue: Int,
    ) : NextReminderExplanation
}

fun explainNextReminder(
    now: Instant,
    zone: ZoneId,
    settings: ReminderSettings,
    stats: ReminderStats,
    history: ReminderHistory = ReminderHistory(),
): NextReminderExplanation {
    val s = settings.validated()
    if (!s.enabled) return NextReminderExplanation.Disabled
    val next = nextReminderTime(
        now = now,
        zone = zone,
        settings = s,
        todaysCount = history.sentToday,
        adaptiveState = history.adaptiveState,
    )
    if (s.adaptive && history.adaptiveState.backoff == AdaptiveBackoff.Paused) {
        return NextReminderExplanation.SlowedDown(next)
    }
    if (s.skipIfReviewedToday && stats.reviewedToday) {
        return NextReminderExplanation.ReviewedToday(next)
    }
    if (next != null && isQuietHours(next.toLocalTime(), s.quietStart, s.quietEnd)) {
        return NextReminderExplanation.QuietHours(next)
    }
    if (stats.deckWords > 0 && stats.due in 1 until s.minDue) {
        return NextReminderExplanation.BelowMinDue(next, stats.due, s.minDue)
    }
    return NextReminderExplanation.Scheduled(next)
}

fun dailyContent(
    deckWords: Int,
    due: Int,
    settings: ReminderSettings,
    pickedWord: String?,
): DailyContent {
    val s = settings.validated()
    return when {
        deckWords <= 0 -> DailyContent.SuggestWord(pickedWord)
        due <= 0 -> if (s.whenNothingDue == NothingDuePolicy.SuggestWord) {
            DailyContent.SuggestWord(pickedWord)
        } else {
            DailyContent.Skip(DailyContentSkipReason.NoneDue)
        }
        due >= s.minDue -> DailyContent.DueSummary(due)
        s.whenNothingDue == NothingDuePolicy.SuggestWord -> DailyContent.SuggestWord(pickedWord)
        else -> DailyContent.Skip(DailyContentSkipReason.BelowMin)
    }
}

data class ReminderStats(
    val deckWords: Int,
    val due: Int,
    val reviewedToday: Boolean,
    val streak: Int,
    val pickedWord: String? = null,
)

data class ReminderHistory(
    val sentToday: Int = 0,
    val lastReminderAt: Instant? = null,
    val adaptiveState: AdaptiveState = AdaptiveState(),
)

sealed interface ReminderDecision {
    data class Notify(val content: DailyContent) : ReminderDecision
    data class Skip(val reason: ReminderSkipReason) : ReminderDecision
}

enum class ReminderSkipReason {
    Disabled,
    NoneDue,
    BelowMin,
    ReviewedToday,
    QuietHours,
    DailyCap,
    SlowedDown,
}

fun decide(
    now: Instant,
    stats: ReminderStats,
    settings: ReminderSettings,
    history: ReminderHistory = ReminderHistory(),
    zone: ZoneId = ZoneId.systemDefault(),
): ReminderDecision {
    val s = settings.validated()
    if (!s.enabled) return ReminderDecision.Skip(ReminderSkipReason.Disabled)

    val adaptive = history.adaptiveState
    if (s.adaptive && adaptive.backoff == AdaptiveBackoff.Paused) {
        return ReminderDecision.Skip(ReminderSkipReason.SlowedDown)
    }
    if (s.adaptive && stats.deckWords <= 0 && adaptive.suggestionsStopped) {
        return ReminderDecision.Skip(ReminderSkipReason.SlowedDown)
    }
    if (s.skipIfReviewedToday && stats.reviewedToday) {
        return ReminderDecision.Skip(ReminderSkipReason.ReviewedToday)
    }

    val nowZoned = now.atZone(zone)
    if (isQuietHours(nowZoned.toLocalTime(), s.quietStart, s.quietEnd)) {
        return ReminderDecision.Skip(ReminderSkipReason.QuietHours)
    }

    val content = dailyContent(stats.deckWords, stats.due, s, stats.pickedWord)
    if (content is DailyContent.Skip) {
        return ReminderDecision.Skip(
            when (content.reason) {
                DailyContentSkipReason.NoneDue -> ReminderSkipReason.NoneDue
                DailyContentSkipReason.BelowMin -> ReminderSkipReason.BelowMin
            },
        )
    }

    if (history.sentToday < s.maxPerDay) {
        return ReminderDecision.Notify(content)
    }

    if (streakProtectionActive(nowZoned, s, stats, history, zone)) {
        return ReminderDecision.Notify(content)
    }

    return ReminderDecision.Skip(ReminderSkipReason.DailyCap)
}

private fun streakProtectionActive(
    nowZoned: ZonedDateTime,
    settings: ReminderSettings,
    stats: ReminderStats,
    history: ReminderHistory,
    zone: ZoneId,
): Boolean {
    if (!settings.streakProtection) return false
    if (stats.streak < 3 || stats.reviewedToday || stats.due <= 0) return false
    if (history.sentToday >= settings.maxPerDay + 1) return false

    val baseExtra = nowZoned.toLocalDate().atTime(20, 0)
    val lastPlusTwoHours = history.lastReminderAt
        ?.atZone(zone)
        ?.toLocalDateTime()
        ?.plusHours(2)
    val extraAt = if (lastPlusTwoHours != null && lastPlusTwoHours.isAfter(baseExtra)) {
        lastPlusTwoHours
    } else {
        baseExtra
    }
    return !nowZoned.toLocalDateTime().isBefore(extraAt)
}

enum class DueAlertSkipReason {
    Disabled,
    BelowMin,
    Gap,
    DailyCap,
    NearDailyReminder,
}

sealed interface DueAlertDecision {
    data class Notify(val count: Int, val at: ZonedDateTime) : DueAlertDecision
    data class Skip(val reason: DueAlertSkipReason) : DueAlertDecision
}

fun dueAlertDecision(
    now: Instant,
    newlyDue: Int,
    lastAlertAt: Instant?,
    alertsToday: Int,
    dailyReminderNextAt: Instant?,
    settings: ReminderSettings,
    zone: ZoneId = ZoneId.systemDefault(),
): DueAlertDecision {
    val s = settings.validated()
    if (!s.enabled || !s.dueAlerts) return DueAlertDecision.Skip(DueAlertSkipReason.Disabled)
    if (newlyDue < s.dueAlertMin) return DueAlertDecision.Skip(DueAlertSkipReason.BelowMin)
    if (lastAlertAt != null && Duration.between(lastAlertAt, now).toMinutes() < s.dueAlertGapHours * 60L) {
        return DueAlertDecision.Skip(DueAlertSkipReason.Gap)
    }
    if (alertsToday >= s.dueAlertMaxPerDay) {
        return DueAlertDecision.Skip(DueAlertSkipReason.DailyCap)
    }
    if (
        dailyReminderNextAt != null &&
        !dailyReminderNextAt.isBefore(now) &&
        !dailyReminderNextAt.isAfter(now.plus(Duration.ofHours(3)))
    ) {
        return DueAlertDecision.Skip(DueAlertSkipReason.NearDailyReminder)
    }

    val nowZoned = now.atZone(zone)
    val at = if (isQuietHours(nowZoned.toLocalTime(), s.quietStart, s.quietEnd)) {
        val resolved = resolveQuietHours(
            nowZoned.toLocalDate(),
            nowZoned.toLocalTime(),
            s.quietStart,
            s.quietEnd,
        )
        ZonedDateTime.of(resolved, zone)
    } else {
        nowZoned
    }
    return DueAlertDecision.Notify(newlyDue, at)
}

data class DueArrival(val at: Instant, val count: Int)

data class DueBatch(val firstAt: Instant, val lastAt: Instant, val count: Int)

fun batchDueArrivals(
    arrivals: List<DueArrival>,
    settings: ReminderSettings,
): List<DueBatch> {
    val windowMillis = settings.validated().dueAlertBatchMinutes * 60_000L
    val sorted = arrivals.filter { it.count > 0 }.sortedBy { it.at }
    val batches = mutableListOf<DueBatch>()
    for (arrival in sorted) {
        val current = batches.lastOrNull()
        if (
            current != null &&
            Duration.between(current.lastAt, arrival.at).toMillis() <= windowMillis
        ) {
            batches[batches.lastIndex] = current.copy(
                lastAt = maxOf(current.lastAt, arrival.at),
                count = current.count + arrival.count,
            )
        } else {
            batches += DueBatch(arrival.at, arrival.at, arrival.count)
        }
    }
    return batches
}

sealed interface DueAlertNotificationState {
    data class Update(val count: Int) : DueAlertNotificationState
    data object Cancel : DueAlertNotificationState
}

fun dueAlertNotificationState(dueNow: Int): DueAlertNotificationState =
    if (dueNow <= 0) {
        DueAlertNotificationState.Cancel
    } else {
        DueAlertNotificationState.Update(dueNow)
    }

data class ReminderDelivery(
    val plannedAt: Instant?,
    val postedAt: Instant?,
)

fun lateTip(
    history: List<ReminderDelivery>,
    dismissed: Boolean = false,
): Boolean {
    if (dismissed) return false
    val latenessMinutes = history.mapNotNull { delivery ->
        val planned = delivery.plannedAt ?: return@mapNotNull null
        val posted = delivery.postedAt ?: return@mapNotNull null
        Duration.between(planned, posted).toMillis() / 60_000.0
    }
    if (latenessMinutes.size < 5) return false
    val sorted = latenessMinutes.sorted()
    val middle = sorted.size / 2
    val median = if (sorted.size % 2 == 1) {
        sorted[middle]
    } else {
        (sorted[middle - 1] + sorted[middle]) / 2.0
    }
    return median >= 20.0
}
