package app.reelvocab.reminders

import android.content.Context
import app.reelvocab.core.data.reminders.ReminderDiagnosticDecision
import app.reelvocab.core.data.reminders.addReminderDecision
import app.reelvocab.core.data.reminders.decodeReminderDecisions
import app.reelvocab.core.data.reminders.encodeReminderDecisions
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

object ReminderDiagnosticKind {
    const val DAILY = "Daily"
    const val DUE = "Due"
    const val SNOOZE = "Snooze"
    const val TEST_DAILY = "Test daily"
    const val TEST_DUE = "Test due"
    const val ARM = "Arm"
    const val GUARDIAN = "Guardian"
    const val TRACKING = "Tracking"
}

object ReminderDiagnosticOutcome {
    const val NOTIFY = "Notify"
    const val SKIP = "Skip"
    const val SCHEDULED = "Scheduled"
    const val OPENED = "Opened"
    const val DISMISSED = "Dismissed"
}

@Singleton
class ReminderDiagnosticsStore @Inject constructor(
    @ApplicationContext context: Context,
    private val clock: Clock,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun record(kind: String, outcome: String, reason: String) {
        val updated = addReminderDecision(
            existing = recentLocked(),
            decision = ReminderDiagnosticDecision(
                atMs = clock.millis(),
                kind = kind,
                outcome = outcome,
                reason = reason,
            ),
        )
        prefs.edit().putString(KEY_DECISIONS, encodeReminderDecisions(updated)).apply()
    }

    @Synchronized
    fun recent(): List<ReminderDiagnosticDecision> = recentLocked()

    private fun recentLocked(): List<ReminderDiagnosticDecision> =
        decodeReminderDecisions(prefs.getString(KEY_DECISIONS, null))

    private companion object {
        const val PREFS = "reminder_diagnostics"
        const val KEY_DECISIONS = "decisions_v1"
    }
}
