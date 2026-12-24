package app.reelvocab.core.data.reminders

import app.reelvocab.core.data.db.ReminderHistoryEntity
import java.time.Instant

const val REMINDER_DECISION_HISTORY_LIMIT = 20

data class ReminderDiagnosticDecision(
    val atMs: Long,
    val kind: String,
    val outcome: String,
    val reason: String,
)

data class ReminderDiagnosticWork(
    val name: String,
    val state: String,
    val nextRunAtMs: Long? = null,
)

fun addReminderDecision(
    existing: List<ReminderDiagnosticDecision>,
    decision: ReminderDiagnosticDecision,
    limit: Int = REMINDER_DECISION_HISTORY_LIMIT,
): List<ReminderDiagnosticDecision> {
    if (limit <= 0) return emptyList()
    return (listOf(decision) + existing).take(limit)
}

fun encodeReminderDecisions(decisions: List<ReminderDiagnosticDecision>): String =
    decisions.joinToString("\n") { decision ->
        listOf(
            decision.atMs.toString(),
            cleanField(decision.kind),
            cleanField(decision.outcome),
            cleanField(decision.reason),
        ).joinToString("|")
    }

fun decodeReminderDecisions(raw: String?): List<ReminderDiagnosticDecision> {
    if (raw.isNullOrBlank()) return emptyList()
    return raw.lineSequence()
        .mapNotNull { line ->
            val parts = line.split('|', limit = 4)
            if (parts.size != 4) return@mapNotNull null
            val atMs = parts[0].toLongOrNull() ?: return@mapNotNull null
            ReminderDiagnosticDecision(
                atMs = atMs,
                kind = cleanField(parts[1]),
                outcome = cleanField(parts[2]),
                reason = cleanField(parts[3]),
            )
        }
        .take(REMINDER_DECISION_HISTORY_LIMIT)
        .toList()
}

private fun cleanField(value: String): String =
    value.replace('|', '/').replace('\n', ' ').take(80)

fun ReminderHistoryEntity.toReminderDelivery(): ReminderDelivery = ReminderDelivery(
    plannedAt = plannedAtMs.takeIf { it > 0L }?.let(Instant::ofEpochMilli),
    postedAt = postedAtMs.takeIf { it > 0L }?.let(Instant::ofEpochMilli),
)
