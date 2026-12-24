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
    BUBBLE,
    ALARM,
    BELL,
}

enum class GuideTargetShape {
    Circle,
    RoundedRect,
}

data class GuideTarget(
    val rect: Rect,
    val shape: GuideTargetShape,
)

@Stable
class GuideTargetRegistry {
    private val targets = mutableStateMapOf<GuideTargetId, GuideTarget>()

    operator fun get(id: GuideTargetId): GuideTarget? = targets[id]

    fun update(id: GuideTargetId, rect: Rect, shape: GuideTargetShape) {
        val target = GuideTarget(rect, shape)
        if (targets[id] != target) {
            targets[id] = target
        }
    }

    fun remove(id: GuideTargetId) {
        targets.remove(id)
    }
}

val LocalGuideTargetRegistry = compositionLocalOf<GuideTargetRegistry?> { null }

fun Modifier.guideTarget(
    id: GuideTargetId,
    shape: GuideTargetShape = GuideTargetShape.RoundedRect,
): Modifier = composed {
    val registry = LocalGuideTargetRegistry.current
    if (registry == null) {
        this
    } else {
        DisposableEffect(registry, id) {
            onDispose { registry.remove(id) }
        }
        onGloballyPositioned { coordinates ->
            if (coordinates.isAttached) {
                registry.update(id, coordinates.boundsInRoot(), shape)
            }
        }
    }
}
