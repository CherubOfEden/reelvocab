package app.reelvocab.feature.media

import app.reelvocab.core.designsystem.icon.ReelIcons

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.util.Log
import android.media.MediaMetadataRetriever
import android.os.Build
import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.capture.InAppCapture
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    route: PlayerRoute,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val window = activity?.window
    
    DisposableEffect(window) {
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.attributes.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        onDispose {
            if (window != null) {
                WindowCompat.setDecorFitsSystemWindows(window, true)
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
    val scope = rememberCoroutineScope()

    val kind = remember(route.kind) {
        when (route.kind.lowercase()) {
            "video" -> PlayerKind.Video
            "audio" -> PlayerKind.Audio
            "image" -> PlayerKind.Image
            else -> PlayerKind.Image
        }
    }
    val playable = kind == PlayerKind.Video || kind == PlayerKind.Audio
    val isVideo = kind == PlayerKind.Video

    val storedQueue = remember(route.uri, route.queue) { PlaybackQueueStore.queueFor(route.uri) }
    val tracks: List<PlayerTrack> = remember(route.uri, route.queue, storedQueue) {
        storedQueue ?: route.queue.ifEmpty {
            listOf(
                PlayerTrack(
                    uri = route.uri,
                    title = route.title,
                    kind = route.kind,
                    mimeType = route.mimeType,
                ),
            )
        }
    }
    val startIndex = remember(route.uri, route.index, storedQueue, tracks) {
        val raw = if (storedQueue != null) {
            PlaybackQueueStore.indexFor(route.uri)
        } else {
            route.index
        }
        raw.coerceIn(0, tracks.lastIndex.coerceAtLeast(0))
    }
    var resumeBackgroundAudio by remember { mutableStateOf(false) }

    val audioController = rememberPlaybackController(enabled = kind != PlayerKind.Image)
    val videoPlayer = remember(route.uri, kind) {
        if (kind == PlayerKind.Video) ExoPlayer.Builder(context).build() else null
    }
    val player: Player? = if (kind == PlayerKind.Audio) audioController else videoPlayer
    val audioCtrlState = rememberUpdatedState(audioController)

    fun buildMediaItems(): List<MediaItem> = tracks.map {
        MediaItem.Builder()
            .setUri(it.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(it.title)
                    .setExtras(Bundle().apply { putString(KEY_MEDIA_KIND, it.kind) })
                    .build(),
            )
            .build()
    }

    DisposableEffect(videoPlayer) {
        val vp = videoPlayer
        onDispose {
            val ctrl = audioCtrlState.value
            if (vp != null && ctrl != null) {
                val dur = vp.duration
                val atEnd = dur > 0L && vp.currentPosition >= dur - 300L
                val hasContent = vp.mediaItemCount > 0
                if (PlayerPreferences.backgroundPlay(context) && hasContent && !atEnd) {
                    // Leaving while "play in background" is ON: hand the video to the background
                    // service, preserving its playing/paused state, so it survives on leaving.
                    val wasPlaying = vp.isPlaying
                    runCatching {
                        ctrl.setMediaItems(
                            buildMediaItems(),
                            vp.currentMediaItemIndex,
                            vp.currentPosition,
                        )
                        ctrl.prepare()
                        if (wasPlaying) ctrl.play() else ctrl.pause()
                    }
                    resumeBackgroundAudio = false
                } else if (resumeBackgroundAudio) {
                    resumeBackgroundAudio = false
                    ctrl.play()
                }
            }
            vp?.release()
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }
    LaunchedEffect(kind) {
        if (
            kind == PlayerKind.Audio || (kind == PlayerKind.Video && PlayerPreferences.backgroundPlay(context)) &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val startBrightness = remember(activity, context) {
        val current = activity?.window?.attributes?.screenBrightness ?: BRIGHTNESS_OVERRIDE_NONE
        if (current >= 0f) {
            current
        } else {
            val system = runCatching {
                Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
            }.getOrDefault(128)
            (system / 255f).coerceIn(0f, 1f)
        }
    }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }
    val volumeFixed = remember(audioManager) { audioManager?.isVolumeFixed ?: false }
    val hapticView = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    fun restoreBrightness() {
        val w = activity?.window ?: return
        val attributes = w.attributes
        attributes.screenBrightness = BRIGHTNESS_OVERRIDE_NONE
        w.attributes = attributes
    }

    DisposableEffect(activity) {
        val window = activity?.window
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (window != null) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            restoreBrightness()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) {
                restoreBrightness()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var orientation by rememberSaveable {
        mutableStateOf(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED)
    }
    LaunchedEffect(activity, orientation) {
        activity?.requestedOrientation = orientation
    }
    val resetAndLeave: () -> Unit = {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onBack()
    }
    BackHandler(onBack = resetAndLeave)

    LaunchedEffect(player, tracks, startIndex, kind, audioController) {
        val exo = player ?: return@LaunchedEffect
        val ctrl = audioController
        var idx = startIndex
        var pos = 0L
        if (kind == PlayerKind.Video && ctrl != null && ctrl !== exo && ctrl.mediaItemCount > 0) {
            val ctrlUri = ctrl.currentMediaItem?.localConfiguration?.uri?.toString()
            val requestedUri = tracks.getOrNull(startIndex)?.uri
            if (ctrlUri != null && ctrlUri == requestedUri) {
                // The clip you tapped is the same one playing in the background:
                // continue it from where the background stopped.
                pos = ctrl.currentPosition.coerceAtLeast(0L)
                runCatching {
                    ctrl.stop()
                    ctrl.clearMediaItems()
                }
                resumeBackgroundAudio = false
            }
            // A different clip is in the background: leave it to the background-audio
            // coordinator (it pauses it), and the tapped clip starts fresh below.
        }
        val existingUri = exo.currentMediaItem?.localConfiguration?.uri?.toString()
        if (exo.mediaItemCount > 0 &&
            exo.currentMediaItemIndex == idx &&
            existingUri == tracks.getOrNull(idx)?.uri
        ) {
            if (pos > 0L && exo.currentPosition < 500L) {
                exo.seekTo(idx, pos)
            }
            return@LaunchedEffect
        }
        exo.setMediaItems(buildMediaItems(), idx, pos)
        exo.prepare()
        exo.playWhenReady = true
    }

    var currentTitle by remember { mutableStateOf(tracks.getOrNull(startIndex)?.title ?: route.title) }
    var currentUri by remember { mutableStateOf(tracks.getOrNull(startIndex)?.uri ?: route.uri) }
    var isPlaying by remember { mutableStateOf(false) }
    var hasPrevious by remember { mutableStateOf(false) }
    var hasNext by remember { mutableStateOf(false) }
    var controlsVisible by remember { mutableStateOf(true) }
    var screenLocked by remember { mutableStateOf(false) }
    var backgroundPlay by remember(context) {
        mutableStateOf(PlayerPreferences.backgroundPlay(context))
    }
    var interactionTick by remember { mutableIntStateOf(0) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var scrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableLongStateOf(0L) }
    var skipSeconds by rememberSaveable { mutableIntStateOf(PlayerPreferences.skipSeconds(context)) }
    var showSkipDialog by remember { mutableStateOf(false) }
    var fastForwardSpeed by remember(context) {
        mutableFloatStateOf(PlayerPreferences.fastForwardSpeed(context))
    }
    var showFastForwardDialog by remember { mutableStateOf(false) }
    var slowMotionSpeed by remember(context) {
        mutableFloatStateOf(PlayerPreferences.slowMotionSpeed(context))
    }
    var showSlowMotionDialog by remember { mutableStateOf(false) }
    var repeatMode by remember(context) {
        mutableIntStateOf(PlayerPreferences.repeatMode(context))
    }
    var rewindHeld by remember { mutableStateOf(false) }
    var skipFeedback by remember { mutableStateOf<SkipFeedback?>(null) }
    val skipAccumulator = remember { SkipAccumulator() }
    var lastSkipAtMs by remember { mutableLongStateOf(Long.MIN_VALUE) }
    var lastSkipZone by remember { mutableStateOf<GestureZone?>(null) }
    val skipAlpha = remember { Animatable(0f) }
    var gestureFeedback by remember { mutableStateOf<GestureFeedback?>(null) }
    var gestureFeedbackTick by remember { mutableIntStateOf(0) }
    var currentBrightness by remember(activity) { mutableFloatStateOf(startBrightness) }
    var autoPlay by remember(context) { mutableStateOf(PlayerPreferences.autoPlay(context)) }
    var imageIndex by remember(route.uri, tracks) { mutableIntStateOf(startIndex) }
    var surfaceWidth by remember { mutableFloatStateOf(0f) }
    val slideX = remember { Animatable(0f) }

    LaunchedEffect(window, controlsVisible, screenLocked) {
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (controlsVisible && !screenLocked) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    fun applyBrightness(value: Float) {
        val w = activity?.window ?: return
        val attributes = w.attributes
        attributes.screenBrightness = value
        w.attributes = attributes
        currentBrightness = value
        gestureFeedback = GestureFeedback.Brightness((value * 100).roundToInt())
        gestureFeedbackTick++
    }

    fun applyVolume(steps: Int, maxSteps: Int) {
        val am = audioManager ?: return
        am.setStreamVolume(AudioManager.STREAM_MUSIC, steps, 0)
        val percent = if (maxSteps > 0) (steps * 100f / maxSteps).roundToInt() else 0
        gestureFeedback = GestureFeedback.Volume(percent)
        gestureFeedbackTick++
    }

    fun refreshPlayerState() {
        val exo = player ?: return
        isPlaying = exo.isPlaying
        hasPrevious = exo.hasPreviousMediaItem()
        hasNext = exo.hasNextMediaItem()
    }

    fun togglePlayback() {
        val exo = player ?: return
        if (exo.isPlaying) {
            exo.pause()
        } else {
            val duration = exo.duration
            val atEnd = exo.playbackState == Player.STATE_ENDED ||
                (duration > 0L && exo.currentPosition >= duration - 300L)
            if (atEnd) {
                // Repeat-off finished clip: play restarts the finished item
                // instead of letting the player advance to the next one.
                exo.seekTo(exo.currentMediaItemIndex, 0L)
            }
            exo.play()
        }
        refreshPlayerState()
    }

    fun applyAutoPlayToNewItem() {
        val exo = player ?: return
        if (autoPlay) {
            exo.playWhenReady = true
            exo.play()
        } else {
            exo.pause()
            exo.playWhenReady = false
        }
    }

    fun slideIn(forward: Boolean) {
        val width = surfaceWidth
        if (width <= 0f) return
        scope.launch {
            slideX.snapTo(if (forward) width else -width)
            slideX.animateTo(0f, tween(220))
        }
    }

    fun navigateMedia(forward: Boolean) {
        if (kind == PlayerKind.Image) {
            val target = imageIndex + if (forward) 1 else -1
            if (target !in tracks.indices) return
            imageIndex = target
            currentTitle = tracks[target].title
            currentUri = tracks[target].uri
            slideIn(forward)
        } else {
            val exo = player ?: return
            val canGo = if (forward) exo.hasNextMediaItem() else exo.hasPreviousMediaItem()
            if (!canGo) return
            if (forward) exo.seekToNextMediaItem() else exo.seekToPreviousMediaItem()
            applyAutoPlayToNewItem()
            slideIn(forward)
            refreshPlayerState()
        }
        controlsVisible = true
        interactionTick++
    }

    fun seekRelative(deltaSeconds: Int) {
        val exo = player ?: return
        val duration = exo.duration.takeIf { it > 0L }
        val target = (exo.currentPosition + deltaSeconds * 1_000L).coerceAtLeast(0L)
        exo.seekTo(if (duration != null) target.coerceAtMost(duration) else target)
        positionMs = exo.currentPosition.coerceAtLeast(0L)
    }

    fun seekByMs(deltaMs: Long) {
        val exo = player ?: return
        val duration = exo.duration.takeIf { it > 0L }
        val target = (exo.currentPosition + deltaMs).coerceAtLeast(0L)
        exo.seekTo(if (duration != null) target.coerceAtMost(duration) else target)
        positionMs = exo.currentPosition.coerceAtLeast(0L)
    }

    LaunchedEffect(player) {
        val exo = player ?: return@LaunchedEffect
        while (true) {
            durationMs = exo.duration.takeIf { it > 0L } ?: 0L
            if (!scrubbing) {
                positionMs = exo.currentPosition.coerceAtLeast(0L)
            }
            delay(500)
        }
    }

    LaunchedEffect(rewindHeld, fastForwardSpeed) {
        // ExoPlayer cannot play in reverse, so approximate a rewind: let the clip run
        // forward for one interval, then jump back far enough that the net motion is
        // ~fastForwardSpeed× backwards. A longer interval means fewer seek breaks, so
        // the sound stays smoother than short, frequent seeks.
        val intervalMs = 500L
        val stepBack = ((fastForwardSpeed + 1f) * intervalMs).toLong()
        while (rewindHeld) {
            val exo = player ?: break
            if (exo.currentPosition <= 0L) break
            seekByMs(-stepBack)
            delay(intervalMs)
        }
    }

    LaunchedEffect(repeatMode, player, videoPlayer) {
        player?.repeatMode = repeatMode
        videoPlayer?.pauseAtEndOfMediaItems = repeatMode == Player.REPEAT_MODE_OFF
    }

    // Background music must not fight the foreground video for sound:
    // pause it while a local (non-background) video plays. It resumes when the video
    // finishes or when you leave the screen (see the ENDED handler and onDispose below).
    LaunchedEffect(audioController, kind, isPlaying) {
        val ctrl = audioController ?: return@LaunchedEffect
        if (kind != PlayerKind.Video) return@LaunchedEffect
        if (player === ctrl) return@LaunchedEffect
        if (isPlaying && ctrl.isPlaying) {
            resumeBackgroundAudio = true
            ctrl.pause()
        }
    }

    DisposableEffect(player, tracks, audioController) {
        val exo = player
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (!playWhenReady &&
                    reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM
                ) {
                    controlsVisible = true
                    if (resumeBackgroundAudio) {
                        resumeBackgroundAudio = false
                        audioController?.play()
                    }
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (exo is ExoPlayer &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
                    exo.repeatMode != Player.REPEAT_MODE_OFF &&
                    !PlayerPreferences.autoPlay(context)
                ) {
                    // Auto-advance with auto-play off: load the next item but keep it paused.
                    exo.pause()
                    exo.playWhenReady = false
                }
                val index = exo?.currentMediaItemIndex ?: return
                currentTitle = tracks.getOrNull(index)?.title ?: route.title
                currentUri = tracks.getOrNull(index)?.uri ?: route.uri
                positionMs = 0L
                refreshPlayerState()
            }
        }
        exo?.addListener(listener)
        refreshPlayerState()
        onDispose { exo?.removeListener(listener) }
    }

    var menuOpen by remember { mutableStateOf(false) }
    LaunchedEffect(controlsVisible, isPlaying, interactionTick, menuOpen) {
        // While the options menu is open the controls stay put, so the menu cannot
        // disappear from under the user's finger. The countdown restarts after it closes.
        if (controlsVisible && isPlaying && !menuOpen) {
            delay(3_500)
            controlsVisible = false
        }
    }

    LaunchedEffect(gestureFeedbackTick) {
        if (gestureFeedback != null) {
            delay(800)
            gestureFeedback = null
        }
    }

    LaunchedEffect(skipFeedback) {
        val feedback = skipFeedback ?: return@LaunchedEffect
        skipAlpha.snapTo(1f)
        skipAlpha.animateTo(0f, tween(700))
        if (skipFeedback === feedback) skipFeedback = null
    }

    var frame by remember { mutableStateOf<Bitmap?>(null) }
    var frameAtMs by remember { mutableLongStateOf(0L) }
    var frameTitle by remember { mutableStateOf(route.title) }
    var capturing by remember { mutableStateOf(false) }

    val onDoubleTapSkip: (GestureZone) -> Unit = { zone ->
        val now = System.currentTimeMillis()
        val result = skipAccumulator.tap(zone, skipSeconds, now)
        seekRelative(if (zone == GestureZone.Right) skipSeconds else -skipSeconds)
        lastSkipAtMs = now
        lastSkipZone = zone
        skipFeedback = SkipFeedback(zone, result.totalSeconds)
        interactionTick++
    }
    
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.overlayDark)
            .onSizeChanged { surfaceWidth = it.width.toFloat() },
    ) {
        // Media content (slides in when moving to the next/previous item).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { translationX = slideX.value },
        ) {
            when (kind) {
                PlayerKind.Video, PlayerKind.Audio -> {
                    val exo = player
                    if (exo != null) {
                        AndroidView(
                            factory = { viewContext ->
                                PlayerView(viewContext).apply {
                                    this.player = exo
                                    useController = false
                                    keepScreenOn = true
                                }
                            },
                            update = { view -> view.player = exo },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                PlayerKind.Image -> {
                    ImagePlayer(uri = tracks.getOrNull(imageIndex)?.uri ?: route.uri)
                }
            }
        }

        // Gesture layer over the video area. The controls, top bar and seek bar
        // are composed after this, so they keep their own touches; edge zones
        // (system gestures) are ignored.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    val edgeDensity = density
                    val doubleTapTimeout = viewConfiguration.doubleTapTimeoutMillis
                    val longPressTimeout = viewConfiguration.longPressTimeoutMillis
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        if (screenLocked) {
                            waitForUpOrCancellation()
                            return@awaitEachGesture
                        }
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val width = size.width.toFloat()
                        val height = size.height.toFloat()
                        if (isEdgeStart(down.position.x, down.position.y, width, height, edgeDensity)) {
                            waitForUpOrCancellation()
                            return@awaitEachGesture
                        }
                        var movedChange: PointerInputChange? = null
                        val finishedBeforeLongPress = withTimeoutOrNull(longPressTimeout) {
                            var finished = false
                            while (!finished) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null || change.changedToUpIgnoreConsumed()) {
                                    finished = true
                                } else if ((change.position - down.position).getDistance() > touchSlop) {
                                    change.consume()
                                    movedChange = change
                                    finished = true
                                }
                            }
                            true
                        }
                        if (finishedBeforeLongPress == null) {
                            // Held without moving: fast-forward, rewind or slow motion.
                            val middle = isMiddleThird(down.position.x, width)
                            val zone = zoneFor(down.position.x, width)
                            when {
                                middle -> {
                                    player?.setPlaybackSpeed(slowMotionSpeed)
                                    waitForUpOrCancellation()
                                    player?.setPlaybackSpeed(1f)
                                }
                                zone == GestureZone.Right -> {
                                    player?.setPlaybackSpeed(fastForwardSpeed)
                                    waitForUpOrCancellation()
                                    player?.setPlaybackSpeed(1f)
                                }
                                else -> {
                                    // Left zone: fast rewind with audio (periodic backward seeks)
                                    rewindHeld = true
                                    waitForUpOrCancellation()
                                    rewindHeld = false
                                }
                            }
                            Log.d("RVGESTURE", "longPress zone=$zone middle=$middle")
                            return@awaitEachGesture
                        }
                        val slopChange = movedChange
                        if (slopChange != null) {
                            val dx = slopChange.position.x - down.position.x
                            val dy = slopChange.position.y - down.position.y
                            if (abs(dy) >= 1.5f * abs(dx)) {
                                val zone = zoneFor(down.position.x, width)
                                val maxSteps = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0
                                val startSteps = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                val dragStartBrightness = currentBrightness
                                var lastBrightness = dragStartBrightness
                                var lastSteps = startSteps
                                verticalDrag(down.id) { change ->
                                    change.consume()
                                    val totalDy = change.position.y - down.position.y
                                    when {
                                        zone == GestureZone.Left && isVideo -> {
                                            val target = brightnessAfter(dragStartBrightness, totalDy, height)
                                            if (target != lastBrightness) {
                                                applyBrightness(target)
                                                if (target <= 0f || target >= 1f) {
                                                    hapticView.performHapticFeedback(
                                                        HapticFeedbackConstants.CLOCK_TICK,
                                                    )
                                                }
                                                lastBrightness = target
                                            }
                                        }
                                        zone == GestureZone.Right && playable && !volumeFixed && maxSteps > 0 -> {
                                            val target = volumeStepsAfter(startSteps, totalDy, height, maxSteps)
                                            if (target != lastSteps) {
                                                applyVolume(target, maxSteps)
                                                if (target == 0 || target == maxSteps) {
                                                    hapticView.performHapticFeedback(
                                                        HapticFeedbackConstants.CLOCK_TICK,
                                                    )
                                                }
                                                lastSteps = target
                                            }
                                        }
                                        else -> Unit
                                    }
                                }
                                Log.d("RVGESTURE", "vertical zone=$zone dy=${dy.toInt()}")
                            } else {
                                var endDx = 0f
                                horizontalDrag(down.id) { change ->
                                    change.consume()
                                    endDx = change.position.x - down.position.x
                                }
                                if (abs(endDx) >= width * 0.15f) {
                                    // right-to-left = next, left-to-right = previous
                                    navigateMedia(forward = endDx < 0f)
                                }
                                Log.d("RVGESTURE", "horizontal dx=${endDx.toInt()}")
                            }
                            return@awaitEachGesture
                        }
                        val second = withTimeoutOrNull(doubleTapTimeout) {
                            awaitFirstDown(requireUnconsumed = false)
                        }
                        if (second != null) {
                            second.consume()
                            waitForUpOrCancellation()
                            val zone = zoneFor(down.position.x, width)
                            if (isMiddleThird(down.position.x, width)) {
                                togglePlayback()
                                Log.d("RVGESTURE", "doubleTap middle toggle")
                            } else {
                                onDoubleTapSkip(zone)
                                Log.d("RVGESTURE", "doubleTap zone=$zone")
                            }
                        } else {
                            val middle = isMiddleThird(down.position.x, width)
                            val zone = zoneFor(down.position.x, width)
                            val now = System.currentTimeMillis()
                            val continued = !middle &&
                                lastSkipZone == zone &&
                                lastSkipAtMs != Long.MIN_VALUE &&
                                now - lastSkipAtMs <= 700L
                            if (continued) {
                                onDoubleTapSkip(zone)
                            } else {
                                controlsVisible = !controlsVisible
                            }
                            Log.d("RVGESTURE", "tap zone=$zone continued=$continued")
                        }
                    }
                },
        )
        
        // Floating top bar
        if (playable && controlsVisible && !screenLocked) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(colors.overlayDark.copy(alpha = 0.45f))
                    .statusBarsPadding()
                    .padding(horizontal = ReelTheme.spacing.xs, vertical = ReelTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = resetAndLeave) {
                    Icon(
                        imageVector = ReelIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.media_back),
                        tint = colors.overlayLight,
                    )
                }
                Text(
                    text = currentTitle,
                    style = ReelTheme.type.bodyL,
                    color = colors.overlayLight,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (isVideo) {
                    IconButton(
                        onClick = {
                            if (capturing) return@IconButton
                            val exo = player ?: return@IconButton
                            capturing = true
                            exo.pause()
                            refreshPlayerState()
                            val atMs = exo.currentPosition.coerceAtLeast(0L)
                            val captureUri = currentUri
                            val captureTitle = currentTitle
                            scope.launch {
                                val bitmap = withContext(Dispatchers.IO) {
                                    extractFrame(context, captureUri, atMs)
                                }
                                if (bitmap != null) {
                                    frameAtMs = atMs
                                    frameTitle = captureTitle
                                    frame = bitmap
                                } else {
                                    Toast.makeText(
                                        context,
                                        R.string.media_capture_failed,
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                }
                                capturing = false
                            }
                        },
                    ) {
                        Icon(
                            imageVector = ReelIcons.ScanText,
                            contentDescription = stringResource(R.string.media_capture),
                            tint = colors.overlayLight,
                        )
                    }
                }
                if (playable) {
                    val exo = player
                    if (exo != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    imageVector = ReelIcons.EllipsisVertical,
                                    contentDescription = stringResource(R.string.media_menu_more),
                                    tint = colors.overlayLight,
                                )
                            }
                            PlayerMenu(
                                expanded = menuOpen,
                                repeatMode = repeatMode,
                                orientation = orientation,
                                skipSeconds = skipSeconds,
                                autoPlay = autoPlay,
                                fastForwardSpeed = fastForwardSpeed,
                                slowMotionSpeed = slowMotionSpeed,
                                backgroundPlay = backgroundPlay,
                                onToggleAutoPlay = {
                                    autoPlay = !autoPlay
                                    PlayerPreferences.setAutoPlay(context, autoPlay)
                                },
                                onDismiss = { menuOpen = false },
                                onRepeatMode = { mode ->
                                    repeatMode = mode
                                    PlayerPreferences.setRepeatMode(context, mode)
                                    menuOpen = false
                                },
                                onOrientation = { requested ->
                                    orientation = requested
                                    activity?.requestedOrientation = requested
                                    menuOpen = false
                                },
                                onSkipDuration = {
                                    menuOpen = false
                                    showSkipDialog = true
                                },
                                onFastForwardSpeed = {
                                    menuOpen = false
                                    showFastForwardDialog = true
                                },
                                onSlowMotionSpeed = {
                                    menuOpen = false
                                    showSlowMotionDialog = true
                                },
                                onBackgroundPlayToggle = {
                                    menuOpen = false
                                    backgroundPlay = !backgroundPlay
                                    PlayerPreferences.setBackgroundPlay(context, backgroundPlay)
                                },
                            )
                        }
                    }
                }
            }
        }
        
        // Controls overlay
        if (playable && controlsVisible && !screenLocked) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = ReelTheme.spacing.s,
                            bottom = ReelTheme.spacing.xs,
                        ),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    IconButton(
                        onClick = {
                            screenLocked = true
                            controlsVisible = false
                        },
                    ) {
                        Icon(
                            imageVector = ReelIcons.Lock,
                            contentDescription = stringResource(R.string.media_controls_lock),
                            tint = colors.overlayLight,
                        )
                    }
                }
                PlayerControls(
                    isPlaying = isPlaying,
                    canGoPrevious = hasPrevious,
                    canGoNext = hasNext,
                    skipSeconds = skipSeconds,
                    onPrevious = {
                        navigateMedia(forward = false)
                    },
                    onRewind = {
                        seekRelative(-skipSeconds)
                        interactionTick++
                    },
                    onTogglePlay = {
                        togglePlayback()
                        interactionTick++
                    },
                    onForward = {
                        seekRelative(skipSeconds)
                        interactionTick++
                    },
                    onNext = {
                        navigateMedia(forward = true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            PlayerTimeline(
                positionMs = if (scrubbing) scrubPositionMs else positionMs,
                durationMs = durationMs,
                waveform = kind == PlayerKind.Audio,
                waveSeed = currentUri.hashCode(),
                onScrub = { target ->
                    scrubbing = true
                    scrubPositionMs = target
                    interactionTick++
                },
                onScrubFinished = {
                    player?.seekTo(scrubPositionMs)
                    positionMs = scrubPositionMs
                    scrubbing = false
                    interactionTick++
                },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // Screen lock: gestures are ignored; only the padlock remains.
        if (screenLocked) {
            IconButton(
                onClick = {
                    screenLocked = false
                    controlsVisible = true
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(ReelTheme.spacing.s)
                    .background(colors.overlayDark.copy(alpha = 0.45f), CircleShape),
            ) {
                Icon(
                    imageVector = ReelIcons.Unlock,
                    contentDescription = stringResource(R.string.media_unlock),
                    tint = colors.overlayLight,
                )
            }
        }

        gestureFeedback?.let { feedback ->
            val isVolume = feedback is GestureFeedback.Volume
            val percent = when (feedback) {
                is GestureFeedback.Volume -> feedback.percent
                is GestureFeedback.Brightness -> feedback.percent
            }
            Column(
                modifier = Modifier
                    .align(if (isVolume) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 24.dp)
                    .background(colors.overlayDark.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                    .padding(horizontal = ReelTheme.spacing.s, vertical = ReelTheme.spacing.m),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
            ) {
                Icon(
                    imageVector = if (isVolume) ReelIcons.Volume2 else ReelIcons.Sun,
                    contentDescription = null,
                    tint = colors.overlayLight,
                )
                Box(
                    modifier = Modifier
                        .width(6.dp)
                        .height(120.dp)
                        .background(colors.overlayLight.copy(alpha = 0.3f), RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Box(
                        modifier = Modifier
                            .width(6.dp)
                            .fillMaxHeight((percent / 100f).coerceIn(0f, 1f))
                            .background(colors.overlayLight, RoundedCornerShape(3.dp)),
                    )
                }
                Text(
                    text = when (feedback) {
                        is GestureFeedback.Volume ->
                            stringResource(R.string.media_volume, feedback.percent)
                        is GestureFeedback.Brightness ->
                            stringResource(R.string.media_brightness, feedback.percent)
                    },
                    style = ReelTheme.type.bodyM,
                    color = colors.overlayLight,
                )
            }
        }

        skipFeedback?.let { feedback ->
            val sign = if (feedback.zone == GestureZone.Right) "+" else "−"
            Box(
                modifier = Modifier
                    .align(
                        if (feedback.zone == GestureZone.Right) Alignment.CenterEnd
                        else Alignment.CenterStart,
                    )
                    .padding(horizontal = 56.dp)
                    .size(132.dp)
                    .alpha(skipAlpha.value)
                    .background(colors.overlayLight.copy(alpha = 0.14f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "$sign${feedback.totalSeconds} s",
                    style = ReelTheme.type.titleM,
                    color = colors.overlayLight,
                )
            }
        }
    }

    if (showSkipDialog) {
        SkipDurationDialog(
            selectedSeconds = skipSeconds,
            onSelect = { seconds ->
                skipSeconds = seconds
                PlayerPreferences.setSkipSeconds(context, seconds)
                showSkipDialog = false
                interactionTick++
            },
            onDismiss = { showSkipDialog = false },
        )
    }

    if (showFastForwardDialog) {
        SpeedDialog(
            title = stringResource(R.string.media_fast_forward_speed_title),
            options = FAST_FORWARD_OPTIONS,
            selected = fastForwardSpeed,
            onSelect = { speed ->
                fastForwardSpeed = speed
                PlayerPreferences.setFastForwardSpeed(context, speed)
                showFastForwardDialog = false
                interactionTick++
            },
            onDismiss = { showFastForwardDialog = false },
        )
    }

    if (showSlowMotionDialog) {
        SpeedDialog(
            title = stringResource(R.string.media_slow_motion_speed_title),
            options = SLOW_MOTION_OPTIONS,
            selected = slowMotionSpeed,
            onSelect = { speed ->
                slowMotionSpeed = speed
                PlayerPreferences.setSlowMotionSpeed(context, speed)
                showSlowMotionDialog = false
                interactionTick++
            },
            onDismiss = { showSlowMotionDialog = false },
        )
    }

    val captured = frame
    if (captured != null) {
        InAppCapture(
            bitmap = captured,
            sourceTitle = frameTitle,
            timestampMs = frameAtMs,
            onDismiss = { frame = null },
            onSaved = { },
        )
    }
}

@Composable
private fun PlayerControls(
    isPlaying: Boolean,
    canGoPrevious: Boolean,
    canGoNext: Boolean,
    skipSeconds: Int,
    onPrevious: () -> Unit,
    onRewind: () -> Unit,
    onTogglePlay: () -> Unit,
    onForward: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = ReelTheme.spacing.s, vertical = ReelTheme.spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ControlButton(
            icon = ReelIcons.SkipBack,
            description = stringResource(R.string.media_controls_previous),
            enabled = canGoPrevious,
            onClick = onPrevious,
        )
        ControlButton(
            icon = ReelIcons.Rewind,
            description = stringResource(R.string.media_controls_rewind, skipSeconds),
            enabled = true,
            onClick = onRewind,
        )
        IconButton(
            onClick = onTogglePlay,
            modifier = Modifier.size(56.dp),
        ) {
            Icon(
                imageVector = if (isPlaying) ReelIcons.Pause else ReelIcons.Play,
                contentDescription = stringResource(
                    if (isPlaying) R.string.media_controls_pause else R.string.media_controls_play,
                ),
                tint = colors.overlayLight,
                modifier = Modifier.size(36.dp),
            )
        }
        ControlButton(
            icon = ReelIcons.FastForward,
            description = stringResource(R.string.media_controls_forward, skipSeconds),
            enabled = true,
            onClick = onForward,
        )
        ControlButton(
            icon = ReelIcons.SkipForward,
            description = stringResource(R.string.media_controls_next),
            enabled = canGoNext,
            onClick = onNext,
        )
    }
}

@Composable
private fun PlayerTimeline(
    positionMs: Long,
    durationMs: Long,
    waveform: Boolean,
    waveSeed: Int,
    onScrub: (Long) -> Unit,
    onScrubFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val duration = durationMs.coerceAtLeast(0L)
    val fraction = if (duration > 0L) {
        (positionMs.toFloat() / duration).coerceIn(0f, 1f)
    } else {
        0f
    }
    val levels = remember(waveSeed, waveform) {
        if (waveform) audioWaveform(waveSeed) else FloatArray(0)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = ReelTheme.spacing.s, vertical = ReelTheme.spacing.xs),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (waveform) 52.dp else 28.dp)
                .pointerInput(duration) {
                    if (duration <= 0L) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            val target = (offset.x / size.width.toFloat() * duration.toFloat()).toLong()
                            onScrub(target.coerceIn(0L, duration))
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val target = (change.position.x / size.width.toFloat() * duration.toFloat()).toLong()
                            onScrub(target.coerceIn(0L, duration))
                        },
                        onDragEnd = onScrubFinished,
                        onDragCancel = onScrubFinished,
                    )
                }
                .pointerInput(duration) {
                    if (duration <= 0L) return@pointerInput
                    detectTapGestures { offset ->
                        val target = (offset.x / size.width.toFloat() * duration.toFloat()).toLong()
                        onScrub(target.coerceIn(0L, duration))
                        onScrubFinished()
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (waveform) 48.dp else 2.dp),
            ) {
                if (waveform && levels.isNotEmpty()) {
                    val gap = size.width / levels.size
                    val barWidth = gap * 0.56f
                    val radius = barWidth / 2f
                    levels.forEachIndexed { index, level ->
                        val barHeight = (size.height * 0.12f + size.height * 0.88f * level)
                            .coerceIn(size.height * 0.08f, size.height)
                        val left = index * gap + (gap - barWidth) / 2f
                        val played = (index + 0.5f) / levels.size <= fraction
                        drawRoundRect(
                            color = if (played) colors.overlayLight else colors.overlayLight.copy(alpha = 0.3f),
                            topLeft = Offset(left, (size.height - barHeight) / 2f),
                            size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(radius, radius),
                        )
                    }
                    drawLine(
                        color = colors.overlayLight,
                        start = Offset(size.width * fraction, 0f),
                        end = Offset(size.width * fraction, size.height),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                } else {
                    val centerY = size.height / 2f
                    val activeWidth = size.width * fraction
                    drawLine(
                        color = colors.overlayLight.copy(alpha = 0.35f),
                        start = Offset(0f, centerY),
                        end = Offset(size.width, centerY),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round,
                    )
                    drawLine(
                        color = colors.overlayLight,
                        start = Offset(0f, centerY),
                        end = Offset(activeWidth, centerY),
                        strokeWidth = size.height,
                        cap = StrokeCap.Round,
                    )
                    drawCircle(
                        color = colors.overlayLight,
                        radius = 4.dp.toPx(),
                        center = Offset(activeWidth.coerceIn(0f, size.width), centerY),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatTimestamp(positionMs),
                style = ReelTheme.type.mono,
                color = colors.overlayLight,
            )
            Text(
                text = formatTimestamp(duration),
                style = ReelTheme.type.mono,
                color = colors.overlayLight,
            )
        }
    }
}

@Composable
private fun SkipDurationDialog(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        title = {
            Text(
                text = stringResource(R.string.media_skip_duration_title),
                style = ReelTheme.type.titleM,
                color = colors.textPrimary,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                SKIP_DURATION_OPTIONS.forEach { seconds ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(seconds) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.media_skip_seconds, seconds),
                            style = ReelTheme.type.bodyM,
                            color = if (seconds == selectedSeconds) colors.accent else colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (seconds == selectedSeconds) {
                            Icon(
                                imageVector = ReelIcons.Check,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.media_skip_cancel),
                    color = colors.accent,
                )
            }
        },
    )
}

@Composable
private fun SpeedDialog(
    title: String,
    options: List<Float>,
    selected: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        title = {
            Text(
                text = title,
                style = ReelTheme.type.titleM,
                color = colors.textPrimary,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { speed ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(speed) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${speedLabel(speed)}x",
                            style = ReelTheme.type.bodyM,
                            color = if (speed == selected) colors.accent else colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        if (speed == selected) {
                            Icon(
                                imageVector = ReelIcons.Check,
                                contentDescription = null,
                                tint = colors.accent,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.media_skip_cancel),
                    color = colors.accent,
                )
            }
        },
    )
}

@Composable
private fun ControlButton(
    icon: ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReelTheme.colors
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(48.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (enabled) colors.overlayLight else colors.overlayLight.copy(alpha = 0.35f),
            modifier = Modifier.size(28.dp),
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun PlayerMenu(
    expanded: Boolean,
    repeatMode: Int,
    orientation: Int,
    skipSeconds: Int,
    autoPlay: Boolean,
    fastForwardSpeed: Float,
    slowMotionSpeed: Float,
    backgroundPlay: Boolean,
    onDismiss: () -> Unit,
    onRepeatMode: (Int) -> Unit,
    onOrientation: (Int) -> Unit,
    onSkipDuration: () -> Unit,
    onFastForwardSpeed: () -> Unit,
    onSlowMotionSpeed: () -> Unit,
    onBackgroundPlayToggle: () -> Unit,
    onToggleAutoPlay: () -> Unit,
) {
    val colors = ReelTheme.colors
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        RepeatOption(
            label = stringResource(R.string.media_menu_repeat_off),
            selected = repeatMode == Player.REPEAT_MODE_OFF,
            onClick = { onRepeatMode(Player.REPEAT_MODE_OFF) },
        )
        RepeatOption(
            label = stringResource(R.string.media_menu_repeat_one),
            selected = repeatMode == Player.REPEAT_MODE_ONE,
            onClick = { onRepeatMode(Player.REPEAT_MODE_ONE) },
        )
        RepeatOption(
            label = stringResource(R.string.media_menu_repeat_all),
            selected = repeatMode == Player.REPEAT_MODE_ALL,
            onClick = { onRepeatMode(Player.REPEAT_MODE_ALL) },
        )
        RotationOption(
            label = stringResource(R.string.media_menu_portrait),
            selected = orientation == ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            onClick = { onOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT) },
        )
        RepeatOption(
            label = stringResource(R.string.media_menu_auto_play),
            selected = autoPlay,
            onClick = onToggleAutoPlay,
        )
        RotationOption(
            label = stringResource(R.string.media_menu_landscape),
            selected = orientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            onClick = { onOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE) },
        )
        RotationOption(
            label = stringResource(R.string.media_menu_auto_rotate),
            selected = orientation == ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            onClick = { onOrientation(ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR) },
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(
                        R.string.media_menu_fast_forward_speed,
                        speedLabel(fastForwardSpeed),
                    ),
                    style = ReelTheme.type.bodyM,
                    color = colors.textPrimary,
                )
            },
            onClick = onFastForwardSpeed,
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(
                        R.string.media_menu_slow_motion_speed,
                        speedLabel(slowMotionSpeed),
                    ),
                    style = ReelTheme.type.bodyM,
                    color = colors.textPrimary,
                )
            },
            onClick = onSlowMotionSpeed,
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = if (backgroundPlay)
                        stringResource(R.string.media_background_play_on)
                    else
                        stringResource(R.string.media_background_play_off),
                    style = ReelTheme.type.bodyM,
                    color = colors.textPrimary,
                )
            },
            onClick = onBackgroundPlayToggle,
        )
        DropdownMenuItem(
            text = {
                Text(
                    text = stringResource(
                        R.string.media_menu_skip_duration,
                        skipSeconds,
                    ),
                    style = ReelTheme.type.bodyM,
                    color = colors.textPrimary,
                )
            },
            onClick = onSkipDuration,
        )
    }
}

@Composable
private fun RepeatOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReelTheme.colors
    DropdownMenuItem(
        text = {
            Text(
                text = if (selected) "✓ $label" else label,
                style = ReelTheme.type.bodyM,
                color = if (selected) colors.accent else colors.textPrimary,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun RotationOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ReelTheme.colors
    DropdownMenuItem(
        text = {
            Text(
                text = if (selected) "✓ $label" else label,
                style = ReelTheme.type.bodyM,
                color = if (selected) colors.accent else colors.textPrimary,
            )
        },
        onClick = onClick,
    )
}

@Composable
private fun ImagePlayer(uri: String) {
    val context = LocalContext.current
    val colors = ReelTheme.colors
    var image by remember(uri) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(uri) {
        image = withContext(Dispatchers.IO) { loadImage(context, uri) }
    }
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = image
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        } else {
            Text(
                text = stringResource(R.string.media_image_loading),
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
        }
    }
}

private const val MAX_IMAGE_DIMENSION = 2_048
private val BRIGHTNESS_OVERRIDE_NONE = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE

private enum class PlayerKind { Video, Image, Audio }

private enum class DragSide { Brightness, Volume }

private sealed interface GestureFeedback {
    data class Brightness(val percent: Int) : GestureFeedback
    data class Volume(val percent: Int) : GestureFeedback
}

private data class SkipFeedback(val zone: GestureZone, val totalSeconds: Int)

private val SKIP_DURATION_OPTIONS = listOf(5, 10, 15)
private val FAST_FORWARD_OPTIONS = listOf(1f,1.5f,2f,2.5f,3f,3.5f,4f,4.5f,5f)
private val SLOW_MOTION_OPTIONS = listOf(0.25f,0.5f,0.75f)

private fun speedLabel(value: Float): String = if (value % 1f == 0f)
    value.toInt().toString()
else
    value.toString()

private fun audioWaveform(seed: Int): FloatArray {
    val count = 56
    return FloatArray(count) { index ->
        val noise = ((seed shr (index % 24)) and 0xff) / 255f
        val wave = abs(sin((index * 0.62f) + (seed % 19)))
        (0.16f + wave.toFloat() * 0.58f + noise * 0.26f).coerceIn(0.08f, 1f)
    }
}

private fun formatTimestamp(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1_000L).toInt()
    val hours = totalSeconds / 3_600
    val minutes = (totalSeconds % 3_600) / 60
    val seconds = totalSeconds % 60
    val paddedMinutes = minutes.toString().padStart(2, '0')
    val paddedSeconds = seconds.toString().padStart(2, '0')
    return if (hours > 0) {
        "$hours:$paddedMinutes:$paddedSeconds"
    } else {
        "$paddedMinutes:$paddedSeconds"
    }
}

private fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun loadImage(context: Context, uri: String): Bitmap? = runCatching {
    val parsed = Uri.parse(uri)
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(parsed)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, bounds)
    }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sampleSize = 1
    while (
        bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
        bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
    ) {
        sampleSize *= 2
    }
    val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
    context.contentResolver.openInputStream(parsed)?.use { stream ->
        BitmapFactory.decodeStream(stream, null, options)
    }
}.getOrNull()

private fun extractFrame(context: Context, uri: String, atMs: Long): Bitmap? = runCatching {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, Uri.parse(uri))
        val frameTimeUs = atMs * 1000
        retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST)
    } finally {
        retriever.release()
    }
}.getOrNull()
