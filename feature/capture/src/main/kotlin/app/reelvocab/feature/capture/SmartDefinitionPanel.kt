package app.reelvocab.feature.capture

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelSheet
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.Enrichment
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Checks if there's network connectivity
 */
@SuppressLint("MissingPermission")
private fun hasNetwork(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * The definition panel used by Smart Copy and Smart OK.
 * Features:
 * - Editable input field at top with underline-only style
 * - Status row below showing loading/AI unavailable state
 * - Definition area below
 * - Save and Cancel buttons
 */
@Composable
fun SmartDefinitionPanel(
    selectedWords: List<CaptureWord>,
    panelVisible: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String?) -> Unit,
    onLookup: suspend (String, String) -> Enrichment?,
) {
    if (!panelVisible) return
    
    val colors = ReelTheme.colors
    val context = LocalContext.current
    
    var text by remember(selectedWords) { 
        mutableStateOf(selectedWords.joinToString(" ") { it.text }) 
    }
    var definition by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var aiUnavailable by remember { mutableStateOf(false) }
    
    // Lookup function
    LaunchedEffect(text) {
        if (text.isBlank()) {
            definition = ""
            isLoading = false
            aiUnavailable = false
            return@LaunchedEffect
        }
        
        delay(500)
        
        isLoading = true
        aiUnavailable = false
        definition = ""
        
        val hasNetwork = hasNetwork(context)
        val enrichment = if (hasNetwork) {
            try {
                withTimeoutOrNull(12_000) {
                    onLookup(text, selectedWords.firstOrNull()?.line ?: "")
                }
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
        
        isLoading = false
        if (enrichment?.definitions?.firstOrNull()?.definition?.isNotBlank() == true) {
            definition = enrichment.definitions.first().definition
            aiUnavailable = false
        } else if (!hasNetwork) {
            aiUnavailable = true
        } else {
            aiUnavailable = true
        }
    }
    
    ReelSheet(onDismiss = onDismiss, title = stringResource(R.string.capture_selection_title)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 700.dp)
                .imePadding()
                .verticalScroll(rememberScrollState()),
        ) {
            // Editable input field with underline-only style
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .drawBehind {
                        // Underline only: 1.5dp line
                        val strokeWidth = 1.5.dp.toPx()
                        drawLine(
                            color = colors.strokeSubtle,
                            start = Offset(0f, size.height - strokeWidth / 2),
                            end = Offset(size.width, size.height - strokeWidth / 2),
                            strokeWidth = strokeWidth,
                        )
                    },
                textStyle = TextStyle(
                    fontSize = 16.sp,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Start,
                ),
                singleLine = false,
                minLines = 1,
                maxLines = Int.MAX_VALUE,
            )
            
            // Definition area - plain text, grows to show everything
            if (definition.isNotBlank()) {
                Text(
                    text = definition,
                    style = TextStyle(
                        fontSize = 14.sp,
                        color = colors.textSecondary,
                        textAlign = TextAlign.Start,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else if (isLoading || aiUnavailable) {
                // Status row shown during loading or when AI unavailable
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                    } else {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = colors.secondary,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            isLoading -> "Looking up the definition..."
                            aiUnavailable -> "AI unavailable. Showing basic word hints."
                            else -> ""
                        },
                        style = ReelTheme.type.bodyM,
                        color = if (isLoading) colors.textSecondary else colors.error,
                    )
                }
            }
            
            Spacer(Modifier.height(8.dp))
            
            ReelButton(
                text = stringResource(R.string.capture_save_selection),
                onClick = { onSave(text, definition.ifBlank { null }) },
                enabled = text.isNotBlank(),
            )
            
            Spacer(Modifier.height(8.dp))
            
            ReelButton(
                text = stringResource(R.string.capture_cancel),
                onClick = onDismiss,
                style = ReelButtonStyle.Ghost,
            )
        }
    }
}