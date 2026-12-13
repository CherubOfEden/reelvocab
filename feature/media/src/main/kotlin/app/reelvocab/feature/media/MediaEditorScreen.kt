package app.reelvocab.feature.media

import app.reelvocab.core.designsystem.icon.ReelIcons

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.view.LayoutInflater
import android.widget.Toast
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelChip
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.VaultKind
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data class EditorRoute(
    val uri: String,
    val title: String,
    val kind: String,
)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MediaEditorScreen(
    route: EditorRoute,
    onBack: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MediaEditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    
    LaunchedEffect(context) {
        ThumbnailCache.init(context)
    }
    BackHandler(onBack = onBack)
    LaunchedEffect(route.uri) {
        viewModel.load(route)
    }
    LaunchedEffect(state.savedUri) {
        if (state.savedUri != null) {
            Toast.makeText(context, R.string.media_editor_saved, Toast.LENGTH_SHORT).show()
            onSaved()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ReelTheme.colors.base)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ReelTheme.spacing.xs, vertical = ReelTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = ReelIcons.ArrowLeft,
                    contentDescription = stringResource(R.string.media_back),
                    tint = ReelTheme.colors.textPrimary,
                )
            }
            Text(
                text = stringResource(R.string.media_editor_title),
                style = ReelTheme.type.titleM,
                color = ReelTheme.colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        when {
            state.loading -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.media_editor_loading),
                        style = ReelTheme.type.bodyM,
                        color = ReelTheme.colors.textSecondary,
                    )
                }
            }

            state.loadError -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.media_editor_failed),
                        style = ReelTheme.type.bodyM,
                        color = ReelTheme.colors.textSecondary,
                    )
                }
            }

            else -> {
                val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
                    android.content.res.Configuration.ORIENTATION_LANDSCAPE
                
                val context = LocalContext.current
                val player = remember(route.uri) { ExoPlayer.Builder(context).build() }

                val clips = state.editState.clips
                val totalDurationMs = state.editState.durationMs

                // Single shared playhead state for both the top progress bar and the bottom frame timeline.
                var playheadMs by remember(route.uri) { mutableStateOf(0L) }
                var playing by remember(route.uri) { mutableStateOf(false) }

                val currentClips by rememberUpdatedState(clips)

                // The player follows the edited timeline: one clipped media item per segment, so
                // deleted gaps are skipped and cuts play back-to-back.
                LaunchedEffect(player, clips, state.kind) {
                    if (state.kind != VaultKind.Video && state.kind != VaultKind.Audio) return@LaunchedEffect
                    if (clips.isEmpty()) return@LaunchedEffect
                    val mediaUri = when {
                        route.uri.startsWith("content://") || route.uri.startsWith("file://") -> android.net.Uri.parse(route.uri)
                        else -> android.net.Uri.parse("file://${route.uri}")
                    }
                    val items = clips.map { clip ->
                        MediaItem.Builder()
                            .setUri(mediaUri)
                            .setClippingConfiguration(
                                MediaItem.ClippingConfiguration.Builder()
                                    .setStartPositionMs(clip.srcStartMs)
                                    .setEndPositionMs(clip.srcEndMs)
                                    .build(),
                            )
                            .build()
                    }
                    val total = clips.sumOf { it.durationMs }
                    val target = playheadMs.coerceIn(0L, total)
                    val (index, offset) = clipOffsetAt(clips, target)
                    val wasPlaying = player.isPlaying
                    player.setMediaItems(items, index, offset)
                    player.prepare()
                    player.playWhenReady = wasPlaying
                    playheadMs = target
                }

                DisposableEffect(player) {
                    onDispose { player.release() }
                }

                // Poll the timeline position from the segment playlist.
                LaunchedEffect(player, state.kind) {
                    if (state.kind != VaultKind.Video && state.kind != VaultKind.Audio) return@LaunchedEffect
                    while (true) {
                        val cs = currentClips
                        playing = player.isPlaying
                        if (cs.isNotEmpty()) {
                            val idx = player.currentMediaItemIndex.coerceIn(0, cs.lastIndex)
                            val prefix = cs.take(idx).sumOf { it.durationMs }
                            val total = cs.sumOf { it.durationMs }
                            if (player.isPlaying) {
                                playheadMs = (prefix + player.currentPosition).coerceIn(0L, total)
                            }
                        }
                        delay(33L)
                    }
                }

                val onSeek: (Long) -> Unit = { ms ->
                    val cs = clips
                    val total = cs.sumOf { it.durationMs }
                    val clamped = ms.coerceIn(0L, total.coerceAtLeast(0L))
                    playheadMs = clamped
                    if ((state.kind == VaultKind.Video || state.kind == VaultKind.Audio) && cs.isNotEmpty()) {
                        val (index, offset) = clipOffsetAt(cs, clamped)
                        player.seekTo(index, offset)
                    }
                }
                val onPause: () -> Unit = {
                    if (player.isPlaying) player.pause()
                }
                val onPlayPause: () -> Unit = {
                    if (player.isPlaying) {
                        player.pause()
                    } else {
                        if (totalDurationMs > 0L && playheadMs >= totalDurationMs - 50L) {
                            onSeek(0L)
                        } else {
                            onSeek(playheadMs)
                        }
                        player.play()
                    }
                }

                if (isLandscape) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = ReelTheme.spacing.screenH),
                        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                    ) {
                        Box(modifier = Modifier.fillMaxHeight().weight(1f)) {
                            EditorPreview(
                                uri = route.uri,
                                title = state.title.ifBlank { route.title },
                                kind = state.kind,
                                cropRect = state.cropRect,
                                cropEnabled = state.crop != EditorCrop.Original,
                                sourceWidth = state.sourceWidth,
                                sourceHeight = state.sourceHeight,
                                onCropRectChange = viewModel::setCropRect,
                                player = player,
                                playheadMs = playheadMs,
                                durationMs = totalDurationMs,
                                playing = playing,
                                onPlayPause = onPlayPause,
                                onSeek = onSeek,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                        ) {
                            EditorControlsContent(
                                state = state,
                                viewModel = viewModel,
                                route = route,
                                player = player,
                                playheadMs = playheadMs,
                                durationMs = totalDurationMs,
                                playing = playing,
                                onSeek = onSeek,
                                onPause = onPause,
                                onPlayPause = onPlayPause,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = ReelTheme.spacing.screenH),
                        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        ) {
                            EditorPreview(
                                uri = route.uri,
                                title = state.title.ifBlank { route.title },
                                kind = state.kind,
                                cropRect = state.cropRect,
                                cropEnabled = state.crop != EditorCrop.Original,
                                sourceWidth = state.sourceWidth,
                                sourceHeight = state.sourceHeight,
                                onCropRectChange = viewModel::setCropRect,
                                player = player,
                                playheadMs = playheadMs,
                                durationMs = totalDurationMs,
                                playing = playing,
                                onPlayPause = onPlayPause,
                                onSeek = onSeek,
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                        ) {
                            EditorControlsContent(
                                state = state,
                                viewModel = viewModel,
                                route = route,
                                player = player,
                                playheadMs = playheadMs,
                                durationMs = totalDurationMs,
                                playing = playing,
                                onSeek = onSeek,
                                onPause = onPause,
                                onPlayPause = onPlayPause,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorControlsContent(
    state: MediaEditorUiState,
    viewModel: MediaEditorViewModel,
    route: EditorRoute,
    player: ExoPlayer?,
    playheadMs: Long,
    durationMs: Long,
    playing: Boolean,
    onSeek: (Long) -> Unit,
    onPause: () -> Unit,
    onPlayPause: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
    ) {
        if (state.kind != VaultKind.Image) {
            TimelineView(
                uri = state.uri,
                kind = state.kind,
                editState = state.editState,
                selectedClipIndex = state.selectedClipIndex,
                onSelectClip = { viewModel.selectClip(it) },
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                playheadMs = playheadMs,
                durationMs = if (durationMs > 0L) durationMs else state.editState.durationMs,
                playing = playing,
                onSeek = onSeek,
                onPause = onPause,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
            ) {
                // Split/Delete tool cells
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EditorToolButton(
                        iconRes = R.drawable.ic_editor_split,
                        label = stringResource(R.string.editor_split),
                        contentDescription = "Split at the line",
                        enabled = true,
                        onClick = { viewModel.splitAtPlayhead(playheadMs) },
                    )
                    EditorToolButton(
                        iconRes = R.drawable.ic_editor_delete,
                        label = stringResource(R.string.editor_delete),
                        contentDescription = "Delete selected",
                        enabled = state.editState.clips.size > 1,
                        onClick = { viewModel.deleteSelected() },
                    )
                }
            }
        }

        if (state.kind != VaultKind.Audio) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
            ) {
                Text(
                    text = stringResource(R.string.media_editor_crop),
                    style = ReelTheme.type.label,
                    color = ReelTheme.colors.textSecondary,
                    modifier = Modifier.padding(end = ReelTheme.spacing.m),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
            ) {
                EditorCrop.entries.forEach { crop ->
                    if (crop == EditorCrop.Free) {
                        ReelChip(
                            text = stringResource(R.string.editor_crop),
                            selected = state.crop == crop,
                            onClick = { viewModel.setCrop(crop) },
                            leadingPainter = painterResource(R.drawable.ic_editor_crop),
                            leadingIconSize = 20.dp,
                        )
                    } else {
                        ReelChip(
                            text = stringResource(crop.labelRes()),
                            selected = state.crop == crop,
                            onClick = { viewModel.setCrop(crop) },
                        )
                    }
                }
            }
        }

        if (state.exporting) {
            Text(
                text = stringResource(R.string.media_editor_exporting, state.progress),
                style = ReelTheme.type.bodyM,
                color = ReelTheme.colors.textSecondary,
            )
            LinearProgressIndicator(
                progress = { state.progress / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = ReelTheme.colors.accent,
                trackColor = ReelTheme.colors.strokeSubtle,
            )
        }

        if (state.error) {
            Text(
                text = stringResource(R.string.media_editor_failed),
                style = ReelTheme.type.bodyM,
                color = ReelTheme.colors.error,
            )
        }

        Text(
            text = stringResource(R.string.media_editor_keep_original),
            style = ReelTheme.type.label,
            color = ReelTheme.colors.textTertiary,
        )
        ReelButton(
            text = stringResource(R.string.media_editor_save),
            onClick = viewModel::export,
            loading = state.exporting,
            enabled = !state.exporting,
        )
        Spacer(Modifier.height(ReelTheme.spacing.xl))
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun EditorPreview(
    uri: String,
    title: String,
    kind: VaultKind,
    cropRect: CropRect,
    cropEnabled: Boolean,
    sourceWidth: Int,
    sourceHeight: Int,
    onCropRectChange: (CropRect) -> Unit,
    player: ExoPlayer?,
    playheadMs: Long,
    durationMs: Long,
    playing: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.card)
    when (kind) {
        VaultKind.Video -> VideoPreview(
            uri = uri,
            shape = shape,
            cropRect = cropRect,
            cropEnabled = cropEnabled,
            sourceWidth = sourceWidth,
            sourceHeight = sourceHeight,
            onCropRectChange = onCropRectChange,
            player = player,
            playheadMs = playheadMs,
            durationMs = durationMs,
            playing = playing,
            onPlayPause = onPlayPause,
            onSeek = onSeek,
        )

        VaultKind.Audio -> AudioPreview(
            uri = uri,
            title = title,
            shape = shape,
            player = player,
            playheadMs = playheadMs,
            durationMs = durationMs,
            playing = playing,
            onPlayPause = onPlayPause,
            onSeek = onSeek,
        )

        VaultKind.Image -> {
            val context = LocalContext.current
            var bitmap by remember(uri) { mutableStateOf<Bitmap?>(null) }
            LaunchedEffect(uri) { bitmap = decodePreview(context, uri) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(colors.elevated),
                contentAlignment = Alignment.Center,
            ) {
                bitmap?.let { image ->
                    Image(
                        bitmap = image.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } ?: Icon(
                    imageVector = ReelIcons.Clapperboard,
                    contentDescription = null,
                    tint = colors.textTertiary,
                    modifier = Modifier.size(40.dp),
                )
                if (cropEnabled) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val contentSize = fitContentSize(sourceWidth, sourceHeight, maxWidth, maxHeight)
                        Box(
                            modifier = Modifier
                                .size(contentSize.width, contentSize.height)
                                .align(Alignment.Center),
                        ) {
                            CropOverlay(
                                rect = cropRect,
                                onRectChange = onCropRectChange,
                            )
                        }
                    }
                }
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoPreview(
    uri: String,
    shape: RoundedCornerShape,
    cropRect: CropRect,
    cropEnabled: Boolean,
    sourceWidth: Int,
    sourceHeight: Int,
    onCropRectChange: (CropRect) -> Unit,
    player: ExoPlayer?,
    playheadMs: Long,
    durationMs: Long,
    playing: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val activePlayer = player ?: remember(uri) { ExoPlayer.Builder(context).build().apply {
        val parsedUri = when {
            uri.startsWith("content://") || uri.startsWith("file://") -> android.net.Uri.parse(uri)
            else -> android.net.Uri.parse("file://$uri")
        }
        setMediaItem(MediaItem.fromUri(parsedUri))
        prepare()
        playWhenReady = false
        repeatMode = Player.REPEAT_MODE_OFF
    } }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .clip(shape)
                .background(colors.elevated),
        ) {
            AndroidView(
                factory = { viewContext ->
                    val view = LayoutInflater.from(viewContext)
                        .inflate(R.layout.media_player_view, null) as PlayerView
                    view.apply {
                        this.player = activePlayer
                        keepScreenOn = true
                    }
                },
                update = { view -> view.player = activePlayer },
                modifier = Modifier.fillMaxSize(),
            )
            if (cropEnabled) {
                // Constrain the crop overlay to the actual video content rect (ignore letterbox bars).
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val contentSize = fitContentSize(sourceWidth, sourceHeight, maxWidth, maxHeight)
                    Box(
                        modifier = Modifier
                            .size(contentSize.width, contentSize.height)
                            .align(Alignment.Center),
                    ) {
                        CropOverlay(
                            rect = cropRect,
                            onRectChange = onCropRectChange,
                        )
                    }
                }
            }
        }
        PlaybackControls(
            positionMs = playheadMs,
            durationMs = durationMs,
            playing = playing,
            onPlayPause = onPlayPause,
            onSeek = onSeek,
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun AudioPreview(
    uri: String,
    title: String,
    shape: RoundedCornerShape,
    player: ExoPlayer?,
    playheadMs: Long,
    durationMs: Long,
    playing: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val activePlayer = player ?: remember(uri) { ExoPlayer.Builder(context).build().apply {
        val parsedUri = when {
            uri.startsWith("content://") || uri.startsWith("file://") -> android.net.Uri.parse(uri)
            else -> android.net.Uri.parse("file://$uri")
        }
        setMediaItem(MediaItem.fromUri(parsedUri))
        prepare()
        playWhenReady = false
    } }

    Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.elevated)
                .padding(ReelTheme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
        ) {
            Icon(
                imageVector = ReelIcons.AudioLines,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(40.dp),
            )
            Text(
                text = title,
                style = ReelTheme.type.bodyL,
                color = colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        PlaybackControls(
            positionMs = playheadMs,
            durationMs = durationMs,
            playing = playing,
            onPlayPause = onPlayPause,
            onSeek = onSeek,
        )
    }
}

@Composable
private fun PlaybackControls(
    positionMs: Long,
    durationMs: Long,
    playing: Boolean,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
) {
    val colors = ReelTheme.colors
    val duration = durationMs.coerceAtLeast(1L)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
    ) {
        IconButton(onClick = onPlayPause) {
            Icon(
                imageVector = if (playing) ReelIcons.Pause else ReelIcons.Play,
                contentDescription = stringResource(
                    if (playing) R.string.media_editor_pause else R.string.media_editor_play,
                ),
                tint = colors.accent,
            )
        }
        Slider(
            value = positionMs.coerceIn(0L, duration).toFloat(),
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..duration.toFloat(),
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatEditorTime(positionMs),
            style = ReelTheme.type.mono,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun CropOverlay(
    rect: CropRect,
    onRectChange: (CropRect) -> Unit,
) {
    val colors = ReelTheme.colors
    val density = LocalDensity.current
    val handleRadius = with(density) { 32.dp.toPx() }
    val handleVisualRadius = with(density) { 7.dp.toPx() }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }
    val currentRect by rememberUpdatedState(rect)
    val currentOnRectChange by rememberUpdatedState(onRectChange)

    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { viewSize = it }
            .pointerInput(viewSize, handleRadius) {
                if (viewSize.width <= 0 || viewSize.height <= 0) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var frame = currentRect
                    val handle = nearestHandle(
                        frame,
                        down.position,
                        viewSize,
                        handleRadius,
                    ) ?: return@awaitEachGesture
                    down.consume()
                    val pointerId = down.id
                    while (true) {
                        val change = awaitPointerEvent()
                            .changes
                            .firstOrNull { it.id == pointerId }
                            ?: break
                        if (!change.pressed) break
                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            frame = frame.dragHandle(
                                handle = handle,
                                dx = delta.x / viewSize.width,
                                dy = delta.y / viewSize.height,
                            )
                            currentOnRectChange(frame)
                            change.consume()
                        }
                    }
                }
            },
    ) {
        val left = rect.left * size.width
        val top = rect.top * size.height
        val right = rect.right * size.width
        val bottom = rect.bottom * size.height
        val shade = colors.cropScrim
        drawRect(shade, topLeft = Offset.Zero, size = Size(size.width, top))
        drawRect(shade, topLeft = Offset(0f, bottom), size = Size(size.width, size.height - bottom))
        drawRect(shade, topLeft = Offset(0f, top), size = Size(left, bottom - top))
        drawRect(
            shade,
            topLeft = Offset(right, top),
            size = Size(size.width - right, bottom - top),
        )
        drawRect(
            color = ComposeColor.White,
            topLeft = Offset(left, top),
            size = Size((right - left).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
            style = Stroke(width = 2.dp.toPx()),
        )
        for (step in 1..2) {
            val x = left + (right - left) * step / 3f
            val y = top + (bottom - top) * step / 3f
            drawLine(
                color = ComposeColor.White.copy(alpha = 0.45f),
                start = Offset(x, top),
                end = Offset(x, bottom),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = ComposeColor.White.copy(alpha = 0.45f),
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1.dp.toPx(),
            )
        }
        cropHandleCenters(rect, size).forEach { (handle, point) ->
            val radius = if (handle.isCorner) handleVisualRadius else handleVisualRadius * 0.72f
            drawCircle(
                color = ComposeColor.Black.copy(alpha = 0.55f),
                radius = radius + 1.5.dp.toPx(),
                center = point,
            )
            drawCircle(
                color = colors.accent,
                radius = radius,
                center = point,
            )
        }
    }
}

private enum class CropHandle {
    Left,
    Top,
    Right,
    Bottom,
    TopLeft,
    TopRight,
    BottomLeft,
    BottomRight,
    ;

    val isCorner: Boolean
        get() = this == TopLeft || this == TopRight || this == BottomLeft || this == BottomRight
}

private fun cropHandleCenters(
    rect: CropRect,
    size: Size,
): List<Pair<CropHandle, Offset>> {
    val left = rect.left * size.width
    val top = rect.top * size.height
    val right = rect.right * size.width
    val bottom = rect.bottom * size.height
    val centerX = (left + right) / 2f
    val centerY = (top + bottom) / 2f
    return listOf(
        CropHandle.TopLeft to Offset(left, top),
        CropHandle.TopRight to Offset(right, top),
        CropHandle.BottomLeft to Offset(left, bottom),
        CropHandle.BottomRight to Offset(right, bottom),
        CropHandle.Top to Offset(centerX, top),
        CropHandle.Bottom to Offset(centerX, bottom),
        CropHandle.Left to Offset(left, centerY),
        CropHandle.Right to Offset(right, centerY),
    )
}

private fun nearestHandle(
    rect: CropRect,
    offset: Offset,
    size: IntSize,
    threshold: Float,
): CropHandle? {
    val left = rect.left * size.width
    val top = rect.top * size.height
    val right = rect.right * size.width
    val bottom = rect.bottom * size.height
    val cornerThreshold = threshold * 1.25f
    val nearLeft = offset.x in (left - threshold)..(left + threshold)
    val nearRight = offset.x in (right - threshold)..(right + threshold)
    val nearTop = offset.y in (top - threshold)..(top + threshold)
    val nearBottom = offset.y in (bottom - threshold)..(bottom + threshold)
    val cornerLeft = offset.x in (left - cornerThreshold)..(left + cornerThreshold)
    val cornerRight = offset.x in (right - cornerThreshold)..(right + cornerThreshold)
    val cornerTop = offset.y in (top - cornerThreshold)..(top + cornerThreshold)
    val cornerBottom = offset.y in (bottom - cornerThreshold)..(bottom + cornerThreshold)

    return when {
        cornerLeft && cornerTop -> CropHandle.TopLeft
        cornerRight && cornerTop -> CropHandle.TopRight
        cornerLeft && cornerBottom -> CropHandle.BottomLeft
        cornerRight && cornerBottom -> CropHandle.BottomRight
        nearTop && offset.x in left..right -> CropHandle.Top
        nearBottom && offset.x in left..right -> CropHandle.Bottom
        nearLeft && offset.y in top..bottom -> CropHandle.Left
        nearRight && offset.y in top..bottom -> CropHandle.Right
        else -> null
    }
}

private fun CropRect.dragHandle(
    handle: CropHandle,
    dx: Float,
    dy: Float,
): CropRect {
    val minSize = MIN_CROP_SIZE
    val safeLeft = left.coerceIn(0f, 1f - minSize)
    val safeTop = top.coerceIn(0f, 1f - minSize)
    val safeRight = right.coerceIn(safeLeft + minSize, 1f)
    val safeBottom = bottom.coerceIn(safeTop + minSize, 1f)
    return when (handle) {
        CropHandle.Left -> CropRect(
            left = (safeLeft + dx).coerceIn(0f, safeRight - minSize),
            top = safeTop,
            right = safeRight,
            bottom = safeBottom,
        )

        CropHandle.Top -> CropRect(
            left = safeLeft,
            top = (safeTop + dy).coerceIn(0f, safeBottom - minSize),
            right = safeRight,
            bottom = safeBottom,
        )

        CropHandle.Right -> CropRect(
            left = safeLeft,
            top = safeTop,
            right = (safeRight + dx).coerceIn(safeLeft + minSize, 1f),
            bottom = safeBottom,
        )

        CropHandle.Bottom -> CropRect(
            left = safeLeft,
            top = safeTop,
            right = safeRight,
            bottom = (safeBottom + dy).coerceIn(safeTop + minSize, 1f),
        )

        CropHandle.TopLeft -> CropRect(
            left = (safeLeft + dx).coerceIn(0f, safeRight - minSize),
            top = (safeTop + dy).coerceIn(0f, safeBottom - minSize),
            right = safeRight,
            bottom = safeBottom,
        )

        CropHandle.TopRight -> CropRect(
            left = safeLeft,
            top = (safeTop + dy).coerceIn(0f, safeBottom - minSize),
            right = (safeRight + dx).coerceIn(safeLeft + minSize, 1f),
            bottom = safeBottom,
        )

        CropHandle.BottomLeft -> CropRect(
            left = (safeLeft + dx).coerceIn(0f, safeRight - minSize),
            top = safeTop,
            right = safeRight,
            bottom = (safeBottom + dy).coerceIn(safeTop + minSize, 1f),
        )

        CropHandle.BottomRight -> CropRect(
            left = safeLeft,
            top = safeTop,
            right = (safeRight + dx).coerceIn(safeLeft + minSize, 1f),
            bottom = (safeBottom + dy).coerceIn(safeTop + minSize, 1f),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimelineView(
    uri: String,
    kind: VaultKind,
    editState: EditState,
    selectedClipIndex: Int,
    onSelectClip: (Int) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    playheadMs: Long,
    durationMs: Long,
    playing: Boolean,
    onSeek: (Long) -> Unit,
    onPause: () -> Unit,
) {
    val colors = ReelTheme.colors
    val density = LocalDensity.current
    val itemWidth = 60.dp
    val itemWidthPx = with(density) { itemWidth.toPx() }

    val effectiveDuration = durationMs.coerceAtLeast(editState.durationMs).coerceAtLeast(1L)
    val totalFrames = ((effectiveDuration + 999L) / 1000L).toInt().coerceAtLeast(1)
    val contentWidthPx = totalFrames * itemWidthPx

    val clampedPlayhead = playheadMs.coerceIn(0L, effectiveDuration)
    val fraction = clampedPlayhead.toFloat() / effectiveDuration.toFloat()

    // One source timestamp per whole second across the (possibly edited) timeline.
    val frameTimes = remember(totalFrames, editState.clips) {
        LongArray(totalFrames) { i ->
            editState.timelineToSource(i * 1000L)?.second
                ?: editState.clips.firstOrNull()?.srcStartMs
                ?: 0L
        }
    }

    // Observable bitmap store so the Canvas repaints as frames finish loading.
    val bitmaps = remember(uri) { mutableStateMapOf<Long, ImageBitmap>() }
    LaunchedEffect(uri, totalFrames, editState.clips) {
        for (t in frameTimes.distinct()) {
            if (!bitmaps.containsKey(t)) {
                ThumbnailCache.getThumbnail(uri, t)?.let { bitmaps[t] = it.asImageBitmap() }
            }
        }
    }

    val currentPlayhead by rememberUpdatedState(clampedPlayhead)
    val currentTotal by rememberUpdatedState(effectiveDuration)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val currentOnPause by rememberUpdatedState(onPause)
    val currentFraction by rememberUpdatedState(fraction)
    val currentContentWidthPx by rememberUpdatedState(contentWidthPx)
    val currentClips by rememberUpdatedState(editState.clips)
    val currentOnSelect by rememberUpdatedState(onSelectClip)

    // Timeline prefix per clip, used to draw the selection highlight.
    val clipPrefix = remember(editState.clips) {
        LongArray(editState.clips.size + 1).also { arr ->
            for (i in editState.clips.indices) arr[i + 1] = arr[i] + editState.clips[i].durationMs
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
    ) {
        // Counter + undo/redo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onUndo, enabled = editState.history.isNotEmpty()) {
                Icon(
                    painter = painterResource(R.drawable.ic_editor_undo),
                    contentDescription = "Undo",
                    modifier = Modifier.size(24.dp),
                    tint = if (editState.history.isNotEmpty()) colors.textPrimary else colors.textPrimary.copy(alpha = 0.38f),
                )
            }
            Text(
                text = formatEditorTime(clampedPlayhead),
                style = ReelTheme.type.mono.copy(fontSize = 12.sp),
                color = colors.gold,
                modifier = Modifier
                    .background(colors.elevated.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
            IconButton(onClick = onRedo, enabled = editState.redoStack.isNotEmpty()) {
                Icon(
                    painter = painterResource(R.drawable.ic_editor_redo),
                    contentDescription = "Redo",
                    modifier = Modifier.size(24.dp),
                    tint = if (editState.redoStack.isNotEmpty()) colors.textPrimary else colors.textPrimary.copy(alpha = 0.38f),
                )
            }
        }

        // Ruler numbers/dots, strictly ABOVE the timeline box, scrolling with the strip.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp),
        ) {
            val paint = android.graphics.Paint().apply {
                color = android.graphics.Color.WHITE
                textSize = 10.dp.toPx()
                textAlign = android.graphics.Paint.Align.CENTER
                isAntiAlias = true
            }
            // Absolute left edge of the strip: at fraction 0 it equals width/2 (the split line).
            val stripLeft = size.width / 2f - fraction * contentWidthPx
            val baselineY = 13.dp.toPx()
            val dotY = baselineY - 5.dp.toPx()
            for (i in 0..totalFrames) {
                val x = stripLeft + i * itemWidthPx
                if (x >= -40f && x <= size.width + 40f) {
                    if (i % 2 == 0) {
                        drawContext.canvas.nativeCanvas.drawText(i.toString(), x, baselineY, paint)
                    } else {
                        drawCircle(
                            color = ComposeColor.Gray,
                            radius = 1.6.dp.toPx(),
                            center = Offset(x, dotY),
                        )
                    }
                }
            }
        }

        // Filmstrip drawn directly in absolute coordinates: x=0 is the true left edge.
        // At fraction 0 the first frame's left edge lands exactly on the center split line.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(ReelTheme.radius.card))
                .background(colors.elevated)
                .pointerInput(contentWidthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Touching the timeline pauses playback immediately.
                        currentOnPause()
                        val startPlayhead = currentPlayhead
                        var accumulated = 0f
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val dx = change.positionChange().x
                            if (dx != 0f) {
                                accumulated += dx
                                if (kotlin.math.abs(accumulated) > viewConfiguration.touchSlop) moved = true
                                // Dragging right moves earlier; dragging left moves later.
                                val deltaMs = (accumulated / contentWidthPx * currentTotal.toFloat()).toLong()
                                val newMs = (startPlayhead - deltaMs).coerceIn(0L, currentTotal)
                                currentOnSeek(newMs)
                                change.consume()
                            }
                        }
                        if (!moved) {
                            // A tap (not a drag) selects the segment under the finger.
                            val stripLeft = size.width / 2f - currentFraction * currentContentWidthPx
                            val tappedMs = ((down.position.x - stripLeft) / currentContentWidthPx * currentTotal)
                                .toLong()
                                .coerceIn(0L, currentTotal)
                            currentOnSelect(clipIndexAt(currentClips, tappedMs))
                        }
                    }
                },
        ) {
            val cellH = size.height
            val cellW = itemWidthPx
            val splitX = size.width / 2f
            val stripLeft = splitX - fraction * contentWidthPx

            for (i in 0 until totalFrames) {
                val left = stripLeft + i * cellW
                if (left + cellW < 0f || left > size.width) continue
                val bmp = bitmaps[frameTimes[i]]
                if (bmp != null) {
                    // Center-crop the thumbnail to fill the cell.
                    val scale = maxOf(cellW / bmp.width, cellH / bmp.height)
                    val srcW = (cellW / scale).roundToInt().coerceIn(1, bmp.width)
                    val srcH = (cellH / scale).roundToInt().coerceIn(1, bmp.height)
                    drawImage(
                        image = bmp,
                        srcOffset = IntOffset((bmp.width - srcW) / 2, (bmp.height - srcH) / 2),
                        srcSize = IntSize(srcW, srcH),
                        dstOffset = IntOffset(left.roundToInt(), 0),
                        dstSize = IntSize(cellW.roundToInt(), cellH.roundToInt()),
                    )
                } else {
                    drawRect(color = colors.elevated, topLeft = Offset(left, 0f), size = Size(cellW, cellH))
                    if (kind == VaultKind.Audio) {
                        // Placeholder for audio waveform
                        val waveLines = 8
                        val waveW = cellW / waveLines
                        for (w in 0 until waveLines) {
                            val h = (cellH * (0.3f + 0.4f * kotlin.random.Random(i * waveLines + w).nextFloat()))
                            drawLine(
                                color = colors.strokeSubtle,
                                start = Offset(left + w * waveW + waveW/2, (cellH - h) / 2),
                                end = Offset(left + w * waveW + waveW/2, (cellH + h) / 2),
                                strokeWidth = 2.dp.toPx(),
                            )
                        }
                    }
                }
                // Thin separator between seconds.
                drawRect(color = colors.strokeSubtle, topLeft = Offset(left, 0f), size = Size(1f, cellH))
            }

            // Highlight the currently selected segment.
            val timelineTotal = editState.durationMs
            if (timelineTotal > 0L && selectedClipIndex in editState.clips.indices) {
                val startTl = clipPrefix[selectedClipIndex].toFloat() / timelineTotal
                val endTl = clipPrefix[selectedClipIndex + 1].toFloat() / timelineTotal
                val hlStart = stripLeft + startTl * contentWidthPx
                val hlWidth = (endTl - startTl) * contentWidthPx
                drawRect(
                    color = colors.accent.copy(alpha = 0.22f),
                    topLeft = Offset(hlStart, 0f),
                    size = Size(hlWidth, cellH),
                )
                drawRect(
                    color = colors.accent,
                    topLeft = Offset(hlStart, 0f),
                    size = Size(hlWidth, cellH),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }

            // Cut marks at segment boundaries.
            if (timelineTotal > 0L && editState.clips.size > 1) {
                for (b in 1 until editState.clips.size) {
                    val boundaryX = stripLeft + clipPrefix[b].toFloat() / timelineTotal * contentWidthPx
                    drawRect(
                        color = colors.textPrimary,
                        topLeft = Offset(boundaryX - 1f, 0f),
                        size = Size(2f, cellH),
                    )
                }
            }

            // Fixed split line at the center of the container.
            drawRect(
                color = colors.gold,
                topLeft = Offset(splitX - 1.dp.toPx(), 0f),
                size = Size(2.dp.toPx(), cellH),
            )
        }
    }
}

private fun clipOffsetAt(clips: List<Clip>, timelineMs: Long): Pair<Int, Long> {
    if (clips.isEmpty()) return 0 to 0L
    var accumulated = 0L
    for ((index, clip) in clips.withIndex()) {
        val end = accumulated + clip.durationMs
        if (timelineMs < end || index == clips.lastIndex) {
            return index to (timelineMs - accumulated).coerceIn(0L, clip.durationMs)
        }
        accumulated = end
    }
    return 0 to 0L
}

private fun clipIndexAt(clips: List<Clip>, timelineMs: Long): Int =
    clipOffsetAt(clips, timelineMs).first

// Largest rect of the source's aspect ratio that fits inside the container (letterbox/pillarbox fit).
private fun fitContentSize(srcW: Int, srcH: Int, maxW: Dp, maxH: Dp): DpSize {
    if (srcW <= 0 || srcH <= 0 || maxW.value <= 0f || maxH.value <= 0f) return DpSize(maxW, maxH)
    val srcAspect = srcW.toFloat() / srcH.toFloat()
    val boxAspect = maxW.value / maxH.value
    return if (srcAspect > boxAspect) {
        DpSize(maxW, (maxW.value / srcAspect).dp)
    } else {
        DpSize((maxH.value * srcAspect).dp, maxH)
    }
}

private suspend fun decodePreview(context: Context, uri: String): Bitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val parsed = Uri.parse(uri)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(parsed)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            var sample = 1
            while (
                bounds.outWidth / sample > PREVIEW_MAX_DIMENSION ||
                bounds.outHeight / sample > PREVIEW_MAX_DIMENSION
            ) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(parsed)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
        }.getOrNull()
    }

private fun EditorCrop.labelRes(): Int = when (this) {
    EditorCrop.Original -> R.string.media_editor_crop_original
    EditorCrop.Free -> R.string.media_editor_crop_free
    EditorCrop.Landscape -> R.string.media_editor_crop_landscape
    EditorCrop.Square -> R.string.media_editor_crop_square
    EditorCrop.Portrait -> R.string.media_editor_crop_portrait
}

@Composable
private fun EditorToolButton(
    iconRes: Int,
    label: String,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val colors = ReelTheme.colors

    val containerColor = when {
        !enabled -> colors.elevated.copy(alpha = 0.38f)
        isPressed -> colors.accent.copy(alpha = 0.2f)
        else -> colors.elevated
    }

    val contentColor = if (enabled) colors.textPrimary else colors.textPrimary.copy(alpha = 0.38f)

    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                onClick = onClick,
            )
            .background(containerColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
                tint = contentColor,
            )
            Text(
                text = label,
                style = ReelTheme.type.label.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}


private const val PREVIEW_MAX_DIMENSION = 2_048
private const val MIN_CROP_SIZE = 0.08f

private fun formatEditorTime(positionMs: Long): String {
    val ms = positionMs.coerceAtLeast(0L) % 1000L
    val hours = (positionMs / 3_600_000L).toInt()
    val minutes = ((positionMs / 60_000L) % 60).toInt()
    val seconds = ((positionMs / 1000L) % 60).toInt()
    val tenths = (ms / 100).toInt()
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d.%d", hours, minutes, seconds, tenths)
    } else {
        String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
    }
}
