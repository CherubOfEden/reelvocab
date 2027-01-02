package app.reelvocab.core.data.theme

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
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

data class CustomTheme(
    val id: String,
    val name: String,
    val colors: List<Long>,
)

data class ThemeLabState(
    val activeComboId: String? = null,
    val editedColors: Map<String, List<Long>> = emptyMap(),
    val customThemes: List<CustomTheme> = emptyList(),
    val reeliFollowTheme: Map<String, Boolean> = emptyMap(),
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
            val edits = mutableMapOf<String, List<Long>>()
            val followMap = mutableMapOf<String, Boolean>()
            var customList = emptyList<CustomTheme>()

            prefs.asMap().forEach { (key, value) ->
                val name = key.name
                when {
                    name.startsWith(COLORS_PREFIX) && value is String -> {
                        decodeColors(value)?.let { edits[name.removePrefix(COLORS_PREFIX)] = it }
                    }
                    name.startsWith(FOLLOW_PREFIX) && value is Boolean -> {
                        followMap[name.removePrefix(FOLLOW_PREFIX)] = value
                    }
                    name == KEY_CUSTOM_THEMES.name && value is String -> {
                        customList = decodeCustomThemes(value)
                    }
                }
            }

            ThemeLabState(
                activeComboId = prefs[KEY_COMBO],
                editedColors = edits,
                customThemes = customList,
                reeliFollowTheme = followMap,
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

    suspend fun saveCustomThemes(themes: List<CustomTheme>) {
        try {
            context.themeLabDataStore.edit { prefs ->
                prefs[KEY_CUSTOM_THEMES] = encodeCustomThemes(themes)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

    suspend fun setReeliFollowTheme(themeId: String, follow: Boolean) {
        try {
            context.themeLabDataStore.edit { prefs ->
                prefs[followKey(themeId)] = follow
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            Unit
        }
    }

    private fun colorsKey(comboId: String) = stringPreferencesKey("$COLORS_PREFIX$comboId")
    private fun followKey(themeId: String) = booleanPreferencesKey("$FOLLOW_PREFIX$themeId")

    private companion object {
        val KEY_COMBO = stringPreferencesKey("combo_id")
        val KEY_CUSTOM_THEMES = stringPreferencesKey("custom_themes_json")
    }
}

private const val FOLLOW_PREFIX = "follow_"

internal fun encodeCustomThemes(themes: List<CustomTheme>): String {
    val arr = JSONArray()
    for (t in themes) {
        val obj = JSONObject()
        obj.put("id", t.id)
        obj.put("name", t.name)
        val cArr = JSONArray()
        for (c in t.colors) cArr.put((c and 0xFFFFFFFFL).toString(16))
        obj.put("colors", cArr)
        arr.put(obj)
    }
    return arr.toString()
}

internal fun decodeCustomThemes(jsonStr: String): List<CustomTheme> {
    val list = mutableListOf<CustomTheme>()
    try {
        val arr = JSONArray(jsonStr)
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.getString("id")
            val name = obj.getString("name")
            val cArr = obj.getJSONArray("colors")
            val colors = mutableListOf<Long>()
            for (j in 0 until cArr.length()) {
                val parsed = cArr.getString(j).toLongOrNull(16)
                if (parsed != null && parsed in 0L..0xFFFFFFFFL) {
                    colors.add(0xFF000000L or parsed)
                }
            }
            if (colors.isNotEmpty()) {
                list.add(CustomTheme(id, name, colors))
            }
        }
    } catch (_: Exception) {}
    return list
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
