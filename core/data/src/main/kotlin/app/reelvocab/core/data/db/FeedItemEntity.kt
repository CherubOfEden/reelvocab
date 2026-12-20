package app.reelvocab.core.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "feed_item",
    indices = [Index(value = ["item_type"], name = "idx_feed_item_type")],
)
data class FeedItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "item_type") val itemType: String,
    @ColumnInfo(name = "item_id") val itemId: String,
    @ColumnInfo(name = "payload_json") val payloadJson: String,
    @ColumnInfo(name = "fetched_at_ms") val fetchedAtMs: Long,
    @ColumnInfo(name = "valid_from_ms") val validFromMs: Long,
    @ColumnInfo(name = "valid_to_ms") val validToMs: Long? = null,
)
