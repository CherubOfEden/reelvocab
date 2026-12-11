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
import androidx.compose.ui.draw.shader.BitmapShader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui graphics.painting.Painting
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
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
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun MediaEditorScreen(
    route: EditorRoute = EditorRoute(uri = "", title = "video.mp4", kind = ""),
    onBack: () -> Unit = {},
) {
    val colors = ReelTheme.colors
    val screenPadding = navigationBarsPadding(LocalContext.current)
    val statusBarHeight = screenPadding.top
    val navBarHeight = screenPadding.bottom

    // Fixed heights per Section 3.1
    val topBarHeight = 56.dp
    val transportRowHeight = 44.dp
    val timelineHeight = 120.dp
    val toolStripHeight = 76.dp

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.base)
    ) {
        // Top bar - 56 dp
        TopAppBar(
            modifier = Modifier.height(topBarHeight),
            elevation = MaterialTheme.elevationSurfacesSmall,
            onBackPressed = onBack,
            colors = TopAppBarDefaults.TopAppBarColors(
                containerColor = colors.base,
                secondaryContainerColor = colors.elevated,
            ),
        ) {
            Row(
                modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                arrangement = Arrangement.SpaceBetween,
            ) {
                // Back button (X)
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

                // Title
                Text(
                    text = route.title,
                    style = ReelTheme.type.titleL,
                    color = colors.textPrimary,
                    overflow = TextOverflow.Ellipsis,
                )

                // Export button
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
            // On 800dp phone: 432dp (54%). On 640dp phone: 272dp (42%).
            // We'll use weight(1f) and let the parent layout handle sizing.
            Box(
                modifier = Modifier
                    .weight(1f)
                    .background(Color.DarkGray)
            ) {
                // Preview placeholder - in real implementation would be PlayerView
                // For now, just a gray box representing the preview
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .aspectRatio(16 / 9)
                )
            }

            // Transport row - 44 dp
            Box(
                modifier = Modifier
                    .height(transportRowHeight)
                    .background(colors.surface)
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Play icon
                    IconButton(
                        contentDescription = stringResource(R.string.play),
                    ) {
                        Icon(
                            imageVector = ReelIcons.PlayArrow,
                            contentDescription = null,
                            tint = colors.gold,
                        )
                    }

                    // Time text
                    Text(
                        text = "00:12 / 01:30",
                        style = ReelTheme.type.bodyM,
                        color = colors.textPrimary,
                    )

                    // Undo/Redo icons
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

            // Timeline area - 120 dp
            Box(
                modifier = Modifier
                    .height(timelineHeight)
                    .background(colors.surface)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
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
                // Simulating 3 clip blocks
                Box(
                    modifier
                        .height(64.dp)
                        .background(colors.surface)
                        .padding(Modifier.vertical(4.dp))
                )
                Box(
                    modifier
                        .height(64.dp)
                        .background(colors.surface)
                        .padding(Modifier.vertical(4.dp))
                )
                Box(
                    modifier
                        .height(64.dp)
                        .background(colors.surface)
                        .padding(Modifier.vertical(4.dp))
                )

                // Playhead (fixed centre)
                Box(
                    modifier
                        .width(32.dp)
                        .height(64.dp)
                        .background(colors.gold)
                        .align(Alignment.CenterHorizontally)
                )
            }

            // Tool strip - 76 dp, horizontal scroll
            Box(
                modifier = Modifier
                    .height(toolStripHeight)
                    .background(colors.surface)
                    .padding(horizontal = 16.dp)
                    .horizontalScroll(rememberScrollState())
            ) {
                // Tool cells - each 64dp wide, 76dp tall
                // But in a horizontal scroll, we show them as scrollable
                Row(
                    modifier
                        .fillMaxWidth()
                        .arrangement(Arrangement.SpaceEvenly),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Split tool
                    ToolCell(
                        icon = ReelIcons.Scissors,
                        label = "Split",
                        isActive = false,
                        colors = colors,
                    )

                    // Delete tool
                    ToolCell(
                        icon = ReelIcons.Trash2,
                        label = "Delete",
                        isActive = false,
                        colors = colors,
                    )

                    // Crop tool
                    ToolCell(
                        icon = ReelIcons.Crop,
                        label = "Crop",
                        isActive = false,
                        colors = colors,
                    )

                    // Rotate tool
                    ToolCell(
                        icon = ReelIcons.Rotate9d,
                        label = "Rotate",
                        isActive = false,
                        colors = colors,
                    )

                    // Speed tool
                    ToolCell(
                        icon = ReelIcons.Speed,
                        label = "1.0x",
                        isActive = true,
                        colors = colors,
                    )

                    // Volume tool
                    ToolCell(
                        icon = ReelIcons.Volume,
                        label = "Vol",
                        isActive = false,
                        colors = colors,
                    )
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
    colors: ReelColors,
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

@Composable
fun DefaultText(text: String, style: TextStyle, color: Color): Text {
    Text(
        text = text,
        style = style,
        color = color,
        overflow = TextOverflow.Ellipsis,
    )
}

@Composable
fun DefaultIcon(
    imageVector: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String?,
    tint: Color,
    contentColor: Color,
) {
    Icon(
        imageVector = imageVector,
        contentDescription = contentDescription,
        tint = tint,
    )
}