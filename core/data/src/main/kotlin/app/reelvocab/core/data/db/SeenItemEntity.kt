package app.reelvocab.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(
    tableName = "seen_item",
    primaryKeys = ["id", "type"],
)
data class SeenItemEntity(
    @ColumnInfo(name = "id") val id: String,
    @ColumnInfo(name = "type") val type: String,
    @ColumnInfo(name = "shownAt") val shownAt: Long,
)
