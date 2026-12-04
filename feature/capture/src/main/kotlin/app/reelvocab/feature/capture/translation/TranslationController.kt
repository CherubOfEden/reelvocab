package app.reelvocab.feature.capture.translation

import android.util.Log
import app.reelvocab.core.data.translation.NotUnderstoodException
import app.reelvocab.core.data.translation.TargetLang
import app.reelvocab.core.data.translation.TranslationClient
import app.reelvocab.core.data.translation.TranslationResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class TranslationController(
    private val scope: CoroutineScope,
    private val client: TranslationClient,
    private val textDebounceMs: Long = 600,
    private val customDebounceMs: Long = 700
) {
    private val _state = MutableStateFlow(TranslationUiState())
    val state: StateFlow<TranslationUiState> = _state.asStateFlow()

    private var activeJob: Job? = null
    private var requestIdCounter = 0L
    private val cache = mutableMapOf<Pair<String, TargetLang>, TranslationResult>()
    private var currentTarget: TargetLang = TargetLang.Listed("English")

    fun setInitialTarget(t: TargetLang) {
        currentTarget = t
        _state.update { it.copy(targetShown = getTargetName(t)) }
    }
    
    fun getCurrentTarget(): TargetLang = currentTarget

    fun onTextChanged(text: String) {
        activeJob?.cancel()
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(
                text = text,
                translation = "",
                sourceLanguage = null,
                // Target should remain
                status = TranslationStatus.Idle
            ) }
            return
        }
        _state.update { it.copy(text = text) }
        
        if (state.value.live && trimmed.length >= 2) {
            activeJob = scope.launch {
                delay(textDebounceMs)
                performTranslation(trimmed, currentTarget, force = false)
            }
        }
    }

    fun onTargetChanged(t: TargetLang, submitNow: Boolean = false) {
        currentTarget = t
        _state.update { it.copy(targetShown = getTargetName(t)) }
        
        if (t is TargetLang.Custom) {
            activeJob?.cancel()
            if (submitNow || state.value.live || state.value.status == TranslationStatus.Ready) {
                activeJob = scope.launch {
                    if (!submitNow) delay(customDebounceMs)
                    performTranslation(state.value.text, t, force = false)
                }
            }
        } else if (t is TargetLang.Listed) {
            if (state.value.live || state.value.status == TranslationStatus.Ready) {
                activeJob?.cancel()
                activeJob = scope.launch {
                    performTranslation(state.value.text, t, force = false)
                }
            }
        }
    }

    fun translateNow(text: String? = null) {
        val textToTranslate = (text ?: state.value.text).trim()
        if (textToTranslate.isEmpty()) {
            _state.update { it.copy(status = TranslationStatus.Error, error = "No text to translate") }
            return
        }
        activeJob?.cancel()
        _state.update { it.copy(live = true) }
        activeJob = scope.launch {
            performTranslation(textToTranslate, currentTarget, force = true)
        }
    }

    fun reset() {
        activeJob?.cancel()
        _state.value = TranslationUiState(
            targetShown = getTargetName(currentTarget)
        )
    }

    private suspend fun performTranslation(text: String, target: TargetLang, force: Boolean) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return

        if (!force) {
            val cached = cache[trimmed.lowercase() to target]
            if (cached != null) {
                updateSuccess(cached)
                return
            }
        }

        val rid = ++requestIdCounter
        _state.update { it.copy(status = TranslationStatus.Loading) }

        val result = client.translate(trimmed, target)
        
        if (rid != requestIdCounter) return

        result.onSuccess { res ->
            cache[trimmed.lowercase() to target] = res
            if (cache.size > 50) {
                val firstKey = cache.keys.first()
                cache.remove(firstKey)
            }
            updateSuccess(res)
        }.onFailure { err ->
            _state.update { it.copy(
                status = if (err is NotUnderstoodException) TranslationStatus.NotUnderstood else TranslationStatus.Error,
                translation = "",
                error = err.message
            ) }
        }
    }

    private fun updateSuccess(res: TranslationResult) {
        val src = res.sourceLanguage.takeUnless { it.equals("unknown", ignoreCase = true) }
        val target = res.targetLanguage
        Log.d("TRANSLATE_DEBUG", "updateSuccess called - sourceLanguage from API: '${res.sourceLanguage}', src after filter: '$src'")
        _state.update { it.copy(
            status = TranslationStatus.Ready,
            translation = res.translation,
            sourceLanguage = src,
            targetShown = target,
            alreadyInTarget = src?.equals(target, ignoreCase = true) == true
        ) }
    }

    private fun getTargetName(t: TargetLang): String = when(t) {
        is TargetLang.Listed -> t.englishName
        is TargetLang.Custom -> t.text
    }
}
