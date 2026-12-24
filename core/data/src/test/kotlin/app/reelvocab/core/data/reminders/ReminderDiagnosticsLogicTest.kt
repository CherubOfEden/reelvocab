package app.reelvocab.core.data.reminders

import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderDiagnosticsLogicTest {

    @Test
    fun `decision history keeps the newest twenty entries`() {
        var history = emptyList<ReminderDiagnosticDecision>()
        repeat(25) { index ->
            history = addReminderDecision(
                history,
                ReminderDiagnosticDecision(
                    atMs = index.toLong(),
                    kind = "Daily",
                    outcome = "Skip",
                    reason = "Reason$index",
                ),
            )
        }

        assertEquals(REMINDER_DECISION_HISTORY_LIMIT, history.size)
        assertEquals(24L, history.first().atMs)
        assertEquals(5L, history.last().atMs)
    }

    @Test
    fun `decisions round trip through encoded storage`() {
        val decisions = listOf(
            ReminderDiagnosticDecision(1000L, "Daily", "Notify", "Summary"),
            ReminderDiagnosticDecision(2000L, "Due", "Skip", "QuietHours"),
        )

        val encoded = encodeReminderDecisions(decisions)

        assertEquals(decisions, decodeReminderDecisions(encoded))
    }

    @Test
    fun `encoded decisions drop delimiters and malformed rows`() {
        val encoded = "10|Daily|Skip|Gap|extra\nbad\n20|Due|Notify|Posted"
        val decoded = decodeReminderDecisions(encoded)

        assertEquals(2, decoded.size)
        assertEquals("Gap/extra", decoded[0].reason)
        assertEquals("Posted", decoded[1].reason)
        assertEquals(emptyList<ReminderDiagnosticDecision>(), decodeReminderDecisions(""))
    }

    @Test
    fun `history row maps planned and posted times for lateness`() {
        val base = 1_800_000_000_000L
        val row = app.reelvocab.core.data.db.ReminderHistoryEntity(
            type = ReminderHistoryType.DAILY,
            plannedAtMs = base,
            postedAtMs = base + 25 * 60_000L,
        )

        val delivery = row.toReminderDelivery()

        assertEquals(base, delivery.plannedAt?.toEpochMilli())
        assertEquals(base + 25 * 60_000L, delivery.postedAt?.toEpochMilli())
    }
}
