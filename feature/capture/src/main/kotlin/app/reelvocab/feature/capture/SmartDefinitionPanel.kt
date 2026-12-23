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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.reelvocab.core.domain.model.OffensiveTerms
import app.reelvocab.core.data.translation.TargetLang
import app.reelvocab.core.data.translation.TranslationClient
import app.reelvocab.core.data.translation.TranslationResult
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelSheet
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.domain.model.WordClass
import app.reelvocab.core.domain.model.Enrichment
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import app.reelvocab.feature.capture.translation.TranslationController
import app.reelvocab.feature.capture.translation.TranslationStatus

private const val SMARTCAP_DEBUG = false
private const val TRANSLATION_DEBOUNCE_MS = 700L

/**
 * Returns a bilingual language display name (e.g., "French (Français)" or just "English").
 */
fun getLanguageDisplayName(englishName: String): String {
    val locale = java.util.Locale.getAvailableLocales().find {
        it.getDisplayLanguage(java.util.Locale.ENGLISH).equals(englishName, ignoreCase = true)
    }
    return if (locale != null) {
        val native = locale.getDisplayLanguage(locale).let { 
            if (it.isEmpty()) it else it[0].uppercase() + it.substring(1)
        }
        val english = locale.getDisplayLanguage(java.util.Locale.ENGLISH).let {
            if (it.isEmpty()) it else it[0].uppercase() + it.substring(1)
        }
        if (native != english) "$english ($native)" else english
    } else {
        englishName
    }
}

/**
 * Language options for translation
 */
data class LanguageOption(
    val name: String,
    val nativeName: String,
    val code: String,
    val isAuto: Boolean,
)

private val TRANSLATION_LANGUAGES = listOf(
    "English",
    "Chinese",
    "French",
    "German",
    "Italian",
    "Japanese",
    "Korean",
    "Portuguese",
    "Russian",
    "Spanish",
    "Turkish"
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
    val ipa: String? = null,
    val wordClass: app.reelvocab.core.domain.model.WordClass? = null,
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
 * Adapter that wraps a translate lambda as a TranslationClient.
 * The lambda returns a TranslationResult containing both translation text and source language.
 */
class TranslationClientAdapter(
    private val translateLambda: suspend (String, String, String) -> app.reelvocab.core.domain.model.TranslationResult?,
    private val targetName: String = "English"
) : TranslationClient {
    override suspend fun translate(query: String, target: TargetLang): Result<TranslationResult> {
        val targetLanguage = when (target) {
            is TargetLang.Listed -> target.englishName
            is TargetLang.Custom -> target.text
        }
        return try {
            val result = translateLambda(query, "", targetLanguage)
            if (result != null) {
                Result.success(TranslationResult(
                    translation = result.translation,
                    sourceLanguage = result.sourceLanguage ?: "unknown",
                    targetLanguage = targetLanguage
                ))
            } else {
                Result.failure(Exception("Translation failed"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

/**
 * The definition panel used by Smart Copy and Smart OK.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartDefinitionPanel(
    selectedWords: List<CaptureWord>,
    panelVisible: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String?, String?, String?, String?, List<String>, List<String>, String?, String?, app.reelvocab.core.domain.model.WordClass?) -> Unit,
    onSaveAndClose: ((String, String?, String?, String?, String?, List<String>, List<String>, String?, String?, app.reelvocab.core.domain.model.WordClass?) -> Unit)? = null,
    onLookup: suspend (String, String) -> Enrichment?,
    onTranslate: suspend (String, String, String) -> app.reelvocab.core.domain.model.TranslationResult?,
) {
    if (!panelVisible) return
    
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val scope = remember { CoroutineScope(Dispatchers.Main + SupervisorJob()) }
    val client = remember { TranslationClientAdapter(onTranslate) }
    val controller = remember(client) { TranslationController(scope, client) }
    val transState by controller.state.collectAsState()
    
    var text by remember(selectedWords) { 
        mutableStateOf(selectedWords.joinToString(" ") { it.text }) 
    }
    var lookupUiState by remember { mutableStateOf(DefinitionUiState()) }
    var lookupJob by remember { mutableStateOf<Job?>(null) }
    
    // Determine if single word or phrase
    val isPhrase = text.split(" ").size > 1
    
    // Initialize controller target when panel becomes visible
    LaunchedEffect(panelVisible) {
        if (panelVisible) {
            controller.setInitialTarget(TargetLang.Listed("English"))
        }
    }
    
    // Cancel previous lookup job when text changes
    LaunchedEffect(text) {
        lookupJob?.cancel()
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            lookupUiState = DefinitionUiState()
            return@LaunchedEffect
        }
        
        lookupUiState = lookupUiState.copy(isLoading = true, aiUnavailable = false, text = trimmed)
        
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
        
        lookupUiState = lookupUiState.copy(isLoading = false)
        
        when {
            // AI available and has results
            enrichment?.definitions?.firstOrNull()?.definition?.isNotBlank() == true -> {
                val isPhraseResult = enrichment.headword.contains(" ")
                if (isPhraseResult || isPhrase) {
                    // Phrase handling: ONE group meaning
                    val firstDef = enrichment.definitions.firstOrNull()?.definition ?: ""
                    val firstExamples = enrichment.definitions.firstOrNull()?.allExamples ?: emptyList()
                    lookupUiState = DefinitionUiState(
                        definitions = listOf(DefinitionItem(1, firstDef)),
                        examples = mapOf(1 to firstExamples),
                        synonyms = enrichment.thesaurus.synonyms,
                        antonyms = enrichment.thesaurus.antonyms,
                        ipa = enrichment.ipa,
                        wordClass = enrichment.wordClass,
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
                    lookupUiState = DefinitionUiState(
                        definitions = definitions,
                        examples = examplesMap,
                        synonyms = enrichment.thesaurus.synonyms,
                        antonyms = enrichment.thesaurus.antonyms,
                        ipa = enrichment.ipa,
                        wordClass = enrichment.wordClass,
                        text = enrichment.headword,
                        aiUnavailable = false,
                    )
                }
            }
            // No network - use local dictionary fallback per word
            !hasNet && !isPhrase -> {
                lookupUiState = lookupUiState.copy(aiUnavailable = true)
            }
            // No results
            else -> {
                lookupUiState = lookupUiState.copy(aiUnavailable = true)
            }
        }
    }
    
    // Smart auto-translation with 700ms debounce on text changes
    var translationDebounceJob by remember { mutableStateOf<Job?>(null) }
    LaunchedEffect(text) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@LaunchedEffect
        
        translationDebounceJob?.cancel()
        translationDebounceJob = launch {
            delay(TRANSLATION_DEBOUNCE_MS)
            // Local check: if ML Kit detected language is the same as target, skip API
            val targetLanguage = transState.targetShown
            if (transState.sourceLanguage?.equals(targetLanguage, ignoreCase = true) == true && transState.translation.isNotBlank()) {
                // Already in target language - no need to translate
                return@launch
            }
            controller.translateNow(trimmed)
        }
    }
    
    // Auto-translate when panel opens
    LaunchedEffect(key1 = panelVisible) {
        if (panelVisible) {
            val trimmed = text.trim()
            if (trimmed.isNotEmpty()) {
                controller.translateNow(trimmed)
            }
        }
    }
    
    // Auto-translate when target changes
    LaunchedEffect(key1 = transState.targetShown) {
        if (!panelVisible) return@LaunchedEffect
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@LaunchedEffect
        
        // Local check: if ML Kit detected language is the same as target, skip API
        val targetLanguage = transState.targetShown
        if (transState.sourceLanguage?.equals(targetLanguage, ignoreCase = true) == true && transState.translation.isNotBlank()) {
            // Already in target language - no need to translate
            return@LaunchedEffect
        }
        
        controller.translateNow(trimmed)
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
                ),
                color = colors.textTertiary,
            )
            
            BasicTextField(
                value = text,
                onValueChange = { 
                    text = it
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
            
            if (lookupUiState.isLoading || lookupUiState.aiUnavailable || (lookupUiState.definitions.isNotEmpty() && !lookupUiState.aiUnavailable)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (lookupUiState.isLoading) {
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
                            lookupUiState.isLoading -> "Looking up the definition..."
                            lookupUiState.aiUnavailable -> "AI unavailable. Showing basic word hints."
                            lookupUiState.definitions.isNotEmpty() -> "Definition is ready"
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
            if (lookupUiState.definitions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.capture_definition),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                lookupUiState.definitions.forEach { item ->
                    Text(
                        text = "${item.number}. ${item.definition}",
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            
            // IPA section
            lookupUiState.ipa?.let { ipa ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = ipa,
                    style = ReelTheme.type.ipa,
                    color = colors.textSecondary,
                )
            }
            
            // Part of Speech section
            lookupUiState.wordClass?.let { pos ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = pos.name,
                    style = ReelTheme.type.label.copy(color = colors.textTertiary),
                )
            }
            
            // EXAMPLES section
            if (lookupUiState.examples.isNotEmpty() && lookupUiState.examples.values.any { it.isNotEmpty() }) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.capture_examples),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                lookupUiState.examples.forEach { (index, examples) ->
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
             
            // CAPTURED LINE section - show only when text matches original word
            val originalWord = selectedWords.firstOrNull()
            val capturedLine = originalWord?.line
            val isOriginalWord = text.equals(originalWord?.text, ignoreCase = true)
            if (isOriginalWord && !capturedLine.isNullOrBlank() && capturedLine != text) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.capture_captured_line),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = capturedLine,
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            
            // SAME AS section (synonyms)
            if (lookupUiState.synonyms.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.capture_same_as),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lookupUiState.synonyms.forEach { word ->
                        SynonymChip(
                            word = word,
                            vulgar = OffensiveTerms.isBlocked(word),
                            vulgarLabel = stringResource(R.string.capture_vulgar),
                            onClick = {
                                text = word
                            },
                        )
                    }
                }
            }
            
            // OPPOSITE section (antonyms)
            if (lookupUiState.antonyms.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.capture_opposite),
                    style = ReelTheme.type.sectionTitle.copy(
                        fontWeight = FontWeight.Medium,
                    ),
                    color = colors.textTertiary,
                )
                Spacer(Modifier.height(8.dp))
                
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    lookupUiState.antonyms.forEach { word ->
                        AntonymChip(
                            word = word,
                            vulgar = OffensiveTerms.isBlocked(word),
                            vulgarLabel = stringResource(R.string.capture_vulgar),
                            onClick = {
                                text = word
                            },
                        )
                    }
                }
            }
            
            // TRANSLATION section
            Spacer(Modifier.height(24.dp))
            Text(
                text = stringResource(R.string.capture_translation),
                style = ReelTheme.type.sectionTitle.copy(
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.textTertiary,
            )
            Spacer(Modifier.height(8.dp))
            
            // Translation UI
            var isOther by remember { mutableStateOf(false) }
            val focusManager = LocalFocusManager.current

            if (isOther) {
                OutlinedTextField(
                    value = transState.targetShown ?: "",
                    onValueChange = { controller.onTargetChanged(TargetLang.Custom(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Language, country or people") },
                    trailingIcon = {
                        IconButton(onClick = { isOther = false }) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = {
                        controller.onTargetChanged(TargetLang.Custom(transState.targetShown ?: ""), submitNow = true)
                        focusManager.clearFocus()
                    }),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(ReelTheme.radius.input),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = colors.textPrimary,
                        unfocusedTextColor = colors.textPrimary,
                        focusedContainerColor = colors.surface,
                        unfocusedContainerColor = colors.surface,
                        focusedBorderColor = colors.accent,
                        unfocusedBorderColor = colors.strokeSubtle,
                        cursorColor = colors.accent,
                    )
                )
            } else {
                Box {
                    var expanded by remember { mutableStateOf(false) }
                    OutlinedTextFieldDropdown(
                        modifier = Modifier.fillMaxWidth(),
                        value = transState.targetShown ?: "",
                        onValueChange = { expanded = true },
                        readOnly = true,
                        label = { Text("To") },
                        trailingIcon = {
                            IconButton(onClick = { expanded = true }) {
                                Icon(
                                    imageVector = ReelIcons.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                )
                            }
                        },
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                    ) {
                        TRANSLATION_LANGUAGES.forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = {
                                    controller.onTargetChanged(TargetLang.Listed(name))
                                    expanded = false
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Other...") },
                            onClick = {
                                isOther = true
                                expanded = false
                            },
                        )
                    }
                }
            }
            
            // Translate button
            Spacer(Modifier.height(12.dp))
            ReelButton(
                text = "Translate",
                onClick = { controller.translateNow(text) },
                modifier = Modifier.fillMaxWidth(),
            )
            
            // Translation result
            Spacer(Modifier.height(16.dp))
            when (transState.status) {
                TranslationStatus.Loading -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Translating...", style = ReelTheme.type.bodyM, color = colors.textSecondary)
                    }
                }
                TranslationStatus.Ready -> {
                    Text(transState.translation, style = ReelTheme.type.bodyM, color = colors.textPrimary)
                    // Always show source language hint (API returns "unknown" when detection fails)
                    val sourceDisplayName = getLanguageDisplayName(transState.sourceLanguage ?: "unknown")
                    val translationText = if (transState.alreadyInTarget) "Already in $sourceDisplayName" else "Translated from $sourceDisplayName"
                    
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = translationText,
                        style = ReelTheme.type.label,
                        color = colors.textTertiary
                    )
                }
                TranslationStatus.Error -> {
                    Text("Translation error: ${transState.error?.takeIf { it.isNotBlank() } ?: "Unknown"}. Tap Translate to retry.", style = ReelTheme.type.bodyM, color = colors.error)
                }
                TranslationStatus.NotUnderstood -> {
                    Text("I couldn't tell which language that is. Try a language name, a country or a people.", style = ReelTheme.type.bodyM, color = colors.error)
                }
                else -> {}
            }
            
            Spacer(Modifier.height(32.dp))
            
            // Save & Close button
            ReelButton(
                text = stringResource(R.string.capture_save_close),
                onClick = {
                    val combinedDefinition = lookupUiState.definitions.joinToString("\n") { "${it.number}. ${it.definition}" }
                    val firstExample = lookupUiState.examples.values.flatten().firstOrNull()
                    
                    if (onSaveAndClose != null) {
                        onSaveAndClose(
                            text,
                            combinedDefinition.ifBlank { null },
                            transState.translation.ifBlank { null },
                            lookupUiState.text, // headword from AI
                            firstExample,
                            lookupUiState.synonyms,
                            lookupUiState.antonyms,
                            selectedWords.firstOrNull()?.line, // context line
                            lookupUiState.ipa,
                            lookupUiState.wordClass
                        )
                    } else {
                        onSave(
                            text,
                            combinedDefinition.ifBlank { null },
                            transState.translation.ifBlank { null },
                            lookupUiState.text, // headword from AI
                            firstExample,
                            lookupUiState.synonyms,
                            lookupUiState.antonyms,
                            selectedWords.firstOrNull()?.line, // context line
                            lookupUiState.ipa,
                            lookupUiState.wordClass
                        )
                        onDismiss()
                    }
                    controller.reset()
                },
                enabled = text.isNotBlank(),
            )
            
            Spacer(Modifier.height(8.dp))
            
            // Close button
            ReelButton(
                text = stringResource(R.string.capture_close),
                onClick = {
                    onDismiss()
                    controller.reset()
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
private fun SynonymChip(
    word: String,
    onClick: () -> Unit,
    vulgar: Boolean = false,
    vulgarLabel: String = "",
) {
    val colors = ReelTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
        if (vulgar) {
            Text(
                text = vulgarLabel,
                style = ReelTheme.type.label.copy(color = colors.textTertiary),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun AntonymChip(
    word: String,
    onClick: () -> Unit,
    vulgar: Boolean = false,
    vulgarLabel: String = "",
) {
    val colors = ReelTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
        if (vulgar) {
            Text(
                text = vulgarLabel,
                style = ReelTheme.type.label.copy(color = colors.textTertiary),
                maxLines = 1,
            )
        }
    }
}
