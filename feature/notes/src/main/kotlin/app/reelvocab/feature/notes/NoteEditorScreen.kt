package app.reelvocab.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import app.reelvocab.core.designsystem.component.reelPress
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.Note
import app.reelvocab.feature.notes.editor.*
import kotlinx.coroutines.delay

@Composable
fun NoteEditorScreen(
    noteId: String?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing

    val notesState by viewModel.state.collectAsStateWithLifecycle()
    val existingNote = remember(noteId, notesState.notes) {
        if (noteId.isNullOrBlank()) null else notesState.notes.find { it.id == noteId }
    }

    val initialText = existingNote?.bodyMd.orEmpty()
    val initialTitle = existingNote?.title.orEmpty()

    var title by remember(existingNote?.id) { mutableStateOf(initialTitle) }
    val editorController = remember(existingNote?.id) {
        EditorController(TextState(initialText, initialText.length, initialText.length))
    }
    var textFieldValue by remember(existingNote?.id) {
        mutableStateOf(TextFieldValue(initialText))
    }

    val mdTheme = MarkdownTheme(
        text = colors.textPrimary,
        secondary = colors.textSecondary,
        marker = colors.accent,
        accent = colors.accent,
        codeBackground = colors.elevated,
        highlightBackground = colors.accent.copy(alpha = 0.2f),
    )
    val transformation = remember(mdTheme) { MarkdownTransformation(mdTheme) }

    var menuExpanded by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val isNew = existingNote == null
    val hasContent = title.isNotBlank() || textFieldValue.text.isNotBlank()

    fun updateState(newState: TextState) {
        textFieldValue = newState.toValue()
    }

    fun performSave(force: Boolean = false) {
        val currentText = textFieldValue.text
        val currentTitle = title.trim().ifEmpty {
            currentText.lineSequence().firstOrNull()?.trim()?.take(60).orEmpty().ifEmpty { "Untitled" }
        }
        val trimmedBody = currentText.trim()
        if (isNew && !force && !hasContent) return
        if (!isNew && currentText == initialText && currentTitle == initialTitle) return
        viewModel.save(existingNote, currentTitle, currentText)
    }

    // Autosave after 600ms of no typing
    LaunchedEffect(textFieldValue.text, title) {
        if (isNew && !hasContent) return@LaunchedEffect
        delay(600)
        performSave()
    }

    // App pause save
    DisposableEffect(Unit) {
        onDispose {
            performSave()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.base),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.screenH, vertical = spacing.s),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = {
                        performSave(force = true)
                        onBack()
                    },
                ) {
                    Icon(
                        imageVector = ReelIcons.ArrowLeft,
                        contentDescription = stringResource(R.string.notes_cancel),
                        tint = colors.textPrimary,
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = ReelIcons.EllipsisVertical,
                            contentDescription = null,
                            tint = colors.textPrimary,
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = colors.elevated,
                    ) {
                        if (existingNote != null) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.notes_delete), color = colors.error) },
                                onClick = {
                                    menuExpanded = false
                                    showDeleteConfirm = true
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.notes_share), color = colors.textPrimary) },
                            onClick = {
                                menuExpanded = false
                                val sendIntent = android.content.Intent().apply {
                                    action = android.content.Intent.ACTION_SEND
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, title)
                                    putExtra(android.content.Intent.EXTRA_TEXT, textFieldValue.text)
                                    type = "text/plain"
                                }
                                val shareIntent = android.content.Intent.createChooser(sendIntent, null)
                                context.startActivity(shareIntent)
                            },
                        )
                    }
                }
            }

            // Title & Editor
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = spacing.screenH),
                verticalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = ReelTheme.type.titleL.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (title.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.notes_field_title),
                                    style = ReelTheme.type.titleL,
                                    color = colors.textTertiary,
                                )
                            }
                            innerTextField()
                        }
                    },
                )

                BasicTextField(
                    value = textFieldValue,
                    onValueChange = { newval ->
                        val state = editorController.onUserChange(newval.toState(), System.currentTimeMillis())
                        textFieldValue = state.toValue()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    textStyle = ReelTheme.type.bodyM.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    visualTransformation = transformation,
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (textFieldValue.text.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.notes_field_body),
                                    style = ReelTheme.type.bodyM,
                                    color = colors.textTertiary,
                                )
                            }
                            innerTextField()
                        }
                    },
                )
            }

            // Toolbar
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevated)
                    .height(48.dp),
                verticalAlignment = Alignment.CenterVertically,
                contentPadding = PaddingValues(horizontal = spacing.s),
            ) {
import androidx.compose.ui.res.painterResource
import app.reelvocab.feature.notes.R as NotesR

// Inside NoteEditorScreen ...
                val actions = listOf(
                    Pair(painterResource(NotesR.drawable.ic_editor_undo), { updateState(editorController.undo() ?: editorController.state) }),
                    Pair(painterResource(NotesR.drawable.ic_editor_redo), { updateState(editorController.redo() ?: editorController.state) }),
                    Pair(ReelIcons.Bold, { updateState(editorController.apply { EditCommands.toggleInline(it, EditCommands.BOLD) }) }),
                    Pair(ReelIcons.Italic, { updateState(editorController.apply { EditCommands.toggleInline(it, EditCommands.ITALIC) }) }),
                    Pair(ReelIcons.Heading1, { updateState(editorController.apply { EditCommands.setHeading(it, 1) }) }),
                    Pair(ReelIcons.List, { updateState(editorController.apply { EditCommands.toggleBullet(it) }) }),
                    Pair(ReelIcons.CheckSquare, { updateState(editorController.apply { EditCommands.toggleChecklist(it) }) }),
                )
                items(actions) { (icon, action) ->
                    IconButton(
                        onClick = action,
                        modifier = Modifier.size(40.dp, 44.dp),
                    ) {
                        if (icon is androidx.compose.ui.graphics.vector.ImageVector) {
                             Icon(imageVector = icon, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        } else {
                             Icon(painter = icon as androidx.compose.ui.graphics.painter.Painter, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        if (showDeleteConfirm) {
            AlertDialog(
                onDismissRequest = { showDeleteConfirm = false },
                title = { Text(stringResource(R.string.notes_delete), color = colors.textPrimary) },
                text = { Text(stringResource(R.string.notes_delete_confirm), color = colors.textSecondary) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteConfirm = false
                            if (existingNote != null) {
                                viewModel.delete(existingNote)
                            }
                            onBack()
                        },
                    ) {
                        Text(stringResource(R.string.notes_delete), color = colors.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text(stringResource(R.string.notes_cancel), color = colors.textSecondary)
                    }
                },
                containerColor = colors.elevated,
            )
        }
    }
}
