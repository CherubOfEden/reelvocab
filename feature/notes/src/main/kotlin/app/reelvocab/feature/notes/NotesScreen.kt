package app.reelvocab.feature.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.core.designsystem.component.EmptyState
import app.reelvocab.core.designsystem.component.OrbState
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelInlineSearchField
import app.reelvocab.core.designsystem.component.Skeleton
import app.reelvocab.core.designsystem.component.reelPress
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.Note
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
data class NoteEditorRoute(val noteId: String? = null)

@Serializable
data object NotesRoute

@Composable
fun NotesScreen(
    onEdit: (String?) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotesViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = colors.base,
    ) { padding ->
        Column(modifier = modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = spacing.screenH,
                        end = spacing.screenH,
                        top = spacing.m,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                Text(
                    text = stringResource(R.string.notes_title),
                    style = ReelTheme.type.titleM,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                ReelButton(
                    text = stringResource(R.string.notes_new),
                    onClick = {
                        if (!loading) onEdit(null)
                    },
                    style = ReelButtonStyle.Secondary,
                    fillWidth = false,
                    singleLine = true,
                )
            }
            ReelInlineSearchField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                placeholder = stringResource(R.string.notes_search_placeholder),
                goDescription = stringResource(R.string.notes_search_go),
                modifier = Modifier.padding(
                    start = spacing.screenH,
                    end = spacing.screenH,
                    top = spacing.xs,
                ),
            )
            val sortedNotes = remember(notes) {
                notes.sortedWith(compareByDescending<Note> { it.pinned }.thenByDescending { it.updatedAt })
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = spacing.screenH,
                    end = spacing.screenH,
                    top = spacing.s,
                    bottom = spacing.xl,
                ),
                verticalArrangement = Arrangement.spacedBy(spacing.s),
            ) {
                when {
                    loading -> items(4, key = { "notes-skeleton-$it" }) {
                        NotesSkeletonRow()
                    }
                    notes.isEmpty() && query.isBlank() -> item {
                        EmptyState(
                            title = stringResource(R.string.notes_empty_title),
                            body = stringResource(R.string.notes_empty_body),
                            ctaLabel = stringResource(R.string.notes_new),
                            onCta = { onEdit(null) },
                            orbState = OrbState.Idle,
                        )
                    }
                    notes.isEmpty() -> item {
                        Text(
                            text = stringResource(R.string.notes_search_no_matches),
                            style = ReelTheme.type.bodyM,
                            color = colors.textSecondary,
                        )
                    }
                    else -> items(items = sortedNotes, key = { it.id }) { note: Note ->
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = {
                                if (it == SwipeToDismissBoxValue.EndToStart || it == SwipeToDismissBoxValue.StartToEnd) {
                                    viewModel.delete(note)
                                    scope.launch {
                                        val result = snackbarHostState.showSnackbar(
                                            message = context.getString(R.string.notes_deleted),
                                            actionLabel = context.getString(R.string.notes_undo),
                                            duration = SnackbarDuration.Short,
                                        )
                                        if (result == SnackbarResult.ActionPerformed) {
                                            viewModel.save(null, note.title, note.bodyMd)
                                        }
                                    }
                                    true
                                } else false
                            },
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(colors.error.copy(alpha = 0.5f))
                                        .padding(horizontal = 16.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Icon(imageVector = ReelIcons.Trash2, contentDescription = null, tint = colors.textPrimary)
                                }
                            },
                            content = {
                                NoteRow(
                                    note = note,
                                    onClick = { onEdit(note.id) },
                                    onPin = { viewModel.togglePin(note) },
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteRow(
    note: Note,
    onClick: () -> Unit,
    onPin: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val shape = RoundedCornerShape(ReelTheme.radius.tile)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .reelPress()
            .clickable(onClick = onClick)
            .background(colors.elevated, shape)
            .padding(spacing.m),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Text(
                text = note.title,
                style = ReelTheme.type.titleM,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = cleanMarkdown(note.bodyMd),
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onPin, modifier = Modifier.size(24.dp)) {
            Icon(
                imageVector = if (note.pinned) ReelIcons.PinFilled else ReelIcons.PinOutline,
                contentDescription = stringResource(if (note.pinned) R.string.notes_unpin else R.string.notes_pin),
                tint = if (note.pinned) colors.accent else colors.textTertiary,
            )
        }
        Text(
            text = note.createdDateLabel(),
            style = ReelTheme.type.caption,
            color = colors.textTertiary,
            maxLines = 1,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

private fun cleanMarkdown(markdown: String): String {
    return markdown
        .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
        .replace(Regex("(\\*{1,2}|_{1,2}|~~|==|`)"), "")
        .replace(Regex("^- \\[([ x])\\]\\s*", RegexOption.MULTILINE), "")
        .replace(Regex("^[-*+>]\\s*", RegexOption.MULTILINE), "")
        .replace('\n', ' ')
        .trim()
}

@Composable
private fun NotesSkeletonRow() {
    val spacing = ReelTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.s),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Skeleton(
            modifier = Modifier.size(spacing.tile),
            shape = RoundedCornerShape(ReelTheme.radius.tile),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Skeleton(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(18.dp),
            )
            Skeleton(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp),
            )
            Skeleton(
                modifier = Modifier
                    .fillMaxWidth(0.78f)
                    .height(12.dp),
            )
        }
        Skeleton(
            modifier = Modifier
                .size(width = 44.dp, height = 12.dp),
        )
    }
}

private fun Note.createdDateLabel(): String = runCatching {
    DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
        .format(Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()))
}.getOrDefault("")
