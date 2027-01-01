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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val notes = state.notes
    val loading = state.loading
    val query = state.query
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing

    Column(modifier = modifier.fillMaxSize()) {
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
                else -> items(notes, key = { it.id }) { note ->
                    NoteRow(
                        note = note,
                        onClick = { onEdit(note.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun NoteRow(
    note: Note,
    onClick: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val shape = RoundedCornerShape(ReelTheme.radius.tile)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .reelPress()
            .clickable(onClick = onClick)
            .padding(vertical = spacing.s),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Box(
            modifier = Modifier
                .size(spacing.tile)
                .clip(shape)
                .background(colors.elevated),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = ReelIcons.NotebookPen,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(spacing.iconS),
            )
        }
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
                text = note.bodyMd.replace('\n', ' '),
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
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
