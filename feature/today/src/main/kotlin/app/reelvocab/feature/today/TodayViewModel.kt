package app.reelvocab.feature.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.core.data.cards.SaveToDeck
import app.reelvocab.core.data.feed.DefaultFeedLoader
import app.reelvocab.core.data.feed.FeedRefresher
import app.reelvocab.core.data.feed.FeedRepository
import app.reelvocab.core.data.home.CinemaCycle
import app.reelvocab.core.data.home.CinemaDayState
import app.reelvocab.core.data.home.CinemaSelection
import app.reelvocab.core.data.home.DailyPick
import app.reelvocab.core.data.home.HomeDayMemory
import app.reelvocab.core.data.home.HomeFeedBuilder
import app.reelvocab.core.data.home.HomeFeedInputs
import app.reelvocab.core.data.home.HomeMemoryStore
import app.reelvocab.core.data.home.ReminderPromptState
import app.reelvocab.core.data.home.ReminderPromptStore
import app.reelvocab.core.data.home.SeenRepository
import app.reelvocab.core.data.home.SeenTypes
import app.reelvocab.core.data.stats.DEFAULT_STUDY_DAY_START_HOUR
import app.reelvocab.core.data.stats.LocalDictionarySource
import app.reelvocab.core.data.stats.NetworkMonitor
import app.reelvocab.core.data.stats.StudyStats
import app.reelvocab.core.data.stats.StudyStatsRepository
import app.reelvocab.core.data.stats.WotdQuality
import app.reelvocab.core.data.stats.pickHighValue
import app.reelvocab.core.data.stats.studyDayOf
import app.reelvocab.core.designsystem.component.DictionaryDetailModel
import app.reelvocab.core.designsystem.component.DictionarySenseModel
import app.reelvocab.core.domain.model.Card
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.DictionaryRepository
import app.reelvocab.core.domain.model.NewCard
import app.reelvocab.core.domain.model.ReviewRepository
import app.reelvocab.feature.today.home.CinemaCardUi
import app.reelvocab.feature.today.home.WordOfDayUi
import app.reelvocab.feature.today.home.difficultyToLevel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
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
    private val seenRepository: SeenRepository,
    private val homeMemoryStore: HomeMemoryStore,
    private val reminderPromptStore: ReminderPromptStore,
    private val saveToDeck: SaveToDeck,
    private val clock: Clock,
) : ViewModel() {

    private data class HomeFeedSnapshot(
        val stats: StudyStats,
        val online: Boolean,
        val cards: List<Card>,
        val reminderPrompt: ReminderPromptState,
        val remindersEnabled: Boolean,
    )

    private val _state = MutableStateFlow(TodayUiState())
    val state: StateFlow<TodayUiState> = _state.asStateFlow()
    private val _remindersEnabled = MutableStateFlow(false)

    private var cinemaCycleUsed: Int = 0
    private var cinemaState: CinemaDayState? = null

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
                reminderPromptStore.state,
                _remindersEnabled,
            ) { stats, online, cardsList, prompt, remindersEnabled ->
                HomeFeedSnapshot(stats, online, cardsList, prompt, remindersEnabled)
            }.collectLatest { snapshot ->
                val stats = snapshot.stats
                val online = snapshot.online
                val cardsList = snapshot.cards
                val deckWordIds = cardsList.map { it.headword.lowercase() }.toSet()
                val nowMs = clock.millis()
                val studyDay = currentStudyDay(nowMs)
                val memory = homeMemoryStore.read(studyDay)
                val wordOfDay = computeWordOfTheDay(deckWordIds, studyDay, memory.wordOfDayId, nowMs)
                val existingCinema = _state.value.cinemaCard
                    .takeIf { cinemaState?.studyDay == studyDay }
                val cinemaCard = existingCinema ?: computeCinemaCard(studyDay, memory, nowMs)
                val inputs = buildInputs(
                    stats = stats,
                    online = online,
                    wordOfDay = wordOfDay,
                    cinema = cinemaCard,
                    reminderPrompt = snapshot.reminderPrompt,
                    remindersEnabled = snapshot.remindersEnabled,
                    nowMs = nowMs,
                )
                val homeCards = HomeFeedBuilder.buildHomeFeed(inputs)
                _state.update {
                        it.copy(
                            homeCards = homeCards,
                            wordOfTheDay = wordOfDay,
                            cinemaCard = cinemaCard,
                            cinemaCyclesAvailable = CinemaCycle.canShowAnother(cinemaCycleUsed),
                            dateLabel = formatDateLabel(nowMs),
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

    fun setRemindersEnabled(enabled: Boolean) {
        _remindersEnabled.value = enabled
    }

    fun dismissReminderPrompt() {
        viewModelScope.launch { reminderPromptStore.dismiss(clock.millis()) }
    }

    fun saveWordOfDay() {
        val word = _state.value.wordOfTheDay ?: return
        if (word.isSaved) return
        viewModelScope.launch {
            saveToDeck(word.toNewCard())
            _state.update { it.copy(wordOfTheDay = it.wordOfTheDay?.copy(isSaved = true)) }
        }
    }

    fun openWordOfDayDetail() {
        val word = _state.value.wordOfTheDay ?: return
        _state.update {
            it.copy(
                wordDetail = null,
                wordDetailLoading = true,
                wordDetailMissingWord = null,
            )
        }
        viewModelScope.launch {
            try {
                val entry = dictionaryRepository.lookupLocal(word.word)
                val model = entry?.toWordDetailModel(word.definition)
                    ?: if (!word.definition.isNullOrBlank()) {
                        DictionaryDetailModel(
                            headword = word.word,
                            fallbackMeaning = word.definition,
                            isKnown = true,
                        )
                    } else {
                        null
                    }
                if (model == null || (model.senses.isEmpty() && model.fallbackMeaning.isNullOrBlank())) {
                    _state.update {
                        it.copy(
                            wordDetail = null,
                            wordDetailLoading = false,
                            wordDetailMissingWord = word.word,
                        )
                    }
                } else {
                    _state.update {
                        it.copy(wordDetail = model, wordDetailLoading = false)
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _state.update {
                    it.copy(
                        wordDetail = null,
                        wordDetailLoading = false,
                        wordDetailMissingWord = word.word,
                    )
                }
            }
        }
    }

    fun closeWordOfDayDetail() {
        _state.update { it.copy(wordDetail = null, wordDetailLoading = false) }
    }

    fun consumeWordDetailMissing() {
        _state.update { it.copy(wordDetailMissingWord = null) }
    }

    fun cycleCinemaCard() {
        if (cinemaCycleUsed >= CinemaCycle.MAX_CYCLES) return
        viewModelScope.launch {
            val nowMs = clock.millis()
            val studyDay = currentStudyDay(nowMs)
            val memory = homeMemoryStore.read(studyDay)
            val branch = loadCinemaBranch(studyDay) ?: return@launch
            val existingState = cinemaState?.takeIf { it.studyDay == studyDay }
                ?: memory.cinemaState()?.takeIf { it.studyDay == studyDay }
                ?: return@launch
            if (existingState.cycleUsed >= CinemaCycle.MAX_CYCLES) return@launch
            existingState.shownIds.lastOrNull()?.let { shownId ->
                seenRepository.markSeen(shownId, branch.type, nowMs)
            }
            val seenRecords = seenRepository.seenRecords(
                branch.type,
                DailyPick.retentionCutoff(nowMs),
            )
            val selection = CinemaCycle.another(
                poolIds = branch.ids,
                studyDay = studyDay,
                state = existingState,
                seenRecords = seenRecords,
                nowMs = nowMs,
            )
            val newCard = applyCinemaSelection(branch, selection, nowMs) ?: return@launch
            _state.update {
                it.copy(
                    cinemaCard = newCard,
                    cinemaCyclesAvailable = CinemaCycle.canShowAnother(cinemaCycleUsed),
                )
            }
        }
    }

    private suspend fun refreshDueCount() {
        try {
            val due = reviews.observeDueCount(clock.millis()).first()
            _state.update { it.copy(dueCount = due) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _state.update { it.copy(dueCount = 0) }
        }
    }

    private suspend fun computeWordOfTheDay(
        deckWordIds: Set<String>,
        studyDay: LocalDate,
        savedWordId: String?,
        nowMs: Long,
    ): WordOfDayUi? {
        val candidates = localDictionarySource.candidates(limit = 5000)
        if (candidates.isEmpty()) return null
        val blocklist = localDictionarySource.loadBlocklist()
        val recentWordIds = seenRepository.seenIds(
            SeenTypes.WORD_OF_DAY,
            DailyPick.retentionCutoff(nowMs),
        )
        val saved = savedWordId?.let { id ->
            candidates.firstOrNull { it.word.equals(id, ignoreCase = true) }
        }
        val picked = saved ?: pickHighValue(
            candidates,
            deckWordIds,
            recentWordIds,
            blocklist,
            studyDay,
            0L,
        ) ?: return null
        if (saved == null) {
            val wordId = picked.word.lowercase()
            seenRepository.markSeen(wordId, SeenTypes.WORD_OF_DAY, nowMs)
            homeMemoryStore.saveWordOfDay(studyDay, wordId)
        }
        val senses = localDictionarySource.sensesFor(picked.word)
        val chosenSense = WotdQuality.pickSense(senses) ?: return null
        val allowedSenses = senses.filterNot { WotdQuality.isBlockedSense(it.definition) }
        val example = chosenSense.example
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: allowedSenses.firstNotNullOfOrNull { sense ->
                sense.example?.trim()?.takeIf { it.isNotEmpty() }
            }
        return WordOfDayUi(
            word = picked.word,
            level = difficultyToLevel(picked.difficulty),
            ipa = picked.ipa,
            definition = chosenSense.definition,
            isSaved = picked.word.lowercase() in deckWordIds,
            example = example,
            wordClass = chosenSense.wordClass,
        )
    }

    private data class CinemaBranch(
        val type: String,
        val ids: List<String>,
        val cardsById: Map<String, CinemaCardUi>,
    )

    private suspend fun computeCinemaCard(
        studyDay: LocalDate,
        memory: HomeDayMemory,
        nowMs: Long,
    ): CinemaCardUi? {
        val branch = loadCinemaBranch(studyDay) ?: return null
        val seenRecords = seenRepository.seenRecords(
            branch.type,
            DailyPick.retentionCutoff(nowMs),
        )
        val savedState = memory.cinemaState()?.takeIf { it.studyDay == studyDay }
        val selection = CinemaCycle.restore(
            poolIds = branch.ids,
            studyDay = studyDay,
            savedState = savedState,
            seenRecords = seenRecords,
            nowMs = nowMs,
        )
        return applyCinemaSelection(branch, selection, nowMs)
    }

    private suspend fun loadCinemaBranch(studyDay: LocalDate): CinemaBranch? {
        val feed = feedRepository.readCachedFeed() ?: defaultFeedLoader.load() ?: return null
        return if (DailyPick.isFactDay(studyDay)) {
            val cards = feed.facts.associate { fact ->
                fact.id to CinemaCardUi(
                    kind = app.reelvocab.feature.today.home.CinemaCardKind.Fact,
                    title = "Cinema fact",
                    subtitle = fact.category ?: "",
                    body = fact.text,
                    listeningPill = null,
                )
            }
            CinemaBranch(
                type = SeenTypes.FACT,
                ids = feed.facts.map { it.id },
                cardsById = cards,
            )
        } else {
            val cards = feed.recommendations.associate { rec ->
                rec.id to CinemaCardUi(
                    kind = app.reelvocab.feature.today.home.CinemaCardKind.Recommendation,
                    title = rec.title,
                    subtitle = rec.year.toString(),
                    body = rec.hook,
                    listeningPill = rec.listening,
                )
            }
            CinemaBranch(
                type = SeenTypes.RECOMMENDATION,
                ids = feed.recommendations.map { it.id },
                cardsById = cards,
            )
        }
    }

    private suspend fun applyCinemaSelection(
        branch: CinemaBranch,
        selection: CinemaSelection,
        nowMs: Long,
    ): CinemaCardUi? {
        val pickedId = selection.pickedId ?: return null
        if (selection.releasedIds.isNotEmpty()) {
            seenRepository.forget(branch.type, selection.releasedIds)
        }
        seenRepository.markSeen(pickedId, branch.type, nowMs)
        homeMemoryStore.saveCinema(selection.state)
        cinemaCycleUsed = selection.state.cycleUsed
        cinemaState = selection.state
        return branch.cardsById[pickedId]
    }

    private suspend fun buildInputs(
        stats: StudyStats,
        online: Boolean,
        wordOfDay: WordOfDayUi?,
        cinema: CinemaCardUi?,
        reminderPrompt: ReminderPromptState,
        remindersEnabled: Boolean,
        nowMs: Long,
    ): HomeFeedInputs = HomeFeedInputs(
        isOnline = online,
        deckWordCount = stats.totalWords,
        dueCount = stats.dueCount,
        dueNext24HoursCount = stats.dueCount,
        newToday = stats.newToday,
        streak = stats.streak,
        reviewedToday = stats.reviewedToday,
        currentHourLocal = ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), ZoneId.systemDefault()).hour,
        recentCapturesCount = 0,
        remindersEnabled = remindersEnabled,
        reminderPromptDismissed = reminderPrompt.hiddenAt(nowMs),
        reminderPromptDismissedForGood = reminderPrompt.dismissedForGood,
        hasOpenedOnMultipleStudyDays = false,
        backupNudgeDismissed = false,
        lastBackupAtMs = null,
        hasWordOfTheDay = wordOfDay != null,
        hasCinemaContent = cinema != null,
        nextDueAtMs = stats.nextDueAtMs,
        announcementText = feedRepository.readCachedFeed()?.announcement?.text?.takeIf { it.isNotBlank() },
        goal = 10,
        nowMs = nowMs,
    )

    private fun currentStudyDay(nowMs: Long): LocalDate =
        studyDayOf(Instant.ofEpochMilli(nowMs), ZoneId.systemDefault(), DEFAULT_STUDY_DAY_START_HOUR)

    private fun formatDateLabel(nowMs: Long): String =
        DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.getDefault())
            .format(ZonedDateTime.ofInstant(Instant.ofEpochMilli(nowMs), ZoneId.systemDefault()))

    private companion object {
        const val DUE_REFRESH_MS = 30_000L
    }
}

internal fun WordOfDayUi.toNewCard(): NewCard = NewCard(
    headword = word,
    meaning = definition.orEmpty(),
    example = example,
    ipa = ipa,
    wordClass = wordClass,
    sourceTitle = "Word of the Day",
    tags = listOf("word-of-day"),
)

private fun DictionaryEntry.toWordDetailModel(fallbackMeaning: String?): DictionaryDetailModel =
    DictionaryDetailModel(
        headword = lemma,
        ipa = ipa,
        partOfSpeech = wordClass?.storageValue,
        difficulty = difficulty,
        senses = senses.map { sense ->
            DictionarySenseModel(
                definition = sense.definition,
                example = sense.example,
                examples = sense.examples,
            )
        },
        synonyms = thesaurus.synonyms,
        antonyms = thesaurus.antonyms,
        fallbackMeaning = fallbackMeaning,
        fallbackWarning = fallbackWarning,
        isKnown = true,
    )
