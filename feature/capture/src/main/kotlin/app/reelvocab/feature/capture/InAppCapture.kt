package app.reelvocab.feature.capture

import app.reelvocab.core.designsystem.icon.ReelIcons

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelSpeakButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelSheet
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.Enrichment
import java.util.Locale

@Composable
fun InAppCapture(
    bitmap: Bitmap,
    sourceTitle: String,
    timestampMs: Long,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    captureMode: WordCaptureMode = WordCaptureMode.GuidedLines,
    viewModel: CaptureViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = ReelTheme.colors
    val context = LocalContext.current
    var phraseRange by remember(state.lines) { mutableStateOf<PhraseRange?>(null) }
    var multiSelect by remember(state.lines) { mutableStateOf(false) }
    var selectedWords by remember(state.lines) { mutableStateOf<Set<CaptureWord>>(emptySet()) }
    var selectedLines by remember(state.lines) { mutableStateOf<Set<Int>>(emptySet()) }
    var smartSelection by remember(state.lines) { mutableStateOf<CaptureWord?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(bitmap) {
        viewModel.recognize(bitmap)
    }

    DisposableEffect(viewModel) {
        onDispose { viewModel.clear() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.scrim.copy(alpha = 0.18f)),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .clip(
                        RoundedCornerShape(
                            topStart = ReelTheme.radius.sheetTop,
                            topEnd = ReelTheme.radius.sheetTop,
                        ),
                    )
                    .background(colors.surface)
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal,
                        ),
                    )
                    .padding(horizontal = ReelTheme.spacing.screenH)
                    .padding(top = ReelTheme.spacing.m, bottom = ReelTheme.spacing.l),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ReelTheme.spacing.l),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(
                            if (multiSelect) {
                                R.string.capture_selection_title
                            } else {
                                R.string.capture_pick_title
                            },
                        ),
                        style = ReelTheme.type.titleL,
                        color = colors.textPrimary,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = ReelIcons.X,
                            contentDescription = stringResource(R.string.capture_close),
                            tint = colors.textSecondary,
                        )
                    }
                }

                if (!captureMode.isSmart) {
                    Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 130.dp)
                            .clip(RoundedCornerShape(ReelTheme.radius.card)),
                        contentScale = ContentScale.Fit,
                    )

                    Spacer(Modifier.height(ReelTheme.spacing.m))
                }

                when {
                    state.loading -> Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                        Text(
                            text = stringResource(R.string.capture_scanning),
                            style = ReelTheme.type.bodyM,
                            color = colors.textSecondary,
                        )
                    }

                    state.error -> Column {
                        Text(
                            text = stringResource(R.string.capture_error),
                            style = ReelTheme.type.bodyM,
                            color = colors.error,
                        )
                        Spacer(Modifier.height(ReelTheme.spacing.s))
                        ReelButton(
                            text = stringResource(R.string.capture_retry),
                            onClick = { viewModel.recognize(bitmap) },
                            style = ReelButtonStyle.Secondary,
                        )
                    }

                    state.lines.isEmpty() -> Text(
                        text = stringResource(R.string.capture_empty),
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                    )

                    else -> if (captureMode.isSmart) {
                        SmartCapturePicker(
                            bitmap = bitmap,
                            lines = state.lines,
                            mode = captureMode,
                            selected = smartSelection,
                            onSelected = { word ->
                                smartSelection = word
                                if (captureMode == WordCaptureMode.SmartCopy) {
                                    viewModel.select(word)
                                }
                            },
                            onConfirm = { word ->
                                smartSelection = null
                                viewModel.select(word)
                            },
                        )
                    } else if (captureMode == WordCaptureMode.QuickWords) {
                        QuickWordPicker(
                            lines = state.lines,
                            onWord = viewModel::select,
                        )
                    } else {
                        val selectedLineTexts = state.lines
                            .filterIndexed { index, _ -> index in selectedLines }
                            .map { it.text.trim().lowercase() }
                            .toSet()
                        val selectedCount = selectedLines.size + selectedWords.count {
                            it.line.trim().lowercase() !in selectedLineTexts
                        }
                        if (multiSelect || phraseRange != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = ReelTheme.spacing.s),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(
                                        if (multiSelect) {
                                            R.string.capture_select_hint
                                        } else {
                                            R.string.capture_phrase_hint
                                        },
                                    ),
                                    style = ReelTheme.type.label,
                                    color = if (multiSelect) colors.success else colors.accent,
                                    modifier = Modifier.weight(1f),
                                )
                                if (multiSelect && selectedCount > 0) {
                                    Text(
                                        text = stringResource(
                                            R.string.capture_selected_count,
                                            selectedCount,
                                        ),
                                        style = ReelTheme.type.label,
                                        color = colors.success,
                                    )
                                }
                            }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .heightIn(max = 430.dp),
                            contentPadding = PaddingValues(bottom = ReelTheme.spacing.s),
                            verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
                        ) {
                            itemsIndexed(
                                items = state.lines,
                                key = { index, line -> "$index:${line.text}" },
                            ) { lineIndex, line ->
                            CaptureLineRow(
                                line = line,
                                lineSelected = lineIndex in selectedLines,
                                onLineSelectedChange = { checked ->
                                    phraseRange = null
                                    val updated = if (checked) {
                                        selectedLines + lineIndex
                                    } else {
                                        selectedLines - lineIndex
                                    }
                                    selectedLines = updated
                                    if (checked) {
                                        multiSelect = true
                                    } else if (updated.isEmpty() && selectedWords.isEmpty()) {
                                        multiSelect = false
                                    }
                                },
                                selectedRange = phraseRange?.takeIf { it.lineIndex == lineIndex },
                                selectedWords = selectedWords,
                                onWordTap = { wordIndex, word ->
                                    if (multiSelect) {
                                        val updated = if (word in selectedWords) {
                                            selectedWords - word
                                        } else {
                                            selectedWords + word
                                        }
                                        selectedWords = updated
                                        if (selectedLines.isEmpty() && updated.isEmpty()) {
                                            multiSelect = false
                                        }
                                    } else {
                                        val active = phraseRange
                                        if (active != null && active.lineIndex == lineIndex) {
                                            val start = minOf(active.start, wordIndex)
                                            val end = maxOf(active.end, wordIndex)
                                            val phrase = line.words
                                                .subList(start, end + 1)
                                                .joinToString(" ") { it.text }
                                            viewModel.select(CaptureWord(text = phrase, line = line.text))
                                            phraseRange = null
                                        } else {
                                            phraseRange = null
                                            viewModel.select(word)
                                        }
                                    }
                                },
                                onWordLongPress = { wordIndex ->
                                    val word = line.words[wordIndex]
                                    phraseRange = null
                                    multiSelect = true
                                    selectedWords = selectedWords + word
                                },
                            )
                            }
                        }
                    }
                }

                if (multiSelect) {
                    Spacer(Modifier.height(ReelTheme.spacing.s))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (state.multiLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = colors.success,
                            )
                            Text(
                                text = stringResource(R.string.capture_preview_loading),
                                style = ReelTheme.type.label,
                                color = colors.textSecondary,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            TextButton(
                                onClick = {
                                    multiSelect = false
                                    selectedWords = emptySet()
                                    selectedLines = emptySet()
                                },
                            ) {
                                Text(
                                    text = stringResource(R.string.capture_cancel),
                                    style = ReelTheme.type.label,
                                    color = colors.textSecondary,
                                )
                            }
                            Spacer(Modifier.weight(1f))
                            Box(modifier = Modifier.weight(0.45f)) {
                                ReelButton(
                                    text = stringResource(R.string.capture_select_ok),
                                    onClick = {
                                        val selectedLineEntries = state.lines
                                            .filterIndexed { index, _ -> index in selectedLines }
                                        val combinedLine = selectedLineEntries
                                            .joinToString(" ") { it.text.trim() }
                                            .trim()
                                        val lineSelection = combinedLine
                                            .takeIf { it.isNotEmpty() }
                                            ?.let {
                                                listOf(CaptureWord(text = it, line = it))
                                            }
                                            .orEmpty()
                                        val selectedLineTexts = selectedLineEntries
                                            .map { it.text.trim().lowercase() }
                                            .toSet()
                                        val individualWords = state.lines
                                            .flatMap { it.words }
                                            .filter { it in selectedWords }
                                            .filter {
                                                it.line.trim().lowercase() !in selectedLineTexts
                                            }
                                        viewModel.prepareSelection(
                                            (lineSelection + individualWords)
                                                .distinctBy { it.text.trim().lowercase() },
                                        )
                                    },
                                    enabled = selectedWords.isNotEmpty() || selectedLines.isNotEmpty(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val selected = state.selected
    if (selected != null) {
        when {
            captureMode.isSmart -> {
                SmartDefinitionPanel(
                    selectedWords = listOf(selected),
                    panelVisible = true,
                    onDismiss = viewModel::dismissSelection,
                    onSave = { edited, definition, translation, headword, example, synonyms, antonyms, contextLine, ipa, wordClass ->
                        viewModel.save(
                            word = selected,
                            editedText = edited,
                            editedDefinition = definition,
                            translation = translation,
                            headword = headword,
                            example = example,
                            synonyms = synonyms,
                            antonyms = antonyms,
                            contextLine = contextLine,
                            ipa = ipa,
                            wordClass = wordClass,
                            sourceTitle = sourceTitle,
                            timestampMs = timestampMs,
                        ) {
                            Toast.makeText(context, R.string.capture_saved, Toast.LENGTH_SHORT).show()
                        }
                    },
                    onLookup = viewModel::enrichSafely,
                    onTranslate = viewModel::translateCustom,
                )
            }
            else -> {
                SaveWordSheet(
                    word = selected,
                    sourceTitle = sourceTitle,
                    timestampMs = timestampMs,
                    preview = state.preview,
                    previewLoading = state.previewLoading,
                    saving = state.saving,
                    saveError = state.saveError,
translation = state.translation,
                    translationLoading = state.translationLoading,
                    translationError = state.translationError,
                    translationErrorMessage = state.translationErrorMessage,
                    onDismiss = viewModel::dismissSelection,
                    onTextChange = { viewModel.previewEdited(it, selected.line) },
                    onTranslate = viewModel::translate,
                    onSave = { edited, definition ->
                        viewModel.save(
                            word = selected,
                            editedText = edited,
                            editedDefinition = definition,
                            translation = state.translation,
                            headword = null,
                            example = null,
                            synonyms = emptyList(),
                            antonyms = emptyList(),
                            contextLine = null,
                            ipa = state.preview?.ipa,
                            wordClass = state.preview?.wordClass,
                            sourceTitle = sourceTitle,
                            timestampMs = timestampMs,
                        ) {
                            Toast.makeText(context, R.string.capture_saved, Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }
        }
    }

    val multiSelection = state.multiSelection
    if (multiSelection != null) {
        SaveSelectionSheet(
            selection = multiSelection,
            saving = state.multiSaving,
            saveError = state.multiError,
            onDismiss = {
                viewModel.dismissMultiSelection()
                multiSelect = false
                selectedWords = emptySet()
                selectedLines = emptySet()
            },
            onSave = { editedDefinitions ->
                viewModel.saveSelection(
                    selection = multiSelection,
                    sourceTitle = sourceTitle,
                    timestampMs = timestampMs,
                    editedDefinitions = editedDefinitions,
                ) {
                    Toast.makeText(context, R.string.capture_saved, Toast.LENGTH_SHORT).show()
                    multiSelect = false
                    selectedWords = emptySet()
                    selectedLines = emptySet()
                    onSaved()
                }
            },
        )
    }
}

private data class PhraseRange(
    val lineIndex: Int,
    val start: Int,
    val end: Int,
)

@Composable
private fun SmartCapturePicker(
    bitmap: Bitmap,
    lines: List<CaptureLine>,
    mode: WordCaptureMode,
    selected: CaptureWord?,
    onSelected: (CaptureWord) -> Unit,
    onConfirm: (CaptureWord) -> Unit,
) {
    val colors = ReelTheme.colors
    val clipboard = LocalClipboardManager.current
    Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s)) {
        SmartSelectionOverlay(
            bitmap = bitmap,
            lines = lines,
            onSelected = onSelected,
        )
        Text(
            text = stringResource(R.string.capture_smart_hint),
            style = ReelTheme.type.label,
            color = colors.textSecondary,
        )
        if (selected != null) {
            Text(
                text = selected.text,
                style = ReelTheme.type.titleM,
                color = colors.textPrimary,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { clipboard.setText(AnnotatedString(selected.text)) },
                ) {
                    Text(
                        text = stringResource(R.string.capture_copy),
                        style = ReelTheme.type.label,
                        color = colors.accent,
                    )
                }
                if (mode == WordCaptureMode.SmartOk) {
                    ReelButton(
                        text = stringResource(R.string.capture_smart_ok),
                        onClick = { onConfirm(selected) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickWordPicker(
    lines: List<CaptureLine>,
    onWord: (CaptureWord) -> Unit,
) {
    val words = remember(lines) {
        lines.flatMap { line -> line.words }
            .distinctBy { word -> word.text.lowercase() }
    }
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 430.dp)
            .verticalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
    ) {
        words.forEach { word ->
            WordChip(
                text = word.text,
                selected = false,
                checked = false,
                onClick = { onWord(word) },
                onLongClick = {},
            )
        }
    }
}

@Composable
private fun SmartSelectionOverlay(
    bitmap: Bitmap,
    lines: List<CaptureLine>,
    onSelected: (CaptureWord) -> Unit,
) {
    val colors = ReelTheme.colors
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    val words = remember(lines) {
        lines.flatMap { line -> line.allWords.filter { word -> word.bounds != null } }
    }
    var range by remember(lines) { mutableStateOf<IntRange?>(null) }
    val shape = RoundedCornerShape(ReelTheme.radius.card)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(shape)
            .background(colors.elevated),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(words, bitmap) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        val imageRect = fitImageRect(
                            Size(size.width.toFloat(), size.height.toFloat()),
                            bitmap.width,
                            bitmap.height,
                        )
                        val start = indexAt(down.position, words, imageRect)
                            ?: return@awaitEachGesture
                        var end = start
                        range = start..start
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                                ?: break
                            if (change.pressed) {
                                indexAt(change.position, words, imageRect)?.let { index ->
                                    end = index
                                    range = minOf(start, end)..maxOf(start, end)
                                }
                                change.consume()
                            } else {
                                break
                            }
                        }
                        val selectedWords = range
                            ?.map { index -> words.getOrNull(index) }
                            ?.filterNotNull()
                            .orEmpty()
                        val phrase = selectedWords.joinToString(" ") { word -> word.text }
                        if (phrase.isNotBlank()) {
                            onSelected(
                                CaptureWord(
                                    text = phrase,
                                    line = selectedWords.first().line,
                                ),
                            )
                        }
                    }
                },
        ) {
            val imageRect = fitImageRect(size, bitmap.width, bitmap.height)
            drawImage(
                image = image,
                dstOffset = IntOffset(
                    imageRect.left.toInt(),
                    imageRect.top.toInt(),
                ),
                dstSize = IntSize(
                    imageRect.width.toInt(),
                    imageRect.height.toInt(),
                ),
            )
            range?.forEach { index ->
                val bounds = words.getOrNull(index)?.bounds ?: return@forEach
                val rect = bounds.toPx(imageRect)
                drawRect(
                    color = colors.accent.copy(alpha = 0.22f),
                    topLeft = rect.topLeft,
                    size = rect.size,
                )
                drawRect(
                    color = colors.accent,
                    topLeft = rect.topLeft,
                    size = rect.size,
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }
    }
}

private fun fitImageRect(container: Size, imageWidth: Int, imageHeight: Int): Rect {
    if (imageWidth <= 0 || imageHeight <= 0) return Rect.Zero
    val scale = minOf(
        container.width / imageWidth.toFloat(),
        container.height / imageHeight.toFloat(),
    )
    val width = imageWidth * scale
    val height = imageHeight * scale
    return Rect(
        left = (container.width - width) / 2f,
        top = (container.height - height) / 2f,
        right = (container.width + width) / 2f,
        bottom = (container.height + height) / 2f,
    )
}

private fun indexAt(position: Offset, words: List<CaptureWord>, imageRect: Rect): Int? {
    words.forEachIndexed { index, word ->
        val bounds = word.bounds ?: return@forEachIndexed
        val rect = bounds.toPx(imageRect)
        if (rect.contains(position)) return index
    }
    return null
}

private fun android.graphics.RectF.toPx(imageRect: Rect): Rect = Rect(
    left = imageRect.left + left * imageRect.width,
    top = imageRect.top + top * imageRect.height,
    right = imageRect.left + right * imageRect.width,
    bottom = imageRect.top + bottom * imageRect.height,
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun CaptureLineRow(
    line: CaptureLine,
    lineSelected: Boolean,
    onLineSelectedChange: (Boolean) -> Unit,
    selectedRange: PhraseRange?,
    selectedWords: Set<CaptureWord>,
    onWordTap: (Int, CaptureWord) -> Unit,
    onWordLongPress: (Int) -> Unit,
) {
    val colors = ReelTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
                checked = lineSelected,
                onCheckedChange = onLineSelectedChange,
            )
            Text(
                text = line.text,
                style = ReelTheme.type.bodyM,
                color = if (lineSelected) colors.textPrimary else colors.textSecondary,
                modifier = Modifier.weight(1f),
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
            verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
        ) {
            line.words.forEachIndexed { index, word ->
                WordChip(
                    text = word.text,
                    selected = selectedRange != null &&
                        index >= selectedRange.start &&
                        index <= selectedRange.end,
                    checked = word in selectedWords,
                    onClick = { onWordTap(index, word) },
                    onLongClick = { onWordLongPress(index) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WordChip(
    text: String,
    selected: Boolean,
    checked: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.chip)
    val active = selected || checked
    val accent = if (checked) colors.success else colors.accent
    val container = if (active) accent.copy(alpha = 0.16f) else colors.elevated
    val border = if (active) accent.copy(alpha = 0.55f) else colors.strokeSubtle
    Box(
        modifier = Modifier
            .clip(shape)
            .background(container)
            .border(ReelTheme.spacing.hairline, border, shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = ReelTheme.spacing.m, vertical = ReelTheme.spacing.s),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
        ) {
            Text(
                text = text,
                style = ReelTheme.type.bodyL,
                color = if (active) accent else colors.textSecondary,
            )
            if (checked) {
                Icon(
                    imageVector = ReelIcons.Check,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun SaveWordSheet(
    word: CaptureWord,
    sourceTitle: String,
    timestampMs: Long,
    preview: Enrichment?,
    previewLoading: Boolean,
    saving: Boolean,
    saveError: Boolean,
    translation: String?,
    translationLoading: Boolean,
    translationError: Boolean,
    translationErrorMessage: String?,
    onDismiss: () -> Unit,
    onTextChange: (String) -> Unit,
    onTranslate: (String) -> Unit,
    onSave: (String, String?) -> Unit,
) {
    val colors = ReelTheme.colors
    val clipboard = LocalClipboardManager.current
    var edited by remember(word) { mutableStateOf(word.text) }
    var editedDefinition by remember(word) { mutableStateOf("") }
    var definitionDirty by remember(word) { mutableStateOf(false) }

    LaunchedEffect(preview) {
        if (!definitionDirty) {
            editedDefinition = preview
                ?.definitions
                ?.firstOrNull()
                ?.definition
                .orEmpty()
        }
    }

    ReelSheet(onDismiss = onDismiss, title = stringResource(R.string.capture_save_title)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            OutlinedTextField(
                value = edited,
                onValueChange = { value ->
                    edited = value
                    editedDefinition = ""
                    definitionDirty = false
                    onTextChange(value)
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 1,
                maxLines = Int.MAX_VALUE,
                label = { Text(stringResource(R.string.capture_word_label)) },
                trailingIcon = {
                    ReelSpeakButton(
                        text = edited,
                        contentDescription = stringResource(R.string.capture_play),
                    )
                },
            )
            Spacer(Modifier.height(ReelTheme.spacing.s))
            Text(
                text = word.line,
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
            Spacer(Modifier.height(ReelTheme.spacing.xs))
            Text(
                text = stringResource(
                    R.string.capture_source_format,
                    sourceTitle,
                    formatTimestamp(timestampMs),
                ),
                style = ReelTheme.type.label,
                color = colors.textTertiary,
            )
            TextButton(onClick = { clipboard.setText(AnnotatedString(edited)) }) {
                Text(
                    text = stringResource(R.string.capture_copy),
                    style = ReelTheme.type.label,
                    color = colors.accent,
                )
            }

            Spacer(Modifier.height(ReelTheme.spacing.l))
            OutlinedTextField(
                value = editedDefinition,
                onValueChange = { value ->
                    definitionDirty = true
                    editedDefinition = value
                },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = Int.MAX_VALUE,
                label = { Text(stringResource(R.string.capture_preview_label)) },
                supportingText = {
                    when {
                        previewLoading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = colors.accent,
                            )
                            Text(
                                text = stringResource(R.string.capture_preview_loading),
                                style = ReelTheme.type.label,
                                color = colors.textSecondary,
                            )
                        }

                        preview == null && !definitionDirty && editedDefinition.isBlank() -> Text(
                            text = stringResource(R.string.capture_preview_unavailable),
                            style = ReelTheme.type.label,
                            color = colors.textTertiary,
                        )

                        else -> Unit
                    }
                },
            )

            Spacer(Modifier.height(ReelTheme.spacing.s))
            val translated = translation?.trim()?.takeIf { it.isNotEmpty() }
            when {
                translationLoading -> Text(
                    text = stringResource(R.string.capture_translating),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )

                translationError -> {
                    Text(
                        text = translationErrorMessage ?: stringResource(R.string.capture_translation_error),
                        style = ReelTheme.type.bodyM,
                        color = colors.error,
                    )
                    TextButton(onClick = { onTranslate(edited) }) {
                        Text(
                            text = stringResource(R.string.capture_translate),
                            style = ReelTheme.type.label,
                            color = colors.accent,
                        )
                    }
                }

                translated != null -> {
                    Text(
                        text = stringResource(R.string.capture_translation).uppercase(),
                        style = ReelTheme.type.label,
                        color = colors.textTertiary,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = translated,
                            style = ReelTheme.type.bodyM,
                            color = colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        ReelSpeakButton(
                            text = translated,
                            contentDescription = stringResource(R.string.capture_play),
                        )
                    }
                }

                else -> TextButton(onClick = { onTranslate(edited) }) {
                    Text(
                        text = stringResource(R.string.capture_translate),
                        style = ReelTheme.type.label,
                        color = colors.accent,
                    )
                }
            }

            preview?.ipa?.let { ipa ->
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                Text(
                    text = ipa,
                    style = ReelTheme.type.ipa,
                    color = colors.textSecondary,
                )
            }
            val synonyms = preview?.thesaurus?.synonyms.orEmpty()
            if (synonyms.isNotEmpty()) {
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                Text(
                    text = stringResource(
                        R.string.capture_preview_synonyms,
                        synonyms.take(4).joinToString(", "),
                    ),
                    style = ReelTheme.type.label,
                    color = colors.secondary,
                )
            }

            if (saveError) {
                Spacer(Modifier.height(ReelTheme.spacing.s))
                Text(
                    text = stringResource(R.string.capture_save_error),
                    style = ReelTheme.type.bodyM,
                    color = colors.error,
                )
            }

            Spacer(Modifier.height(ReelTheme.spacing.xl))
            ReelButton(
                text = stringResource(R.string.capture_save),
                onClick = {
                    onSave(
                        edited,
                        editedDefinition.trim().takeIf { it.isNotEmpty() },
                    )
                },
                loading = saving,
                enabled = edited.isNotBlank(),
            )
            Spacer(Modifier.height(ReelTheme.spacing.s))
            ReelButton(
                text = stringResource(R.string.capture_cancel),
                onClick = onDismiss,
                style = ReelButtonStyle.Ghost,
                enabled = !saving,
            )
        }
    }
}

@Composable
private fun SaveSelectionSheet(
    selection: MultiSelection,
    saving: Boolean,
    saveError: Boolean,
    onDismiss: () -> Unit,
    onSave: (List<String?>) -> Unit,
) {
    val colors = ReelTheme.colors
    var definitions by remember(selection) {
        mutableStateOf(
            selection.words.map { selected ->
                selected.enrichment
                    ?.definitions
                    ?.firstOrNull()
                    ?.definition
                    .orEmpty()
            } + if (selection.phrase.isNotBlank()) {
                listOf(
                    selection.phraseEnrichment
                        ?.definitions
                        ?.firstOrNull()
                        ?.definition
                        .orEmpty(),
                )
            } else {
                emptyList()
            },
        )
    }
    fun updateDefinition(index: Int, value: String) {
        definitions = definitions.toMutableList().also { updated ->
            while (updated.size <= index) updated.add("")
            updated[index] = value
        }
    }

    ReelSheet(onDismiss = onDismiss, title = stringResource(R.string.capture_selection_title)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 480.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            selection.words.forEachIndexed { index, selected ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = selected.word.text,
                        style = ReelTheme.type.titleM,
                        color = colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    ReelSpeakButton(
                        text = selected.word.text,
                        contentDescription = stringResource(R.string.capture_play),
                    )
                }
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                OutlinedTextField(
                    value = definitions.getOrElse(index) { "" },
                    onValueChange = { updateDefinition(index, it) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1,
                    maxLines = Int.MAX_VALUE,
                    label = { Text(stringResource(R.string.capture_preview_label)) },
                )
                Spacer(Modifier.height(ReelTheme.spacing.m))
            }
            if (selection.phrase.isNotBlank()) {
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                Text(
                    text = stringResource(R.string.capture_phrase_title),
                    style = ReelTheme.type.label,
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(ReelTheme.spacing.xxs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = selection.phrase,
                        style = ReelTheme.type.titleM,
                        color = colors.accent,
                        modifier = Modifier.weight(1f),
                    )
                    ReelSpeakButton(
                        text = selection.phrase,
                        contentDescription = stringResource(R.string.capture_play),
                    )
                }
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                OutlinedTextField(
                    value = definitions.getOrElse(selection.words.size) { "" },
                    onValueChange = { updateDefinition(selection.words.size, it) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 1,
                    maxLines = Int.MAX_VALUE,
                    label = { Text(stringResource(R.string.capture_preview_label)) },
                )
            }
        }
        if (saveError) {
            Spacer(Modifier.height(ReelTheme.spacing.s))
            Text(
                text = stringResource(R.string.capture_save_error),
                style = ReelTheme.type.bodyM,
                color = colors.error,
            )
        }
        Spacer(Modifier.height(ReelTheme.spacing.xl))
        ReelButton(
            text = stringResource(R.string.capture_save_selection),
            onClick = { onSave(definitions) },
            loading = saving,
        )
        Spacer(Modifier.height(ReelTheme.spacing.s))
        ReelButton(
            text = stringResource(R.string.capture_cancel),
            onClick = onDismiss,
            style = ReelButtonStyle.Ghost,
            enabled = !saving,
        )
    }
}


internal fun formatTimestamp(timestampMs: Long): String {
    val totalSeconds = (timestampMs / 1000).coerceAtLeast(0)
    return String.format(
        Locale.US,
        "%d:%02d",
        totalSeconds / 60,
        totalSeconds % 60,
    )
}
