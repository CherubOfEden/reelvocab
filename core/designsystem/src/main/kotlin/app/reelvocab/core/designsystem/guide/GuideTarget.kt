package app.reelvocab.core.designsystem.guide

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

enum class GuideTargetId {
    MENU,
    BUBBLE,
    ALARM,
    BELL,
}

@Stable
class GuideTargetRegistry {
    private val bounds = mutableStateMapOf<GuideTargetId, Rect>()

    operator fun get(id: GuideTargetId): Rect? = bounds[id]

    fun update(id: GuideTargetId, rect: Rect) {
        if (bounds[id] != rect) {
            bounds[id] = rect
        }
    }

    fun remove(id: GuideTargetId) {
        bounds.remove(id)
    }
}

val LocalGuideTargetRegistry = compositionLocalOf<GuideTargetRegistry?> { null }

fun Modifier.guideTarget(id: GuideTargetId): Modifier = composed {
    val registry = LocalGuideTargetRegistry.current
    if (registry == null) {
        this
    } else {
        DisposableEffect(registry, id) {
            onDispose { registry.remove(id) }
        }
        onGloballyPositioned { coordinates ->
            if (coordinates.isAttached) {
                registry.update(id, coordinates.boundsInRoot())
            }
        }
    }
}
