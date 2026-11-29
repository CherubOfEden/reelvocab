package app.reelvocab.feature.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlinx.coroutines.delay

@Composable
fun rememberPlaybackController(enabled: Boolean = true): MediaController? {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<MediaController?>(null) }
    DisposableEffect(context, enabled) {
        if (!enabled) {
            controller = null
            onDispose { }
        } else {
            val future = MediaController.Builder(
                context,
                PlaybackService.sessionToken(context),
            ).buildAsync()
            future.addListener(
                {
                    controller = runCatching { future.get() }.getOrNull()
                },
                ContextCompat.getMainExecutor(context),
            )
            onDispose {
                controller = null
                MediaController.releaseFuture(future)
            }
        }
    }
    return controller
}

@Composable
fun MediaMiniPlayer(
    controller: MediaController?,
    onOpen: (PlayerRoute) -> Unit,
    modifier: Modifier = Modifier,
) {
    var item by remember(controller) { mutableStateOf<MediaItem?>(null) }
    var playing by remember(controller) { mutableStateOf(false) }
    var position by remember(controller) { mutableLongStateOf(0L) }
    var duration by remember(controller) { mutableLongStateOf(0L) }
    val colors = ReelTheme.colors

    DisposableEffect(controller) {
        if (controller == null) {
            onDispose { }
        } else {
            val listener = object : Player.Listener {
                override fun onEvents(player: Player, events: Player.Events) {
                    item = player.currentMediaItem
                    playing = player.isPlaying
                    duration = player.duration.coerceAtLeast(0L)
                    position = player.currentPosition.coerceAtLeast(0L)
                }
            }
            controller.addListener(listener)
            item = controller.currentMediaItem
            playing = controller.isPlaying
            duration = controller.duration.coerceAtLeast(0L)
            position = controller.currentPosition.coerceAtLeast(0L)
            onDispose { controller.removeListener(listener) }
        }
    }

    LaunchedEffect(controller, item) {
        val player = controller ?: return@LaunchedEffect
        while (item != null) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            playing = player.isPlaying
            delay(500L)
        }
    }

    val current = item ?: return
    val uri = current.localConfiguration?.uri?.toString() ?: return
    val title = current.mediaMetadata.title?.toString().orEmpty()
        .ifBlank { uri.substringAfterLast('/') }
    val progress = if (duration > 0L) {
        (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface)
            .clickable {
                onOpen(PlayerRoute(uri = uri, title = title, kind = "audio"))
            }
            .padding(horizontal = ReelTheme.spacing.m, vertical = ReelTheme.spacing.xs),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ReelIcons.Music,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(22.dp),
            )
            Text(
                text = title,
                style = ReelTheme.type.bodyM,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = ReelTheme.spacing.s),
            )
            IconButton(
                onClick = {
                    val player = controller ?: return@IconButton
                    if (player.isPlaying) player.pause() else player.play()
                },
            ) {
                Icon(
                    imageVector = if (playing) ReelIcons.Pause else ReelIcons.Play,
                    contentDescription = stringResource(
                        if (playing) R.string.media_controls_pause else R.string.media_controls_play,
                    ),
                    tint = colors.textPrimary,
                )
            }
            IconButton(
                onClick = {
                    controller?.stop()
                    controller?.clearMediaItems()
                    item = null
                },
            ) {
                Icon(
                    imageVector = ReelIcons.X,
                    contentDescription = stringResource(R.string.media_close),
                    tint = colors.textSecondary,
                )
            }
        }
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = colors.accent,
            trackColor = colors.strokeSubtle,
        )
    }
}
