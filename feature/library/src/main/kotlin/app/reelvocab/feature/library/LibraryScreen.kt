package app.reelvocab.feature.library

import app.reelvocab.core.designsystem.icon.ReelIcons

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.core.designsystem.component.EmptyState
import app.reelvocab.core.designsystem.component.ReelChip
import app.reelvocab.core.designsystem.component.ReelInlineSearchField
import app.reelvocab.core.designsystem.component.ReelMenu
import app.reelvocab.core.designsystem.component.ReelMenuItem
import app.reelvocab.core.designsystem.component.SectionHeader
import app.reelvocab.core.designsystem.component.Skeleton
import app.reelvocab.core.designsystem.component.reelPress
import app.reelvocab.core.designsystem.component.ReelUnderlineTab
import app.reelvocab.core.designsystem.illustration.ReelIllustration
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.VaultItem
import app.reelvocab.core.domain.model.VaultKind
import app.reelvocab.feature.media.MediaScreen
import app.reelvocab.feature.media.PlaybackQueueStore
import app.reelvocab.feature.media.PlayerRoute
import app.reelvocab.feature.media.PlayerTrack
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object LibraryRoute

private enum class LibrarySection(val labelRes: Int) {
    InternalMedia(R.string.library_segment_internal_media),
    Vault(R.string.library_segment_vault),
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    onOpenDeck: () -> Unit,
    onEdit: (uri: String, title: String, kind: String) -> Unit,
    onPlayMedia: (PlayerRoute) -> Unit,
    modifier: Modifier = Modifier,
    nowPlayingUri: String? = null,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = ReelTheme.colors
    val keyboard = LocalSoftwareKeyboardController.current
    var section by rememberSaveable { mutableStateOf(LibrarySection.Vault) }
    var vaultSearch by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detailsFor by remember { mutableStateOf<VaultItem?>(null) }
    var deleteFor by remember { mutableStateOf<VaultItem?>(null) }
    var exportFor by remember { mutableStateOf<VaultItem?>(null) }
    var renameFor by remember { mutableStateOf<VaultItem?>(null) }
    var renameTitle by remember { mutableStateOf("") }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*"),
    ) { target ->
        val item = exportFor
        exportFor = null
        if (target != null && item != null) {
            scope.launch {
                val exported = withContext(Dispatchers.IO) {
                    exportVaultItem(context, item, target)
                }
                Toast.makeText(
                    context,
                    if (exported) R.string.library_export_done else R.string.library_export_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    val imageLoader = remember(context) {
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .crossfade(true)
            .build()
    }
    DisposableEffect(imageLoader) {
        onDispose { imageLoader.shutdown() }
    }
    val visible = if (state.category == null) {
        state.items
    } else {
        state.items.filter { it.kind == state.category }
    }
    val filtered = if (vaultSearch.isBlank()) {
        visible
    } else {
        val query = vaultSearch.trim()
        visible.filter { it.title.contains(query, ignoreCase = true) }
    }
    val grouped = remember(filtered) {
        groupVaultItems(filtered, System.currentTimeMillis())
    }

    Column(modifier = modifier.fillMaxSize()) {
        LibrarySectionToggle(
            selected = section,
            onSelect = { section = it },
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Transparent)
                .padding(horizontal = ReelTheme.spacing.screenH)
                .padding(top = ReelTheme.spacing.m, bottom = ReelTheme.spacing.s),
        )

        if (section == LibrarySection.InternalMedia) {
            MediaScreen(
                onPlay = onPlayMedia,
                onEdit = onEdit,
                modifier = Modifier.weight(1f),
                embedded = true,
                nowPlayingUri = nowPlayingUri,
            )
        } else {
            Column(modifier = Modifier.weight(1f)) {
                ReelInlineSearchField(
                    value = vaultSearch,
                    onValueChange = { vaultSearch = it },
                    placeholder = stringResource(R.string.library_search_placeholder),
                    goDescription = stringResource(R.string.library_search_go),
                    onGo = { keyboard?.hide() },
                    modifier = Modifier.padding(
                        start = ReelTheme.spacing.screenH,
                        end = ReelTheme.spacing.screenH,
                        top = ReelTheme.spacing.s,
                    ),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = ReelTheme.spacing.screenH),
                    horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.xs),
                ) {
                    ReelChip(
                        text = stringResource(R.string.library_all),
                        selected = state.category == null,
                        onClick = { viewModel.setCategory(null) },
                    )
                    ReelChip(
                        text = stringResource(R.string.library_videos),
                        selected = state.category == VaultKind.Video,
                        onClick = { viewModel.setCategory(VaultKind.Video) },
                    )
                    ReelChip(
                        text = stringResource(R.string.library_audio),
                        selected = state.category == VaultKind.Audio,
                        onClick = { viewModel.setCategory(VaultKind.Audio) },
                    )
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = ReelTheme.spacing.screenH,
                        end = ReelTheme.spacing.screenH,
                        top = ReelTheme.spacing.s,
                        bottom = ReelTheme.spacing.xl,
                    ),
                    verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                ) {
                    if (state.loading) {
                        items(4, key = { "vault-skeleton-$it" }) {
                            VaultSkeletonRow()
                        }
                    } else if (visible.isEmpty()) {
                        item {
                            EmptyState(
                                title = stringResource(R.string.library_empty_title),
                                body = stringResource(R.string.library_empty_body),
                                ctaLabel = stringResource(R.string.library_cta_deck),
                                onCta = onOpenDeck,
                                illustration = ReelIllustration.Ticket,
                            )
                        }
                    } else if (filtered.isEmpty()) {
                        item {
                            Text(
                                text = stringResource(R.string.library_search_no_matches),
                                style = ReelTheme.type.bodyM,
                                color = colors.textSecondary,
                            )
                        }
                    } else {
                        grouped.forEach { (group, groupItems) ->
                            item(key = "header-${group.name}") {
                                SectionHeader(text = stringResource(group.labelRes))
                            }
                            items(groupItems, key = { it.id }) { item ->
                                VaultRow(
                                    item = item,
                                    imageLoader = imageLoader,
                                    nowPlayingUri = nowPlayingUri,
                                    onPlay = {
                                        val sameKind = visible.filter { it.kind == item.kind }
                                        val index = sameKind.indexOfFirst { it.id == item.id }
                                            .coerceAtLeast(0)
                                        val tracks = sameKind.map { candidate ->
                                            PlayerTrack(
                                                uri = candidate.uri,
                                                title = candidate.title,
                                                kind = candidate.kind.playerKind(),
                                            )
                                        }
                                        PlaybackQueueStore.remember(item.uri, tracks, index)
                                        onPlayMedia(
                                            PlayerRoute(
                                                uri = item.uri,
                                                title = item.title,
                                                kind = item.kind.playerKind(),
                                                index = index,
                                            ),
                                        )
                                    },
                                    onDetails = { detailsFor = item },
                                    onEdit = {
                                        onEdit(item.uri, item.title, item.kind.playerKind())
                                    },
                                    onExport = {
                                        exportFor = item
                                        exportLauncher.launch(exportFileName(item))
                                    },
                                    onRename = {
                                        renameFor = item
                                        renameTitle = item.title
                                    },
                                    onDelete = { deleteFor = item },
                                )
                            }
                        }
                    }
                }
            }

        }
    }

    detailsFor?.let { item ->
        VaultDetailsDialog(item = item, onDismiss = { detailsFor = null })
    }
    deleteFor?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteFor = null },
            title = {
                Text(
                    text = stringResource(R.string.library_delete_title),
                    style = ReelTheme.type.titleM,
                    color = colors.textPrimary,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.library_delete_body, item.title),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.delete(item)
                        deleteFor = null
                    },
                ) {
                    Text(
                        text = stringResource(R.string.library_delete_confirm),
                        color = colors.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteFor = null }) {
                    Text(
                        text = stringResource(R.string.library_cancel),
                        color = colors.textSecondary,
                    )
                }
            },
            containerColor = colors.elevated,
        )
    }
    renameFor?.let { item ->
        AlertDialog(
            onDismissRequest = { renameFor = null },
            title = {
                Text(
                    text = stringResource(R.string.library_rename_title),
                    style = ReelTheme.type.titleM,
                    color = colors.textPrimary,
                )
            },
            text = {
                OutlinedTextField(
                    value = renameTitle,
                    onValueChange = { renameTitle = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    textStyle = ReelTheme.type.bodyM,
                    label = {
                        Text(
                            text = stringResource(R.string.library_rename_label),
                            style = ReelTheme.type.caption,
                        )
                    },
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.rename(item, renameTitle)
                        renameFor = null
                    },
                    enabled = renameTitle.isNotBlank(),
                ) {
                    Text(
                        text = stringResource(R.string.library_rename_confirm),
                        color = if (renameTitle.isNotBlank()) {
                            colors.accent
                        } else {
                            colors.textTertiary
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { renameFor = null }) {
                    Text(
                        text = stringResource(R.string.library_cancel),
                        color = colors.textSecondary,
                    )
                }
            },
            containerColor = colors.elevated,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibrarySectionToggle(
    selected: LibrarySection,
    onSelect: (LibrarySection) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier) {
        LibrarySection.entries.forEach { section ->
            ReelUnderlineTab(
                text = stringResource(section.labelRes),
                selected = selected == section,
                onClick = { onSelect(section) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun VaultRow(
    item: VaultItem,
    imageLoader: ImageLoader,
    nowPlayingUri: String?,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
    onEdit: () -> Unit,
    onExport: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val isPlaying = nowPlayingUri != null && item.uri == nowPlayingUri
    val meta = rememberVaultMeta(item)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .reelPress()
            .clickable(onClick = onPlay)
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        VaultThumbnail(
            item = item,
            imageLoader = imageLoader,
            modifier = Modifier.size(width = 88.dp, height = 50.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xxs),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isPlaying) {
                    Icon(
                        imageVector = ReelIcons.AudioLines,
                        contentDescription = stringResource(R.string.library_now_playing),
                        tint = colors.accent,
                        modifier = Modifier
                            .padding(end = spacing.xxs)
                            .size(16.dp),
                    )
                }
                Text(
                    text = item.title,
                    style = ReelTheme.type.titleM,
                    color = if (isPlaying) colors.accent else colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = if (isPlaying) {
                    stringResource(R.string.library_now_playing)
                } else {
                    vaultMetaLine(item, meta)
                },
                style = ReelTheme.type.caption,
                color = if (isPlaying) colors.accent else colors.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box {
            var menuOpen by remember { mutableStateOf(false) }
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(spacing.minTouchTarget),
            ) {
                Icon(
                    imageVector = ReelIcons.EllipsisVertical,
                    contentDescription = stringResource(R.string.library_more),
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            ReelMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
            ) {
                ReelMenuItem(
                    text = { Text(stringResource(R.string.library_details)) },
                    leadingIcon = { Icon(ReelIcons.Info, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onDetails()
                    },
                )
                ReelMenuItem(
                    text = { Text(stringResource(R.string.library_edit)) },
                    leadingIcon = { Icon(ReelIcons.Pencil, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onEdit()
                    },
                )
                ReelMenuItem(
                    text = { Text(stringResource(R.string.library_export)) },
                    leadingIcon = { Icon(ReelIcons.Share2, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onExport()
                    },
                )
                ReelMenuItem(
                    text = { Text(stringResource(R.string.library_rename)) },
                    leadingIcon = { Icon(ReelIcons.Type, contentDescription = null) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    },
                )
                ReelMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.library_delete),
                            color = colors.error,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            ReelIcons.Trash2,
                            contentDescription = null,
                            tint = colors.error,
                        )
                    },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun VaultSkeletonRow() {
    val spacing = ReelTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Skeleton(
            modifier = Modifier.size(width = 88.dp, height = 50.dp),
            shape = RoundedCornerShape(8.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(spacing.xs),
        ) {
            Skeleton(
                modifier = Modifier
                    .fillMaxWidth(0.68f)
                    .height(18.dp),
            )
            Skeleton(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(12.dp),
            )
        }
    }
}

@Composable
private fun VaultThumbnail(
    item: VaultItem,
    imageLoader: ImageLoader,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(8.dp)
    if (item.kind == VaultKind.Audio) {
        Box(
            modifier = modifier
                .clip(shape)
                .background(colors.elevated),
            contentAlignment = Alignment.Center,
        ) {
            VaultThumbnailPlaceholder(kind = item.kind)
        }
        return
    }
    val request = remember(item.uri, item.kind, context) {
        ImageRequest.Builder(context)
            .data(Uri.parse(item.uri))
            .apply {
                if (item.kind == VaultKind.Video) {
                    videoFrameMillis(1_000L)
                }
            }
            .size(512, 512)
            .crossfade(true)
            .build()
    }
    SubcomposeAsyncImage(
        model = request,
        imageLoader = imageLoader,
        contentDescription = item.title,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .clip(shape)
            .background(colors.elevated),
        loading = { VaultThumbnailPlaceholder(kind = item.kind) },
        error = { VaultThumbnailPlaceholder(kind = item.kind) },
    )
}

@Composable
private fun VaultThumbnailPlaceholder(kind: VaultKind) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ReelTheme.colors.elevated),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = kind.thumbnailIcon(),
            contentDescription = null,
            tint = ReelTheme.colors.textTertiary,
            modifier = Modifier.size(20.dp),
        )
    }
}

private data class VaultMeta(
    val durationMs: Long? = null,
    val sizeBytes: Long? = null,
)

@Composable
private fun rememberVaultMeta(item: VaultItem): VaultMeta {
    val context = LocalContext.current
    var meta by remember(item.uri, item.kind) { mutableStateOf(VaultMeta()) }
    LaunchedEffect(item.uri, item.kind) {
        meta = withContext(Dispatchers.IO) { loadVaultMeta(context, item) }
    }
    return meta
}

private fun loadVaultMeta(context: Context, item: VaultItem): VaultMeta {
    val size = vaultFile(item)?.takeIf { it.exists() }?.length()
    val duration = if (item.kind == VaultKind.Video || item.kind == VaultKind.Audio) {
        runCatching {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(item.uri))
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()
            } finally {
                runCatching { retriever.release() }
            }
        }.getOrNull()
    } else {
        null
    }
    return VaultMeta(durationMs = duration, sizeBytes = size)
}

private fun vaultMetaLine(item: VaultItem, meta: VaultMeta): String = buildList {
    meta.durationMs?.let { add(formatVaultDuration(it)) }
    meta.sizeBytes?.let { add(formatFileSize(it)) }
    item.createdDateLabel().takeIf { it.isNotBlank() }?.let(::add)
}.joinToString(" · ")

internal enum class VaultDateGroup(val labelRes: Int) {
    Today(R.string.library_group_today),
    ThisWeek(R.string.library_group_this_week),
    Earlier(R.string.library_group_earlier),
}

internal fun groupVaultItems(
    items: List<VaultItem>,
    nowMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<Pair<VaultDateGroup, List<VaultItem>>> {
    val today = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate()
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val buckets = VaultDateGroup.entries.associateWith { mutableListOf<VaultItem>() }
    items.sortedByDescending { it.createdAtEpochMs }.forEach { item ->
        val date = Instant.ofEpochMilli(item.createdAtEpochMs).atZone(zoneId).toLocalDate()
        val group = when {
            !date.isBefore(today) -> VaultDateGroup.Today
            !date.isBefore(weekStart) -> VaultDateGroup.ThisWeek
            else -> VaultDateGroup.Earlier
        }
        buckets.getValue(group).add(item)
    }
    return VaultDateGroup.entries.mapNotNull { group ->
        buckets.getValue(group).takeIf { it.isNotEmpty() }?.let { group to it }
    }
}

private fun formatVaultDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

private fun VaultKind.thumbnailIcon(): ImageVector = when (this) {
    VaultKind.Image -> ReelIcons.Image
    VaultKind.Video -> ReelIcons.Clapperboard
    VaultKind.Audio -> ReelIcons.AudioLines
}

private fun VaultKind.playerKind(): String = when (this) {
    VaultKind.Image -> "image"
    VaultKind.Video -> "video"
    VaultKind.Audio -> "audio"
}

@Composable
private fun VaultKind.label(): String = stringResource(
    when (this) {
        VaultKind.Image -> R.string.library_images
        VaultKind.Video -> R.string.library_videos
        VaultKind.Audio -> R.string.library_audio
    },
)

private fun VaultItem.createdLabel(): String = runCatching {
    Instant.ofEpochMilli(createdAtEpochMs)
        .atZone(ZoneId.systemDefault())
        .format(
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM)
                .withLocale(Locale.getDefault()),
        )
}.getOrDefault("")

private fun VaultItem.createdDateLabel(): String = runCatching {
    Instant.ofEpochMilli(createdAtEpochMs)
        .atZone(ZoneId.systemDefault())
        .format(
            DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
                .withLocale(Locale.getDefault()),
        )
}.getOrDefault("")

@Composable
private fun VaultDetailsDialog(
    item: VaultItem,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val file = remember(item.uri) { vaultFile(item) }
    val sizeLabel = remember(file) {
        file?.takeIf { it.exists() }?.length()?.let(::formatFileSize) ?: "—"
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.library_details_title),
                style = ReelTheme.type.titleM,
                color = colors.textPrimary,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
            ) {
                DetailLine(stringResource(R.string.library_detail_title), item.title)
                DetailLine(stringResource(R.string.library_detail_kind), item.kind.label())
                DetailLine(stringResource(R.string.library_detail_size), sizeLabel)
                DetailLine(stringResource(R.string.library_detail_created), item.createdLabel())
                DetailLine(
                    stringResource(R.string.library_detail_path),
                    file?.absolutePath ?: item.uri,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.library_close), color = colors.accent)
            }
        },
        containerColor = colors.elevated,
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = ReelTheme.type.label,
            color = ReelTheme.colors.textTertiary,
        )
        Text(
            text = value,
            style = ReelTheme.type.bodyM,
            color = ReelTheme.colors.textPrimary,
        )
    }
}

private fun vaultFile(item: VaultItem): File? = runCatching {
    val uri = Uri.parse(item.uri)
    if (uri.scheme != "file") return@runCatching null
    uri.path?.let(::File)
}.getOrNull()

private fun exportFileName(item: VaultItem): String =
    vaultFile(item)?.name ?: item.title

private fun exportVaultItem(context: Context, item: VaultItem, target: Uri): Boolean =
    runCatching {
        val source = vaultFile(item)?.takeIf { it.exists() } ?: return@runCatching false
        val output = context.contentResolver.openOutputStream(target)
            ?: return@runCatching false
        output.use { destination ->
            source.inputStream().use { input -> input.copyTo(destination) }
        }
        true
    }.getOrDefault(false)

private fun formatFileSize(bytes: Long): String {
    if (bytes < 1_024L) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB")
    var value = bytes.toDouble() / 1_024.0
    var unit = 0
    while (value >= 1_024.0 && unit < units.lastIndex) {
        value /= 1_024.0
        unit++
    }
    return String.format(Locale.getDefault(), "%.1f %s", value, units[unit])
}
