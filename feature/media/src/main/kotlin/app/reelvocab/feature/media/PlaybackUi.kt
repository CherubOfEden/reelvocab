package app.reelvocab.feature.media

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import app.reelvocab.core.designsystem.component.ReelInlineSearchField
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import kotlinx.coroutines.delay

internal const val KEY_MEDIA_KIND = "media_kind"

private const val QUEUE_ROW_HEIGHT_DP = 52
private const val MAX_QUEUE_ROWS = 6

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
    var currentIndex by remember(controller) { mutableIntStateOf(0) }
    var queueTitles by remember(controller) { mutableStateOf<List<String>>(emptyList()) }
    var expanded by remember { mutableStateOf(false) }
    var queueSearch by rememberSaveable { mutableStateOf("") }
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current

    fun buildTitles(player: Player): List<String> {
        val out = ArrayList<String>(player.mediaItemCount)
        for (i in 0 until player.mediaItemCount) {
            val media = player.getMediaItemAt(i)
            val text = media.mediaMetadata.title?.toString().orEmpty()
            out.add(
                text.ifBlank {
                    media.localConfiguration?.uri?.toString()?.substringAfterLast('/').orEmpty()
                },
            )
        }
        return out
    }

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
                    currentIndex = player.currentMediaItemIndex
                }
            }
            controller.addListener(listener)
            item = controller.currentMediaItem
            playing = controller.isPlaying
            duration = controller.duration.coerceAtLeast(0L)
            position = controller.currentPosition.coerceAtLeast(0L)
            currentIndex = controller.currentMediaItemIndex
            queueTitles = buildTitles(controller)
            onDispose { controller.removeListener(listener) }
        }
    }

    LaunchedEffect(controller, item) {
        val player = controller ?: return@LaunchedEffect
        while (item != null) {
            position = player.currentPosition.coerceAtLeast(0L)
            duration = player.duration.coerceAtLeast(0L)
            playing = player.isPlaying
            currentIndex = player.currentMediaItemIndex
            if (player.mediaItemCount != queueTitles.size) {
                queueTitles = buildTitles(player)
            }
            delay(500L)
        }
    }

    val current = item ?: return
    val uri = current.localConfiguration?.uri?.toString() ?: return
    val title = current.mediaMetadata.title?.toString().orEmpty()
        .ifBlank { uri.substringAfterLast('/') }
    val kind = current.mediaMetadata.extras?.getString(KEY_MEDIA_KIND) ?: "audio"
    val progress = if (duration > 0L) {
        (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    fun extractQueue(): List<PlayerTrack> {
        val player = controller ?: return emptyList()
        val list = mutableListOf<PlayerTrack>()
        for (i in 0 until player.mediaItemCount) {
            val media = player.getMediaItemAt(i)
            val itemUri = media.localConfiguration?.uri?.toString() ?: ""
            val itemTitle = media.mediaMetadata.title?.toString().orEmpty()
            val itemKind = media.mediaMetadata.extras?.getString(KEY_MEDIA_KIND) ?: "audio"
            list.add(PlayerTrack(uri = itemUri, title = itemTitle, kind = itemKind))
        }
        return list
    }

    fun playAt(index: Int) {
        val player = controller ?: return
        if (index !in 0 until player.mediaItemCount) return
        player.seekTo(index, 0L)
        player.play()
        expanded = false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.surface),
    ) {
        if (expanded) {
            val titles = queueTitles
            val query = queueSearch.trim()
            val matches = if (query.isEmpty()) {
                titles.indices.toList()
            } else {
                titles.indices.filter { titles[it].contains(query, ignoreCase = true) }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = ReelTheme.spacing.m, end = ReelTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.media_queue_title),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
                ReelInlineSearchField(
                    value = queueSearch,
                    onValueChange = { queueSearch = it },
                    placeholder = stringResource(R.string.media_queue_search),
                    goDescription = stringResource(R.string.media_search_go),
                    onGo = { keyboard?.hide() },
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = ReelTheme.spacing.s),
                )
                IconButton(onClick = { expanded = false }) {
                    Icon(
                        imageVector = ReelIcons.X,
                        contentDescription = stringResource(R.string.media_close),
                        tint = colors.textSecondary,
                    )
                }
            }
            val rows = titles.size.coerceIn(1, MAX_QUEUE_ROWS)
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((rows * QUEUE_ROW_HEIGHT_DP).dp),
            ) {
                if (matches.isEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.media_queue_no_matches),
                            style = ReelTheme.type.bodyM,
                            color = colors.textSecondary,
                            modifier = Modifier.padding(
                                horizontal = ReelTheme.spacing.m,
                                vertical = ReelTheme.spacing.s,
                            ),
                        )
                    }
                }
                items(matches, key = { it }) { i ->
                    val label = titles.getOrElse(i) { "" }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { playAt(i) }
                            .padding(
                                horizontal = ReelTheme.spacing.m,
                                vertical = ReelTheme.spacing.s,
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (i == currentIndex) ReelIcons.Pause else ReelIcons.Music,
                            contentDescription = null,
                            tint = if (i == currentIndex) colors.accent else colors.textSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = label,
                            style = ReelTheme.type.bodyM,
                            color = if (i == currentIndex) colors.accent else colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ReelTheme.spacing.s, vertical = ReelTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = ReelIcons.Music,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier
                    .size(22.dp)
                    .padding(start = ReelTheme.spacing.xs),
            )
            Text(
                text = title,
                style = ReelTheme.type.bodyM,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = ReelTheme.spacing.s)
                    .clickable {
                        val queue = extractQueue()
                        if (queue.isNotEmpty()) {
                            PlaybackQueueStore.remember(uri, queue, currentIndex)
                            onOpen(
                                PlayerRoute(
                                    uri = uri,
                                    title = title,
                                    kind = kind,
                                    index = currentIndex,
                                ),
                            )
                        } else {
                            onOpen(PlayerRoute(uri = uri, title = title, kind = kind))
                        }
                    },
            )
            IconButton(
                onClick = {
                    val player = controller ?: return@IconButton
                    if (player.hasPreviousMediaItem()) {
                        player.seekTo(player.currentMediaItemIndex - 1, 0L)
                        if (PlayerPreferences.autoPlay(context)) player.play() else player.pause()
                    }
                },
            ) {
                Icon(
                    imageVector = ReelIcons.SkipBack,
                    contentDescription = stringResource(R.string.media_controls_previous),
                    tint = colors.textPrimary,
                )
            }
            IconButton(
                onClick = {
                    val player = controller ?: return@IconButton
                    if (player.isPlaying) {
                        player.pause()
                    } else {
                        val dur = player.duration
                        val atEnd = player.playbackState == Player.STATE_ENDED ||
                            (dur > 0L && player.currentPosition >= dur - 300L)
                        if (atEnd) player.seekTo(player.currentMediaItemIndex, 0L)
                        player.play()
                    }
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
                    val player = controller ?: return@IconButton
                    if (player.hasNextMediaItem()) {
                        player.seekTo(player.currentMediaItemIndex + 1, 0L)
                        if (PlayerPreferences.autoPlay(context)) player.play() else player.pause()
                    }
                },
            ) {
                Icon(
                    imageVector = ReelIcons.SkipForward,
                    contentDescription = stringResource(R.string.media_controls_next),
                    tint = colors.textPrimary,
                )
            }
            IconButton(onClick = { expanded = !expanded }) {
                Icon(
                    imageVector = ReelIcons.ListFilter,
                    contentDescription = stringResource(R.string.media_queue_title),
                    tint = if (expanded) colors.accent else colors.textPrimary,
                )
            }
            IconButton(
                onClick = {
                    controller?.stop()
                    controller?.clearMediaItems()
                    item = null
                    expanded = false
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
