package app.reelvocab.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.reelvocab.R
import app.reelvocab.core.data.notifications.NotificationDayGroup
import app.reelvocab.core.data.notifications.NotificationItem
import app.reelvocab.core.data.notifications.NotificationType
import app.reelvocab.core.designsystem.component.EmptyState
import app.reelvocab.core.designsystem.component.LoadingState
import app.reelvocab.core.designsystem.component.OrbState
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelMenu
import app.reelvocab.core.designsystem.component.ReelMenuItem
import app.reelvocab.core.designsystem.component.ReelSectionLabel
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable
data object NotificationCenterRoute

@Composable
fun NotificationCenterScreen(
    state: NotificationCenterUiState,
    onBack: () -> Unit,
    onMarkAllRead: () -> Unit,
    onDelete: (NotificationItem) -> Unit = {},
    onClearAll: () -> Unit = {},
    onUndo: (Long) -> Unit = {},
    onUndoDismissed: (Long) -> Unit = {},
    onItemClick: (NotificationItem) -> Unit = {},
    onAddSampleNotification: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val snackbarHostState = remember { SnackbarHostState() }
    val undoLabel = stringResource(R.string.notifications_undo)
    val deletedMessage = stringResource(R.string.notifications_deleted)
    val clearedMessage = stringResource(R.string.notifications_cleared_all)
    var confirmClearAll by rememberSaveable { mutableStateOf(false) }
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.pendingUndo?.token) {
        val pending = state.pendingUndo ?: return@LaunchedEffect
        val message = when (pending) {
            is NotificationUndo.Delete -> deletedMessage
            is NotificationUndo.ClearAll -> clearedMessage
        }
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = undoLabel,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onUndo(pending.token)
        } else {
            onUndoDismissed(pending.token)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = ReelTheme.spacing.screenH,
                end = ReelTheme.spacing.screenH,
                top = ReelTheme.spacing.s,
                bottom = ReelTheme.spacing.screenBottom,
            ),
            verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = ReelIcons.ArrowLeft,
                            contentDescription = stringResource(R.string.common_back),
                            tint = colors.textSecondary,
                        )
                    }
                    Text(
                        text = stringResource(R.string.notifications_title),
                        style = ReelTheme.type.titleL,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = ReelTheme.spacing.xs),
                    )
                    Spacer(Modifier.weight(1f))
                    if (!state.loading && state.groups.isNotEmpty()) {
                        IconButton(onClick = { confirmClearAll = true }) {
                            Icon(
                                imageVector = ReelIcons.Trash2,
                                contentDescription = stringResource(R.string.notifications_clear_all),
                                tint = colors.textSecondary,
                            )
                        }
                    }
                    if (onAddSampleNotification != null) {
                        Box {
                            IconButton(onClick = { menuOpen = true }) {
                                Icon(
                                    imageVector = ReelIcons.EllipsisVertical,
                                    contentDescription = stringResource(R.string.notifications_more),
                                    tint = colors.textSecondary,
                                )
                            }
                            ReelMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false },
                            ) {
                                ReelMenuItem(
                                    text = {
                                        Text(
                                            stringResource(
                                                R.string.notifications_add_sample_debug,
                                            ),
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        onAddSampleNotification?.invoke()
                                    },
                                )
                            }
                        }
                    }
                }
            }

            if (!state.loading && state.unreadCount > 0) {
                item {
                    ReelButton(
                        text = stringResource(R.string.notifications_mark_all_read),
                        onClick = onMarkAllRead,
                        style = ReelButtonStyle.Secondary,
                        singleLine = true,
                    )
                }
            }

            if (state.loading) {
                item {
                    LoadingState()
                }
            } else if (state.groups.isEmpty()) {
                item {
                    EmptyState(
                        title = stringResource(R.string.notifications_empty_title),
                        body = stringResource(R.string.notifications_empty_body),
                        ctaLabel = stringResource(R.string.notifications_empty_cta),
                        onCta = onBack,
                        orbState = OrbState.Sleeping,
                    )
                }
            } else {
                state.groups.forEach { group ->
                    item(key = "day-${group.date}") {
                        NotificationDayHeader(group = group, today = state.today)
                    }
                    items(group.items, key = { it.id }) { item ->
                        NotificationSwipeRow(
                            item = item,
                            onDelete = { onDelete(item) },
                            onOpen = { onItemClick(item) },
                        )
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding(),
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = {
                Text(
                    text = stringResource(R.string.notifications_clear_all_confirm_title),
                    style = ReelTheme.type.titleM,
                    color = colors.textPrimary,
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.notifications_clear_all_confirm_body),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClearAll = false
                        onClearAll()
                    },
                ) {
                    Text(stringResource(R.string.notifications_clear_all_confirm_action))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text(stringResource(R.string.notifications_cancel))
                }
            },
        )
    }
}

@Composable
private fun NotificationDayHeader(
    group: NotificationDayGroup,
    today: LocalDate?,
) {
    val label = when (group.date) {
        today -> stringResource(R.string.notifications_today)
        today?.minusDays(1) -> stringResource(R.string.notifications_yesterday)
        else -> group.date.format(
            DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()),
        )
    }
    ReelSectionLabel(
        text = label,
        modifier = Modifier.padding(top = ReelTheme.spacing.s),
    )
}

@Composable
private fun NotificationSwipeRow(
    item: NotificationItem,
    onDelete: () -> Unit,
    onOpen: () -> Unit,
) {
    val density = LocalDensity.current
    val thresholdPx = with(density) { 80.dp.toPx() }
    val maxDragPx = with(density) { 112.dp.toPx() }
    var dragOffset by remember(item.id) { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(item.id) {
                detectHorizontalDragGestures(
                    onDragStart = { dragOffset = 0f },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        dragOffset = (dragOffset + dragAmount).coerceIn(-maxDragPx, 0f)
                    },
                    onDragEnd = {
                        if (dragOffset <= -thresholdPx) {
                            onDelete()
                        }
                        dragOffset = 0f
                    },
                    onDragCancel = { dragOffset = 0f },
                )
            },
    ) {
        NotificationCard(
            item = item,
            onClick = onOpen,
            onDelete = onDelete,
            modifier = Modifier.graphicsLayer { translationX = dragOffset },
        )
    }
}

@Composable
private fun NotificationCard(
    item: NotificationItem,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ReelTheme.colors
    val shape = RoundedCornerShape(ReelTheme.radius.input)
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
        .withLocale(Locale.getDefault())
        .format(Instant.ofEpochMilli(item.createdAt).atZone(ZoneId.systemDefault()))
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(ReelTheme.spacing.hairline, colors.divider, shape)
            .clickable(onClick = onClick)
            .padding(ReelTheme.spacing.l),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
    ) {
        Box(
            modifier = Modifier
                .padding(top = ReelTheme.spacing.xs)
                .size(8.dp)
                .clip(CircleShape)
                .background(if (item.read) colors.divider else colors.accent),
        )
        Icon(
            imageVector = item.icon(),
            contentDescription = null,
            tint = if (item.read) colors.textTertiary else colors.accent,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = ReelTheme.type.titleM,
                color = if (item.read) colors.textSecondary else colors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(ReelTheme.spacing.xxs))
            Text(
                text = item.body,
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
            Spacer(Modifier.size(ReelTheme.spacing.xs))
            Text(
                text = time,
                style = ReelTheme.type.label,
                color = colors.textTertiary,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = ReelIcons.Trash2,
                contentDescription = stringResource(R.string.notifications_delete),
                tint = colors.textTertiary,
            )
        }
    }
}

private fun NotificationItem.icon(): ImageVector = when (type) {
    NotificationType.WordsDue -> ReelIcons.BookOpenText
    NotificationType.StreakAtRisk -> ReelIcons.TriangleAlert
}
