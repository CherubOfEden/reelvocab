package app.reelvocab.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CardDao {
    @Query("SELECT * FROM cards ORDER BY created_at DESC")
    fun observeAll(): Flow<List<CardEntity>>

    @Query("SELECT COUNT(*) FROM cards")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cards WHERE LOWER(headword) = LOWER(:headword)")
    suspend fun countByHeadword(headword: String): Int

    @Insert
    suspend fun insert(card: CardEntity): Long

    @Query("UPDATE cards SET tags = :tags WHERE id = :id")
    suspend fun updateTags(id: Long, tags: String)

    @Query("UPDATE cards SET is_favorite = :favorite WHERE id = :id")
    suspend fun updateFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM cards WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM cards WHERE id = :id")
    suspend fun byId(id: Long): CardEntity?

    @Query("SELECT * FROM cards")
    suspend fun getAll(): List<CardEntity>
}

@Dao
interface WordDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(word: WordEntity): Long

    @Query("SELECT * FROM words WHERE normalized = :normalized LIMIT 1")
    suspend fun findByNormalized(normalized: String): WordEntity?
}

@Dao
interface FilmDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(film: FilmEntity): Long

    @Query("SELECT * FROM films ORDER BY title")
    fun observeAll(): Flow<List<FilmEntity>>
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews WHERE due_at <= :now ORDER BY due_at ASC LIMIT :limit")
    suspend fun due(now: Long, limit: Int): List<ReviewEntity>

    @Query("SELECT COUNT(*) FROM reviews WHERE due_at <= :now")
    fun observeDueCount(now: Long): Flow<Int>

    @Query("SELECT card_id FROM reviews WHERE due_at <= :now")
    fun observeDueCardIds(now: Long): Flow<List<Long>>

    @Query("SELECT * FROM reviews WHERE card_id = :cardId")
    suspend fun byCard(cardId: Long): ReviewEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(review: ReviewEntity)

    @Insert
    suspend fun insertLog(log: ReviewLogEntity)

    @Query("SELECT * FROM review_logs WHERE card_id = :cardId ORDER BY reviewed_at DESC LIMIT :limit")
    suspend fun history(cardId: Long, limit: Int): List<ReviewLogEntity>

    @Query("SELECT * FROM review_logs")
    fun observeAllLogs(): Flow<List<ReviewLogEntity>>

    @Query("SELECT COUNT(*) FROM reviews WHERE due_at <= :now")
    suspend fun dueCount(now: Long): Int

    @Query("SELECT MIN(due_at) FROM reviews WHERE due_at > :now")
    suspend fun nextDueAt(now: Long): Long?

    @Query("SELECT * FROM reviews WHERE due_at <= :now")
    suspend fun dueAll(now: Long): List<ReviewEntity>

    @Query("SELECT * FROM review_logs")
    suspend fun getAllLogs(): List<ReviewLogEntity>
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notification_item ORDER BY created_at DESC, id DESC")
    fun observeAll(): Flow<List<NotificationItemEntity>>

    @Query("SELECT * FROM notification_item ORDER BY created_at DESC, id DESC")
    suspend fun getAll(): List<NotificationItemEntity>

    @Query("SELECT * FROM notification_item WHERE id = :id")
    suspend fun getById(id: Long): NotificationItemEntity?

    @Query("SELECT COUNT(*) FROM notification_item WHERE is_read = 0")
    fun observeUnreadCount(): Flow<Int>

    @Insert
    suspend fun insert(item: NotificationItemEntity): Long

    @Query("UPDATE notification_item SET is_read = 1 WHERE id = :id")
    suspend fun markRead(id: Long)

    @Query("UPDATE notification_item SET is_read = 1 WHERE is_read = 0")
    suspend fun markAllRead()

    @Query("DELETE FROM notification_item WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM notification_item")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM notification_item WHERE type = :type AND created_at >= :startMs AND created_at < :endMs")
    suspend fun countTypeBetween(type: String, startMs: Long, endMs: Long): Int
}
