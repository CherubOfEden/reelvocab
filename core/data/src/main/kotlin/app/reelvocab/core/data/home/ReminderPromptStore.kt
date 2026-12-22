package app.reelvocab.core.data.home

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

const val REMINDER_PROMPT_COOLDOWN_MS = 7L * 24L * 60L * 60L * 1000L
const val REMINDER_PROMPT_MAX_DISMISSALS = 3

data class ReminderPromptState(
    val dismissedAtMs: Long? = null,
    val dismissCount: Int = 0,
) {
    val dismissedForGood: Boolean
        get() = dismissCount >= REMINDER_PROMPT_MAX_DISMISSALS

    fun hiddenAt(nowMs: Long): Boolean =
        dismissedForGood ||
            (dismissedAtMs != null && nowMs < dismissedAtMs + REMINDER_PROMPT_COOLDOWN_MS)

    fun dismiss(nowMs: Long): ReminderPromptState =
        copy(
            dismissedAtMs = nowMs,
            dismissCount = (dismissCount + 1).coerceAtMost(REMINDER_PROMPT_MAX_DISMISSALS),
        )
}

private val Context.reminderPromptDataStore by preferencesDataStore(
    name = "reminder_prompt",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

private val KEY_DISMISSED_AT = longPreferencesKey("dismissed_at_ms")
private val KEY_DISMISS_COUNT = intPreferencesKey("dismiss_count")

@Singleton
class ReminderPromptStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val state: Flow<ReminderPromptState> = context.reminderPromptDataStore.data
        .catch { error ->
            if (error is CancellationException) throw error
            emit(emptyPreferences())
        }
        .map { it.toPromptState() }

    suspend fun dismiss(nowMs: Long) {
        try {
            context.reminderPromptDataStore.edit { prefs ->
                val next = prefs.toPromptState().dismiss(nowMs)
                prefs[KEY_DISMISSED_AT] = next.dismissedAtMs ?: 0L
                prefs[KEY_DISMISS_COUNT] = next.dismissCount
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

}

private fun Preferences.toPromptState(): ReminderPromptState = ReminderPromptState(
    dismissedAtMs = this[KEY_DISMISSED_AT],
    dismissCount = (this[KEY_DISMISS_COUNT] ?: 0)
        .coerceIn(0, REMINDER_PROMPT_MAX_DISMISSALS),
)
