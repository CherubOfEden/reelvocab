package app.reelvocab.core.data.notes

import app.reelvocab.core.data.db.NoteDao
import app.reelvocab.core.data.db.NoteEntity
import app.reelvocab.core.data.db.NoteFolderDao
import app.reelvocab.core.data.db.NoteFolderEntity
import app.reelvocab.core.data.db.NoteLinkDao
import app.reelvocab.core.data.db.NoteTagDao
import app.reelvocab.core.data.db.NoteTagEntity
import app.reelvocab.core.domain.model.Note
import app.reelvocab.core.domain.model.NoteFolder
import app.reelvocab.core.domain.model.NoteLink
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class NotesRepository @Inject constructor(
    private val noteDao: NoteDao,
    private val folderDao: NoteFolderDao,
    private val tagDao: NoteTagDao,
    private val linkDao: NoteLinkDao,
    private val clock: Clock,
) {
    fun observeAll(): Flow<List<Note>> =
        noteDao.observeAll().map { entities -> entities.map(NoteEntity::toDomain) }

    fun search(query: String): Flow<List<Note>> =
        noteDao.search(query.trim()).map { entities -> entities.map(NoteEntity::toDomain) }

    suspend fun get(id: String): Note? = noteDao.get(id)?.toDomain()

    suspend fun upsert(note: Note): Note {
        val id = note.id.ifBlank { UUID.randomUUID().toString() }
        val existing = noteDao.get(id)
        val now = clock.millis()
        val createdAt = existing?.createdAt ?: note.createdAt.takeIf { it > 0L } ?: now
        val entity = NoteEntity(
            id = id,
            title = note.title,
            bodyMd = note.bodyMd,
            createdAt = createdAt,
            updatedAt = now,
            pinned = existing?.pinned ?: note.pinned,
            color = note.color,
            folderId = note.folderId,
            locked = note.locked,
        )
        noteDao.upsert(entity)
        return entity.toDomain()
    }

    suspend fun delete(id: String) {
        noteDao.delete(id)
    }

    suspend fun setPinned(id: String, pinned: Boolean) {
        noteDao.setPinned(id, pinned)
    }

    fun observeFolders(): Flow<List<NoteFolder>> =
        folderDao.observeAll().map { entities -> entities.map(NoteFolderEntity::toDomain) }

    suspend fun upsertFolder(folder: NoteFolder): NoteFolder {
        val id = folder.id.ifBlank { UUID.randomUUID().toString() }
        val createdAt = folder.createdAt.takeIf { it > 0L } ?: clock.millis()
        val entity = NoteFolderEntity(id = id, name = folder.name, createdAt = createdAt)
        folderDao.upsert(entity)
        return entity.toDomain()
    }

    suspend fun deleteFolder(id: String) {
        folderDao.delete(id)
    }

    suspend fun tags(noteId: String): List<String> = tagDao.tagsForNote(noteId)

    suspend fun setTags(noteId: String, tags: List<String>) {
        tagDao.replaceForNote(noteId, normalizeTags(tags))
    }

    suspend fun addTag(noteId: String, tag: String) {
        val cleaned = tag.trim()
        if (cleaned.isEmpty()) return
        tagDao.insert(NoteTagEntity(noteId = noteId, tag = cleaned))
    }

    suspend fun removeTag(noteId: String, tag: String) {
        tagDao.deleteTag(noteId, tag)
    }

    suspend fun links(noteId: String): List<NoteLink> =
        linkDao.linksForNote(noteId).mapNotNull { it.toDomain() }

    suspend fun addLink(link: NoteLink): NoteLink {
        val saved = link.copy(
            id = link.id.ifBlank { UUID.randomUUID().toString() },
            createdAt = link.createdAt.takeIf { it > 0L } ?: clock.millis(),
        )
        linkDao.insert(saved.toEntity())
        return saved
    }

    suspend fun removeLink(id: String) {
        linkDao.delete(id)
    }

    private fun normalizeTags(tags: List<String>): List<String> =
        tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
}
