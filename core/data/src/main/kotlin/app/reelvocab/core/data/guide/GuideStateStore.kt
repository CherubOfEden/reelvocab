package app.reelvocab.core.data.guide

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.guideStateDataStore by preferencesDataStore(
    name = "guide_state",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class GuideStateStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val state: Flow<GuideState> = context.guideStateDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            GuideState.fromPersisted(
                step = prefs[KEY_STEP],
                completed = prefs[KEY_COMPLETED] ?: false,
                skipped = prefs[KEY_SKIPPED] ?: false,
            )
        }

    suspend fun read(): GuideState = state.first()

    suspend fun save(state: GuideState) {
        try {
            context.guideStateDataStore.edit { prefs ->
                prefs[KEY_STEP] = state.currentStep.name
                prefs[KEY_COMPLETED] = state.completed
                prefs[KEY_SKIPPED] = state.skipped
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

    suspend fun replay() {
        save(GuideState())
    }

    private companion object {
        val KEY_STEP = stringPreferencesKey("step")
        val KEY_COMPLETED = booleanPreferencesKey("completed")
        val KEY_SKIPPED = booleanPreferencesKey("skipped")
    }
}
