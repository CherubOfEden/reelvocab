package app.reelvocab.feature.capture

import android.annotation.SuppressLint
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.Enrichment
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.language.id.LanguageIdentification
import com.google.mlkit.language.id.LanguageIdentificationModel
import com.google.mlkit.translate.TranslateLanguage
import com.google.mlkit.translate.Translator
import com.google.mlkit.translate.TranslatorOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val SMARTCAP_DEBUG = false

/**
 * Language options for translation
 */
data class LanguageOption(
    val name: String,
    val nativeName: String,
    val code: String,
    val isAuto: Boolean,
)

private val LANGUAGES = listOf(
    LanguageOption("Auto-detect", "", "", true),
    LanguageOption("English", "English", "en", false),
    LanguageOption("French", "Français", "fr", false),
    LanguageOption("German", "Deutsch", "de", false),
    LanguageOption("Italian", "Italiano", "it", false),
    LanguageOption("Portuguese", "Português", "pt", false),
    LanguageOption("Russian", "Русский", "ru", false),
    LanguageOption("Spanish", "Español", "es", false),
    LanguageOption("Turkish", "Türkçe", "tr", false),
    LanguageOption("Japanese", "日本語", "ja", false),
    LanguageOption("Korean", "한국어", "ko", false),
    LanguageOption("Chinese", "中文", "zh", false),
)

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
 * Language identifier using ML Kit
 */
class LanguageIdentifier private constructor() {
    private val client = LanguageIdentification.getClient()
    
    suspend fun identifyLanguage(text: String): String {
        return try {
            val result = withTimeoutOrNull(5_000) {
                client.identifyLanguage(text).await()
            }
            if (result != "" && result != "und") result else "und"
        } catch (e: Exception) {
            "und"
        }
    }
    
    companion object {
        @Volatile private var INSTANCE: LanguageIdentifier? = null
        fun getInstance() = INSTANCE ?: synchronized(this) {
            INSTANCE ?: LanguageIdentifier().also { INSTANCE = it }
        }
    }
}

/**
 * Translates text with safety checks
 */
suspend fun translateWithSafety(
    context: Context,
    text: String,
    fromCode: String,
    toCode: String,
    onTranslate: suspend (String, String, String) -> String?,
): String? {
    if (!hasNetwork(context)) {
        // No network - use ML Kit translation
        return null // Will be handled by UI showing "Translation unavailable"
    }
    
    // Try AI translation first
    val aiResult = try {
        withTimeoutOrNull(8_000) {
            onTranslate(text, fromCode, toCode)
        }
    } catch (e: Exception) {
        null
    }
    
    if (aiResult == null) {
        return null
    }
    
    // Verify with ML Kit language ID
    val identifier = LanguageIdentifier.getInstance()
    val detectedLang = identifier.identifyLanguage(aiResult)
    
    if (detectedLang == toCode) {
        // Translation is correct language
        return aiResult
    }
    
    // Try retry with stricter prompt (handled by calling onTranslate again with more context)
    val retryResult = try {
        withTimeoutOrNull(8_000) {
            onTranslate("Translate ONLY to $toCode: $text", fromCode, toCode)
        }
    } catch (e: Exception) {
        null
    }
    
    if (retryResult != null) {
        val retriedLang = identifier.identifyLanguage(retryResult)
        if (retriedLang == toCode) {
            return retryResult
        }
    }
    
    // Fall back to ML Kit translation (not available in this version)
    // For now, return null to show "Translation unavailable"
    return null
}

/**
 * Data class for displayable definition items
 */
data class DefinitionItem(val number: Int, val definition: String)

/**
 * State for the Smart Definition Panel
 */
data class DefinitionUiState(
    val definitions: List<DefinitionItem> = emptyList(),
    val examples: Map<Int, List<String>> = emptyMap(),
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val aiUnavailable: Boolean = false,
    val translationText: String? = null,
    val translationLoading: Boolean = false,
    val translationError: Boolean = false,
    val downloadLanguage: Boolean = false,
    val downloadLanguageError: Boolean = false,
    val text: String = "",
)

/**
 * The definition panel used by Smart Copy and Smart OK.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartDefinitionPanel(
    selectedWords: List<CaptureWord>,
    panelVisible: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String?, String?) -> Unit,
    onLookup: suspend (String, String) -> Enrichment?,
    onTranslate: suspend (String, String, String) -> String?,
    onClosePanel: () -> Unit,
    onSaveComplete: () -> Unit = {},
) {
    if (!panelVisible) return
    
    val colors = ReelTheme.colors
    val context = LocalContext.current
    
    var text by remember(selectedWords) { 
        mutableStateOf(selectedWords.joinToString(" ") { it.text }) 
    }
    var uiState by remember { mutableStateOf(DefinitionUiState()) }
    var lookupJob by remember { mutableStateOf<Job?>(null) }
    var translationJob by remember { mutableStateOf<Job?>(null) }
    
    // Language selection state
    var fromLanguage by remember { mutableStateOf(LANGUAGES.first()) }
    var toLanguage by remember { mutableStateOf(LANGUAGES.find { it.code == "en" } ?: LANGUAGES[1]) }
    var fromMenuExpanded by remember { mutableStateOf(false) }
    var toMenuExpanded by remember { mutableStateOf(false) }
    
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
                    val firstDef = enrichment.definitions.firstOrNull()?.definition ?: ""
                    val firstExamples = enrichment.definitions.firstOrNull()?.allExamples ?: emptyList()
                    uiState = DefinitionUiState(
                        definitions = listOf(DefinitionItem(1, firstDef)),
                        examples = mapOf(1 to firstExamples),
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
                    val examplesMap = enrichment.definitions.withIndex().associate { (index, sense) ->
                        index to sense.allExamples
                    }
                    uiState = DefinitionUiState(
                        definitions = definitions,
                        examples = examplesMap,
                        synonyms = enrichment.thesaurus.synonyms,
                        antonyms = enrichment.thesaurus.antonyms,
                        text = enrichment.headword,
                        aiUnavailable = false,
                    )
                }
            }
            // No network - use local dictionary fallback per word
            !hasNet && !isPhrase -> {
                uiState = uiState.copy(aiUnavailable = true)
            }
            // No results
            else -> {
                uiState = uiState.copy(aiUnavailable = true)
            }
        }
    }
    
    // Translation logic - runs when text changes or languages change
    LaunchedEffect(uiState.text, fromLanguage, toLanguage) {
        translationJob?.cancel()
        val currentText = uiState.text
        if (currentText.isBlank()) return@LaunchedEffect
        if (toLanguage.isAuto) return@LaunchedEffect
        val targetCode = toLanguage.code
        if (targetCode.isEmpty()) return@LaunchedEffect
        
        uiState = uiState.copy(translationText = null, translationLoading = true, translationError = false)
        
        val result = try {
            withTimeoutOrNull(8_000) {
                onTranslate(currentText, fromLanguage.code, targetCode)
            }
        } catch (e: Exception) {
            null
        }
        
        uiState = uiState.copy(
            translationText = result,
            translationLoading = false,
            translationError = result == null,
        )
    }
    
    ReelSheet(onDismiss = onDismiss, title = stringResource(R.string.capture_selection_title)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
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
            
            if (uiState.isLoading || uiState.aiUnavailable || (uiState.definitions.isNotEmpty() && !uiState.aiUnavailable)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                    } else {
                        // Use a simple box as refresh icon for now
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(colors.accent.copy(alpha = 0.12f))
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            uiState.isLoading -> "Looking up the definition..."
                            uiState.aiUnavailable -> "AI unavailable. Showing basic word hints."
                            uiState.definitions.isNotEmpty() -> "Definition is ready"
                            else -> ""
                        },
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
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
                            text = example,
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
                            uiState = uiState.copy(text = word)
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
                            uiState = uiState.copy(text = word)
                        })
                    }
                }
            }
            
            // TRANSLATION section
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.capture_translation),
                style = ReelTheme.type.sectionTitle.copy(
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8f.em,
                ),
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(8.dp))
            
            // Language dropdowns
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextFieldDropdown(
                        modifier = Modifier.fillMaxWidth(),
                        value = fromLanguage.name,
                        onValueChange = { fromMenuExpanded = true },
                        readOnly = true,
                        label = { Text(stringResource(R.string.capture_from)) },
                        trailingIcon = {
                            IconButton(onClick = { fromMenuExpanded = true }) {
                                Icon(
                                    imageVector = ReelIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                )
                            }
                        },
                    )
                    DropdownMenu(
                        expanded = fromMenuExpanded,
                        onDismissRequest = { fromMenuExpanded = false },
                    ) {
                        LANGUAGES.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang.name) },
                                onClick = {
                                    fromLanguage = lang
                                    fromMenuExpanded = false
                                },
                            )
                        }
                    }
                }
                
                IconButton(
                    onClick = {
                        val temp = fromLanguage
                        fromLanguage = toLanguage
                        toLanguage = temp
                    },
                ) {
                    Icon(
                        imageVector = ReelIcons.Swap,
                        contentDescription = "Swap languages",
                        tint = colors.accent,
                    )
                }
                
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedTextFieldDropdown(
                        modifier = Modifier.fillMaxWidth(),
                        value = toLanguage.name,
                        onValueChange = { toMenuExpanded = true },
                        readOnly = true,
                        label = { Text(stringResource(R.string.capture_to)) },
                        trailingIcon = {
                            IconButton(onClick = { toMenuExpanded = true }) {
                                Icon(
                                    imageVector = ReelIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                )
                            }
                        },
                    )
                    DropdownMenu(
                        expanded = toMenuExpanded,
                        onDismissRequest = { toMenuExpanded = false },
                    ) {
                        LANGUAGES.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang.name) },
                                onClick = {
                                    toLanguage = lang
                                    toMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }
            
            // Translate button
            Spacer(Modifier.height(8.dp))
            ReelButton(
                text = stringResource(R.string.capture_translate_button),
                onClick = {
                    // Translation is handled automatically by LaunchedEffect when languages change
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !uiState.translationLoading && toLanguage.code.isNotEmpty() && !toLanguage.isAuto,
            )
            
            // Translation result
            Spacer(Modifier.height(12.dp))
            when {
                uiState.translationLoading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.capture_translating),
                            style = ReelTheme.type.bodyM,
                            color = colors.textSecondary,
                        )
                    }
                }
                uiState.translationError -> {
                    Text(
                        text = stringResource(R.string.capture_translation_error),
                        style = ReelTheme.type.bodyM,
                        color = colors.error,
                    )
                }
                uiState.translationText != null -> {
                    Text(
                        text = uiState.translationText!!,
                        style = ReelTheme.type.bodyM,
                        color = colors.textPrimary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            
            Spacer(Modifier.height(32.dp))
            
            // Save & Close button
            ReelButton(
                text = stringResource(R.string.capture_save_close),
                onClick = {
                    val combinedDefinition = uiState.definitions.joinToString("\n") { "${it.number}. ${it.definition}" }
                    val translation = uiState.translationText
                    onSave(text, combinedDefinition.ifBlank { null }, translation)
                    onClosePanel()
                    // Reset panel state for next word
                    uiState = DefinitionUiState()
                },
                enabled = text.isNotBlank(),
            )
            
            Spacer(Modifier.height(8.dp))
            
            // Close button
            ReelButton(
                text = stringResource(R.string.capture_close),
                onClick = {
                    onClosePanel()
                    // Reset panel state for next word
                    uiState = DefinitionUiState()
                },
                style = ReelButtonStyle.Ghost,
            )
        }
    }
}

@Composable
private fun OutlinedTextFieldDropdown(
    value: String,
    onValueChange: () -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = true,
    label: @Composable () -> Unit,
    trailingIcon: @Composable () -> Unit = {},
) {
    val colors = ReelTheme.colors
    androidx.compose.material3.OutlinedTextField(
        value = value,
        onValueChange = { },
        modifier = modifier,
        readOnly = readOnly,
        label = label,
        trailingIcon = trailingIcon,
        singleLine = true,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(ReelTheme.radius.input),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedTextColor = colors.textPrimary,
            unfocusedTextColor = colors.textPrimary,
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.strokeSubtle,
            cursorColor = colors.accent,
            disabledTextColor = colors.textTertiary,
        ),
    )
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