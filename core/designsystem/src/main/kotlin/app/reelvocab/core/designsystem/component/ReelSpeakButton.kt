package app.reelvocab.core.designsystem.component

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.tts.Availability
import app.reelvocab.core.designsystem.tts.LocalReelSpeaker
import app.reelvocab.core.designsystem.tts.localeFromLanguageTag

@Composable
fun ReelSpeakButton(
    text: String,
    languageTag: String? = null,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val speaker = LocalReelSpeaker.current
    val speakingText by speaker.speaking
    val context = LocalContext.current
    val term = text.trim()
    
    var availability by remember(languageTag) {
        mutableStateOf(speaker.availability(languageTag))
    }
    
    // Only show icon if language is supported
    if (availability == Availability.UNSUPPORTED) {
        return
    }
    
    // Show a small message with download button if voice data is missing
    if (availability == Availability.NEEDS_DOWNLOAD) {
        val languageName = languageTag?.let { 
            localeFromLanguageTag(it)?.getDisplayName(java.util.Locale.ENGLISH) ?: it 
        } ?: "Voice"
        
        Column {
            Text(
                text = "$languageName voice is not installed.",
                style = ReelTheme.type.bodyM,
                color = ReelTheme.colors.textSecondary,
            )
            TextButton(onClick = {
                availability = speaker.availability(languageTag) // refresh
                if (availability == Availability.NEEDS_DOWNLOAD) {
                    showTtsInstallIntent(context)
                } else {
                    speaker.speak(term, languageTag)
                }
            }) {
                Text("Download")
            }
        }
        return
    }
    
    TtsButton(
        onClick = {
            // Speak with optional language
            if (languageTag != null) {
                speaker.speak(term, languageTag)
            } else {
                speaker.speak(term)
            }
        },
        speaking = term.isNotEmpty() && speakingText == term,
        contentDescription = contentDescription,
        modifier = modifier,
    )
}

private fun showTtsInstallIntent(context: Context) {
    try {
        // Try to start the TTS data installer
        val intent = android.content.Intent(android.speech.tts.TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
        context.startActivity(intent)
    } catch (e: android.content.ActivityNotFoundException) {
        // Fallback to TTS settings page
        try {
            val intent = android.content.Intent("com.android.settings.TTS_SETTINGS")
            context.startActivity(intent)
        } catch (e2: android.content.ActivityNotFoundException) {
            // Final fallback: show Toast with settings path
            Toast.makeText(context, "Open phone Settings > Text-to-speech to install voices", Toast.LENGTH_LONG).show()
        }
    }
}