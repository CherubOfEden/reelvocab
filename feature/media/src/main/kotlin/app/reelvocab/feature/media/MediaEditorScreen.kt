package app.reelvocab.feature.media

import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Background
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.size
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@Composable
fun MediaEditorScreen(
    route: EditorRoute = EditorRoute(uri = "", title = "video.mp4", kind = ""),
    onBack: () -> Unit = {},
) {
    val colors = ReelTheme.colors
    val screenPadding = navigationBarsPadding(LocalContext.current)
    val statusBarHeight = screenPadding.top
    val navBarHeight = screenPadding.bottom

    // Fixed heights per Section 3.1 of the blueprint
    val topBarHeight = 56.dp
    val transportRowHeight = 44.dp
    val timelineHeight = 120.dp
    val toolStripHeight = 76.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.base)
    ) {
        // Top bar - 56 dp: X icon, title, Export button
        TopAppBar(
            modifier = Modifier.height(topBarHeight),
            onBackPressed = onBack,
            colors = TopAppBarDefaults.TopAppBarColors(
                containerColor = colors.base,
                secondaryContainerColor = colors.elevated,
            ),
        ) {
            Row(
                modifier.fillMaxSize().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                arrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onBack,
                    contentDescription = stringResource(R.string.back),
                ) {
                    Icon(
                        imageVector = ReelIcons.ArrowBack,
                        contentDescription = null,
                        tint = colors.textPrimary,
                    )
                }

                Text(
                    text = route.title,
                    style = ReelTheme.type.titleL,
                    color = colors.textPrimary,
                    overflow = TextOverflow.Ellipsis,
                )

                IconButton(
                    contentDescription = stringResource(R.string.export),
                ) {
                    Icon(
                        imageVector = ReelIcons.Share2,
                        contentDescription = null,
                        tint = colors.gold,
                    )
                }
            }
        }

        // Main column with preview
        Column(
            modifier = Modifier
                .padding(topBarHeight)
                .fillMaxWidth()
                .weight(1f)
                .background(colors.base)
        ) {
            // Preview area - weight 1f, at least 38% of height
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(Color.DarkGray)
            ) {
                // Preview placeholder - in real implementation would be PlayerView
                Box(
                    modifier.fillMaxSize().aspectRatio(16 / 9),
                )
            }

            // Transport row - 44 dp: Play icon, time text, Undo/Redo
            Box(
                modifier = Modifier.height(transportRowHeight).background(colors.surface).padding(horizontal = 16.dp),
            ) {
                Row(
                    modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        contentDescription = stringResource(R.string.play),
                    ) {
                        Icon(
                            imageVector = ReelIcons.PlayArrow,
                            contentDescription = null,
                            tint = colors.gold,
                        )
                    }

                    Text(
                        text = "00:12 / 01:30",
                        style = ReelTheme.type.bodyM,
                        color = colors.textPrimary,
                    )

                    IconButton(enabled = false) {
                        Icon(
                            imageVector = ReelIcons.Undo,
                            contentDescription = null,
                            tint = colors.textTertiary,
                        )
                    }
                    IconButton(enabled = false) {
                        Icon(
                            imageVector = ReelIcons.Redo,
                            contentDescription = null,
                            tint = colors.textTertiary,
                        )
                    }
                }
            }

            // Timeline area - 120 dp: ruler + clip blocks + playhead
            Box(
                modifier = Modifier.height(timelineHeight).background(colors.surface).padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                // Ruler
                Row(
                    modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "0:00",
                        style = ReelTheme.type.caption,
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.width(80))
                    Text(
                        text = "0:05",
                        style = ReelTheme.type.caption,
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.width(80))
                    Text(
                        text = "0:10",
                        style = ReelTheme.type.caption,
                        color = colors.textTertiary,
                    )
                    Spacer(Modifier.width(80))
                    Text(
                        text = "0:15",
                        style = ReelTheme.type.caption,
                        color = colors.textTertiary,
                    )
                }

                // Clip blocks (fake)
                Box(modifier.height(64.dp).background(colors.surface).padding(Modifier.vertical(4.dp)))
                Box(modifier.height(64.dp).background(colors.surface).padding(Modifier.vertical(4.dp)))
                Box(modifier.height(64.dp).background(colors.surface).padding(Modifier.vertical(4.dp)))

                // Playhead (fixed centre)
                Box(
                    modifier.width(32.dp).height(64.dp).background(colors.gold).align(Alignment.CenterHorizontally),
                )
            }

            // Tool strip - 76 dp, horizontal scroll: Split, Delete, Crop, Rotate, Speed, Volume
            Box(
                modifier = Modifier.height(toolStripHeight).background(colors.surface).padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()),
            ) {
                Row(
                    modifier.fillMaxWidth().arrangement(Arrangement.SpaceEvenly).verticalAlignment(Alignment.CenterVertically),
                ) {
                    ToolCell(icon = ReelIcons.Scissors, label = "Split", isActive = false, colors = colors)
                    ToolCell(icon = ReelIcons.Trash2, label = "Delete", isActive = false, colors = colors)
                    ToolCell(icon = ReelIcons.Crop, label = "Crop", isActive = false, colors = colors)
                    ToolCell(icon = ReelIcons.Rotate9d, label = "Rotate", isActive = false, colors = colors)
                    ToolCell(icon = ReelIcons.Speed, label = "1.0x", isActive = true, colors = colors)
                    ToolCell(icon = ReelIcons.Volume, label = "Vol", isActive = false, colors = colors)
                }
            }
        }
    }
}

@Composable
fun ToolCell(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isActive: Boolean,
    colors: androidx.compose.ui.graphics.Color,
) {
    IconButton(
        enabled = isActive,
        contentDescription = label,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isActive) colors.gold else colors.textTertiary,
        )
    }
    Text(
        text = label,
        style = ReelTheme.type.caption,
        color = if (isActive) colors.gold else colors.textTertiary,
        modifier = Modifier.padding(8.dp),
    )
}