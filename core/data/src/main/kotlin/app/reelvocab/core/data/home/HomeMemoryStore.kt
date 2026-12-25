package app.reelvocab.core.data.home

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

private val Context.homeMemoryDataStore by preferencesDataStore(
    name = "home_memory",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

data class HomeDayMemory(
    val studyDay: LocalDate,
    val cinemaCycleUsed: Int = 0,
    val cinemaShownIds: List<String> = emptyList(),
    val wordOfDayId: String? = null,
    val goalCelebratedFor: LocalDate? = null,
) {
    fun cinemaState(): CinemaDayState? =
        if (cinemaShownIds.isEmpty()) null
        else CinemaDayState(studyDay = studyDay, cycleUsed = cinemaCycleUsed, shownIds = cinemaShownIds)
}

@Singleton
class HomeMemoryStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    suspend fun read(studyDay: LocalDate): HomeDayMemory {
        val prefs = try {
            context.homeMemoryDataStore.data.first()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return HomeDayMemory(studyDay = studyDay)
        }
        val celebratedFor = prefs[KEY_GOAL_CELEBRATED_FOR]?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        val savedDay = prefs[KEY_STUDY_DAY]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        if (savedDay != studyDay) {
            return HomeDayMemory(studyDay = studyDay, goalCelebratedFor = celebratedFor)
        }
        return HomeDayMemory(
            studyDay = studyDay,
            cinemaCycleUsed = prefs[KEY_CINEMA_CYCLE_USED] ?: 0,
            cinemaShownIds = decodeIds(prefs[KEY_CINEMA_SHOWN_IDS].orEmpty()),
            wordOfDayId = prefs[KEY_WORD_OF_DAY_ID],
            goalCelebratedFor = celebratedFor,
        )
    }

    suspend fun saveCinema(state: CinemaDayState) {
        updateForDay(state.studyDay) { prefs ->
            prefs[KEY_CINEMA_CYCLE_USED] = state.cycleUsed
            prefs[KEY_CINEMA_SHOWN_IDS] = encodeIds(state.shownIds)
        }
    }

    suspend fun saveWordOfDay(studyDay: LocalDate, wordId: String) {
        updateForDay(studyDay) { prefs ->
            prefs[KEY_WORD_OF_DAY_ID] = wordId
        }
    }

    suspend fun markGoalCelebrated(studyDay: LocalDate) {
        updateForDay(studyDay) { prefs ->
            prefs[KEY_GOAL_CELEBRATED_FOR] = studyDay.toString()
        }
    }

    private suspend fun updateForDay(
        studyDay: LocalDate,
        update: (MutablePreferences) -> Unit,
    ) {
        try {
            context.homeMemoryDataStore.edit { prefs ->
                val storedDay = prefs[KEY_STUDY_DAY]?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (storedDay != studyDay) {
                    prefs.remove(KEY_CINEMA_CYCLE_USED)
                    prefs.remove(KEY_CINEMA_SHOWN_IDS)
                    prefs.remove(KEY_WORD_OF_DAY_ID)
                    prefs.remove(KEY_GOAL_CELEBRATED_FOR)
                    prefs[KEY_STUDY_DAY] = studyDay.toString()
                }
                update(prefs)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

    private fun encodeIds(ids: List<String>): String = ids.joinToString("\n")

    private fun decodeIds(value: String): List<String> =
        if (value.isEmpty()) emptyList() else value.split('\n').filter { it.isNotEmpty() }

    private companion object {
        val KEY_STUDY_DAY = stringPreferencesKey("study_day")
        val KEY_CINEMA_CYCLE_USED = intPreferencesKey("cinema_cycle_used")
        val KEY_CINEMA_SHOWN_IDS = stringPreferencesKey("cinema_shown_ids")
        val KEY_WORD_OF_DAY_ID = stringPreferencesKey("word_of_day_id")
        val KEY_GOAL_CELEBRATED_FOR = stringPreferencesKey("goal_celebrated_for")
    }
}
