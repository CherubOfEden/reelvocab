package app.reelvocab.core.data.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ReminderLogicTest {

    private val lagos = ZoneId.of("Africa/Lagos")
    private val london = ZoneId.of("Europe/London")
    private val newYork = ZoneId.of("America/New_York")

    private fun localInstant(
        zone: ZoneId,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Instant = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone).toInstant()

    private fun zoned(
        zone: ZoneId,
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): ZonedDateTime = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, zone)

    @Test
    fun `formatTime formats 12-hour and 24-hour values`() {
        assertEquals("9:00 AM", formatTime(LocalTime.of(9, 0), is24h = false))
        assertEquals("09:00", formatTime(LocalTime.of(9, 0), is24h = true))
        assertEquals("12:30 AM", formatTime(LocalTime.of(0, 30), is24h = false))
        assertEquals("00:30", formatTime(LocalTime.of(0, 30), is24h = true))
        assertEquals("12:00 PM", formatTime(LocalTime.of(12, 0), is24h = false))
        assertEquals("12:00", formatTime(LocalTime.of(12, 0), is24h = true))
        assertEquals("11:59 PM", formatTime(LocalTime.of(23, 59), is24h = false))
        assertEquals("23:59", formatTime(LocalTime.of(23, 59), is24h = true))
    }

    @Test
    fun `daysSummary formats every day weekdays weekends and selected days`() {
        assertEquals("Every day", daysSummary(DayOfWeek.entries.toSet()))
        assertEquals(
            "Weekdays",
            daysSummary(
                setOf(
                    DayOfWeek.MONDAY,
                    DayOfWeek.TUESDAY,
                    DayOfWeek.WEDNESDAY,
                    DayOfWeek.THURSDAY,
                    DayOfWeek.FRIDAY,
                ),
            ),
        )
        assertEquals("Weekends", daysSummary(setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)))
        assertEquals(
            "Mon, Wed, Fri",
            daysSummary(setOf(DayOfWeek.FRIDAY, DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY)),
        )
    }

    @Test
    fun `quietHoursSummary formats start and end in selected clock`() {
        assertEquals(
            "10:00 PM to 6:00 AM",
            quietHoursSummary(LocalTime.of(22, 0), LocalTime.of(6, 0), is24h = false),
        )
        assertEquals(
            "22:00 to 06:00",
            quietHoursSummary(LocalTime.of(22, 0), LocalTime.of(6, 0), is24h = true),
        )
    }

    @Test
    fun `validator clamps values and normalizes times and days`() {
        val defaults = ReminderSettings().validated()
        assertFalse(defaults.enabled)
        assertEquals(ReminderTimeFormat.System, defaults.timeFormat)
        assertEquals(listOf(LocalTime.of(9, 0)), defaults.times)
        assertEquals(DayOfWeek.entries.toSet(), defaults.days)
        assertEquals(LocalTime.of(22, 0), defaults.quietStart)
        assertEquals(LocalTime.of(8, 0), defaults.quietEnd)
        assertEquals(1, defaults.minDue)
        assertEquals(2, defaults.maxPerDay)
        assertTrue(defaults.skipIfReviewedToday)
        assertTrue(defaults.streakProtection)
        assertTrue(defaults.adaptive)
        assertEquals(NothingDuePolicy.Quiet, defaults.whenNothingDue)
        assertTrue(defaults.dueAlerts)
        assertEquals(3, defaults.dueAlertMin)
        assertEquals(2, defaults.dueAlertMaxPerDay)
        assertEquals(3, defaults.dueAlertGapHours)
        assertEquals(30, defaults.dueAlertBatchMinutes)

        val clamped = ReminderSettings(
            minDue = 0,
            maxPerDay = 0,
            dueAlertMin = 99,
            dueAlertMaxPerDay = 99,
            dueAlertGapHours = 0,
            dueAlertBatchMinutes = 999,
        ).validated()
        assertEquals(1, clamped.minDue)
        assertEquals(1, clamped.maxPerDay)
        assertEquals(50, clamped.dueAlertMin)
        assertEquals(10, clamped.dueAlertMaxPerDay)
        assertEquals(1, clamped.dueAlertGapHours)
        assertEquals(120, clamped.dueAlertBatchMinutes)

        val fourTimes = ReminderSettings(
            times = listOf(
                LocalTime.of(6, 0),
                LocalTime.of(9, 0),
                LocalTime.of(12, 0),
                LocalTime.of(15, 0),
            ),
        ).validated().times
        assertEquals(listOf(LocalTime.of(6, 0), LocalTime.of(9, 0), LocalTime.of(12, 0)), fourTimes)

        val tooClose = ReminderSettings(
            times = listOf(LocalTime.of(9, 0), LocalTime.of(10, 0), LocalTime.of(12, 0)),
        ).validated().times
        assertEquals(listOf(LocalTime.of(9, 0), LocalTime.of(12, 0)), tooClose)

        val empty = ReminderSettings(times = emptyList(), days = emptySet()).validated()
        assertEquals(listOf(LocalTime.of(9, 0)), empty.times)
        assertEquals(DayOfWeek.entries.toSet(), empty.days)
    }

    @Test
    fun `nextReminderTime uses default 0900 and respects past times`() {
        val now = Instant.parse("2026-12-01T08:00:00Z")
        assertEquals(
            zoned(lagos, 2026, 12, 1, 9, 0),
            nextReminderTime(now, lagos, ReminderSettings(), 0),
        )

        val daytime = ReminderSettings(times = listOf(LocalTime.of(19, 0)))
        assertEquals(
            zoned(lagos, 2026, 12, 1, 19, 0),
            nextReminderTime(localInstant(lagos, 2026, 12, 1, 18, 0), lagos, daytime, 0),
        )
        assertEquals(
            zoned(lagos, 2026, 12, 2, 19, 0),
            nextReminderTime(localInstant(lagos, 2026, 12, 1, 19, 30), lagos, daytime, 0),
        )
    }

    @Test
    fun `nextReminderTime keeps a quiet-hours time today instead of moving to tomorrow`() {
        val settings = ReminderSettings(times = listOf(LocalTime.of(23, 0)))
        val result = nextReminderTime(
            localInstant(lagos, 2026, 12, 1, 10, 0),
            lagos,
            settings,
            0,
        )
        assertEquals(zoned(lagos, 2026, 12, 1, 23, 0), result)
    }

    @Test
    fun `nextReminderTime respects weekdays and maxPerDay`() {
        val weekdays = DayOfWeek.entries.filter {
            it != DayOfWeek.SATURDAY && it != DayOfWeek.SUNDAY
        }.toSet()
        val weekdaySettings = ReminderSettings(
            times = listOf(LocalTime.of(9, 0)),
            days = weekdays,
        )
        assertEquals(
            zoned(lagos, 2026, 12, 7, 9, 0),
            nextReminderTime(localInstant(lagos, 2026, 12, 5, 8, 0), lagos, weekdaySettings, 0),
        )

        val mondayLate = ReminderSettings(
            times = listOf(LocalTime.of(23, 0)),
            days = setOf(DayOfWeek.MONDAY),
        )
        assertEquals(
            zoned(lagos, 2026, 12, 7, 23, 0),
            nextReminderTime(localInstant(lagos, 2026, 12, 6, 10, 0), lagos, mondayLate, 0),
        )

        val capSettings = ReminderSettings(
            times = listOf(LocalTime.of(9, 0), LocalTime.of(15, 0)),
            maxPerDay = 2,
        )
        val now = localInstant(lagos, 2026, 12, 1, 10, 0)
        assertEquals(
            zoned(lagos, 2026, 12, 1, 15, 0),
            nextReminderTime(now, lagos, capSettings, 2),
        )
        assertEquals(
            zoned(lagos, 2026, 12, 1, 15, 0),
            nextReminderTime(now, lagos, capSettings, 1),
        )
    }

    @Test
    fun `quietHoursConflict detects times inside quiet hours and suggests a safe end`() {
        val settings = ReminderSettings(
            quietStart = LocalTime.of(22, 0),
            quietEnd = LocalTime.of(8, 0),
        )
        val late = quietHoursConflict(settings, LocalTime.of(23, 0))
        assertEquals(LocalTime.of(23, 0), late?.time)
        assertEquals(LocalTime.of(8, 0), late?.quietEnd)
        assertEquals(LocalTime.of(22, 59), late?.suggestedQuietEnd)

        val early = quietHoursConflict(settings, LocalTime.of(0, 30))
        assertEquals(LocalTime.of(0, 29), early?.suggestedQuietEnd)

        assertNull(quietHoursConflict(settings, LocalTime.of(8, 0)))
        assertNull(quietHoursConflict(settings, LocalTime.of(21, 59)))
        assertNull(quietHoursConflict(settings, LocalTime.of(12, 0)))

        val disabled = settings.copy(
            quietStart = LocalTime.of(22, 0),
            quietEnd = LocalTime.of(22, 0),
        )
        assertNull(quietHoursConflict(disabled, LocalTime.of(23, 0)))
    }

    @Test
    fun `quickReminderAt adds the requested minutes`() {
        val now = Instant.parse("2026-12-01T08:00:00Z")
        assertEquals(Instant.parse("2026-12-01T08:30:00Z"), quickReminderAt(now, 30))
        assertEquals(Instant.parse("2026-12-01T09:00:00Z"), quickReminderAt(now, 60))
        assertEquals(Instant.parse("2026-12-01T11:00:00Z"), quickReminderAt(now, 180))
        assertEquals(Instant.parse("2026-12-01T08:01:00Z"), quickReminderAt(now, 0))
    }

    @Test
    fun `explainNextReminder reports scheduled and skip reasons`() {
        val now = localInstant(lagos, 2026, 12, 1, 8, 0)
        val settings = ReminderSettings(enabled = true, minDue = 5)
        val stats = ReminderStats(10, 5, false, 0)

        val scheduled = explainNextReminder(now, lagos, settings, stats)
        assertEquals(
            NextReminderExplanation.Scheduled(zoned(lagos, 2026, 12, 1, 9, 0)),
            scheduled,
        )
        assertEquals(
            NextReminderExplanation.Disabled,
            explainNextReminder(now, lagos, settings.copy(enabled = false), stats),
        )
        assertEquals(
            NextReminderExplanation.ReviewedToday(zoned(lagos, 2026, 12, 1, 9, 0)),
            explainNextReminder(now, lagos, settings, stats.copy(reviewedToday = true)),
        )
        assertEquals(
            NextReminderExplanation.BelowMinDue(zoned(lagos, 2026, 12, 1, 9, 0), 2, 5),
            explainNextReminder(now, lagos, settings, stats.copy(due = 2)),
        )
        assertEquals(
            NextReminderExplanation.SlowedDown(null),
            explainNextReminder(
                now,
                lagos,
                settings,
                stats,
                ReminderHistory(adaptiveState = AdaptiveState(consecutiveIgnored = 10)),
            ),
        )
        val quietSettings = settings.copy(
            times = listOf(LocalTime.of(23, 0)),
            quietStart = LocalTime.of(22, 0),
            quietEnd = LocalTime.of(8, 0),
        )
        assertEquals(
            NextReminderExplanation.QuietHours(zoned(lagos, 2026, 12, 1, 23, 0)),
            explainNextReminder(now, lagos, quietSettings, stats),
        )
    }

    @Test
    fun `nextReminderTime resolves daylight-saving gaps forward and overlaps earlier`() {
        val noQuiet = ReminderSettings(
            times = listOf(LocalTime.of(1, 30)),
            quietStart = LocalTime.MIDNIGHT,
            quietEnd = LocalTime.MIDNIGHT,
        )

        val spring = nextReminderTime(
            Instant.parse("2027-03-27T12:00:00Z"),
            london,
            noQuiet,
            0,
        )
        assertEquals(zoned(london, 2027, 3, 28, 2, 30), spring)
        assertEquals(ZoneOffset.ofHours(1), spring?.offset)

        val fall = nextReminderTime(
            Instant.parse("2026-10-31T12:00:00Z"),
            newYork,
            noQuiet,
            0,
        )
        assertEquals(zoned(newYork, 2026, 11, 1, 1, 30), fall)
        assertEquals(ZoneOffset.ofHours(-4), fall?.offset)
    }

    @Test
    fun `adaptive backoff changes the next allowed day and resets`() {
        val settings = ReminderSettings(times = listOf(LocalTime.of(9, 0)))
        val now = localInstant(lagos, 2026, 12, 1, 8, 0)

        assertEquals(
            zoned(lagos, 2026, 12, 1, 9, 0),
            nextReminderTime(now, lagos, settings, 0, AdaptiveState(consecutiveIgnored = 2)),
        )
        assertEquals(
            zoned(lagos, 2026, 12, 3, 9, 0),
            nextReminderTime(now, lagos, settings, 0, AdaptiveState(consecutiveIgnored = 3)),
        )
        assertEquals(
            zoned(lagos, 2026, 12, 5, 9, 0),
            nextReminderTime(now, lagos, settings, 0, AdaptiveState(consecutiveIgnored = 6)),
        )
        assertNull(nextReminderTime(now, lagos, settings, 0, AdaptiveState(consecutiveIgnored = 10)))
        assertEquals(
            zoned(lagos, 2026, 12, 1, 9, 0),
            nextReminderTime(
                now,
                lagos,
                settings,
                0,
                AdaptiveState(consecutiveIgnored = 10).reset(),
            ),
        )
        assertEquals(
            zoned(lagos, 2026, 12, 1, 9, 0),
            nextReminderTime(
                now,
                lagos,
                settings.copy(adaptive = false),
                0,
                AdaptiveState(consecutiveIgnored = 10),
            ),
        )

        assertEquals(AdaptiveState(), AdaptiveState(consecutiveIgnored = 5).onOpened())
        assertEquals(AdaptiveState(), AdaptiveState(consecutiveIgnored = 5).onReviewFinished())
        assertEquals(
            AdaptiveState(),
            AdaptiveState(consecutiveIgnored = 5).recordOutcome(openedWithin12Hours = true),
        )
        val ignored = AdaptiveState(consecutiveIgnored = 2, ignoredSuggestions = 2)
            .recordOutcome(openedWithin12Hours = false, wasSuggestion = true)
        assertEquals(3, ignored.consecutiveIgnored)
        assertEquals(3, ignored.ignoredSuggestions)
    }

    @Test
    fun `dailyContent covers empty deck, due summary, suggestion and skips`() {
        val quiet = ReminderSettings(minDue = 5)
        val suggest = ReminderSettings(minDue = 5, whenNothingDue = NothingDuePolicy.SuggestWord)

        assertEquals(DailyContent.SuggestWord("grit"), dailyContent(0, 0, quiet, "grit"))
        assertEquals(DailyContent.SuggestWord("grit"), dailyContent(0, 50, quiet, "grit"))
        assertEquals(DailyContent.DueSummary(5), dailyContent(10, 5, quiet, "grit"))
        assertEquals(
            DailyContent.Skip(DailyContentSkipReason.NoneDue),
            dailyContent(10, 0, quiet, "grit"),
        )
        assertEquals(
            DailyContent.Skip(DailyContentSkipReason.BelowMin),
            dailyContent(10, 3, quiet, "grit"),
        )
        assertEquals(DailyContent.SuggestWord("grit"), dailyContent(10, 0, suggest, "grit"))
        assertEquals(DailyContent.SuggestWord("grit"), dailyContent(10, 3, suggest, "grit"))
        assertEquals(DailyContent.DueSummary(5), dailyContent(10, 5, suggest, "grit"))
    }

    @Test
    fun `decide returns notify or every skip reason`() {
        val now = localInstant(lagos, 2026, 12, 1, 10, 0)
        val stats = ReminderStats(10, 5, false, 0, "grit")
        val enabled = ReminderSettings(enabled = true, minDue = 5)

        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.Disabled),
            decide(now, stats, ReminderSettings(enabled = false), ReminderHistory(), lagos),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.NoneDue),
            decide(now, stats.copy(due = 0), enabled, ReminderHistory(), lagos),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.BelowMin),
            decide(now, stats.copy(due = 4), enabled, ReminderHistory(), lagos),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.ReviewedToday),
            decide(now, stats.copy(reviewedToday = true), enabled, ReminderHistory(), lagos),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.QuietHours),
            decide(
                localInstant(lagos, 2026, 12, 1, 23, 0),
                stats,
                enabled,
                ReminderHistory(),
                lagos,
            ),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.DailyCap),
            decide(now, stats, enabled, ReminderHistory(sentToday = 2), lagos),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.SlowedDown),
            decide(
                now,
                stats,
                enabled,
                ReminderHistory(adaptiveState = AdaptiveState(consecutiveIgnored = 10)),
                lagos,
            ),
        )
        assertEquals(
            ReminderDecision.Notify(DailyContent.DueSummary(5)),
            decide(now, stats, enabled, ReminderHistory(), lagos),
        )
        assertEquals(
            ReminderDecision.Notify(DailyContent.SuggestWord("grit")),
            decide(now, stats.copy(deckWords = 0, due = 0), enabled, ReminderHistory(), lagos),
        )
        assertEquals(
            ReminderDecision.Notify(DailyContent.DueSummary(5)),
            decide(
                now,
                stats.copy(reviewedToday = true),
                enabled.copy(skipIfReviewedToday = false),
                ReminderHistory(),
                lagos,
            ),
        )
    }

    @Test
    fun `empty deck suggestions stop after seven ignored ones`() {
        var state = AdaptiveState()
        repeat(6) { state = state.recordIgnored(wasSuggestion = true) }
        assertFalse(state.suggestionsStopped)

        val now = localInstant(lagos, 2026, 12, 1, 10, 0)
        val stats = ReminderStats(0, 0, false, 0, "grit")
        val enabled = ReminderSettings(enabled = true)
        assertEquals(
            ReminderDecision.Notify(DailyContent.SuggestWord("grit")),
            decide(now, stats, enabled, ReminderHistory(adaptiveState = state), lagos),
        )

        state = state.recordIgnored(wasSuggestion = true)
        assertTrue(state.suggestionsStopped)
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.SlowedDown),
            decide(now, stats, enabled, ReminderHistory(adaptiveState = state), lagos),
        )
    }

    @Test
    fun `streak protection allows only one extra notification`() {
        val enabled = ReminderSettings(enabled = true)
        val stats = ReminderStats(10, 5, false, 5, "grit")
        val history = ReminderHistory(
            sentToday = 2,
            lastReminderAt = localInstant(lagos, 2026, 12, 1, 15, 0),
        )

        assertEquals(
            ReminderDecision.Notify(DailyContent.DueSummary(5)),
            decide(localInstant(lagos, 2026, 12, 1, 20, 0), stats, enabled, history, lagos),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.DailyCap),
            decide(localInstant(lagos, 2026, 12, 1, 19, 59), stats, enabled, history, lagos),
        )

        val lateHistory = ReminderHistory(
            sentToday = 2,
            lastReminderAt = localInstant(lagos, 2026, 12, 1, 19, 30),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.DailyCap),
            decide(localInstant(lagos, 2026, 12, 1, 20, 0), stats, enabled, lateHistory, lagos),
        )
        assertEquals(
            ReminderDecision.Notify(DailyContent.DueSummary(5)),
            decide(localInstant(lagos, 2026, 12, 1, 21, 30), stats, enabled, lateHistory, lagos),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.DailyCap),
            decide(
                localInstant(lagos, 2026, 12, 1, 20, 0),
                stats,
                enabled,
                history.copy(sentToday = 3),
                lagos,
            ),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.DailyCap),
            decide(
                localInstant(lagos, 2026, 12, 1, 20, 0),
                stats,
                enabled.copy(streakProtection = false),
                history,
                lagos,
            ),
        )
        assertEquals(
            ReminderDecision.Skip(ReminderSkipReason.QuietHours),
            decide(localInstant(lagos, 2026, 12, 1, 22, 30), stats, enabled, history, lagos),
        )
    }

    @Test
    fun `dueAlertDecision enforces minimum, gap, cap and daily reminder proximity`() {
        val now = localInstant(lagos, 2026, 12, 1, 10, 0)
        val settings = ReminderSettings(enabled = true)
        val atNow = zoned(lagos, 2026, 12, 1, 10, 0)

        assertEquals(
            DueAlertDecision.Notify(50, atNow),
            dueAlertDecision(now, 50, null, 0, null, settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Skip(DueAlertSkipReason.BelowMin),
            dueAlertDecision(now, 2, null, 0, null, settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Skip(DueAlertSkipReason.Gap),
            dueAlertDecision(now, 50, now.minusSeconds(2 * 3600), 0, null, settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Notify(50, atNow),
            dueAlertDecision(now, 50, now.minusSeconds(3 * 3600), 0, null, settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Skip(DueAlertSkipReason.DailyCap),
            dueAlertDecision(now, 50, null, 2, null, settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Skip(DueAlertSkipReason.NearDailyReminder),
            dueAlertDecision(now, 50, null, 0, now.plusSeconds(90 * 60), settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Skip(DueAlertSkipReason.NearDailyReminder),
            dueAlertDecision(now, 50, null, 0, now, settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Notify(50, atNow),
            dueAlertDecision(now, 50, null, 0, now.plusSeconds(4 * 3600), settings, lagos),
        )
        assertEquals(
            DueAlertDecision.Skip(DueAlertSkipReason.Disabled),
            dueAlertDecision(now, 50, null, 0, null, ReminderSettings(enabled = false), lagos),
        )
        assertEquals(
            DueAlertDecision.Skip(DueAlertSkipReason.Disabled),
            dueAlertDecision(now, 50, null, 0, null, settings.copy(dueAlerts = false), lagos),
        )
    }

    @Test
    fun `dueAlertDecision moves a quiet-hours instant to quietEnd`() {
        val settings = ReminderSettings(enabled = true)
        val quietNow = localInstant(lagos, 2026, 12, 1, 23, 0)
        assertEquals(
            DueAlertDecision.Notify(50, zoned(lagos, 2026, 12, 2, 8, 0)),
            dueAlertDecision(quietNow, 50, null, 0, null, settings, lagos),
        )
    }

    @Test
    fun `due arrivals within the batch window join one alert`() {
        val start = localInstant(lagos, 2026, 12, 1, 10, 0)
        val settings = ReminderSettings(enabled = true)
        val batches = batchDueArrivals(
            listOf(
                DueArrival(start, 50),
                DueArrival(start.plusSeconds(10 * 60), 1),
                DueArrival(start.plusSeconds(20 * 60), 1),
                DueArrival(start.plusSeconds(60 * 60), 3),
            ),
            settings,
        )

        assertEquals(2, batches.size)
        assertEquals(
            DueBatch(start, start.plusSeconds(20 * 60), 52),
            batches[0],
        )
        assertEquals(
            DueBatch(start.plusSeconds(60 * 60), start.plusSeconds(60 * 60), 3),
            batches[1],
        )
    }

    @Test
    fun `due alert notification state updates and cancels at zero`() {
        assertEquals(DueAlertNotificationState.Update(50), dueAlertNotificationState(50))
        assertEquals(DueAlertNotificationState.Update(49), dueAlertNotificationState(49))
        assertEquals(DueAlertNotificationState.Cancel, dueAlertNotificationState(0))
        assertEquals(DueAlertNotificationState.Cancel, dueAlertNotificationState(-1))
    }

    @Test
    fun `lateTip requires five deliveries, median lateness and no dismissal`() {
        val base = Instant.parse("2026-12-01T10:00:00Z")
        fun deliveries(vararg minutes: Long): List<ReminderDelivery> = minutes.map { minutesLate ->
            ReminderDelivery(base, base.plusSeconds(minutesLate * 60L))
        }

        assertFalse(lateTip(deliveries(10, 10, 10, 10, 10)))
        assertTrue(lateTip(deliveries(20, 20, 20, 20, 20)))
        assertTrue(lateTip(deliveries(10, 20, 20, 20, 30)))
        assertTrue(lateTip(deliveries(35, 35, 35, 35, 35)))
        assertFalse(lateTip(deliveries(10, 10, 10, 10)))
        assertFalse(lateTip(deliveries(35, 35, 35, 35, 35), dismissed = true))
        assertFalse(
            lateTip(
                listOf(
                    ReminderDelivery(null, base),
                    ReminderDelivery(base, null),
                    ReminderDelivery(base, base.plusSeconds(60)),
                    ReminderDelivery(base, base.plusSeconds(60)),
                    ReminderDelivery(base, base.plusSeconds(60)),
                ),
            ),
        )
    }
}
