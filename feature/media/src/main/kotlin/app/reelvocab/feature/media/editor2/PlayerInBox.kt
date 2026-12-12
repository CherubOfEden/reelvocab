package app.reelvocab.feature.media.editor2

import android.graphics.Typeface
import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.reelvocab.core.designsystem.theme.ReelColors
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.media.R
import app.reelvocab.feature.media.editor2.model.Project

@OptIn(UnstableApi::class)
@Composable
fun PlayerInBox(
    uri: String,
    contentW: Int,
    contentH: Int,
    boxWidth: Float,
    boxHeight: Float,
    project: Project,
    colors: ReelColors,
) {
    val context = LocalContext.current
    
    val player = remember(uri) {
        ExoPlayer.Builder(context).build().apply {
            val effectiveUri = if (uri.startsWith("content://") || uri.startsWith("file://")) uri else "file://$uri"
            setMediaItem(MediaItem.fromUri(Uri.parse(effectiveUri)))
            prepare()
            playWhenReady = false
        }
    }

    DisposableEffect(player) {
        onDispose {
            player.release()
        }
    }

    Box(
        modifier = Modifier
            .width(boxWidth.dp)
            .height(boxHeight.dp)
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                val view = LayoutInflater.from(ctx).inflate(R.layout.media_player_view, null) as PlayerView
                view.player = player
                view.useController = false
                view
            },
            update = { view ->
                view.player = player
            },
            modifier = Modifier.fillMaxSize()
        )
        
        // Draw text overlays on top
        Canvas(modifier = Modifier.fillMaxSize()) {
            val frameW = boxWidth
            val frameH = boxHeight
            
            for (text in project.texts) {
                // Calculate text position
                val textHeight = text.sizeFrac * frameH
                val centerX = text.cx * frameW
                val centerY = text.cy * frameH
                
                drawIntoCanvas { canvas ->
                    val paint = android.graphics.Paint().apply {
                        textSize = textHeight
                        isAntiAlias = true
                        color = text.colorArgb
                        if (text.bold) {
                            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                        }
                    }
                    
                    val textBounds = android.graphics.Rect()
                    paint.getTextBounds(text.text, 0, text.text.length, textBounds)
                    val textWidth = textBounds.width().toFloat()
                    
                    canvas.nativeCanvas.drawText(
                        text.text,
                        centerX - textWidth / 2,
                        centerY + textHeight / 3,
                        paint
                    )
                }
            }
        }
    }
}