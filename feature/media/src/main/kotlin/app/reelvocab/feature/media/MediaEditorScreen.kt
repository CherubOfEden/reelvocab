package app.reelvocab.feature.media

import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.base)
    ) {
        TopAppBar(
            modifier = Modifier.height(56.dp),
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

        Box(
            modifier = Modifier
                .padding(56.dp)
                .fillMaxWidth()
                .weight(1f)
                .background(colors.base)
        ) {
            Box(
                modifier = Modifier.weight(1f).background(Color.DarkGray),
            )

            Box(
                modifier = Modifier.height(44.dp).background(colors.surface).padding(horizontal = 16.dp),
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

            Box(
                modifier = Modifier.height(120.dp).background(colors.surface).padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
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

                Box(modifier.height(64.dp).background(colors.surface).padding(Modifier.vertical(4.dp)))
                Box(modifier.height(64.dp).background(colors.surface).padding(Modifier.vertical(4.dp)))
                Box(modifier.height(64.dp).background(colors.surface).padding(Modifier.vertical(4.dp)))

                Box(
                    modifier.width(32.dp).height(64.dp).background(colors.gold).align(Alignment.CenterHorizontally),
                )
            }

            Box(
                modifier = Modifier.height(76.dp).background(colors.surface).padding(horizontal = 16.dp).horizontalScroll(rememberScrollState()),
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