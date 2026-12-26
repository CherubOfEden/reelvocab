package app.reelvocab.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updated_at DESC, id ASC")
    fun observeAll(): Flow<List<NoteEntity>>

    @Query(
        """
        SELECT * FROM notes
        WHERE title LIKE '%' || :query || '%' OR body_md LIKE '%' || :query || '%'
        ORDER BY pinned DESC, updated_at DESC, id ASC
        """,
    )
    fun search(query: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun get(id: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<NoteEntity>): List<Long>

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE notes SET pinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean)
}

@Dao
interface NoteFolderDao {
    @Query("SELECT * FROM note_folders ORDER BY name COLLATE NOCASE ASC, created_at ASC, id ASC")
    fun observeAll(): Flow<List<NoteFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: NoteFolderEntity)

    @Query("DELETE FROM note_folders WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
abstract class NoteTagDao {
    @Query("SELECT tag FROM note_tags WHERE note_id = :noteId ORDER BY tag ASC")
    abstract suspend fun tagsForNote(noteId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insert(tag: NoteTagEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(tags: List<NoteTagEntity>)

    @Query("DELETE FROM note_tags WHERE note_id = :noteId")
    abstract suspend fun deleteForNote(noteId: String)

    @Query("DELETE FROM note_tags WHERE note_id = :noteId AND tag = :tag")
    abstract suspend fun deleteTag(noteId: String, tag: String)

    @Transaction
    open suspend fun replaceForNote(noteId: String, tags: List<String>) {
        deleteForNote(noteId)
        if (tags.isNotEmpty()) {
            insertAll(tags.map { NoteTagEntity(noteId = noteId, tag = it) })
        }
    }
}

@Dao
interface NoteLinkDao {
    @Query("SELECT * FROM note_links WHERE note_id = :noteId ORDER BY created_at ASC, id ASC")
    suspend fun linksForNote(noteId: String): List<NoteLinkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(link: NoteLinkEntity)

    @Query("DELETE FROM note_links WHERE id = :id")
    suspend fun delete(id: String)
}
