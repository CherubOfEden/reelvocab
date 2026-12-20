package app.reelvocab.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.core.data.feed.DefaultFeedLoader
import app.reelvocab.core.data.feed.FeedRefresher
import app.reelvocab.core.data.feed.FeedRepository
import app.reelvocab.core.data.home.DailyPick
import app.reelvocab.core.data.home.HomeFeedBuilder
import app.reelvocab.core.data.home.HomeFeedInputs
import app.reelvocab.core.data.stats.DEFAULT_STUDY_DAY_START_HOUR
import app.reelvocab.core.data.stats.LocalDictionarySource
import app.reelvocab.core.data.stats.NetworkMonitor
import app.reelvocab.core.data.stats.StudyStats
import app.reelvocab.core.data.stats.StudyStatsRepository
import app.reelvocab.core.data.stats.pickHighValue
import app.reelvocab.core.data.stats.studyDayOf
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.DictionaryRepository
import app.reelvocab.core.domain.model.NewCard
import app.reelvocab.core.domain.model.ReviewRepository
import app.reelvocab.feature.today.home.CinemaCardUi
import app.reelvocab.feature.today.home.WordOfDayUi
import app.reelvocab.feature.today.home.difficultyToLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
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
    private val networkMonitor: NetworkMonitor,
    private val localDictionarySource: LocalDictionarySource,
    private val feedRepository: FeedRepository,
    private val defaultFeedLoader: DefaultFeedLoader,
    private val dictionaryRepository: DictionaryRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()

    private var cinemaCycleUsed: Int = 0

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
        viewModelScope.launch {
            combine(
                statsRepository.flow(),
                networkMonitor.isOnline,
                cards.observeCards(),
            ) { stats, online, cardsList -> Triple(stats, online, cardsList) }
                .collectLatest { (stats, online, cardsList) ->
                    val deckWordIds = cardsList.map { it.headword.lowercase() }.toSet()
                    val wordOfDay = computeWordOfTheDay(deckWordIds)
                    val existingCinema = _state.value.cinemaCard
                    val cinemaCard = existingCinema ?: computeCinemaCard(0L)
                    val inputs = buildInputs(stats, online, wordOfDay, cinemaCard)
                    val homeCards = HomeFeedBuilder.buildHomeFeed(inputs)
                    _state.update {
                        it.copy(
                            homeCards = homeCards,
                            wordOfTheDay = wordOfDay,
                            cinemaCard = cinemaCard,
                            cinemaCyclesAvailable = cinemaCycleUsed < 3,
                            dateLabel = formatDateLabel(),
                            stats = stats,
                            loading = false,
                        )
                    }
                }
        }
    }

    fun refresh() {
        viewModelScope.launch { refreshDueCount() }
    }

    fun saveWordOfDay() {
        val word = _state.value.wordOfTheDay ?: return
        if (word.isSaved) return
        viewModelScope.launch {
            cards.addCard(NewCard(headword = word.word, meaning = word.definition ?: ""))
            _state.update { it.copy(wordOfTheDay = it.wordOfTheDay?.copy(isSaved = true)) }
        }
    }

    fun cycleCinemaCard() {
        if (cinemaCycleUsed >= 3) return
        cinemaCycleUsed += 1
        viewModelScope.launch {
            val newCard = computeCinemaCard(cinemaCycleUsed.toLong())
            _state.update {
                it.copy(
                    cinemaCard = newCard,
                    cinemaCyclesAvailable = cinemaCycleUsed < 3,
                )
            }
        }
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

    private suspend fun computeWordOfTheDay(deckWordIds: Set<String>): WordOfDayUi? {
        val candidates = localDictionarySource.candidates(limit = 5000)
        if (candidates.isEmpty()) return null
        val blocklist = localDictionarySource.loadBlocklist()
        val studyDay = studyDayOf(Instant.now(), ZoneId.systemDefault(), DEFAULT_STUDY_DAY_START_HOUR)
        val picked = pickHighValue(candidates, deckWordIds, emptySet(), blocklist, studyDay, 0L) ?: return null
        val definition = dictionaryRepository.lookupLocal(picked.word)?.senses?.firstOrNull()?.definition
        return WordOfDayUi(
            word = picked.word,
            level = difficultyToLevel(picked.difficulty),
            ipa = picked.ipa,
            definition = definition,
            isSaved = picked.word.lowercase() in deckWordIds,
        )
    }

    private suspend fun computeCinemaCard(seed: Long = 0L): CinemaCardUi? {
        val studyDay = studyDayOf(Instant.now(), ZoneId.systemDefault(), DEFAULT_STUDY_DAY_START_HOUR)
        val feed = feedRepository.readCachedFeed() ?: defaultFeedLoader.load() ?: return null
        return if (DailyPick.isFactDay(studyDay)) {
            val ids = feed.facts.map { it.id }
            val pickedId = DailyPick.pickDaily(ids, studyDay, seed, emptySet()) ?: return null
            val fact = feed.facts.firstOrNull { it.id == pickedId } ?: return null
            CinemaCardUi(
                kind = app.reelvocab.feature.today.home.CinemaCardKind.Fact,
                title = "Cinema fact",
                subtitle = fact.category ?: "",
                body = fact.text,
                listeningPill = null,
            )
        } else {
            val ids = feed.recommendations.map { it.id }
            val pickedId = DailyPick.pickDaily(ids, studyDay, seed, emptySet()) ?: return null
            val rec = feed.recommendations.firstOrNull { it.id == pickedId } ?: return null
            CinemaCardUi(
                kind = app.reelvocab.feature.today.home.CinemaCardKind.Recommendation,
                title = rec.title,
                subtitle = rec.year.toString(),
                body = rec.hook,
                listeningPill = rec.listening,
            )
        }
    }

    private suspend fun buildInputs(
        stats: StudyStats,
        online: Boolean,
        wordOfDay: WordOfDayUi?,
        cinema: CinemaCardUi?,
    ): HomeFeedInputs = HomeFeedInputs(
        isOnline = online,
        deckWordCount = stats.totalWords,
        dueCount = stats.dueCount,
        dueNext24HoursCount = stats.dueCount,
        streak = stats.streak,
        reviewedToday = stats.reviewedToday,
        currentHourLocal = ZonedDateTime.now().hour,
        recentCapturesCount = 0,
        remindersEnabled = false,
        reminderPromptDismissed = false,
        reminderPromptDismissedForGood = false,
        hasOpenedOnMultipleStudyDays = false,
        backupNudgeDismissed = false,
        lastBackupAtMs = null,
        hasWordOfTheDay = wordOfDay != null,
        hasCinemaContent = cinema != null,
        nextDueAtMs = null,
        announcementText = feedRepository.readCachedFeed()?.announcement?.text?.takeIf { it.isNotBlank() },
        goal = 10,
        nowMs = System.currentTimeMillis(),
    )

    private fun formatDateLabel(): String =
        DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault())
            .format(ZonedDateTime.now())

    private companion object {
        const val DUE_REFRESH_MS = 30_000L
    }
}
