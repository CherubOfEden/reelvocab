package app.reelvocab.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminder_history",
    indices = [Index("posted_at"), Index("type")],
)
data class ReminderHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    @ColumnInfo(name = "planned_at") val plannedAtMs: Long,
    @ColumnInfo(name = "posted_at") val postedAtMs: Long,
    @ColumnInfo(name = "opened_at") val openedAtMs: Long? = null,
    @ColumnInfo(name = "dismissed_at") val dismissedAtMs: Long? = null,
    @ColumnInfo(name = "was_suggestion") val wasSuggestion: Boolean = false,
    val count: Int = 0,
)

@androidx.room.Dao
interface ReminderHistoryDao {
    @androidx.room.Insert
    suspend fun insert(row: ReminderHistoryEntity): Long

    @androidx.room.Query("UPDATE reminder_history SET opened_at = :openedAt WHERE id = :id")
    suspend fun markOpened(id: Long, openedAt: Long)

    @androidx.room.Query("UPDATE reminder_history SET dismissed_at = :dismissedAt WHERE id = :id")
    suspend fun markDismissed(id: Long, dismissedAt: Long)

    @androidx.room.Query("UPDATE reminder_history SET opened_at = posted_at WHERE opened_at IS NULL")
    suspend fun markAllUnopenedAsOpened()

    @androidx.room.Query("SELECT * FROM reminder_history ORDER BY posted_at DESC LIMIT :limit")
    suspend fun recent(limit: Int): List<ReminderHistoryEntity>

    @androidx.room.Query(
        "SELECT * FROM reminder_history WHERE type != :excludedType ORDER BY posted_at DESC LIMIT :limit",
    )
    suspend fun recentExcludingType(
        excludedType: String,
        limit: Int,
    ): List<ReminderHistoryEntity>

    @androidx.room.Query(
        "SELECT id FROM reminder_history WHERE type = :type ORDER BY posted_at DESC LIMIT 1",
    )
    suspend fun latestIdForType(type: String): Long?
}
