package app.reelvocab.feature.media.editor2

import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import app.reelvocab.feature.media.editor2.model.Clip
import app.reelvocab.feature.media.editor2.model.Project
import app.reelvocab.feature.media.editor2.model.Selection
import app.reelvocab.feature.media.editor2.model.TimelineFunctions
import kotlin.uuid.Uuid

class Editor2ViewModel : ViewModel() {
    private val _currentProject = mutableStateOf(createDummyProject())
    val currentProject: Project get() = _currentProject.value

    private val _history = mutableStateOf(
        app.reelvocab.feature.media.editor2.model.History(present = _currentProject.value)
    )
    val history: app.reelvocab.feature.media.editor2.model.History get() = _history.value

    val canUndo: Boolean get() = history.past.isNotEmpty()
    val canRedo: Boolean get() = history.future.isNotEmpty()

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

    fun onAddText(text: String, colorArgb: Int = 0xFFFFFFF0.toInt(), bold: Boolean = false, sizeFrac: Float = 0.05f) {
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
        val laneAssignment = TimelineFunctions.assignLanes(newTexts)
        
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
            is Selection.TextOf -> selection.textId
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
        
        val laneAssignment = TimelineFunctions.assignLanes(newTexts)
        val newProject = project.copy(texts = newTexts, selection = Selection.None)
        pushToHistory(newProject)
    }

    fun onDeleteText() {
        val project = currentProject
        val selectedTextId = when (val selection = project.selection) {
            is Selection.TextOf -> selection.textId
            else -> return
        }
        
        val newTexts = project.texts.filter { it.id != selectedTextId }
        val newProject = project.copy(texts = newTexts, selection = Selection.None)
        pushToHistory(newProject)
    }
}