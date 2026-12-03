package app.reelvocab.feature.capture.translation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TranslationController(
    private val scope: CoroutineScope,
    private val client: TranslationClient,
    private val textDebounceMs: Long = 600,
    private val customDebounceMs: Long = 700
) {
    private val _state = MutableStateFlow(TranslationUiState())
    val state: StateFlow<TranslationUiState> = _state.asStateFlow()

    fun setInitialTarget(t: TargetLang) {}
    fun onTextChanged(text: String) {}
    fun onTargetChanged(t: TargetLang, submitNow: Boolean = false) {}
    fun translateNow() {}
    fun reset() {}
}
