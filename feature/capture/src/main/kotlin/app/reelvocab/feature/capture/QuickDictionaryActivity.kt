package app.reelvocab.feature.capture

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.reelvocab.core.data.theme.ThemeLabState
import app.reelvocab.core.data.theme.ThemeLabStore
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.dictionary.DictionaryScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class QuickDictionaryActivity : ComponentActivity() {

    @Inject lateinit var themeLabStore: ThemeLabStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            val labState by themeLabStore.state.collectAsState(initial = ThemeLabState())
            ReelTheme(
                darkTheme = true,
                comboId = labState.activeComboId,
                comboEdits = labState.editedColors,
            ) {
                QuickDictionaryContent(
                    onDismiss = {
                        finish()
                        overridePendingTransition(0, 0)
                    }
                )
            }
        }
    }
}

@Composable
private fun QuickDictionaryContent(
    onDismiss: () -> Unit
) {
    val colors = ReelTheme.colors
    val configuration = LocalConfiguration.current
    val screenHeight = configuration.screenHeightDp.dp
    val sheetHeight = screenHeight * 0.9f
    
    var offsetY by remember { mutableStateOf(0f) }
    val dismissThreshold = (sheetHeight.value * 0.3f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.overlayDark.copy(alpha = 0.4f))
            .pointerInput(Unit) {
                detectDragGestures(
                    onDrag = { change, dragAmount ->
                        change.consume()
                        offsetY = (offsetY + dragAmount.y).coerceAtLeast(0f)
                    },
                    onDragEnd = {
                        if (offsetY > dismissThreshold) {
                            onDismiss()
                        } else {
                            offsetY = 0f
                        }
                    }
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(sheetHeight)
                .offset { IntOffset(0, offsetY.roundToInt()) },
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            color = colors.elevated
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Handle & Close
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // Drag handle
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .background(
                                color = colors.textTertiary.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(2.dp)
                            )
                    )
                    
                    // Close button
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.align(Alignment.CenterEnd)
                    ) {
                        Icon(
                            imageVector = ReelIcons.X,
                            contentDescription = "Close",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                
                Box(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    DictionaryScreen(showBottomBar = false)
                }
            }
        }
    }
}
