package app.reelvocab.feature.notes

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.core.designsystem.component.reelPress
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.Note
import app.reelvocab.feature.notes.editor.*
import app.reelvocab.feature.notes.R
import kotlinx.coroutines.delay

private val noteColorPalette = listOf(
    0xFFE53935, 0xFFFB8C00, 0xFFFDD835, 0xFF43A047, 0xFF00897B,
    0xFF1E88E5, 0xFF3949AB, 0xFF8E24AA, 0xFFD81B60, 0xFF757575,
)

@OptIn(ExperimentalFoundationApi::class)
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
    var headingMenuExpanded by remember { mutableStateOf(false) }
    var caseMenuExpanded by remember { mutableStateOf(false) }
    var colorMenuExpanded by remember { mutableStateOf(false) }
    var colorBackground by remember { mutableStateOf(false) }
    var showSizeDialog by remember { mutableStateOf(false) }
    var sizeInput by remember { mutableStateOf("24") }

    val imeInsets = WindowInsets.ime
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    var layoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    val bringIntoViewRequester = remember { BringIntoViewRequester() }

    val imeBottom = imeInsets.getBottom(density)

    LaunchedEffect(textFieldValue.selection, imeBottom, layoutResult, viewportSize) {
        withFrameNanos { }
        layoutResult?.let { layout ->
            val transformedSelection = transformation
                .filter(AnnotatedString(textFieldValue.text))
                .offsetMapping
                .originalToTransformed(textFieldValue.selection.end)
            val rect = layout.getCursorRect(transformedSelection)
            bringIntoViewRequester.bringIntoView(rect)
        }
    }

    val minBodyHeight = with(density) {
        (viewportSize.height - 64.dp.roundToPx()).coerceAtLeast(0).toDp()
    }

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

    LaunchedEffect(textFieldValue.text, title) {
        if (isNew && !hasContent) return@LaunchedEffect
        delay(600)
        performSave()
    }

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = spacing.s),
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
                                    putExtra(android.content.Intent.EXTRA_TEXT, stripFormatTags(textFieldValue.text))
                                    type = "text/plain"
                                }
                                val shareIntent = android.content.Intent.createChooser(sendIntent, null)
                                context.startActivity(shareIntent)
                            },
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .onSizeChanged { viewportSize = it }
                    .verticalScroll(scrollState)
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
                        .heightIn(min = minBodyHeight)
                        .bringIntoViewRequester(bringIntoViewRequester),
                    textStyle = ReelTheme.type.bodyM.copy(
                        color = colors.textPrimary,
                        lineHeight = TextUnit.Unspecified,
                    ),
                    cursorBrush = SolidColor(colors.accent),
                    visualTransformation = transformation,
                    onTextLayout = { layoutResult = it },
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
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

            val undoPainter = painterResource(R.drawable.ic_editor_undo)
            val redoPainter = painterResource(R.drawable.ic_editor_redo)

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(colors.elevated)
                    .height(44.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(horizontal = spacing.s),
            ) {
                    item {
                        IconButton(
                            onClick = { updateState(editorController.undo() ?: editorController.state) },
                            modifier = Modifier.size(40.dp, 44.dp),
                        ) {
                            Icon(painter = undoPainter, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { updateState(editorController.redo() ?: editorController.state) },
                            modifier = Modifier.size(40.dp, 44.dp),
                        ) {
                            Icon(painter = redoPainter, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { updateState(editorController.apply { EditCommands.toggleInline(it, EditCommands.BOLD) }) },
                            modifier = Modifier.size(40.dp, 44.dp),
                        ) {
                            Icon(imageVector = ReelIcons.Bold, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { updateState(editorController.apply { EditCommands.toggleInline(it, EditCommands.ITALIC) }) },
                            modifier = Modifier.size(40.dp, 44.dp),
                        ) {
                            Icon(imageVector = ReelIcons.Italic, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        Box {
                            IconButton(
                                onClick = { headingMenuExpanded = true },
                                modifier = Modifier.size(40.dp, 44.dp),
                            ) {
                                Icon(imageVector = ReelIcons.Heading1, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(
                                expanded = headingMenuExpanded,
                                onDismissRequest = { headingMenuExpanded = false },
                                containerColor = colors.elevated,
                            ) {
                                val headings = listOf(
                                    R.string.notes_heading_normal to 0,
                                    R.string.notes_heading_1 to 1,
                                    R.string.notes_heading_2 to 2,
                                    R.string.notes_heading_3 to 3,
                                    R.string.notes_heading_4 to 4,
                                    R.string.notes_heading_5 to 5,
                                    R.string.notes_heading_6 to 6,
                                )
                                headings.forEach { (labelRes, level) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(labelRes), color = colors.textPrimary) },
                                        onClick = {
                                            headingMenuExpanded = false
                                            updateState(editorController.apply { EditCommands.setHeading(it, level) })
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        IconButton(
                            onClick = { showSizeDialog = true },
                            modifier = Modifier.size(40.dp, 44.dp),
                        ) {
                            Text("Aa", color = colors.textPrimary, fontSize = 18.sp)
                        }
                    }
                    item {
                        Box {
                            IconButton(
                                onClick = { caseMenuExpanded = true },
                                modifier = Modifier.size(40.dp, 44.dp),
                            ) {
                                Text("Tt", color = colors.textPrimary, fontSize = 18.sp)
                            }
                            DropdownMenu(
                                expanded = caseMenuExpanded,
                                onDismissRequest = { caseMenuExpanded = false },
                                containerColor = colors.elevated,
                            ) {
                                val cases = listOf(
                                    R.string.notes_case_normal to CaseMode.NORMAL,
                                    R.string.notes_case_upper to CaseMode.UPPER,
                                    R.string.notes_case_title to CaseMode.TITLE,
                                    R.string.notes_case_lower to CaseMode.LOWER,
                                )
                                cases.forEach { (labelRes, mode) ->
                                    DropdownMenuItem(
                                        text = { Text(stringResource(labelRes), color = colors.textPrimary) },
                                        onClick = {
                                            caseMenuExpanded = false
                                            updateState(editorController.apply { EditCommands.transformCase(it, mode) })
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Box {
                            IconButton(
                                onClick = { colorMenuExpanded = true },
                                modifier = Modifier.size(40.dp, 44.dp),
                            ) {
                                Icon(imageVector = ReelIcons.Palette, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                            }
                            DropdownMenu(
                                expanded = colorMenuExpanded,
                                onDismissRequest = { colorMenuExpanded = false },
                                containerColor = colors.elevated,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    TextButton(onClick = { colorBackground = false }) {
                                        Text(
                                            text = stringResource(R.string.notes_color_text),
                                            color = if (colorBackground) colors.textSecondary else colors.accent,
                                        )
                                    }
                                    TextButton(onClick = { colorBackground = true }) {
                                        Text(
                                            text = stringResource(R.string.notes_color_background),
                                            color = if (colorBackground) colors.accent else colors.textSecondary,
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    noteColorPalette.forEach { argb ->
                                        Box(
                                            modifier = Modifier
                                                .size(24.dp)
                                                .clip(CircleShape)
                                                .background(Color(argb))
                                                .clickable {
                                                    colorMenuExpanded = false
                                                    updateState(editorController.apply { EditCommands.applyColor(it, argb, colorBackground) })
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        IconButton(
                            onClick = { updateState(editorController.apply { EditCommands.toggleBullet(it) }) },
                            modifier = Modifier.size(40.dp, 44.dp),
                        ) {
                            Icon(imageVector = ReelIcons.List, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                    item {
                        IconButton(
                            onClick = { updateState(editorController.apply { EditCommands.toggleChecklist(it) }) },
                            modifier = Modifier.size(40.dp, 44.dp),
                        ) {
                            Icon(imageVector = ReelIcons.CheckSquare, contentDescription = null, tint = colors.textPrimary, modifier = Modifier.size(20.dp))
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

            if (showSizeDialog) {
                val parsedSize = sizeInput.toIntOrNull()
                val sizeValid = parsedSize != null && parsedSize in 10..48
                AlertDialog(
                    onDismissRequest = { showSizeDialog = false },
                    title = { Text(stringResource(R.string.notes_size_title), color = colors.textPrimary) },
                    text = {
                        OutlinedTextField(
                            value = sizeInput,
                            onValueChange = { input ->
                                sizeInput = input.filter { it.isDigit() }.take(2)
                            },
                            singleLine = true,
                            label = { Text(stringResource(R.string.notes_size_hint)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        )
                    },
                    confirmButton = {
                        TextButton(
                            enabled = sizeValid,
                            onClick = {
                                showSizeDialog = false
                                if (parsedSize != null) {
                                    updateState(editorController.apply { EditCommands.applySize(it, parsedSize) })
                                    editorController.setPendingSize(parsedSize)
                                }
                            },
                        ) {
                            Text(stringResource(R.string.notes_apply), color = colors.accent)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showSizeDialog = false }) {
                            Text(stringResource(R.string.notes_cancel), color = colors.textSecondary)
                        }
                    },
                    containerColor = colors.elevated,
                )
            }
        }
    }
}