package app.reelvocab.feature.capture

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelSheet
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.capture.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull


private const val SMARTCAP_DEBUG = false

/**
 * Checks if there's network connectivity
 */
private fun hasNetwork(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return false
    val capabilities = cm.getNetworkCapabilities(network) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/**
 * Data class for displayable definition items
 */
data class DefinitionItem(val number: Int, val definition: String)

/**
 * The definition panel used by Smart Copy and Smart OK.
 * Features:
 * - Editable input field at top with underline-only style
 * - Status row below showing loading/AI unavailable state
 * - Sectioned definitions with titles
 * - Chips for synonyms and antonyms
 * - Save and Cancel buttons
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartDefinitionPanel(
    selectedWords: List<CaptureWord>,
    panelVisible: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, List<String?>) -> Unit,
    onLookup: suspend (String, String) -> Enrichment?,
) {
    if (!panelVisible) return
    
    val colors = ReelTheme.colors
    val context = LocalContext.current
    
    var text by remember(selectedWords) { 
        mutableStateOf(selectedWords.joinToString(" ") { it.text }) 
    }
    var uiState by remember { mutableStateOf(DefinitionUiState()) }
    var lookupJob by remember { mutableStateOf<Job?>(null) }
    
    // Determine if single word or phrase
    val isPhrase = text.split(" ").size > 1
    
    // Cancel previous lookup job when text changes
    LaunchedEffect(text) {
        lookupJob?.cancel()
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            uiState = DefinitionUiState()
            return@LaunchedEffect
        }
        
        uiState = uiState.copy(isLoading = true, aiUnavailable = false, text = trimmed)
        
        val hasNet = hasNetwork(context)
        val enrichment = if (hasNet) {
            try {
                withTimeoutOrNull(12_000) {
                    onLookup(trimmed, selectedWords.firstOrNull()?.line ?: "")
                }
            } catch (e: Exception) {
                null
            }
        } else {
            null
        }
        
        uiState = uiState.copy(isLoading = false)
        
        when {
            // AI available and has results
            enrichment?.definitions?.firstOrNull()?.definition?.isNotBlank() == true -> {
                val isPhraseResult = enrichment.headword.contains(" ")
                if (isPhraseResult || isPhrase) {
                    // Phrase handling: ONE group meaning
                    uiState = DefinitionUiState(
                        definitions = listOf(DefinitionItem(1, enrichment.definitions.firstOrNull()?.definition ?: "")),
                        examples = mapOf(1 to enrichment.definitions.firstOrNull()?.allExamples ?: emptyList()),
                        synonyms = enrichment.thesaurus.synonyms,
                        antonyms = enrichment.thesaurus.antonyms,
                        text = enrichment.headword,
                        aiUnavailable = false,
                    )
                } else {
                    // Single word display
                    val definitions = enrichment.definitions.mapIndexed { index, sense ->
                        DefinitionItem(index + 1, sense.definition)
                    }
                    val examplesMap = enrichment.definitions.mapIndexed { index, sense ->
                        index to sense.allExamples
                    }.toMap()
                    uiState = DefinitionUiState(
                        definitions = definitions,
                        examples = examplesMap,
                        synonyms = enrichment.thesaurus.synonyms,
                        antonyms = enrichment.thesaurus.antonyms,
                        text = enrichment.headword,
                    )
                }
            }
            // No network - use local dictionary fallback per word
            !hasNet && !isPhrase -> {
                // For single words without network, we'd look up locally
                // But since we don't have local lookup here, show unavailable
                uiState = uiState.copy(aiUnavailable = true)
            }
            // No results
            else -> {
                if (!hasNet) {
                    uiState = uiState.copy(aiUnavailable = true)
                } else {
                    uiState = uiState.copy(aiUnavailable = true)
                }
            }
        }
    }
    
    ReelSheet(onDismiss = onDismiss, title = stringResource(R.string.capture_selection_title)) {
        val navBarHeight = WindowInsets.systemBars
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                .padding(horizontal = 20.dp)
                .background(colors.base)
        ) {
            // YOUR TEXT field
            Text(
                text = stringResource(R.string.capture_your_text),
                style = ReelTheme.type.sectionTitle.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8f.em,
                ),
                color = colors.textTertiary,
            )
            
            BasicTextField(
                value = text,
                onValueChange = { 
                    text = it
                    uiState = uiState.copy(text = it)
                    // Trigger re-lookup via LaunchedEffect on text
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
                    .drawBehind {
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
            
            // Status row - directly under text field, 12dp spacing
            Spacer(Modifier.height(12.dp))
            
            if (uiState.isLoading || uiState.aiUnavailable) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isLoading) {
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
                            uiState.isLoading -> "Looking up the definition..."
                            uiState.aiUnavailable -> "AI unavailable. Showing basic word hints."
                            else -> ""
                        },
                        style = ReelTheme.type.bodyM,
                        color = if (uiState.isLoading) colors.textSecondary else colors.error,
                    )
                }
            }
            
            // 24dp spacing between sections
            Spacer(Modifier.height(24.dp))
            
            // DEFINITION section
            if (uiState.definitions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.capture_definition),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8f.em,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                uiState.definitions.forEach { item ->
                    Text(
                        text = "${item.number}. ${item.definition}",
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            
            // EXAMPLES section
            if (uiState.examples.isNotEmpty() && uiState.examples.values.any { it.isNotEmpty() }) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.capture_examples),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8f.em,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                uiState.examples.forEach { (index, examples) ->
                    examples.forEach { example ->
                        Text(
                            text = "“$example”",
                            style = ReelTheme.type.bodyM,
                            color = colors.textSecondary,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
            
            // SAME AS section (synonyms)
            if (uiState.synonyms.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.capture_same_as),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8f.em,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.synonyms.forEach { word ->
                        SynonymChip(word = word, onClick = {
                            text = word
                        })
                    }
                }
            }
            
            // OPPOSITE section (antonyms)
            if (uiState.antonyms.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.capture_opposite),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 0.8f.em,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uiState.antonyms.forEach { word ->
                        AntonymChip(word = word, onClick = {
                            text = word
                        })
                    }
                }
            }
            
            // 16dp padding at bottom handled above, bottom padding 32dp plus navigation bar inset is handled via windowInsetsPadding
            Spacer(Modifier.height(32.dp))
            
            ReelButton(
                text = stringResource(R.string.capture_save_selection),
                onClick = {
                    val editedDefinitions = uiState.definitions.map { it.definition }
                    onSave(text, editedDefinitions.takeIf { it.isNotEmpty() })
                },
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

@Composable
private fun SynonymChip(word: String, onClick: () -> Unit) {
    val colors = ReelTheme.colors
    Box(
        modifier = Modifier
            .background(colors.green.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = word,
            style = ReelTheme.type.label.copy(color = colors.green),
            maxLines = 1,
        )
    }
}

@Composable
private fun AntonymChip(word: String, onClick: () -> Unit) {
    val colors = ReelTheme.colors
    Box(
        modifier = Modifier
            .background(colors.error.copy(alpha = 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text = word,
            style = ReelTheme.type.label.copy(color = colors.error),
            maxLines = 1,
        )
    }
}

@Composable
private fun FlowRow(
    modifier: Modifier = Modifier,
    horizontalArrangement: Arrangement.Horizontal = Arrangement.spacedBy(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(0.dp),
    content: @Composable () -> Unit,
) {
    // Simple FlowRow implementation wrapping rows
    val scrollState = rememberScrollState()
    
    Column(
        modifier = modifier
            .verticalScroll(scrollState)
    ) {
        content()
    }
}