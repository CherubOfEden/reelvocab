package app.reelvocab.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

@Dao
abstract class FeedItemDao {
    @Query("SELECT * FROM feed_item ORDER BY id")
    abstract suspend fun readAll(): List<FeedItemEntity>

    @Query("SELECT * FROM feed_item WHERE item_type = :type ORDER BY id")
    abstract suspend fun readByType(type: String): List<FeedItemEntity>

    @Query("SELECT MAX(fetched_at_ms) FROM feed_item")
    abstract suspend fun readLastFetchedAtMs(): Long?

    @Query("DELETE FROM feed_item")
    abstract suspend fun clear()

    @Insert
    abstract suspend fun insertAll(items: List<FeedItemEntity>)

    @Transaction
    open suspend fun replaceAll(items: List<FeedItemEntity>) {
        clear()
        insertAll(items)
    }
}
