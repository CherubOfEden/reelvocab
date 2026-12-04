package app.reelvocab.core.designsystem.component

import android.content.Context
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.reelvocab.core.designsystem.tts.LocalReelSpeaker
import java.util.Locale

@Composable
fun ReelSpeakButton(
    text: String,
    languageName: String? = null,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val speaker = LocalReelSpeaker.current
    val speakingText by speaker.speaking
    val context = LocalContext.current
    val term = text.trim()
    
    TtsButton(
        onClick = {
            // Speak with optional language
            if (languageName != null) {
                // Check if voice data is available for this language before speaking
                val locale = localeFromLanguageName(languageName)
                if (locale != null) {
                    var ttsReady = false
                    var resultChecked = false
                    val ttsObj = TextToSpeech(context) { status ->
                        ttsReady = status == TextToSpeech.SUCCESS
                        if (ttsReady) {
                            // Delay checking until we're in the right scope
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                val result = ttsObj.isLanguageAvailable(locale)
                                when (result) {
                                    TextToSpeech.LANG_AVAILABLE, TextToSpeech.LANG_COUNTRY_AVAILABLE -> {
                                        // Language is available, speak with it
                                        speaker.speak(term, languageName)
                                    }
                                    TextToSpeech.LANG_MISSING_DATA -> {
                                        // Show notification and fall back to default
                                        Toast.makeText(
                                            context,
                                            "Voice data for $languageName is not installed. " +
                                                "Please install it in Text-to-Speech settings.",
                                            Toast.LENGTH_LONG
                                        ).show()
                                        speaker.speak(term)
                                    }
                                    TextToSpeech.LANG_NOT_SUPPORTED -> {
                                        // Language not supported, use default
                                        speaker.speak(term)
                                    }
                                    else -> speaker.speak(term, languageName)
                                }
                                ttsObj.shutdown()
                            }
                        } else {
                            speaker.speak(term, languageName)
                            ttsObj.shutdown()
                        }
                    }
                } else {
                    speaker.speak(term, languageName)
                }
            } else {
                speaker.speak(term)
            }
        },
        speaking = term.isNotEmpty() && speakingText == term,
        contentDescription = contentDescription,
        modifier = modifier,
    )
}

private fun localeFromLanguageName(languageName: String): Locale? {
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