package app.reelvocab.feature.media.editor2

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.media.editor2.model.Selection

@Composable
fun Editor2Screen(
    onBack: () -> Unit,
    uri: String,
    contentW: Int,
    contentH: Int,
    viewModel: Editor2ViewModel = viewModel()
) {
    val project = viewModel.currentProject
    val colors = ReelTheme.colors
    val canUndo = remember { derivedStateOf { viewModel.canUndo } }
    val canRedo = remember { derivedStateOf { viewModel.canRedo } }
    
    var showTextDialog by remember { mutableStateOf(false) }
    var textInput by remember { mutableStateOf("") }
    
    val boxSize = PreviewMath.calculatePreviewBox(contentW, contentH, 328f, 424f)

    if (showTextDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showTextDialog = false },
            title = { Text("Add Text") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = textInput,
                    onValueChange = { textInput = it },
                    label = { Text("Text content") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (textInput.isNotBlank()) {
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
            val selectedClipIndex = when {
                project.selection is Selection.ClipAt -> (project.selection as Selection.ClipAt).index
                else -> null
            }
            val selectedTextId = when (val selection = project.selection) {
                is Selection.TextOf -> selection.textId
                else -> null
            }

            // Canvas tools row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Scissors button
                IconButton(onClick = {
                    // TODO: Show submenu with Split and Delete
                }) {
                    Icon(ReelIcons.Scissors, null, tint = colors.textPrimary)
                }

                // Text button
                IconButton(onClick = { showTextDialog = true }) {
                    Icon(ReelIcons.Type, null, tint = colors.textPrimary)
                }

                // Canvas button
                IconButton(onClick = {}) {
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

        // Edit Text Dialog
        if (showTextDialog) {
            val selectedText = project.texts.find { it.id == selectedTextId }
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showTextDialog = false },
                title = { Text(if (selectedTextId != null) "Edit Text" else "Add Text") },
                text = {
                    Column {
                        androidx.compose.material3.OutlinedTextField(
                            value = if (selectedTextId != null && selectedText != null) selectedText.text else textInput,
                            onValueChange = { newText ->
                                if (selectedTextId != null && selectedText != null) {
                                    viewModel.onEditText(selectedTextId, newText, selectedText.colorArgb, selectedText.bold, selectedText.sizeFrac)
                                } else {
                                    textInput = newText
                                }
                            },
                            label = { Text("Text content") }
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (selectedTextId != null && selectedText != null) {
                            // Already updated via onValueChange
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
    }
}