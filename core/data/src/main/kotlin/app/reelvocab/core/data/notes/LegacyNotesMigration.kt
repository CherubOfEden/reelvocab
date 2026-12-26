package app.reelvocab.core.data.notes

import android.content.Context
import androidx.room.withTransaction
import app.reelvocab.core.data.db.NoteDao
import app.reelvocab.core.data.db.NoteEntity
import app.reelvocab.core.data.db.ReelDatabase
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

internal const val LEGACY_NOTES_PREFS = "reel_notes"
internal const val LEGACY_NOTES_KEY = "notes"
internal const val LEGACY_NOTES_MIGRATED_KEY = "notes_migrated_v1"

data class LegacyNotesParseResult(
    val entities: List<NoteEntity>,
    val skippedCount: Int,
) {
    val validCount: Int get() = entities.size
}

data class LegacyNotesMigrationResult(
    val validCount: Int,
    val skippedCount: Int,
    val insertedCount: Int,
    val completed: Boolean,
    val alreadyMigrated: Boolean,
)

fun legacyNotesToEntities(json: String?): LegacyNotesParseResult {
    if (json.isNullOrBlank()) return LegacyNotesParseResult(emptyList(), 0)
    val root = try {
        Json.parseToJsonElement(json)
    } catch (_: Exception) {
        return LegacyNotesParseResult(emptyList(), 1)
    }
    val array = root as? JsonArray ?: return LegacyNotesParseResult(emptyList(), 1)
    val seenIds = HashSet<String>()
    val entities = mutableListOf<NoteEntity>()
    var skipped = 0
    for (element in array) {
        val obj = element as? JsonObject
        if (obj == null) {
            skipped++
            continue
        }
        val id = obj.stringOrNull("id")?.takeIf { it.isNotBlank() }
        if (id == null) {
            skipped++
            continue
        }
        val title = obj.stringOrDefault("title")
        val body = obj.stringOrDefault("body")
        val createdAt = obj.longOrDefault("createdAtEpochMs", "createdAt")
        if (title == null || body == null || createdAt == null) {
            skipped++
            continue
        }
        if (!seenIds.add(id)) {
            skipped++
            continue
        }
        entities += NoteEntity(
            id = id,
            title = title,
            bodyMd = body,
            createdAt = createdAt,
            updatedAt = createdAt,
            pinned = false,
            color = 0,
            folderId = null,
            locked = false,
        )
    }
    return LegacyNotesParseResult(entities = entities, skippedCount = skipped)
}

private fun JsonObject.stringOrNull(key: String): String? {
    val element: JsonElement? = this[key]
    if (element == null || element is JsonNull) return null
    return (element as? JsonPrimitive)?.content
}

private fun JsonObject.stringOrDefault(key: String): String? {
    if (!containsKey(key)) return ""
    val element: JsonElement? = this[key]
    if (element == null || element is JsonNull) return ""
    return (element as? JsonPrimitive)?.content
}

private fun JsonObject.longOrDefault(vararg keys: String): Long? {
    val key = keys.firstOrNull { containsKey(it) } ?: return 0L
    val element: JsonElement? = this[key]
    if (element == null || element is JsonNull) return 0L
    val primitive = element as? JsonPrimitive ?: return null
    return primitive.longOrNull ?: primitive.content.toLongOrNull()
}

@Singleton
class LegacyNotesMigrator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: ReelDatabase,
    private val noteDao: NoteDao,
) {
    private val mutex = Mutex()

    suspend fun migrateIfNeeded(): LegacyNotesMigrationResult = mutex.withLock {
        val prefs = context.getSharedPreferences(LEGACY_NOTES_PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(LEGACY_NOTES_MIGRATED_KEY, false)) {
            return@withLock LegacyNotesMigrationResult(
                validCount = 0,
                skippedCount = 0,
                insertedCount = 0,
                completed = true,
                alreadyMigrated = true,
            )
        }
        val parsed = legacyNotesToEntities(prefs.getString(LEGACY_NOTES_KEY, null))
        val inserted = database.withTransaction {
            if (parsed.entities.isEmpty()) {
                0
            } else {
                noteDao.insertAll(parsed.entities).count { it != -1L }
            }
        }
        val completed = inserted == parsed.validCount
        if (completed) {
            prefs.edit().putBoolean(LEGACY_NOTES_MIGRATED_KEY, true).apply()
        }
        LegacyNotesMigrationResult(
            validCount = parsed.validCount,
            skippedCount = parsed.skippedCount,
            insertedCount = inserted,
            completed = completed,
            alreadyMigrated = false,
        )
    }
}
