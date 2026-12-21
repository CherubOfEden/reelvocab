package app.reelvocab.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
abstract class SeenItemDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(item: SeenItemEntity)

    @Query("SELECT id FROM seen_item WHERE type = :type AND shownAt >= :since ORDER BY shownAt ASC, id ASC")
    abstract suspend fun seenIds(type: String, since: Long): List<String>

    @Query("SELECT * FROM seen_item WHERE type = :type AND shownAt >= :since ORDER BY shownAt ASC, id ASC")
    abstract suspend fun seenRecords(type: String, since: Long): List<SeenItemEntity>

    @Query("DELETE FROM seen_item WHERE type = :type AND id IN (:ids)")
    abstract suspend fun deleteIds(type: String, ids: List<String>)
}
