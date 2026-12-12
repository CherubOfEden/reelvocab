package app.reelvocab.feature.media.editor2

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.media.editor2.model.Selection
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun Editor2Screen(
    onBack: () -> Unit,
    uri: String,
    contentW: Int,
    contentH: Int,
    viewModel: Editor2ViewModel = hiltViewModel()
) {
    val project = viewModel.currentProject
    val colors = ReelTheme.colors
    val canUndo = remember { derivedStateOf { viewModel.canUndo } }
    val canRedo = remember { derivedStateOf { viewModel.canRedo } }
    
    var showTextDialog by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }
    var showCanvasDialog by remember { mutableStateOf(false) }
    var cropRatio by remember { mutableStateOf(0f) }
    var useDragHandles by remember { mutableStateOf(true) } // true = drag, false = swipe
    
    val selectedTextId = when (val selection = project.selection) {
        is Selection.TextOf -> selection.id
        else -> null
    }

    val selectedClipIndex = when {
        project.selection is Selection.ClipAt -> (project.selection as Selection.ClipAt).index
        else -> null
    }

    // Auto-open edit dialog when text is selected
    LaunchedEffect(selectedTextId) {
        if (selectedTextId != null) {
            val existingText = project.texts.find { it.id == selectedTextId }
            textInput = existingText?.text ?: ""
            showTextDialog = true
        } else {
            showTextDialog = false
        }
    }

    // Text input dialog
    if (showTextDialog) {
        val editingText = selectedTextId?.let { id -> project.texts.find { t -> id == t.id } }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text(if (editingText != null) "Edit Text" else "Add Text") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = editingText?.text ?: textInput,
                    onValueChange = { newText ->
                        textInput = newText
                    },
                    label = { Text("Text content") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (editingText != null) {
                        viewModel.onEditText(editingText.id, textInput, editingText.colorArgb, editingText.bold, editingText.sizeFrac)
                        showTextDialog = false
                    } else if (textInput.isNotBlank()) {
                        viewModel.onAddText(textInput)
                        textInput = ""
                        showTextDialog = false
                    }
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTextDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val boxSize = PreviewMath.calculatePreviewBox(contentW, contentH, 328f, 424f)

    Column(modifier = Modifier
        .fillMaxSize()
        .background(colors.base)
        .windowInsetsPadding(WindowInsets.navigationBars)
    ) {
        // 1. Top bar
        Box(modifier = Modifier.height(48.dp).fillMaxWidth().background(colors.surface)) {
            IconButton(onClick = onBack) {
                Icon(ReelIcons.ChevronRight, null, tint = colors.textPrimary)
            }
            Text("Editor v2", modifier = Modifier.align(Alignment.Center), color = colors.textPrimary)
        }

        // 2. Preview Area with aspect-ratio-fitting PreviewBox
        Box(
            modifier = Modifier.weight(1f).fillMaxWidth()
                .background(Color.Black)
                .border(1.dp, Color.Red),
            contentAlignment = Alignment.Center
        ) {
            PlayerInBox(
                uri = uri,
                contentW = contentW,
                contentH = contentH,
                boxWidth = boxSize.width.toFloat(),
                boxHeight = boxSize.height.toFloat(),
                project = project,
                colors = colors,
            )
        }

        // 3. Control row: undo/redo (left), play/pause (center), full-view (right)
        Box(modifier = Modifier.height(48.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.Blue)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Undo/Redo
                IconButton(onClick = { viewModel.onUndo() }) {
                    Icon(
                        ReelIcons.Undo,
                        null,
                        tint = if (canUndo.value) colors.textPrimary else Color.Gray
                    )
                }
                IconButton(onClick = { viewModel.onRedo() }) {
                    Icon(
                        ReelIcons.Redo,
                        null,
                        tint = if (canRedo.value) colors.textPrimary else Color.Gray
                    )
                }

                // Play/Pause
                Spacer(Modifier.width(24.dp))
                Icon(
                    ReelIcons.Pause,
                    null,
                    modifier = Modifier.size(24.dp),
                    tint = colors.textPrimary
                )
            }
        }

        // 4 & 5. Ruler and Frame timeline
        val timelineState = rememberTimelineState(project.timelineDurationMs)
        TimelineView(
            state = timelineState,
            project = project,
            onTextSelected = { textItem ->
                textItem?.let { viewModel.onSelectText(it.id) }
            }
        )

        // 6. Text lanes
        Box(modifier = Modifier.height(32.dp).fillMaxWidth().background(colors.elevated).border(1.dp, Color.Magenta)) {
            Text("Text Lanes", modifier = Modifier.align(Alignment.Center), color = colors.textSecondary)
        }

        // 7. Tool row: scissors (with submenu), text, canvas, Save
        Column(modifier = Modifier.height(72.dp).fillMaxWidth().background(colors.surface).border(1.dp, Color.White)) {
            // Canvas tools row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Scissors button
                IconButton(onClick = {
                    if (selectedClipIndex != null) {
                        viewModel.onSplit()
                    }
                }) {
                    Icon(ReelIcons.Scissors, null, tint = colors.textPrimary)
                }

                // Text button
                IconButton(onClick = { showTextDialog = true }) {
                    Icon(ReelIcons.Type, null, tint = colors.textPrimary)
                }

                // Canvas button
                IconButton(onClick = { showCanvasDialog = true }) {
                    Icon(ReelIcons.Crop, null, tint = colors.textPrimary)
                }

                Spacer(Modifier.weight(1f))

                // Save button
                IconButton(onClick = {}) {
                    Icon(ReelIcons.Save, null, tint = colors.textPrimary)
                }
            }

            // Split/Delete row for clip
            if (selectedClipIndex != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.elevated)
                        .padding(horizontal = 48.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = { viewModel.onSplit() }) {
                        Text("Split")
                    }
                    TextButton(onClick = { viewModel.onDelete() }) {
                        Text("Delete")
                    }
                }
            }

            // Split/Delete row for text
            if (selectedTextId != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.elevated)
                        .padding(horizontal = 48.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = { viewModel.onSplitText() }) {
                        Text("Split")
                    }
                    TextButton(onClick = { viewModel.onDeleteText() }) {
                        Text("Delete")
                    }
                }
            }
        }

        // Canvas/Crop Dialog
        if (showCanvasDialog) {
            val originalAspect = project.displayedW.toFloat() / project.displayedH.toFloat()
            AlertDialog(
                onDismissRequest = { showCanvasDialog = false },
                title = { Text("Canvas & Crop", color = colors.textPrimary) },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Crop Mode:", color = colors.textSecondary)
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Drag",
                                color = if (useDragHandles) colors.gold else colors.textSecondary
                            )
                            androidx.compose.material3.Switch(
                                checked = useDragHandles,
                                onCheckedChange = { useDragHandles = it }
                            )
                            Text(
                                "Swipe",
                                color = if (!useDragHandles) colors.gold else colors.textSecondary
                            )
                        }
                        
                        Text("Aspect Ratio:", color = colors.textSecondary)
                        CropChips(
                            selectedRatio = cropRatio,
                            onSelect = { ratio ->
                                cropRatio = ratio
                            }
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showCanvasDialog = false
                    }) {
                        Text("Done", color = colors.gold)
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        cropRatio = 0f
                        useDragHandles = true
                        showCanvasDialog = false
                    }) {
                        Text("Reset", color = colors.textSecondary)
                    }
                }
            )
        }
    }
}