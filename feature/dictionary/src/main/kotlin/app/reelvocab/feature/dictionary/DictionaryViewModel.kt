package app.reelvocab.feature.dictionary

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.core.designsystem.component.DictionaryDetailModel
import app.reelvocab.core.designsystem.component.DictionarySenseModel
import app.reelvocab.core.data.cards.SaveToDeck
import app.reelvocab.core.data.enrichment.CloudTranslationService
import app.reelvocab.core.data.home.WordOfTheDaySelector
import app.reelvocab.core.data.stats.studyDayOf
import app.reelvocab.core.domain.model.DictionaryAiException
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.blockedAntonyms
import app.reelvocab.core.domain.model.blockedSynonyms
import app.reelvocab.core.domain.model.DictionaryRepository
import app.reelvocab.core.domain.model.DictionarySense
import app.reelvocab.core.domain.model.Enrichment
import app.reelvocab.core.domain.model.EnrichmentService
import app.reelvocab.core.domain.model.NewCard
import app.reelvocab.core.domain.model.Thesaurus
import app.reelvocab.core.domain.model.TranslationService
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DictionaryUiState(
    val query: String = "",
    val results: List<DictionaryEntry> = emptyList(),
    val searching: Boolean = false,
    val searched: Boolean = false,
    val error: Boolean = false,
    val aiError: Boolean = false,
    val detail: DictionaryDetailModel? = null,
    val detailLoading: Boolean = false,
    val wordOfTheDay: DictionaryEntry? = null,
    val wordOfTheDayLoading: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
)

@HiltViewModel
class DictionaryViewModel @Inject constructor(
    private val dictionary: DictionaryRepository,
    private val saveToDeck: SaveToDeck,
    private val enrichment: EnrichmentService,
    private val cloudTranslation: CloudTranslationService,
    private val translation: TranslationService,
    private val wordOfTheDaySelector: WordOfTheDaySelector,
    private val cards: CardRepository,
    private val clock: Clock,
) : ViewModel() {

    private val _state = MutableStateFlow(DictionaryUiState())
    val state: StateFlow<DictionaryUiState> = _state.asStateFlow()

    private var searchJob: Job? = null
    private var detailJob: Job? = null
    private var translationJob: Job? = null
    private var detailEntry: DictionaryEntry? = null

    fun loadWordOfTheDay() {
        if (_state.value.wordOfTheDayLoading) return
        viewModelScope.launch {
            _state.update { it.copy(wordOfTheDayLoading = true) }
            val entry = try {
                val nowMs = clock.millis()
                val studyDay = studyDayOf(
                    java.time.Instant.ofEpochMilli(nowMs),
                    ZoneId.systemDefault(),
                )
                val deckWordIds = cards.observeCards().first()
                    .map { it.headword.lowercase() }
                    .toSet()
                wordOfTheDaySelector.select(deckWordIds, studyDay, nowMs)?.let { selected ->
                    DictionaryEntry(
                        lemma = selected.word,
                        wordClass = selected.wordClass,
                        ipa = selected.ipa,
                        frequencyRank = null,
                        difficulty = selected.difficulty,
                        senses = listOf(
                            DictionarySense(
                                definition = selected.definition,
                                example = selected.example,
                            ),
                        ),
                        thesaurus = Thesaurus(),
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            _state.update { it.copy(wordOfTheDay = entry, wordOfTheDayLoading = false) }
        }
    }

    fun onQueryChange(value: String) {
        searchJob?.cancel()
        detailJob?.cancel()
        translationJob?.cancel()
        detailEntry = null
        _state.update {
            it.copy(
                query = value,
                searching = false,
                searched = false,
                error = false,
                aiError = false,
                detail = null,
                detailLoading = false,
                saving = false,
                saved = false,
            )
        }
        val term = value.trim()
        if (term.length < 2) {
            _state.update { it.copy(results = emptyList()) }
            return
        }
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            _state.update { current ->
                if (current.query.trim() == term) current.copy(searching = true) else current
            }
            try {
                var matches = dictionary.search(term)
                if (matches.isEmpty() && !term.contains(' ')) {
                    dictionary.lookup(term)?.let { matches = listOf(it) }
                }
                _state.update { current ->
                    if (current.query.trim() == term) {
                        current.copy(
                            results = matches,
                            searching = false,
                            searched = true,
                            error = false,
                            aiError = false,
                        )
                    } else {
                        current
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: DictionaryAiException) {
                _state.update { current ->
                    if (current.query.trim() == term) {
                        current.copy(
                            results = emptyList(),
                            searching = false,
                            searched = true,
                            error = false,
                            aiError = true,
                        )
                    } else {
                        current
                    }
                }
            } catch (error: Exception) {
                _state.update { current ->
                    if (current.query.trim() == term) {
                        current.copy(
                            results = emptyList(),
                            searching = false,
                            searched = true,
                            error = true,
                            aiError = false,
                        )
                    } else {
                        current
                    }
                }
            }
        }
    }

    fun openDetail(entry: DictionaryEntry) {
        detailJob?.cancel()
        translationJob?.cancel()
        detailEntry = entry
        _state.update {
            it.copy(
                detail = entry.toDetailModel(),
                detailLoading = false,
                saving = false,
                saved = false,
            )
        }
    }

    fun openWord(word: String) {
        detailJob?.cancel()
        translationJob?.cancel()
        detailEntry = null
        _state.update {
            it.copy(
                detail = DictionaryDetailModel(headword = word, isKnown = false),
                detailLoading = true,
                saving = false,
                saved = false,
            )
        }
        detailJob = viewModelScope.launch {
            val entry = try {
                dictionary.lookup(word)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            if (entry != null) detailEntry = entry
            _state.update { current ->
                current.copy(
                    detail = entry?.toDetailModel()
                        ?: DictionaryDetailModel(headword = word, isKnown = false),
                    detailLoading = false,
                )
            }
        }
    }

    fun translateDetail() {
        val detail = _state.value.detail ?: return
        val headword = detail.headword.trim()
        if (headword.isEmpty() || detail.translationLoading) return
        translationJob?.cancel()
        _state.update {
            it.copy(
                detail = it.detail?.copy(
                    translation = null,
                    translationLoading = true,
                    translationError = false,
                    translationErrorMessage = null,
                ),
            )
        }
        translationJob = viewModelScope.launch {
            val result = try {
                cloudTranslation.translateWithErrors(headword, "", "English")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                null
            }
            _state.update { current ->
                val active = current.detail
                if (active == null || active.headword != detail.headword) {
                    current
                } else if (result == null) {
                    current.copy(
                        detail = active.copy(
                            translationLoading = false,
                            translationError = true,
                            translationErrorMessage = "Translation failed. Please check your connection or try again later.",
                        ),
                    )
                } else {
                    current.copy(
                        detail = active.copy(
                            translation = result.translation,
                            sourceLanguage = result.sourceLanguage?.takeIf { it != "unknown" },
                            translationLoading = false,
                            translationError = false,
                            translationErrorMessage = null,
                        ),
                    )
                }
            }
        }
    }

    fun saveDetail() {
        val detail = _state.value.detail ?: return
        if (_state.value.saving || _state.value.saved) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val entry = detailEntry
            val bestSense = entry?.pickBestSense()
            val meaning = bestSense?.definition
                ?: detail.senses.firstOrNull()?.definition
                ?: detail.fallbackMeaning
                ?: detail.headword
            val example = bestSense?.allExamples?.firstOrNull()
            try {
                val enriched = if (entry != null) {
                    null
                } else {
                    try {
                        enrichment.enrich(detail.headword, null)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        null
                    }
                }
                saveToDeck(
                    NewCard(
                        headword = entry?.lemma ?: detail.headword,
                        meaning = enriched?.definitions?.firstOrNull()?.definition ?: meaning,
                        example = enriched?.definitions
                            ?.firstNotNullOfOrNull { sense -> sense.example?.trim()?.takeIf { it.isNotEmpty() } }
                            ?: example,
                        ipa = entry?.ipa ?: enriched?.ipa,
                        wordClass = entry?.wordClass ?: enriched?.wordClass,
                        tags = listOf("dictionary"),
                    ),
                )
                detailEntry = null
                _state.update {
                    it.copy(
                        saving = false,
                        saved = true,
                        detail = null,
                        detailLoading = false,
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(saving = false) }
            }
        }
    }

    fun closeDetail() {
        detailJob?.cancel()
        translationJob?.cancel()
        detailEntry = null
        _state.update { it.copy(detail = null, detailLoading = false, saved = false) }
    }

    private companion object {
        const val SEARCH_DEBOUNCE_MS = 220L
    }
}

private fun DictionaryEntry.toDetailModel(): DictionaryDetailModel = DictionaryDetailModel(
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
    vulgarSynonyms = thesaurus.blockedSynonyms(),
    vulgarAntonyms = thesaurus.blockedAntonyms(),
    fallbackMeaning = null,
    fallbackWarning = fallbackWarning,
    isKnown = true,
)
