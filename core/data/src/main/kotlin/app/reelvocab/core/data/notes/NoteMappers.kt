package app.reelvocab.core.data.notes

import app.reelvocab.core.data.db.NoteEntity
import app.reelvocab.core.data.db.NoteFolderEntity
import app.reelvocab.core.data.db.NoteLinkEntity
import app.reelvocab.core.data.db.NoteTagEntity
import app.reelvocab.core.domain.model.Note
import app.reelvocab.core.domain.model.NoteFolder
import app.reelvocab.core.domain.model.NoteLink
import app.reelvocab.core.domain.model.NoteLinkTargetType
import app.reelvocab.core.domain.model.NoteTag

internal fun NoteEntity.toDomain(): Note = Note(
    id = id,
    title = title,
    bodyMd = bodyMd,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pinned = pinned,
    color = color,
    folderId = folderId,
    locked = locked,
)

internal fun Note.toEntity(): NoteEntity = NoteEntity(
    id = id,
    title = title,
    bodyMd = bodyMd,
    createdAt = createdAt,
    updatedAt = updatedAt,
    pinned = pinned,
    color = color,
    folderId = folderId,
    locked = locked,
)

internal fun NoteFolderEntity.toDomain(): NoteFolder = NoteFolder(
    id = id,
    name = name,
    createdAt = createdAt,
)

internal fun NoteFolder.toEntity(): NoteFolderEntity = NoteFolderEntity(
    id = id,
    name = name,
    createdAt = createdAt,
)

internal fun NoteTagEntity.toDomain(): NoteTag = NoteTag(
    noteId = noteId,
    tag = tag,
)

internal fun NoteTag.toEntity(): NoteTagEntity = NoteTagEntity(
    noteId = noteId,
    tag = tag,
)

internal fun NoteLinkEntity.toDomain(): NoteLink? {
    val type = NoteLinkTargetType.fromStorage(targetType) ?: return null
    return NoteLink(
        id = id,
        noteId = noteId,
        targetType = type,
        targetId = targetId,
        label = label,
        createdAt = createdAt,
    )
}

internal fun NoteLink.toEntity(): NoteLinkEntity = NoteLinkEntity(
    id = id,
    noteId = noteId,
    targetType = targetType.name,
    targetId = targetId,
    label = label,
    createdAt = createdAt,
)
