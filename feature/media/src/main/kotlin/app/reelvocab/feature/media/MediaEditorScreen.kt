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
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
                
                DisposableEffect(player, route.uri) {
                    if (state.kind == VaultKind.Video || state.kind == VaultKind.Audio) {
                        val parsedUri = when {
                            route.uri.startsWith("content://") || route.uri.startsWith("file://") -> android.net.Uri.parse(route.uri)
                            else -> android.net.Uri.parse("file://${route.uri}")
                        }
                        player.setMediaItem(MediaItem.fromUri(parsedUri))
                        player.prepare()
                        player.playWhenReady = false
                        player.repeatMode = Player.REPEAT_MODE_OFF
                    }
                    onDispose { player.release() }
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
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                        ) {
                            EditorControlsContent(state, viewModel, route, player)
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
                            )
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                        ) {
                            EditorControlsContent(state, viewModel, route, player)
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
) {
    var selectedClipIndex by remember { mutableStateOf(state.selectedClipIndex) }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val itemWidthPx = with(density) { 60.dp.toPx() }
    
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
    ) {
        if (state.kind != VaultKind.Image) {
            TimelineView(
                uri = state.uri,
                editState = state.editState,
                selectedClipIndex = state.selectedClipIndex,
                scrollState = scrollState,
                onSelectClip = { viewModel.selectClip(it) },
                onUndo = { viewModel.undo() },
                onRedo = { viewModel.redo() },
                player = player,
            )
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
                
                // Split/Delete icons
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { viewModel.splitAtPlayhead((scrollState.value * 1000L / itemWidthPx.toLong()).coerceAtLeast(0L)) },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(ReelIcons.Scissors, null, tint = ReelTheme.colors.accent)
                    }
                    IconButton(
                        onClick = { viewModel.deleteSelected() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(ReelIcons.Trash2, null, tint = ReelTheme.colors.error)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
            ) {
                EditorCrop.entries.forEach { crop ->
                    ReelChip(
                        text = stringResource(crop.labelRes()),
                        selected = state.crop == crop,
                        onClick = { viewModel.setCrop(crop) },
                    )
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
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.card)
    when (kind) {
        VaultKind.Video -> VideoPreview(
            uri = uri,
            shape = shape,
            cropRect = cropRect,
            cropEnabled = cropEnabled,
            onCropRectChange = onCropRectChange,
            player = player,
        )

        VaultKind.Audio -> AudioPreview(uri = uri, title = title, shape = shape, player = player)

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
                    CropOverlay(
                        rect = cropRect,
                        onRectChange = onCropRectChange,
                    )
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
    onCropRectChange: (CropRect) -> Unit,
    player: ExoPlayer?,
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
    
    var positionMs by remember(activePlayer) { mutableStateOf(0L) }
    var durationMs by remember(activePlayer) { mutableStateOf(0L) }
    var playing by remember(activePlayer) { mutableStateOf(false) }

    LaunchedEffect(activePlayer) {
        while (true) {
            positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
            durationMs = activePlayer.duration.coerceAtLeast(0L)
            playing = activePlayer.isPlaying
            delay(250L)
        }
    }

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
                CropOverlay(
                    rect = cropRect,
                    onRectChange = onCropRectChange,
                )
            }
        }
        PlaybackControls(
            positionMs = positionMs,
            durationMs = durationMs,
            playing = playing,
            onPlayPause = {
                if (activePlayer.isPlaying) {
                    activePlayer.pause()
                } else {
                    if (durationMs > 0L && activePlayer.currentPosition >= durationMs - 250L) {
                        activePlayer.seekTo(0L)
                    }
                    activePlayer.play()
                }
            },
            onSeek = { activePlayer.seekTo(it) },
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
    
    var positionMs by remember(activePlayer) { mutableStateOf(0L) }
    var durationMs by remember(activePlayer) { mutableStateOf(0L) }
    var playing by remember(activePlayer) { mutableStateOf(false) }

    LaunchedEffect(activePlayer) {
        while (true) {
            positionMs = activePlayer.currentPosition.coerceAtLeast(0L)
            durationMs = activePlayer.duration.coerceAtLeast(0L)
            playing = activePlayer.isPlaying
            delay(250L)
        }
    }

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
            positionMs = positionMs,
            durationMs = durationMs,
            playing = playing,
            onPlayPause = {
                if (activePlayer.isPlaying) activePlayer.pause() else activePlayer.play()
            },
            onSeek = { activePlayer.seekTo(it) },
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
            color = androidx.compose.ui.graphics.Color.White,
            topLeft = Offset(left, top),
            size = Size((right - left).coerceAtLeast(0f), (bottom - top).coerceAtLeast(0f)),
            style = Stroke(width = 2.dp.toPx()),
        )
        for (step in 1..2) {
            val x = left + (right - left) * step / 3f
            val y = top + (bottom - top) * step / 3f
            drawLine(
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f),
                start = Offset(x, top),
                end = Offset(x, bottom),
                strokeWidth = 1.dp.toPx(),
            )
            drawLine(
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.45f),
                start = Offset(left, y),
                end = Offset(right, y),
                strokeWidth = 1.dp.toPx(),
            )
        }
        cropHandleCenters(rect, size).forEach { (handle, point) ->
            val radius = if (handle.isCorner) handleVisualRadius else handleVisualRadius * 0.72f
            drawCircle(
                color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f),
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
    editState: EditState,
    selectedClipIndex: Int,
    scrollState: androidx.compose.foundation.ScrollState,
    onSelectClip: (Int) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    player: ExoPlayer?,
) {
    val colors = ReelTheme.colors
    val density = LocalDensity.current
    val containerHeight = 36.dp // Reduced height for thumbnail row only
    var containerWidth by remember { mutableStateOf(0) }
    val itemWidth = 60.dp
    val itemWidthPx = with(density) { itemWidth.toPx() }

    // Sync scroll state with player position when playing
    LaunchedEffect(player) {
        if (player == null) return@LaunchedEffect
        while (true) {
            if (player.isPlaying) {
                val currentPosMs = player.currentPosition.coerceAtLeast(0L)
                val targetScrollPx = (currentPosMs / 1000f * itemWidthPx).toInt()
                if (scrollState.value != targetScrollPx) {
                    scrollState.scrollTo(targetScrollPx)
                }
            }
            delay(50L)
        }
    }

    // When user drags the timeline (not playing), update player position instantly
    LaunchedEffect(scrollState.value) {
        if (player != null && !player.isPlaying) {
            val targetMs = (scrollState.value / itemWidthPx * 1000f).toLong().coerceAtLeast(0L)
            if (kotlin.math.abs(player.currentPosition - targetMs) > 100L) {
                player.seekTo(targetMs)
            }
        }
    }

    // Calculate time at current scroll position
    val scrollPixels = scrollState.value.toFloat()
    val displayTimeMs = (scrollPixels / itemWidthPx * 1000f).toLong().coerceAtLeast(0L)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(player) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // Touch timeline while playing -> pause video immediately
                    player?.let {
                        if (it.isPlaying) {
                            it.pause()
                        }
                    }
                }
            },
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
    ) {
        // Counter with undo/redo buttons
        Row(
            modifier = Modifier
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onUndo, enabled = editState.history.isNotEmpty()) {
                Icon(ReelIcons.Undo, null, tint = if (editState.history.isNotEmpty()) colors.accent else colors.textTertiary)
            }
            Text(
                text = formatEditorTime(displayTimeMs),
                style = ReelTheme.type.mono.copy(fontSize = 12.sp),
                color = colors.gold,
                modifier = Modifier
                    .background(colors.elevated.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
            IconButton(onClick = onRedo, enabled = editState.redoStack.isNotEmpty()) {
                Icon(ReelIcons.Redo, null, tint = if (editState.redoStack.isNotEmpty()) colors.accent else colors.textTertiary)
            }
        }

        // Timeline with ruler, thumbnails, and split line
        var rulerHeight by remember { mutableStateOf(0) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(containerHeight)
                .clip(RoundedCornerShape(ReelTheme.radius.card))
                .background(colors.elevated)
                .onSizeChanged { containerWidth = it.width },
            contentAlignment = Alignment.Center,
        ) {
            // Ruler marks above thumbnails: Even numbers (0, 2, 4...) and dots (.) for odd seconds
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
            ) {
                val durationMs = editState.durationMs
                val numSeconds = (durationMs / 1000L).toInt()
                val centerX = size.width / 2

                for (i in 0..numSeconds) {
                    val x = (i * itemWidthPx) - scrollPixels + centerX - (containerWidth / 2)
                    if (x >= -50f && x <= size.width + 50f) {
                        if (i % 2 == 0) {
                            // Even second: show number
                            drawContext.canvas.nativeCanvas.drawText(
                                i.toString(),
                                x,
                                16.dp.toPx(),
                                android.graphics.Paint().apply {
                                    color = android.graphics.Color.WHITE
                                    textSize = 10.dp.toPx()
                                    textAlign = android.graphics.Paint.Align.CENTER
                                    isAntiAlias = true
                                }
                            )
                        } else {
                            // Odd second: show dot
                            drawCircle(
                                color = Color.Gray,
                                radius = 2.dp.toPx(),
                                center = Offset(x, 10.dp.toPx())
                            )
                        }
                    }
                }
            }

            // Thumbnails row
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(scrollState),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(modifier = Modifier.width(with(density) { (containerWidth / 2f).toDp() }))

                editState.clips.forEachIndexed { index, clip ->
                    TimelineClipItem(
                        uri = uri,
                        clip = clip,
                        isSelected = index == selectedClipIndex,
                        colors = colors,
                    )
                }
            }

            // Split line at center
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(colors.gold),
            )
        }
    }
}

@Composable
private fun TimelineClipItem(
    uri: String,
    clip: Clip,
    isSelected: Boolean,
    colors: app.reelvocab.core.designsystem.theme.ReelColors,
) {
    val duration = clip.srcEndMs - clip.srcStartMs
    val seconds = (duration / 1000L).coerceAtLeast(1L).toInt()
    val itemWidth = 60.dp
    
    Row(
        modifier = Modifier
            .background(if (isSelected) colors.accent.copy(alpha = 0.3f) else colors.surface, RoundedCornerShape(4.dp))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (i in 0 until seconds) {
            val timeMs = clip.srcStartMs + (i * 1000L)
            var bitmap by remember(uri, timeMs) { mutableStateOf<Bitmap?>(null) }
            
            LaunchedEffect(uri, timeMs) {
                bitmap = ThumbnailCache.getThumbnail(uri, timeMs)
            }

            Box(
                modifier = Modifier
                    .width(itemWidth)
                    .height(48.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.elevated),
                contentAlignment = Alignment.Center,
            ) {
                bitmap?.let { bmp ->
                    // To fill the frame perfectly, use ContentScale.Crop and fillMaxSize().
                    // This automatically cuts the excess sides (top/bottom or left/right)
                    // and centers the image, covering the box without leaving blank space.
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop, 
                        modifier = Modifier.fillMaxSize(),
                    )
                } ?: Text(
                    text = "${i + 1}s",
                    style = ReelTheme.type.caption,
                    color = colors.textPrimary,
                )
            }
        }
    }
    Spacer(modifier = Modifier.width(4.dp))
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
