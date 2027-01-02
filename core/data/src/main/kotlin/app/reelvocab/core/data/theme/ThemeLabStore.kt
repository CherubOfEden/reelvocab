package app.reelvocab.core.data.theme

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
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

private val Context.themeLabDataStore by preferencesDataStore(
    name = "theme_lab",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class ThemeLabStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val comboId: Flow<String?> = context.themeLabDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs -> prefs[KEY_COMBO] }

    suspend fun read(): String? = comboId.first()

    suspend fun setComboId(id: String?) {
        try {
            context.themeLabDataStore.edit { prefs ->
                if (id == null) prefs.remove(KEY_COMBO) else prefs[KEY_COMBO] = id
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

    suspend fun clear() = setComboId(null)

    private companion object {
        val KEY_COMBO = stringPreferencesKey("combo_id")
    }
}
