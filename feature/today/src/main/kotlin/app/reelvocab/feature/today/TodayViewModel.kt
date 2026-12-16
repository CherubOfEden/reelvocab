package app.reelvocab.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.core.data.feed.FeedRefresher
import app.reelvocab.core.data.stats.StudyStatsRepository
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@HiltViewModel
class TodayViewModel @Inject constructor(
    private val cards: CardRepository,
    private val reviews: ReviewRepository,
    private val statsRepository: StudyStatsRepository,
    private val feedRefresher: FeedRefresher,
) : ViewModel() {

    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    private val stats: StateFlow<app.reelvocab.core.data.stats.StudyStats?> = statsRepository.flow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch {
            cards.observeCount().collect { count ->
                _state.update { it.copy(cardCount = count, loading = false) }
            }
        }
        viewModelScope.launch {
            stats.collect { s ->
                _state.update { it.copy(stats = s, loading = false) }
            }
        }
        viewModelScope.launch {
            while (isActive) {
                refreshDueCount()
                delay(DUE_REFRESH_MS)
            }
        }
        viewModelScope.launch {
            feedRefresher.refreshIfStale()
        }
    }

    fun refresh() {
        viewModelScope.launch { refreshDueCount() }
    }

    private suspend fun refreshDueCount() {
        try {
            val due = reviews.observeDueCount(System.currentTimeMillis()).first()
            _state.update { it.copy(dueCount = due) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _state.update { it.copy(dueCount = 0) }
        }
    }

    private companion object {
        const val DUE_REFRESH_MS = 30_000L
    }
}