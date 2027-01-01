package app.reelvocab.feature.capture

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.ViewTreeSavedStateRegistryOwner
import app.reelvocab.core.designsystem.component.Reeli
import app.reelvocab.core.designsystem.component.ReeliMood

class ReeliBubbleView(context: Context) : ComposeView(context), LifecycleOwner, SavedStateRegistryOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val handler = Handler(Looper.getMainLooper())
    private var mood by mutableStateOf(ReeliMood.Idle)
    private var animate by mutableStateOf(false)

    private val resetToIdle = Runnable {
        mood = ReeliMood.Idle
        animate = false
    }

    init {
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
        ViewTreeLifecycleOwner.set(this, this)
        ViewTreeSavedStateRegistryOwner.set(this, this)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
        setContent {
            Reeli(
                mood = mood,
                animate = animate,
                showZzz = false,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    fun showIdle() {
        handler.removeCallbacks(resetToIdle)
        mood = ReeliMood.Idle
        animate = false
    }

    fun showHappy() {
        handler.removeCallbacks(resetToIdle)
        mood = ReeliMood.Happy
        animate = true
        handler.postDelayed(resetToIdle, 1200L)
    }

    fun disposeComposition() {
        handler.removeCallbacks(resetToIdle)
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
    }
}
