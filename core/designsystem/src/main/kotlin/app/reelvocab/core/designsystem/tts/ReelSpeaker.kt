package app.reelvocab.core.designsystem.tts

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.util.Locale

interface ReelSpeaker {
    val speaking: State<String?>

    fun speak(text: String, languageName: String? = null)

    fun stop()
}

val LocalReelSpeaker = staticCompositionLocalOf<ReelSpeaker> { NoopReelSpeaker }

object NoopReelSpeaker : ReelSpeaker {
    private val idle = mutableStateOf<String?>(null)

    override val speaking: State<String?> = idle

    override fun speak(text: String, languageName: String?) = Unit

    override fun stop() = Unit
}

@Composable
fun ProvideReelSpeaker(content: @Composable () -> Unit) {
    val context = LocalContext.current.applicationContext
    val speaker = remember(context) { AndroidReelSpeaker(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, speaker) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) speaker.stop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            speaker.shutdown()
        }
    }

    CompositionLocalProvider(LocalReelSpeaker provides speaker, content = content)
}

private class AndroidReelSpeaker(private val appContext: Context) : ReelSpeaker, TextToSpeech.OnInitListener {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val appContext = context
    private val speakingState = mutableStateOf<String?>(null)
    private var engine: TextToSpeech? = null
    private var ready = false
    private var pendingText: String? = null
    private var pendingLanguage: String? = null
    private var activeUtteranceId: String? = null
    private var utteranceCounter = 0

    override val speaking: State<String?> = speakingState

    init {
        engine = TextToSpeech(appContext, this)
        engine?.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit

                override fun onDone(utteranceId: String?) {
                    finishUtterance(utteranceId)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    finishUtterance(utteranceId)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    finishUtterance(utteranceId)
                }
            },
        )
    }

    override fun onInit(status: Int) {
        mainHandler.post {
            val tts = engine
            if (status != TextToSpeech.SUCCESS || tts == null) {
                tts?.shutdown()
                engine = null
                ready = false
                pendingText = null
                pendingLanguage = null
                activeUtteranceId = null
                speakingState.value = null
                return@post
            }
            // Start with English locale
            val language = tts.setLanguage(Locale.US)
            if (language == TextToSpeech.LANG_MISSING_DATA ||
                language == TextToSpeech.LANG_NOT_SUPPORTED
            ) {
                tts.setLanguage(Locale.getDefault())
            }
            ready = true
            pendingText?.let { text ->
                val lang = pendingLanguage
                pendingText = null
                pendingLanguage = null
                speakNow(text, lang)
            }
        }
    }

    override fun speak(text: String, languageName: String?) {
        val term = text.trim()
        if (term.isEmpty() || engine == null) return
        if (speakingState.value == term) {
            stop()
            return
        }
        stop()
        speakingState.value = term
        if (ready) {
            speakNow(term, languageName)
        } else {
            pendingText = term
            pendingLanguage = languageName
        }
    }

    private fun speakNow(text: String, languageName: String?) {
        val tts = engine
        if (tts == null) {
            activeUtteranceId = null
            speakingState.value = null
            return
        }
        
        val locale = languageName?.let { toLocale(it) }
        
        if (locale != null) {
            val result = tts.isLanguageAvailable(locale)
            when (result) {
                TextToSpeech.LANG_AVAILABLE, TextToSpeech.LANG_COUNTRY_AVAILABLE -> {
                    tts.setLanguage(locale)
                }
                TextToSpeech.LANG_MISSING_DATA -> {
                    // Show Toast to inform user about missing voice data
                    mainHandler.post {
                        Toast.makeText(
                            appContext,
                            "Voice data for $languageName is not installed. " +
                                "Please install it in Text-to-Speech settings.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    tts.setLanguage(Locale.getDefault())
                }
                TextToSpeech.LANG_NOT_SUPPORTED -> {
                    tts.setLanguage(Locale.getDefault())
                }
            }
        }
        
        val id = "reel-${++utteranceCounter}"
        activeUtteranceId = id
        val bundle = Bundle().apply {
            putString("utteranceId", id)
        }
        val result = tts.speak(text, TextToSpeech.QUEUE_FLUSH, bundle, id)
        if (result == TextToSpeech.ERROR) {
            activeUtteranceId = null
            speakingState.value = null
        }
    }

    /**
     * Converts an English language name to a Locale.
     * E.g., "Turkish" -> Locale("tr", "TR"), "French" -> Locale("fr", "FR")
     */
    private fun toLocale(languageName: String): Locale? {
        return when (languageName.lowercase()) {
            "english" -> Locale.US
            "chinese" -> Locale("zh", "CN")
            "french" -> Locale.FRANCE
            "german" -> Locale.GERMANY
            "italian" -> Locale.ITALY
            "japanese" -> Locale.JAPAN
            "korean" -> Locale.KOREA
            "portuguese" -> Locale("pt", "PT")
            "russian" -> Locale("ru", "RU")
            "spanish" -> Locale("es", "ES")
            "turkish" -> Locale("tr", "TR")
            "arabic" -> Locale("ar", "SA")
            "hindi" -> Locale("hi", "IN")
            "greek" -> Locale("el", "GR")
            "dutch" -> Locale("nl", "NL")
            "polish" -> Locale("pl", "PL")
            "swedish" -> Locale("sv", "SE")
            "finnish" -> Locale("fi", "FI")
            "hungarian" -> Locale("hu", "HU")
            "czech" -> Locale("cs", "CZ")
            "romanian" -> Locale("ro", "RO")
            "thai" -> Locale("th", "TH")
            "vietnamese" -> Locale("vi", "VN")
            "indonesian" -> Locale("id", "ID")
            "malay" -> Locale("ms", "MY")
            "hebrew" -> Locale("he", "IL")
            "persian" -> Locale("fa", "IR")
            else -> null
        }
    }

    override fun availability(languageTag: String?): Availability {
        val locale = localeFromLanguageTag(languageTag) ?: return Availability.SPEAK
        val tts = engine ?: return Availability.UNSUPPORTED
        return decideAvailability(tts.isLanguageAvailable(locale))
    }

    override fun stop() {
        pendingText = null
        pendingLanguage = null
        activeUtteranceId = null
        engine?.stop()
        speakingState.value = null
    }

    fun shutdown() {
        stop()
        engine?.shutdown()
        engine = null
        ready = false
    }

    private fun finishUtterance(utteranceId: String?) {
        mainHandler.post {
            if (utteranceId == null || utteranceId == activeUtteranceId) {
                activeUtteranceId = null
                speakingState.value = null
            }
        }
    }
}