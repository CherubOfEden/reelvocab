package app.reelvocab.core.data.reminders

import app.reelvocab.core.data.db.ReminderHistoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderScheduleLogicTest {

    private val lagos = ZoneId.of("Africa/Lagos")

    private fun localInstant(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
    ): Instant = ZonedDateTime.of(year, month, day, hour, minute, 0, 0, lagos).toInstant()

    @Test
    fun `arm plan computes daily and due alert delays with batch window`() {
        val now = localInstant(2026, 12, 1, 8, 0)
        val nextDueAtMs = now.plusSeconds(2 * 3600).toEpochMilli()
        val plan = reminderArmPlan(
            now = now,
            zone = lagos,
            settings = ReminderSettings(enabled = true),
            todaysCount = 0,
            nextDueAtMs = nextDueAtMs,
        )

        assertEquals(
            ReminderWorkSpec(
                name = REMINDER_WORK_NAME,
                delayMs = 60 * 60 * 1000L,
                plannedAtMs = localInstant(2026, 12, 1, 9, 0).toEpochMilli(),
            ),
            plan.daily,
        )
        assertEquals(
            ReminderWorkSpec(
                name = DUE_ALERT_WORK_NAME,
                delayMs = (2 * 60 + 30) * 60 * 1000L,
                plannedAtMs = nextDueAtMs + 30 * 60 * 1000L,
            ),
            plan.due,
        )
    }

    @Test
    fun `disabled reminders and disabled due alerts produce no work`() {
        val now = localInstant(2026, 12, 1, 8, 0)
        val disabled = reminderArmPlan(
            now = now,
            zone = lagos,
            settings = ReminderSettings(enabled = false),
            todaysCount = 0,
            nextDueAtMs = now.plusSeconds(3600).toEpochMilli(),
        )
        assertNull(disabled.daily)
        assertNull(disabled.due)

        val noDueAlerts = reminderArmPlan(
            now = now,
            zone = lagos,
            settings = ReminderSettings(enabled = true, dueAlerts = false),
            todaysCount = 0,
            nextDueAtMs = now.plusSeconds(3600).toEpochMilli(),
        )
        assertEquals(REMINDER_WORK_NAME, noDueAlerts.daily?.name)
        assertNull(noDueAlerts.due)
    }

    @Test
    fun `scheduling twice leaves exactly one pending alarm per unique name`() {
        val now = localInstant(2026, 12, 1, 8, 0)
        val plan = reminderArmPlan(
            now = now,
            zone = lagos,
            settings = ReminderSettings(enabled = true),
            todaysCount = 0,
            nextDueAtMs = now.plusSeconds(2 * 3600).toEpochMilli(),
        )

        val first = applyReminderArmPlan(emptyMap(), plan)
        val second = applyReminderArmPlan(first, plan)

        assertEquals(2, second.size)
        assertEquals(1, second.values.count { it.name == REMINDER_WORK_NAME })
        assertEquals(1, second.values.count { it.name == DUE_ALERT_WORK_NAME })
        assertEquals(plan.daily, second[REMINDER_WORK_NAME])
        assertEquals(plan.due, second[DUE_ALERT_WORK_NAME])
    }

    @Test
    fun `scheduling twice with only a daily alarm leaves one pending alarm`() {
        val now = localInstant(2026, 12, 1, 8, 0)
        val plan = reminderArmPlan(
            now = now,
            zone = lagos,
            settings = ReminderSettings(enabled = true, dueAlerts = false),
            todaysCount = 0,
        )

        val first = applyReminderArmPlan(emptyMap(), plan)
        val second = applyReminderArmPlan(first, plan)

        assertEquals(1, second.size)
        assertEquals(REMINDER_WORK_NAME, second.keys.single())
    }

    @Test
    fun `runtime state counts today rows and derives adaptive state`() {
        val now = localInstant(2026, 12, 1, 10, 0)
        val rows = listOf(
            ReminderHistoryEntity(
                type = ReminderHistoryType.DAILY,
                plannedAtMs = localInstant(2026, 12, 1, 7, 0).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 7, 0).toEpochMilli(),
            ),
            ReminderHistoryEntity(
                type = ReminderHistoryType.SUGGESTION,
                plannedAtMs = localInstant(2026, 12, 1, 8, 0).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 8, 0).toEpochMilli(),
                wasSuggestion = true,
            ),
            ReminderHistoryEntity(
                type = ReminderHistoryType.DUE,
                plannedAtMs = localInstant(2026, 12, 1, 9, 0).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 9, 0).toEpochMilli(),
                count = 5,
            ),
        )

        val state = reminderRuntimeState(now, lagos, rows)

        assertEquals(2, state.todaysCount)
        assertEquals(localInstant(2026, 12, 1, 8, 0), state.lastReminderAt)
        assertEquals(1, state.alertsToday)
        assertEquals(localInstant(2026, 12, 1, 9, 0), state.lastAlertAt)
        assertEquals(AdaptiveState(consecutiveIgnored = 2, ignoredSuggestions = 1), state.adaptiveState)
    }

    @Test
    fun `runtime state resets adaptive ignores after an opened reminder within twelve hours`() {
        val now = localInstant(2026, 12, 1, 10, 0)
        val rows = listOf(
            ReminderHistoryEntity(
                type = ReminderHistoryType.DAILY,
                plannedAtMs = localInstant(2026, 12, 1, 7, 0).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 7, 0).toEpochMilli(),
            ),
            ReminderHistoryEntity(
                type = ReminderHistoryType.SUGGESTION,
                plannedAtMs = localInstant(2026, 12, 1, 8, 0).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 8, 0).toEpochMilli(),
                openedAtMs = localInstant(2026, 12, 1, 8, 30).toEpochMilli(),
                wasSuggestion = true,
            ),
        )

        val state = reminderRuntimeState(now, lagos, rows)

        assertEquals(0, state.adaptiveState.consecutiveIgnored)
        assertEquals(0, state.adaptiveState.ignoredSuggestions)
    }

    @Test
    fun `runtime state counts a dismissed suggestion as ignored`() {
        val now = localInstant(2026, 12, 1, 10, 0)
        val rows = listOf(
            ReminderHistoryEntity(
                type = ReminderHistoryType.SUGGESTION,
                plannedAtMs = localInstant(2026, 12, 1, 8, 0).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 8, 0).toEpochMilli(),
                dismissedAtMs = localInstant(2026, 12, 1, 8, 5).toEpochMilli(),
                wasSuggestion = true,
            ),
        )

        val state = reminderRuntimeState(now, lagos, rows)

        assertEquals(AdaptiveState(consecutiveIgnored = 1, ignoredSuggestions = 1), state.adaptiveState)
    }

    @Test
    fun `runtime state keeps previous study day rows before four in the morning`() {
        val now = localInstant(2026, 12, 2, 3, 0)
        val rows = listOf(
            ReminderHistoryEntity(
                type = ReminderHistoryType.DAILY,
                plannedAtMs = localInstant(2026, 12, 1, 9, 0).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 9, 0).toEpochMilli(),
            ),
        )

        val state = reminderRuntimeState(now, lagos, rows)

        assertEquals(1, state.todaysCount)
        assertTrue(state.adaptiveState.consecutiveIgnored == 1)
    }

    @Test
    fun `runtime state ignores dismissed test notification rows`() {
        val now = localInstant(2026, 12, 1, 10, 0)
        val rows = (0 until 5).map { index ->
            ReminderHistoryEntity(
                type = ReminderHistoryType.TEST,
                plannedAtMs = localInstant(2026, 12, 1, 8, index).toEpochMilli(),
                postedAtMs = localInstant(2026, 12, 1, 8, index).toEpochMilli(),
                dismissedAtMs = localInstant(2026, 12, 1, 8, index + 1).toEpochMilli(),
                wasSuggestion = index % 2 == 0,
                count = if (index % 2 == 0) 0 else 3,
            )
        }

        val state = reminderRuntimeState(now, lagos, rows)

        assertEquals(0, state.todaysCount)
        assertEquals(0, state.alertsToday)
        assertNull(state.lastReminderAt)
        assertNull(state.lastAlertAt)
        assertEquals(AdaptiveState(), state.adaptiveState)
    }
}
