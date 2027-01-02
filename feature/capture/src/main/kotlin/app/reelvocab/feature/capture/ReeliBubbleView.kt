package app.reelvocab.feature.capture

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import app.reelvocab.core.designsystem.component.Reeli
import app.reelvocab.core.designsystem.component.ReeliMood

class ReeliBubbleView(context: Context) : FrameLayout(context), LifecycleOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val handler = Handler(Looper.getMainLooper())
    private var mood by mutableStateOf(ReeliMood.Idle)
    private var animate by mutableStateOf(false)

    private val resetToIdle = Runnable {
        mood = ReeliMood.Idle
        animate = false
    }

    init {
        setViewTreeLifecycleOwner(this)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED

        val composeView = ComposeView(context)
        composeView.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        composeView.setContent {
            Reeli(
                mood = mood,
                animate = animate,
                modifier = Modifier.fillMaxSize(),
            )
        }
        addView(composeView)
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry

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

    fun dispose() {
        handler.removeCallbacks(resetToIdle)
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    }
}