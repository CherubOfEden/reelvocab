package app.reelvocab.guide

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.reelvocab.core.data.guide.GuideState
import app.reelvocab.core.data.guide.GuideStateStore
import app.reelvocab.core.data.guide.GuideStep
import app.reelvocab.core.data.guide.isNewUserForGuide
import app.reelvocab.core.domain.model.CardRepository
import app.reelvocab.core.domain.model.MediaVaultRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class GuideUiState(
    val active: Boolean = false,
    val step: GuideStep = GuideStep.Bubble,
)

private data class GuideSnapshot(
    val guide: GuideState,
    val deckCount: Int,
    val vaultCount: Int,
)

private data class CaptureBaseline(
    val deckCount: Int,
    val vaultCount: Int,
)

@HiltViewModel
class GuideViewModel @Inject constructor(
    private val guideStateStore: GuideStateStore,
    private val cardRepository: CardRepository,
    private val vaultRepository: MediaVaultRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(GuideUiState())
    val state: StateFlow<GuideUiState> = _state.asStateFlow()

    private var persistedState = GuideState()
    private var autoChecked = false
    private var awaitingReset = false
    private var captureBaseline: CaptureBaseline? = null
    private var latestDeckCount: Int? = null
    private var latestVaultCount: Int? = null
    private var persistTail: Job? = null

    init {
        viewModelScope.launch {
            combine(
                guideStateStore.state,
                cardRepository.observeCount(),
                vaultRepository.observeAll(),
            ) { guide, deckCount, vaultItems ->
                GuideSnapshot(guide, deckCount, vaultItems.size)
            }.collect { snapshot -> onSnapshot(snapshot) }
        }
    }

    fun next() {
        val step = _state.value.step
        if (step == GuideStep.Alarm || step == GuideStep.Bell) {
            advanceFrom(step)
        }
    }

    fun onBubbleTurnedOn() {
        advanceFrom(GuideStep.Bubble)
    }

    fun onRemindersHandled() {
        advanceFrom(GuideStep.Reminders)
    }

    fun skip() {
        val current = _state.value
        if (!current.active) return
        val skipped = persistedState.copy(currentStep = current.step).skip()
        persistedState = skipped
        captureBaseline = null
        _state.value = current.copy(active = false)
        persist(skipped)
    }

    fun startGuide() {
        autoChecked = true
        awaitingReset = true
        captureBaseline = null
        persistedState = GuideState()
        _state.value = GuideUiState(active = true, step = GuideStep.Bubble)
        persist(GuideState())
    }

    fun resetGuideState() {
        captureBaseline = null
        persistedState = GuideState()
        val deck = latestDeckCount
        val vault = latestVaultCount
        val knownCounts = deck != null && vault != null
        autoChecked = knownCounts
        val shouldShow = knownCounts && isNewUserForGuide(deck ?: 0, vault ?: 0)
        awaitingReset = shouldShow
        _state.value = GuideUiState(active = shouldShow, step = GuideStep.Bubble)
        persist(GuideState())
    }

    private fun onSnapshot(snapshot: GuideSnapshot) {
        persistedState = snapshot.guide
        latestDeckCount = snapshot.deckCount
        latestVaultCount = snapshot.vaultCount
        val current = _state.value

        if (awaitingReset && current.active && snapshot.guide.isFinished) {
            return
        }
        if (!snapshot.guide.isFinished) {
            awaitingReset = false
        }

        if (snapshot.guide.isFinished) {
            autoChecked = true
            captureBaseline = null
            if (current.active) {
                _state.value = current.copy(active = false)
            }
            return
        }

        if (!current.active && !autoChecked) {
            autoChecked = true
            if (isNewUserForGuide(snapshot.deckCount, snapshot.vaultCount)) {
                _state.value = GuideUiState(
                    active = true,
                    step = snapshot.guide.currentStep,
                )
                if (snapshot.guide.currentStep == GuideStep.Final) {
                    captureBaseline = CaptureBaseline(snapshot.deckCount, snapshot.vaultCount)
                }
            }
        }

        val active = _state.value
        if (!active.active || active.step != GuideStep.Final) return

        val baseline = captureBaseline ?: CaptureBaseline(
            deckCount = snapshot.deckCount,
            vaultCount = snapshot.vaultCount,
        ).also { captureBaseline = it }

        if (snapshot.deckCount > baseline.deckCount || snapshot.vaultCount > baseline.vaultCount) {
            completeGuide()
        }
    }

    private fun advanceFrom(expectedStep: GuideStep) {
        val current = _state.value
        if (!current.active || current.step != expectedStep) return
        val next = persistedState
            .copy(currentStep = expectedStep, completed = false, skipped = false)
            .advance()
        persistedState = next
        if (next.isFinished) {
            captureBaseline = null
            _state.value = current.copy(active = false)
        } else {
            _state.value = current.copy(step = next.currentStep)
            if (next.currentStep == GuideStep.Final) {
                captureBaseline = CaptureBaseline(
                    deckCount = latestDeckCount ?: 0,
                    vaultCount = latestVaultCount ?: 0,
                )
            }
        }
        persist(next)
    }

    private fun completeGuide() {
        val completed = persistedState
            .copy(currentStep = GuideStep.Final, completed = false, skipped = false)
            .advance()
        persistedState = completed
        captureBaseline = null
        _state.value = _state.value.copy(active = false)
        persist(completed)
    }

    private fun persist(state: GuideState) {
        val previous = persistTail
        persistTail = viewModelScope.launch {
            previous?.join()
            guideStateStore.save(state)
        }
    }
}
