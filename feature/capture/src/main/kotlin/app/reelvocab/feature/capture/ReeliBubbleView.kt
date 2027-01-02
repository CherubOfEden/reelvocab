package app.reelvocab.feature.capture

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import app.reelvocab.core.designsystem.component.Reeli
import app.reelvocab.core.designsystem.component.ReeliMood

class ReeliBubbleView(context: Context) : ComposeView(context) {
    private val handler = Handler(Looper.getMainLooper())
    private var mood by mutableStateOf(ReeliMood.Idle)
    private var animate by mutableStateOf(false)

    private val resetToIdle = Runnable {
        mood = ReeliMood.Idle
        animate = false
    }

    init {
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            Reeli(
                mood = mood,
                animate = animate,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    fun showIdle() {
        handler.removeCallbacks(resetToIdle)
        mood = ReeliMood.Idle
        animate = false
    }

    fun showListening() {
        handler.removeCallbacks(resetToIdle)
        mood = ReeliMood.Listening
        animate = true
    }

    fun showThinking() {
        handler.removeCallbacks(resetToIdle)
        mood = ReeliMood.Thinking
        animate = true
    }

    fun showHappy() {
        handler.removeCallbacks(resetToIdle)
        mood = ReeliMood.Happy
        animate = true
        handler.postDelayed(resetToIdle, 1200L)
    }

    fun showSleep() {
        handler.removeCallbacks(resetToIdle)
        mood = ReeliMood.Sleep
        animate = false
    }
}