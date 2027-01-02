package app.reelvocab.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.reelvocab.R
import app.reelvocab.core.data.theme.ThemeLabState
import app.reelvocab.core.data.theme.ThemeLabStore
import app.reelvocab.core.domain.model.CustomTheme
import app.reelvocab.core.designsystem.theme.Advanced
import app.reelvocab.core.designsystem.theme.AdvancedThemes
import app.reelvocab.core.designsystem.theme.RoleLabels
import app.reelvocab.core.designsystem.theme.ReeliLabels
import app.reelvocab.core.designsystem.theme.advancedToReelColors
import app.reelvocab.core.designsystem.component.ReelButton
import app.reelvocab.core.designsystem.component.ReelButtonStyle
import app.reelvocab.core.designsystem.component.ReelSwitch
import app.reelvocab.core.designsystem.icon.ReelIcons
import app.reelvocab.core.designsystem.theme.Combo
import app.reelvocab.core.designsystem.theme.Combos
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.theme.labColors
import app.reelvocab.core.designsystem.theme.labContrast
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ThemeLabViewModel @Inject constructor(
    private val store: ThemeLabStore,
) : ViewModel() {

    val state: StateFlow<ThemeLabState> = store.state
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeLabState())

    fun applyCombo(id: String?) {
        viewModelScope.launch { store.setComboId(id) }
    }

    fun saveColors(comboId: String, colors: List<Long>) {
        viewModelScope.launch { store.saveColors(comboId, colors) }
    }

    fun resetColors(comboId: String) {
        viewModelScope.launch { store.resetColors(comboId) }
    }

    fun saveCustomThemes(themes: List<CustomTheme>) {
        viewModelScope.launch { store.saveCustomThemes(themes) }
    }

    fun setReeliFollowTheme(themeId: String, follow: Boolean) {
        viewModelScope.launch { store.setReeliFollowTheme(themeId, follow) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeLabScreen(
    onBack: () -> Unit,
    viewModel: ThemeLabViewModel = hiltViewModel(),
) {
    BackHandler(onBack = onBack)
    val state by viewModel.state.collectAsStateWithLifecycle()
    val initialDark = ReelTheme.colors.isDark
    var previewDark by remember { mutableStateOf(initialDark) }
    var selectedTab by remember { mutableStateOf(0) }
    var editingComboId by remember { mutableStateOf<String?>(null) }
    var editingIndex by remember { mutableIntStateOf(-1) }
    var editorSession by remember { mutableIntStateOf(0) }

    ReelTheme(
        darkTheme = previewDark,
        comboId = state.activeComboId,
        comboEdits = state.editedColors,
        customThemes = state.customThemes,
        reeliFollowTheme = state.reeliFollowTheme
    ) {
        val colors = ReelTheme.colors
        val spacing = ReelTheme.spacing
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.base)
                .systemBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.s, vertical = spacing.s),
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
                    text = stringResource(R.string.theme_lab_title),
                    style = ReelTheme.type.titleL,
                    color = colors.textPrimary,
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = spacing.screenH)
                    .padding(bottom = spacing.huge),
                verticalArrangement = Arrangement.spacedBy(spacing.l),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                ) {
                    ReelButton(
                        text = stringResource(R.string.theme_lab_light),
                        onClick = { previewDark = false },
                        modifier = Modifier.weight(1f),
                        style = if (!previewDark) ReelButtonStyle.Primary else ReelButtonStyle.Secondary,
                    )
                    ReelButton(
                        text = stringResource(R.string.theme_lab_dark),
                        onClick = { previewDark = true },
                        modifier = Modifier.weight(1f),
                        style = if (previewDark) ReelButtonStyle.Primary else ReelButtonStyle.Secondary,
                    )
                }

                ThemeLabPreview(state = state, previewDark = previewDark)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.s),
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.theme_lab_default),
                            style = ReelTheme.type.titleM,
                            color = colors.textPrimary,
                        )
                        if (state.activeComboId == null) {
                            Text(
                                text = stringResource(R.string.theme_lab_default_active),
                                style = ReelTheme.type.label,
                                color = colors.accent,
                            )
                        }
                    }
                    ReelButton(
                        text = stringResource(R.string.theme_lab_default),
                        onClick = { viewModel.applyCombo(null) },
                        modifier = Modifier.width(120.dp),
                        style = if (state.activeComboId == null) ReelButtonStyle.Primary else ReelButtonStyle.Secondary,
                    )
                }

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val tabs = listOf(
                        stringResource(R.string.theme_lab_tab_default_themes),
                        "Combos"
                    )
                    tabs.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 2),
                        ) {
                            Text(text = label, style = ReelTheme.type.label)
                        }
                    }
                }

                if (selectedTab == 0) {
                    AdvancedThemes.forEachIndexed { index, advanced ->
                        val id = "adv_$index"
                        val palette = state.editedColors[id] ?: if (previewDark) advanced.dark else advanced.light
                        ComboLabRow(
                            combo = Combo(id, advanced.name, palette),
                            palette = palette,
                            previewDark = previewDark,
                            active = state.activeComboId == id,
                            edited = state.editedColors.containsKey(id),
                            editingIndex = if (editingComboId == id) editingIndex else null,
                            editorSession = editorSession,
                            reeliFollow = state.reeliFollowTheme[id] ?: false,
                            onApply = { checked -> viewModel.applyCombo(if (checked) id else null) },
                            onReset = { viewModel.resetColors(id) },
                            onSwatchClick = { i ->
                                editingComboId = id
                                editingIndex = i
                                editorSession++
                            },
                            onColorChange = { i, argb ->
                                val updated = palette.toMutableList()
                                updated[i] = argb
                                viewModel.saveColors(id, updated)
                            },
                            onSaveEditor = { editingComboId = null },
                            onToggleFollow = { viewModel.setReeliFollowTheme(id, it) },
                            isCustom = false
                        )
                    }
                    ReelButton(text = stringResource(R.string.theme_lab_new_custom), onClick = {
                        val base = AdvancedThemes.first()
                        val newCustom = CustomTheme("cust_${System.currentTimeMillis()}", "New Theme", base.dark)
                        viewModel.saveCustomThemes(state.customThemes + newCustom)
                    })
                } else {
                    val selectedCount by remember { mutableIntStateOf(2) }
                    Combos.filter { it.colors.size == selectedCount }.forEach { combo ->
                        val palette = state.editedColors[combo.id] ?: combo.colors
                        ComboLabRow(
                            combo = combo,
                            palette = palette,
                            previewDark = previewDark,
                            active = state.activeComboId == combo.id,
                            edited = state.editedColors.containsKey(combo.id),
                            editingIndex = if (editingComboId == combo.id) editingIndex else null,
                            editorSession = editorSession,
                            reeliFollow = state.reeliFollowTheme[combo.id] ?: false,
                            onApply = { checked -> viewModel.applyCombo(if (checked) combo.id else null) },
                            onReset = { viewModel.resetColors(combo.id) },
                            onSwatchClick = { i ->
                                editingComboId = combo.id
                                editingIndex = i
                                editorSession++
                            },
                            onColorChange = { i, argb ->
                                val updated = palette.toMutableList()
                                updated[i] = argb
                                viewModel.saveColors(combo.id, updated)
                            },
                            onSaveEditor = { editingComboId = null },
                            onToggleFollow = { viewModel.setReeliFollowTheme(combo.id, it) },
                            isCustom = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeLabPreview(
    state: ThemeLabState,
    previewDark: Boolean,
) {
    val activeCombo = state.activeComboId?.let { id -> Combos.firstOrNull { it.id == id } }
    ReelTheme(
        darkTheme = previewDark,
        comboId = state.activeComboId,
        comboEdits = state.editedColors,
    ) {
        val colors = ReelTheme.colors
        val spacing = ReelTheme.spacing
        val shape = RoundedCornerShape(ReelTheme.radius.card)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(colors.surface)
                .border(ReelTheme.spacing.hairline, colors.strokeSubtle, shape)
                .padding(spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            Text(
                text = stringResource(R.string.theme_lab_preview),
                style = ReelTheme.type.label,
                color = colors.textSecondary,
            )
            Text(
                text = if (activeCombo != null) {
                    "${activeCombo.id.uppercase()} · ${activeCombo.name}"
                } else {
                    stringResource(R.string.theme_lab_preview_default)
                },
                style = ReelTheme.type.titleM,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.theme_lab_preview_primary),
                style = ReelTheme.type.bodyM,
                color = colors.textPrimary,
            )
            Text(
                text = stringResource(R.string.theme_lab_preview_secondary),
                style = ReelTheme.type.bodyM,
                color = colors.textSecondary,
            )
            ReelButton(
                text = stringResource(R.string.theme_lab_preview_action),
                onClick = {},
                fillWidth = false,
                style = ReelButtonStyle.Primary,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ComboLabRow(
    combo: Combo,
    palette: List<Long>,
    previewDark: Boolean,
    active: Boolean,
    edited: Boolean,
    editingIndex: Int?,
    editorSession: Int,
    reeliFollow: Boolean,
    onApply: (Boolean) -> Unit,
    onReset: () -> Unit,
    onSwatchClick: (Int) -> Unit,
    onColorChange: (Int, Long) -> Unit,
    onSaveEditor: () -> Unit,
    onToggleFollow: (Boolean) -> Unit,
    isCustom: Boolean,
    onDelete: (() -> Unit)? = null,
    onNameChange: ((String) -> Unit)? = null,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val lab = labColors(palette.map { Color(it) }, previewDark)
    val hardToRead = labContrast(lab.text, lab.background) < 4.5f
    val shape = RoundedCornerShape(ReelTheme.radius.card)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(spacing.hairline, colors.strokeSubtle, shape)
            .padding(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (isCustom && onNameChange != null) {
                    OutlinedTextField(
                        value = combo.name,
                        onValueChange = onNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.theme_lab_theme_name)) }
                    )
                } else {
                    Text(
                        text = "${combo.id.uppercase()} · ${combo.name}",
                        style = ReelTheme.type.bodyL,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (hardToRead) {
                    Text(
                        text = stringResource(R.string.theme_lab_hard_to_read),
                        style = ReelTheme.type.label,
                        color = colors.error,
                    )
                }
            }
            Text(
                text = stringResource(R.string.theme_lab_apply),
                style = ReelTheme.type.label,
                color = colors.textSecondary,
            )
            ReelSwitch(checked = active, onCheckedChange = onApply)
        }

        // Dark and Light sections
        Text(stringResource(R.string.theme_lab_dark_section), style = ReelTheme.type.label, color = colors.textSecondary)
        palette.take(14).forEachIndexed { index, argb ->
            val label = RoleLabels.getOrElse(index) { "Role $index" }
            val contrast = labContrast(Color(argb), lab.background)
            val badContrast = contrast < 4.5f
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.s)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color(argb))
                        .border(spacing.hairline, colors.strokeSubtle, CircleShape)
                        .clickable { onSwatchClick(index) }
                )
                Text(
                    text = "$label: ${formatHexColor(argb)}",
                    style = ReelTheme.type.label,
                    color = colors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (badContrast) {
                    Text(
                        text = stringResource(R.string.theme_lab_hard_to_read),
                        style = ReelTheme.type.label,
                        color = colors.error
                    )
                }
            }
        }

        // Reeli section
        Text(stringResource(R.string.theme_lab_reeli_section), style = ReelTheme.type.label, color = colors.textSecondary)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s)
        ) {
            Text(
                text = if (reeliFollowThemeLabel(reeliFollow)) stringResource(R.string.theme_lab_reeli_follow) else stringResource(R.string.theme_lab_reeli_custom),
                style = ReelTheme.type.label,
                color = colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            ReelSwitch(checked = reeliFollow, onCheckedChange = onToggleFollow)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            ReelButton(
                text = stringResource(R.string.theme_lab_reset),
                onClick = onReset,
                modifier = Modifier.width(96.dp),
                style = if (edited) ReelButtonStyle.Secondary else ReelButtonStyle.Ghost,
                fillWidth = false,
            )
            if (isCustom && onDelete != null) {
                ReelButton(
                    text = stringResource(R.string.theme_lab_delete),
                    onClick = onDelete,
                    modifier = Modifier.width(96.dp),
                    style = ReelButtonStyle.Destructive,
                    fillWidth = false,
                )
            }
        }

        if (editingIndex != null && editingIndex in palette.indices) {
            SwatchEditor(
                comboId = combo.id,
                index = editingIndex,
                currentArgb = palette[editingIndex],
                originalArgb = palette[editingIndex],
                edited = edited,
                session = editorSession,
                onColorChange = { argb -> onColorChange(editingIndex, argb) },
                onReset = onReset,
                onSave = onSaveEditor,
            )
        }
    }
}

private fun reeliFollowThemeLabel(follow: Boolean): Boolean = follow


@Composable
private fun SwatchEditor(
    comboId: String,
    index: Int,
    currentArgb: Long,
    originalArgb: Long,
    edited: Boolean,
    session: Int,
    onColorChange: (Long) -> Unit,
    onReset: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = ReelTheme.colors
    val spacing = ReelTheme.spacing
    val shape = RoundedCornerShape(ReelTheme.radius.cardSmall)
    var draftArgb by remember(comboId, index, session) { mutableLongStateOf(currentArgb) }
    var hexText by remember(comboId, index, session) { mutableStateOf("") }
    var wasEdited by remember(comboId, index, session) { mutableStateOf(edited) }

    LaunchedEffect(edited) {
        if (wasEdited && !edited) {
            draftArgb = currentArgb
            hexText = formatHexColor(currentArgb)
        }
        wasEdited = edited
    }

    fun applyDraft(argb: Long, updateHex: Boolean) {
        draftArgb = argb
        if (updateHex) hexText = formatHexColor(argb)
        onColorChange(argb)
    }

    fun updateChannel(red: Int = redOf(draftArgb), green: Int = greenOf(draftArgb), blue: Int = blueOf(draftArgb)) {
        val argb = 0xFF000000L or
            (red.coerceIn(0, 255).toLong() shl 16) or
            (green.coerceIn(0, 255).toLong() shl 8) or
            blue.coerceIn(0, 255).toLong()
        applyDraft(argb, updateHex = true)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.elevated)
            .padding(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.s),
    ) {
        Text(
            text = stringResource(R.string.theme_lab_edit_colour),
            style = ReelTheme.type.label,
            color = colors.textSecondary,
        )
        OutlinedTextField(
            value = hexText,
            onValueChange = { input ->
                val filtered = input.filter {
                    it == '#' || it.isDigit() || it.lowercaseChar() in 'a'..'f'
                }.take(7)
                hexText = filtered
                val digits = filtered.removePrefix("#")
                if (digits.length == 6) {
                    val rgb = digits.toLongOrNull(16)
                    if (rgb != null) applyDraft(0xFF000000L or rgb, updateHex = false)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(stringResource(R.string.theme_lab_hex)) },
            placeholder = { Text(stringResource(R.string.theme_lab_hex_hint)) },
        )
        RgbSlider(
            label = stringResource(R.string.theme_lab_red),
            value = redOf(draftArgb),
            onValueChange = { updateChannel(red = it) },
        )
        RgbSlider(
            label = stringResource(R.string.theme_lab_green),
            value = greenOf(draftArgb),
            onValueChange = { updateChannel(green = it) },
        )
        RgbSlider(
            label = stringResource(R.string.theme_lab_blue),
            value = blueOf(draftArgb),
            onValueChange = { updateChannel(blue = it) },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            ReelButton(
                text = stringResource(R.string.theme_lab_reset),
                onClick = {
                    onReset()
                    draftArgb = originalArgb
                    hexText = formatHexColor(originalArgb)
                },
                modifier = Modifier.weight(1f),
                style = ReelButtonStyle.Secondary,
            )
            ReelButton(
                text = stringResource(R.string.theme_lab_save),
                onClick = {
                    onColorChange(draftArgb)
                    onSave()
                },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RgbSlider(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
) {
    val colors = ReelTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
    ) {
        Text(
            text = stringResource(R.string.theme_lab_channel, label, value),
            style = ReelTheme.type.label,
            color = colors.textSecondary,
            modifier = Modifier.width(44.dp),
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f),
        )
    }
}

private fun formatHexColor(argb: Long): String =
    "#" + (argb and 0xFFFFFFL).toString(16).uppercase().padStart(6, '0')

private fun redOf(argb: Long): Int = ((argb shr 16) and 0xFF).toInt()
private fun greenOf(argb: Long): Int = ((argb shr 8) and 0xFF).toInt()
private fun blueOf(argb: Long): Int = (argb and 0xFF).toInt()
