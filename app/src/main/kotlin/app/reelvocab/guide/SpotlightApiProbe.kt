package app.reelvocab.guide

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import app.reelvocab.core.designsystem.guide.GuideTargetRegistry
import app.reelvocab.core.designsystem.guide.LocalGuideTargetRegistry

internal object SpotlightApiProbe {
    @Composable
    fun probeSpotlightLayer(modifier: Modifier = Modifier) {
        val registry = remember { GuideTargetRegistry() }
        CompositionLocalProvider(LocalGuideTargetRegistry provides registry) {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .semantics {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = "probe"
                    },
            )
        }
    }

    fun probeClearCutout(scope: DrawScope) {
        with(scope) {
            drawRoundRect(
                color = Color.Transparent,
                topLeft = Offset.Zero,
                size = Size(1f, 1f),
                cornerRadius = CornerRadius(1f, 1f),
                blendMode = BlendMode.Clear,
            )
        }
    }

    fun probeTouchBlocking(modifier: Modifier): Modifier = modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            val event = awaitPointerEvent()
            event.changes.forEach { it.consume() }
        }
    }
}
