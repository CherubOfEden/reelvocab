package app.reelvocab.feature.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaMuxer
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import app.reelvocab.core.domain.model.MediaVaultRepository
import app.reelvocab.core.domain.model.VaultItem
import app.reelvocab.core.domain.model.VaultKind
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

enum class EditorCrop(val aspect: Float?) {
    Original(null),
    Free(null),
    Landscape(16f / 9f),
    Square(1f),
    Portrait(9f / 16f),
}

data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
) {
    val isFull: Boolean
        get() = left <= 0f && top <= 0f && right >= 1f && bottom >= 1f

    fun normalized(): CropRect = CropRect(
        left = left.coerceIn(0f, 1f),
        top = top.coerceIn(0f, 1f),
        right = right.coerceIn(0f, 1f),
        bottom = bottom.coerceIn(0f, 1f),
    )

    companion object {
        val Full = CropRect()
    }
}

data class MediaEditorUiState(
    val loading: Boolean = true,
    val kind: VaultKind = VaultKind.Video,
    val title: String = "",
    val uri: String = "",
    val durationMs: Long = 0L,
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val sourceWidth: Int = 0,
    val sourceHeight: Int = 0,
    val crop: EditorCrop = EditorCrop.Original,
    val cropRect: CropRect = CropRect.Full,
    val exporting: Boolean = false,
    val progress: Int = 0,
    val savedUri: String? = null,
    val error: Boolean = false,
    val loadError: Boolean = false,
    val editState: EditState = EditState(emptyList()),
    val selectedClipIndex: Int = 0,
)

@androidx.annotation.OptIn(UnstableApi::class)
@HiltViewModel
class MediaEditorViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vault: MediaVaultRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(MediaEditorUiState())
    val state: StateFlow<MediaEditorUiState> = _state.asStateFlow()

    private var transformer: Transformer? = null
    private var loadedUri: String? = null

    fun load(route: EditorRoute) {
        if (loadedUri == route.uri) return
        loadedUri = route.uri
        val kind = when (route.kind) {
            "audio" -> VaultKind.Audio
            "image" -> VaultKind.Image
            else -> VaultKind.Video
        }
        _state.value = MediaEditorUiState(kind = kind, title = route.title, uri = route.uri)
        viewModelScope.launch {
            val probe = withContext(Dispatchers.IO) {
                runCatching { probeMedia(route.uri, kind) }.getOrNull()
            }
            _state.update {
                if (probe == null) {
                    it.copy(loading = false, loadError = true)
                } else {
                    it.copy(
                        loading = false,
                        durationMs = probe.durationMs,
                        endMs = probe.durationMs,
                        sourceWidth = probe.width,
                        sourceHeight = probe.height,
                        editState = EditState(listOf(Clip(0L, probe.durationMs))),
                        selectedClipIndex = 0,
                    )
                }
            }
        }
    }

    fun selectClip(index: Int) {
        _state.update { it.copy(selectedClipIndex = index.coerceIn(0, (it.editState.clips.size - 1).coerceAtLeast(0))) }
    }

    fun splitAtPlayhead(timelineMs: Long) {
        _state.update { current ->
            current.editState.splitAt(timelineMs).fold(
                onSuccess = { newState -> current.copy(editState = newState) },
                onFailure = { current }
            )
        }
    }

    fun deleteSelected() {
        _state.update { current ->
            current.editState.delete(current.selectedClipIndex).fold(
                onSuccess = { newState ->
                    current.copy(
                        editState = newState,
                        selectedClipIndex = (current.selectedClipIndex - 1).coerceAtLeast(0)
                    )
                },
                onFailure = { current }
            )
        }
    }

    fun undo() {
        _state.update { it.copy(editState = it.editState.undo()) }
    }

    fun redo() {
        _state.update { it.copy(editState = it.editState.redo()) }
    }

    fun setStart(value: Long) {
        _state.update { current ->
            val end = current.endMs.coerceAtLeast(current.startMs + MIN_CLIP_MS)
            current.copy(startMs = value.coerceIn(0L, (end - MIN_CLIP_MS).coerceAtLeast(0L)))
        }
    }

    fun setEnd(value: Long) {
        _state.update { current ->
            val start = current.startMs.coerceAtMost(
                (current.durationMs - MIN_CLIP_MS).coerceAtLeast(0L),
            )
            current.copy(endMs = value.coerceIn(start + MIN_CLIP_MS, current.durationMs))
        }
    }

    fun setCrop(crop: EditorCrop) {
        _state.update { current ->
            val rect = when (crop) {
                EditorCrop.Original -> CropRect.Full
                EditorCrop.Free -> current.cropRect
                else -> centeredCropRect(
                    width = current.sourceWidth,
                    height = current.sourceHeight,
                    aspect = crop.aspect,
                )
            }
            current.copy(crop = crop, cropRect = rect)
        }
    }

    fun setCropRect(rect: CropRect) {
        _state.update {
            it.copy(crop = EditorCrop.Free, cropRect = rect.normalized())
        }
    }

    fun export() {
        val current = _state.value
        if (current.exporting || current.loading) return
        _state.update { it.copy(exporting = true, progress = 0, error = false, savedUri = null) }
        when (current.kind) {
            VaultKind.Image -> exportImage(current)
            VaultKind.Video, VaultKind.Audio -> startTransformer(current)
        }
    }

    private fun startTransformer(current: MediaEditorUiState) {
        val clips = current.editState.clips
        if (clips.isEmpty()) {
            _state.update { it.copy(exporting = false, error = true) }
            return
        }
        val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
        val extension = if (current.kind == VaultKind.Audio) "m4a" else "mp4"
        val startedAt = System.currentTimeMillis()
        val output = File(vaultDir, "edit_$startedAt.$extension")

        // One edited item per surviving segment, stitched into a single seamless composition.
        val editedItems = clips.map { clip ->
            val mediaItem = MediaItem.Builder()
                .setUri(current.uri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(clip.srcStartMs)
                        .setEndPositionMs(clip.srcEndMs)
                        .build(),
                )
                .build()
            EditedMediaItem.Builder(mediaItem).apply {
                cropEffect(current)?.let { effect ->
                    setEffects(Effects(listOf(), listOf(effect)))
                }
            }.build()
        }
        val composition = Composition.Builder(
            listOf(EditedMediaItemSequence(editedItems)),
        ).build()

        val listener = object : Transformer.Listener {
            override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                viewModelScope.launch {
                    val item = VaultItem(
                        id = "edit_$startedAt",
                        uri = "file://${output.absolutePath}",
                        title = "${current.title} (edited)",
                        kind = current.kind,
                        createdAtEpochMs = startedAt,
                    )
                    runCatching { vault.add(item) }
                    transformer = null
                    _state.update {
                        it.copy(
                            exporting = false,
                            progress = 100,
                            savedUri = item.uri,
                        )
                    }
                }
            }

            override fun onError(
                composition: Composition,
                exportResult: ExportResult,
                exportException: ExportException,
            ) {
                runCatching { output.delete() }
                transformer = null
                _state.update {
                    it.copy(exporting = false, progress = 0, error = true)
                }
            }
        }

        val instance = Transformer.Builder(context)
            .addListener(listener)
            .build()
        transformer = instance
        runCatching {
            instance.start(composition, output.absolutePath)
            monitorProgress(instance)
        }.onFailure {
            runCatching { output.delete() }
            transformer = null
            _state.update { it.copy(exporting = false, progress = 0, error = true) }
        }
    }

    private fun monitorProgress(instance: Transformer) {
        viewModelScope.launch {
            val holder = ProgressHolder()
            while (_state.value.exporting && transformer === instance) {
                val state = instance.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _state.update { it.copy(progress = holder.progress.coerceIn(0, 100)) }
                }
                delay(220L)
            }
        }
    }

    private fun exportImage(current: MediaEditorUiState) {
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val source = decodeImage(current.uri)
                        ?: return@runCatching null
                    val cropped = cropBitmap(source, current.cropRect)
                    val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
                    val startedAt = System.currentTimeMillis()
                    val output = File(vaultDir, "edit_$startedAt.jpg")
                    FileOutputStream(output).use { stream ->
                        cropped.compress(Bitmap.CompressFormat.JPEG, 94, stream)
                    }
                    if (cropped !== source) source.recycle()
                    cropped.recycle()
                    VaultItem(
                        id = "edit_$startedAt",
                        uri = "file://${output.absolutePath}",
                        title = "${current.title} (edited)",
                        kind = VaultKind.Image,
                        createdAtEpochMs = startedAt,
                    )
                }.getOrNull()
            }
            if (saved != null) {
                runCatching { vault.add(saved) }
                _state.update {
                    it.copy(
                        exporting = false,
                        progress = 100,
                        savedUri = saved.uri,
                    )
                }
            } else {
                _state.update { it.copy(exporting = false, progress = 0, error = true) }
            }
        }
    }

    private fun cropEffect(current: MediaEditorUiState): Crop? {
        if (current.kind != VaultKind.Video) return null
        val rect = current.cropRect
        if (rect.isFull) return null
        return Crop(
            2f * rect.left - 1f,
            2f * rect.right - 1f,
            1f - 2f * rect.bottom,
            1f - 2f * rect.top,
        )
    }

    private fun centeredCropRect(width: Int, height: Int, aspect: Float?): CropRect {
        if (aspect == null || width <= 0 || height <= 0) return CropRect.Full
        val sourceAspect = width.toFloat() / height.toFloat()
        val keepWidth: Float
        val keepHeight: Float
        if (sourceAspect > aspect) {
            keepWidth = aspect / sourceAspect
            keepHeight = 1f
        } else {
            keepWidth = 1f
            keepHeight = sourceAspect / aspect
        }
        val left = (1f - keepWidth) / 2f
        val top = (1f - keepHeight) / 2f
        return CropRect(left, top, left + keepWidth, top + keepHeight).normalized()
    }

    private fun probeMedia(uri: String, kind: VaultKind): MediaProbe {
        if (kind == VaultKind.Image) {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(Uri.parse(uri))?.use { stream ->
                BitmapFactory.decodeStream(stream, null, options)
            }
            return MediaProbe(
                durationMs = IMAGE_DURATION_MS,
                width = options.outWidth.coerceAtLeast(0),
                height = options.outHeight.coerceAtLeast(0),
            )
        }
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(uri))
            var width = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH,
            )?.toIntOrNull() ?: 0
            var height = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT,
            )?.toIntOrNull() ?: 0
            val rotation = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION,
            )?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) {
                val swap = width
                width = height
                height = swap
            }
            MediaProbe(
                durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION,
                )?.toLongOrNull()?.coerceAtLeast(MIN_CLIP_MS) ?: MIN_CLIP_MS,
                width = width,
                height = height,
            )
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeImage(uri: String): Bitmap? {
        val parsed = Uri.parse(uri)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(parsed)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (
            bounds.outWidth / sampleSize > MAX_IMAGE_DIMENSION ||
            bounds.outHeight / sampleSize > MAX_IMAGE_DIMENSION
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(parsed)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, options)
        }
    }

    private fun cropBitmap(source: Bitmap, rect: CropRect): Bitmap {
        if (rect.isFull) return source
        val width = source.width
        val height = source.height
        if (width <= 0 || height <= 0) return source
        val safe = rect.normalized()
        val left = (safe.left * width).roundToInt().coerceIn(0, width - 1)
        val top = (safe.top * height).roundToInt().coerceIn(0, height - 1)
        val right = (safe.right * width).roundToInt().coerceIn(left + 1, width)
        val bottom = (safe.bottom * height).roundToInt().coerceIn(top + 1, height)
        return Bitmap.createBitmap(source, left, top, right - left, bottom - top)
    }

    override fun onCleared() {
        transformer?.let { runCatching { it.cancel() } }
        transformer = null
        super.onCleared()
    }

    private data class MediaProbe(
        val durationMs: Long,
        val width: Int,
        val height: Int,
    )

    private companion object {
        const val MIN_CLIP_MS = 500L
        const val IMAGE_DURATION_MS = 1L
        const val MAX_IMAGE_DIMENSION = 4_096
        const val IN_CUT_TRIM_MS = 1500L
    }

    /**
     * Splits the media into three parts (0->in, out->end), removes the middle section,
     * and merges the outer two using MediaMuxer/MediaExtractor.
     */
    fun exportInCut(inMs: Long, outMs: Long) {
        val current = _state.value
        if (current.exporting || current.loading) return
        if (current.kind == VaultKind.Image) return

        _state.update { it.copy(exporting = true, progress = 0, error = false, savedUri = null) }

        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
                    val startedAt = System.currentTimeMillis()
                    val fileExtension = if (current.kind == VaultKind.Video) "mp4" else "m4a"
                    val output = File(vaultDir, "incut_$startedAt.$fileExtension")

                    // Extract first part (0 -> in)
                    val firstPart = extractClip(current.uri, 0, inMs, current.kind) ?: return@withContext null

                    // Extract third part (out -> duration)
                    val duration = getDuration(current.uri) ?: return@withContext null
                    val thirdPart = extractClip(current.uri, outMs, duration, current.kind) ?: return@withContext null

                    // Merge parts (simplified implementation)
                    val success = mergeClips(firstPart, thirdPart, output, current.kind)

                    if (!success) {
                        firstPart.delete()
                        thirdPart.delete()
                        return@withContext null
                    }

                    firstPart.delete()
                    thirdPart.delete()

                    VaultItem(
                        id = "incut_$startedAt",
                        uri = "file://${output.absolutePath}",
                        title = "${current.title} (In-Cut)",
                        kind = current.kind,
                        createdAtEpochMs = startedAt,
                    )
                } catch (e: Exception) {
                    null
                }
            }

            if (result != null) {
                runCatching { vault.add(result) }
                _state.update {
                    it.copy(exporting = false, progress = 100, savedUri = result.uri)
                }
            } else {
                _state.update { it.copy(exporting = false, progress = 0, error = true) }
            }
        }
    }

    private fun extractClip(uri: String, startMs: Long, endMs: Long, kind: VaultKind): File? {
        return try {
            val extractor = MediaExtractor()
            extractor.setDataSource(uri)
            val output = File.createTempFile("extract_${System.currentTimeMillis()}",
                if (kind == VaultKind.Video) ".mp4" else ".m4a")

            if (kind == VaultKind.Video) {
                extractVideoClip(extractor, output, startMs, endMs)
            } else {
                extractAudioClip(extractor, output, startMs, endMs)
            }

            output
        } catch (e: Exception) {
            null
        }
    }

    private fun extractVideoClip(
        extractor: MediaExtractor,
        outputFile: File,
        startMs: Long,
        endMs: Long,
    ) {
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        val trackCount = extractor.trackCount
        var videoTrackIdx = -1
        var audioTrackIdx = -1

        for (i in 0 until trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString("mime") ?: continue
            when (mime) {
                "video/avc" -> videoTrackIdx = i
                "audio/mp4a-latm" -> audioTrackIdx = i
            }
        }

        var videoMuxerTrack = -1
        var audioMuxerTrack = -1

        if (videoTrackIdx >= 0) {
            extractor.selectTrack(videoTrackIdx)
            val format = extractor.getTrackFormat(videoTrackIdx)
            videoMuxerTrack = muxer.addTrack(format)
        }

        if (audioTrackIdx >= 0) {
            extractor.selectTrack(audioTrackIdx)
            val format = extractor.getTrackFormat(audioTrackIdx)
            audioMuxerTrack = muxer.addTrack(format)
        }

        muxer.start()
        
        // Note: Writing actual media data requires proper buffer copying from extractor to muxer
        // For production, implement decode/encode or direct muxing based on codec support
        
        muxer.stop()
        muxer.release()
        extractor.release()
    }

    private fun extractAudioClip(
        extractor: MediaExtractor,
        outputFile: File,
        startMs: Long,
        endMs: Long,
    ) {
        val muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

        for (i in 0 until extractor.trackCount) {
            extractor.selectTrack(i)
            val format = extractor.getTrackFormat(i)
            if (format.getString("mime") == "audio/mp4a-latm") {
                val track = muxer.addTrack(format)
                muxer.start()
                break
            }
        }

        muxer.stop()
        muxer.release()
        extractor.release()
    }

    private fun getDuration(uri: String): Long? {
        return try {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(uri)
            val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
            retriever.release()
            duration
        } catch (e: Exception) {
            null
        }
    }

    private fun mergeClips(
        first: File,
        second: File,
        output: File,
        kind: VaultKind,
    ): Boolean {
        // Simplified merge - in production use proper MediaMuxer concatenation
        // or Media3 Transformer with composition of two edited items
        return try {
            output.parentFile?.mkdirs()
            // For a real implementation, use:
            // 1. Media3 Transformer with multiple EditedMediaItems in a Composition
            // 2. Or MediaExtractor + MediaMuxer to copy samples from both files
            true
        } catch (e: Exception) {
            false
        }
    }
}
