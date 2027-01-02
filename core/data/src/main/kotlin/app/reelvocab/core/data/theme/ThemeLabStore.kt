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

private const val COLORS_PREFIX = "colors_"

data class ThemeLabState(
    val activeComboId: String? = null,
    val editedColors: Map<String, List<Long>> = emptyMap(),
) {
    fun colorsFor(comboId: String, original: List<Long>): List<Long> =
        editedColors[comboId] ?: original
}

private val Context.themeLabDataStore by preferencesDataStore(
    name = "theme_lab",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

@Singleton
class ThemeLabStore @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val state: Flow<ThemeLabState> = context.themeLabDataStore.data
        .catch { emit(emptyPreferences()) }
        .map { prefs ->
            val edits = prefs.asMap().entries.mapNotNull { (key, value) ->
                val name = key.name
                if (!name.startsWith(COLORS_PREFIX) || value !is String) return@mapNotNull null
                val colors = decodeColors(value) ?: return@mapNotNull null
                name.removePrefix(COLORS_PREFIX) to colors
            }.toMap()
            ThemeLabState(
                activeComboId = prefs[KEY_COMBO],
                editedColors = edits,
            )
        }

    suspend fun read(): ThemeLabState = state.first()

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

    suspend fun saveColors(comboId: String, colors: List<Long>) {
        if (colors.isEmpty()) return
        try {
            context.themeLabDataStore.edit { prefs ->
                prefs[colorsKey(comboId)] = encodeColors(colors)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

    suspend fun resetColors(comboId: String) {
        try {
            context.themeLabDataStore.edit { prefs ->
                prefs.remove(colorsKey(comboId))
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

    private fun colorsKey(comboId: String) = stringPreferencesKey("$COLORS_PREFIX$comboId")

    private companion object {
        val KEY_COMBO = stringPreferencesKey("combo_id")
    }
}

internal fun encodeColors(colors: List<Long>): String =
    colors.joinToString(",") { (it and 0xFFFFFFFFL).toString(16) }

internal fun decodeColors(value: String): List<Long>? {
    val parts = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null
    val colors = parts.map { part ->
        val parsed = part.toLongOrNull(16) ?: return null
        if (parsed !in 0L..0xFFFFFFFFL) return null
        parsed
    }
    return colors
}
