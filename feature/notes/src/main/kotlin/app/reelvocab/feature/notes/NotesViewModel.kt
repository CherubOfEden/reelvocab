package app.reelvocab.feature.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.core.data.notes.LegacyNotesMigrator
import app.reelvocab.core.data.notes.NotesRepository
import app.reelvocab.core.domain.model.Note
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class NotesUiState(
    val notes: List<Note> = emptyList(),
    val loading: Boolean = true,
    val query: String = "",
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: NotesRepository,
    private val migrator: LegacyNotesMigrator,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val _state = MutableStateFlow(NotesUiState())
    val state: StateFlow<NotesUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                migrator.migrateIfNeeded()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep whatever is already stored in Room.
            }
            query
                .flatMapLatest { raw ->
                    val trimmed = raw.trim()
                    if (trimmed.isEmpty()) repository.observeAll() else repository.search(trimmed)
                }
                .catch { _state.update { it.copy(loading = false) } }
                .collect { notes ->
                    _state.update { it.copy(notes = notes, loading = false) }
                }
        }
    }

    fun onQueryChange(value: String) {
        query.value = value
        _state.update { it.copy(query = value) }
    }

    fun save(existing: Note?, title: String, bodyMd: String) {
        val now = System.currentTimeMillis()
        val note = existing?.copy(title = title, bodyMd = bodyMd)
            ?: Note(
                id = "",
                title = title,
                bodyMd = bodyMd,
                createdAt = now,
                updatedAt = now,
            )
        viewModelScope.launch {
            try {
                repository.upsert(note)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the old data if saving fails.
            }
        }
    }

    fun delete(note: Note) {
        viewModelScope.launch {
            try {
                repository.delete(note.id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the row visible if deletion fails.
            }
        }
    }

    fun togglePin(note: Note) {
        viewModelScope.launch {
            repository.setPinned(note.id, !note.pinned)
        }
    }
}
