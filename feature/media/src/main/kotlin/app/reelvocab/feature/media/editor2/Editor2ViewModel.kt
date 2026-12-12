package app.reelvocab.feature.media.editor2

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import app.reelvocab.core.domain.model.MediaVaultRepository
import app.reelvocab.core.domain.model.VaultItem
import app.reelvocab.core.domain.model.VaultKind
import app.reelvocab.feature.media.editor2.model.Clip
import app.reelvocab.feature.media.editor2.model.Project
import app.reelvocab.feature.media.editor2.model.Selection
import app.reelvocab.feature.media.editor2.model.TextItem
import app.reelvocab.feature.media.editor2.model.TimelineFunctions
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Suppress("androidx.media3.common.util.UnstableApiUsage")
@androidx.annotation.OptIn(UnstableApi::class)
@HiltViewModel
class Editor2ViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vault: MediaVaultRepository,
) : ViewModel() {

    data class ExportState(
        val exporting: Boolean = false,
        val progress: Int = 0,
        val savedUri: String? = null,
        val error: Boolean = false,
    )

    private val _exportState = MutableStateFlow(ExportState())
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _currentProject = mutableStateOf(createDummyProject())
    val currentProject: Project get() = _currentProject.value

    private val _history = mutableStateOf(
        app.reelvocab.feature.media.editor2.model.History(present = _currentProject.value)
    )
    val history: app.reelvocab.feature.media.editor2.model.History get() = _history.value

    val canUndo: Boolean get() = history.past.isNotEmpty()
    val canRedo: Boolean get() = history.future.isNotEmpty()

    private var transformer: Transformer? = null

    private fun createDummyProject(): Project {
        val duration = 90000L // 1:30
        val clip = Clip(0L, duration)
        return Project(
            sourceUri = "file:///sdcard/test_video.mp4", // Placeholder
            sourceDurationMs = duration,
            displayedW = 1080,
            displayedH = 1920,
            clips = listOf(clip),
            texts = emptyList()
        )
    }

    fun onSplit() {
        val project = currentProject
        val selectedClipIndex = when (val selection = project.selection) {
            is Selection.ClipAt -> selection.index
            else -> findClipUnderPlayhead()
        } ?: return

        val playheadMs = project.timelineDurationMs / 2 // Midpoint for demo
        val clips = project.clips

        TimelineFunctions.splitClip(clips, playheadMs).onSuccess { newClips ->
            val newProject = project.copy(clips = newClips, selection = Selection.None)
            pushToHistory(newProject)
        }
    }

    fun onDelete() {
        val project = currentProject
        val selectedClipIndex = when (val selection = project.selection) {
            is Selection.ClipAt -> selection.index
            else -> findClipUnderPlayhead()
        } ?: return

        val texts = project.texts
        TimelineFunctions.deleteClipWithRipple(project.clips, texts, selectedClipIndex)
            .onSuccess { (newClips, newTexts) ->
                val newProject = project.copy(clips = newClips, texts = newTexts, selection = Selection.None)
                pushToHistory(newProject)
            }
    }

    private fun findClipUnderPlayhead(): Int? {
        // Simplified: find middle clip
        val clips = currentProject.clips
        if (clips.isEmpty()) return null
        val playheadMs = currentProject.timelineDurationMs / 2
        var accumulated = 0L
        for (i in clips.indices) {
            val clip = clips[i]
            if (playheadMs in accumulated..(accumulated + clip.durationMs)) {
                return i
            }
            accumulated += clip.durationMs
        }
        return null
    }

    private fun pushToHistory(newProject: Project) {
        _history.value = history.push(newProject)
        _currentProject.value = newProject
    }

    fun onUndo() {
        if (canUndo) {
            val newHistory = history.undo()
            _history.value = newHistory
            _currentProject.value = newHistory.present
        }
    }

    fun onRedo() {
        if (canRedo) {
            val newHistory = history.redo()
            _history.value = newHistory
            _currentProject.value = newHistory.present
        }
    }

    fun onAddText(text: String, colorArgb: Int = 0xFFFFFFFF.toInt(), bold: Boolean = false, sizeFrac: Float = 0.05f) {
        val project = currentProject
        val playheadMs = project.timelineDurationMs / 2

        val newText = TimelineFunctions.addTextDefaults(
            id = java.util.UUID.randomUUID().toString(),
            text = text,
            playheadMs = playheadMs,
            projectDurationMs = project.timelineDurationMs,
            colorArgb = colorArgb,
            bold = bold,
            sizeFrac = sizeFrac
        )

        val newTexts = project.texts + newText
        
        val newProject = project.copy(texts = newTexts, selection = Selection.TextOf(newText.id))
        pushToHistory(newProject)
    }

    fun onSelectText(textId: String) {
        val project = currentProject
        val textItem = project.texts.find { it.id == textId } ?: return
        val newProject = project.copy(selection = Selection.TextOf(textId))
        _currentProject.value = newProject
    }

    fun onEditText(textId: String, newText: String, newColorArgb: Int, newBold: Boolean, newSizeFrac: Float) {
        val project = currentProject
        val oldText = project.texts.find { it.id == textId } ?: return
        val updatedText = oldText.copy(
            text = newText,
            colorArgb = newColorArgb,
            bold = newBold,
            sizeFrac = newSizeFrac
        )
        val newTexts = project.texts.map { if (it.id == textId) updatedText else it }
        val newProject = project.copy(texts = newTexts, selection = Selection.TextOf(textId))
        pushToHistory(newProject)
    }

    fun onSplitText() {
        val project = currentProject
        val selectedTextId = when (val selection = project.selection) {
            is Selection.TextOf -> selection.id
            else -> return
        }
        val selectedText = project.texts.find { it.id == selectedTextId } ?: return
        
        val playheadMs = project.timelineDurationMs / 2
        val newTexts = TimelineFunctions.splitText(
            project.texts,
            selectedTextId,
            playheadMs,
            { java.util.UUID.randomUUID().toString() }
        ).getOrDefault(project.texts)
        
        val newProject = project.copy(texts = newTexts, selection = Selection.None)
        pushToHistory(newProject)
    }

    fun onDeleteText() {
        val project = currentProject
        val selectedTextId = when (val selection = project.selection) {
            is Selection.TextOf -> selection.id
            else -> return
        }
        
        val newTexts = project.texts.filter { it.id != selectedTextId }
        val newProject = project.copy(texts = newTexts, selection = Selection.None)
        pushToHistory(newProject)
    }

    @OptIn(UnstableApi::class)
    fun onSave() {
        val project = currentProject
        if (_exportState.value.exporting || project.clips.isEmpty()) return

        _exportState.update { it.copy(exporting = true, progress = 0, error = false, savedUri = null) }

        viewModelScope.launch {
            val startedAt = System.currentTimeMillis()
            val vaultDir = File(context.filesDir, "vault").apply { mkdirs() }
            val output = File(vaultDir, "edit_$startedAt.mp4")

            // Build media items for each clip with effects
            val mediaItems = project.clips.mapIndexed { index, clip ->
                val mediaItem = MediaItem.Builder()
                    .setUri(Uri.parse(project.sourceUri))
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.srcStartMs)
                            .setEndPositionMs(clip.srcEndMs)
                            .build()
                    )
                    .build()
                
                val cropEffect = project.crop?.let { crop ->
                    val l = 2f * crop.left - 1f
                    val r = 2f * crop.right - 1f
                    val t = 1f - 2f * crop.top
                    val b = 1f - 2f * crop.bottom
                    Crop(l, r, b, t)
                }

                val editedItem = EditedMediaItem.Builder(mediaItem).apply {
                    val effects = mutableListOf<androidx.media3.common.Effect>()
                    if (cropEffect != null) {
                        effects.add(cropEffect)
                    }
                    // Add text overlays for this clip-time range
                    val overlays = project.texts.filter { text ->
                        text.startMs < clip.srcEndMs && text.endMs > clip.srcStartMs
                    }.map { text ->
                        BitmapOverlay.createStaticBitmapOverlay(renderTextBitmap(text))
                    }
                    effects.addAll(overlays as List<androidx.media3.common.Effect>)
                    setEffects(Effects(emptyList(), effects))
                }.build()
                
                editedItem
            }

                        val composition = Composition.Builder(
                listOf(androidx.media3.transformer.EditedMediaItemSequence(mediaItems))
            ).build()

            val transformerInstance = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(
                        composition: Composition,
                        exportResult: ExportResult,
                    ) {
                        val savedItem = VaultItem(
                            id = "edit_$startedAt",
                            uri = "file://${output.absolutePath}",
                            title = "Video (edited)",
                            kind = VaultKind.Video,
                            createdAtEpochMs = startedAt,
                        )
                        viewModelScope.launch {
                            runCatching { vault.add(savedItem) }
                            _exportState.update {
                                it.copy(
                                    exporting = false,
                                    progress = 100,
                                    savedUri = savedItem.uri,
                                )
                            }
                        }
                        transformer = null
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exception: ExportException,
                    ) {
                        runCatching { output.delete() }
                        viewModelScope.launch {
                            _exportState.update { it.copy(exporting = false, progress = 0, error = true) }
                        }
                        transformer = null
                    }
                })
                .build()

            transformer = transformerInstance
            transformerInstance.start(composition, output.absolutePath)
            monitorProgress(transformerInstance)
        }
    }

    private fun renderTextBitmap(text: TextItem): Bitmap {
        val w = currentProject.displayedW
        val h = currentProject.displayedH
        val textSizePx = text.sizeFrac * h
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            color = text.colorArgb
            textSize = textSizePx
            isAntiAlias = true
        }
        if (text.bold) {
            paint.isFakeBoldText = true
        }
        val textWidth = paint.measureText(text.text)
        val x = (text.cx * w) - (textWidth / 2)
        val y = (text.cy * h) + (textSizePx / 3) // Simple baseline adjustment
        canvas.drawText(text.text, x, y, paint)
        return bitmap
    }

    private fun monitorProgress(instance: Transformer) {
        viewModelScope.launch {
            val holder = ProgressHolder()
            while (_exportState.value.exporting && transformer === instance) {
                val state = instance.getProgress(holder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    _exportState.update { it.copy(progress = holder.progress.coerceIn(0, 100)) }
                }
                delay(220L)
            }
        }
    }

    override fun onCleared() {
        transformer?.cancel()
        transformer = null
        super.onCleared()
    }
}