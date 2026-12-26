package app.reelvocab.core.domain.model

enum class NoteLinkTargetType {
    CARD,
    VAULT,
    NOTE,
    WORD,
    CAPTURE,
    ;

    companion object {
        fun fromStorage(value: String): NoteLinkTargetType? =
            entries.firstOrNull { it.name == value }
    }
}

data class Note(
    val id: String,
    val title: String,
    val bodyMd: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pinned: Boolean = false,
    val color: Int = 0,
    val folderId: String? = null,
    val locked: Boolean = false,
)

data class NoteFolder(
    val id: String,
    val name: String,
    val createdAt: Long,
)

data class NoteTag(
    val noteId: String,
    val tag: String,
)

data class NoteLink(
    val id: String,
    val noteId: String,
    val targetType: NoteLinkTargetType,
    val targetId: String,
    val label: String,
    val createdAt: Long,
)
