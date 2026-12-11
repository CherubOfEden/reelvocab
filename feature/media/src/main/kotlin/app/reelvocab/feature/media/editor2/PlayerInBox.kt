package app.reelvocab.feature.media.editor2

import android.net.Uri
import android.view.LayoutInflater
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.reelvocab.feature.media.R

@OptIn(UnstableApi::class)
@Composable
fun PlayerInBox(
    uri: String,
    contentW: Int,
    contentH: Int,
    boxWidth: Float,
    boxHeight: Float,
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
            .background(Color.Black),
        contentAlignment = Alignment.Center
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
    }
}
