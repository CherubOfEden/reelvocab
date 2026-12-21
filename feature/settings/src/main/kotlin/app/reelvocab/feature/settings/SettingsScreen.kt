package app.reelvocab.feature.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import android.os.Build
import app.reelvocab.core.data.bubble.BubbleSettings
import app.reelvocab.core.data.bubble.CaptureMode
import app.reelvocab.core.data.bubble.MenuGroup
import app.reelvocab.core.data.bubble.encodeMenuModes
import app.reelvocab.core.data.bubble.groupCaptureModes
import app.reelvocab.core.data.bubble.parseMenuModes
import app.reelvocab.core.designsystem.component.CardSurface
import app.reelvocab.core.designsystem.component.ReelListRow
import app.reelvocab.core.designsystem.component.ReelScreenHeader
import app.reelvocab.core.designsystem.component.ReelSectionLabel
import app.reelvocab.core.designsystem.theme.ReelTheme
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

@Serializable
data object SettingsRoute

@Serializable
data object DiagRoute

enum class WordMode(val labelRes: Int) {
    Ask(R.string.settings_word_mode_ask),
    SmartCopy(R.string.settings_word_mode_smart_copy),
    SmartOk(R.string.settings_word_mode_smart_ok),
    GuidedLines(R.string.settings_word_mode_guided),
    QuickWords(R.string.settings_word_mode_quick),
}

enum class ThemeMode(val labelRes: Int) {
    System(R.string.settings_theme_system),
    Dark(R.string.settings_theme_dark),
    Light(R.string.settings_theme_light),
}

@Immutable
data class CloudSettingsUi(
    val enabled: Boolean = true,
)

@Composable
fun SettingsScreen(
    onOpenLicenses: () -> Unit,
    onOpenDesignSystem: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onOpenDictionaryProbe: (() -> Unit)? = null,
    onEnableFloatingCapture: (() -> Unit)? = null,
    wordMode: WordMode = WordMode.Ask,
    onWordModeChange: ((WordMode) -> Unit)? = null,
    cropOverlayEnabled: Boolean = false,
    onToggleCropOverlay: (() -> Unit)? = null,
    cropStyle: String = "swipe",
    onCropStyleChange: ((String) -> Unit)? = null,
    cropMaskEnabled: Boolean = false,
    onToggleCropMask: (() -> Unit)? = null,
    overlayAvailable: Boolean = true,
    onOpenOverlaySettings: (() -> Unit)? = null,
    themeMode: ThemeMode = ThemeMode.System,
    onThemeModeChange: ((ThemeMode) -> Unit)? = null,
    reminderEnabled: Boolean = false,
    reminderHour: Int = 9,
    reminderMinute: Int = 0,
    reminderIs24Hour: Boolean = false,
    onToggleReminder: (() -> Unit)? = null,
    onReminderTimeChange: ((Int, Int, Boolean) -> Unit)? = null,
    fullScreenAlarm: Boolean = true,
    fullScreenAlarmAvailable: Boolean = true,
    onToggleFullScreenAlarm: (() -> Unit)? = null,
    onOpenFullScreenAlarmSettings: (() -> Unit)? = null,
    appVersion: String = "",
    appVersionConfig: Int = 0,
    cloud: CloudSettingsUi = CloudSettingsUi(),
onCloudChange: ((CloudSettingsUi) -> Unit)? = null,
    onOpenDiag: (() -> Unit)? = null,
    onOpenDebugStats: (() -> Unit)? = null,
    onAddSampleNotification: (() -> Unit)? = null,
    onResetGuideState: (() -> Unit)? = null,
    bubbleSettings: BubbleSettings = BubbleSettings(),
    onBubbleSettingsChange: ((BubbleSettings) -> Unit)? = null,
    onRequestAddTile: (() -> Unit)? = null,
) {
    val colors = ReelTheme.colors
    val context = LocalContext.current
    val watermarkImagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val saved = runCatching {
            val dir = File(context.filesDir, "bubble_watermark").apply { mkdirs() }
            val target = File(dir, "watermark.img")
            val input = context.contentResolver.openInputStream(uri) ?: return@runCatching null
            input.use { ins ->
                target.outputStream().use { outs ->
                    val buffer = ByteArray(8 * 1024)
                    var total = 0L
                    while (true) {
                        val read = ins.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > 1_048_576L) {
                            outs.flush()
                            target.delete()
                            return@runCatching null
                        }
                        outs.write(buffer, 0, read)
                    }
                }
            }
            target
        }.getOrNull()
        if (saved == null) {
            Toast.makeText(context, "Image must be 1 MB or smaller", Toast.LENGTH_LONG).show()
        } else {
            onBubbleSettingsChange?.invoke(
                bubbleSettings.copy(watermarkMode = "image", watermarkImageUri = saved.absolutePath),
            )
        }
    }
    var showImageSizeDialog by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var showWordPicker by remember { mutableStateOf(false) }
    var showSleepOpacityDialog by remember { mutableStateOf(false) }
    var showAutoSleepDialog by remember { mutableStateOf(false) }
    var showRecordingOpacityDialog by remember { mutableStateOf(false) }
    var showWatermarkDialog by remember { mutableStateOf(false) }
    var showFontSizeDialog by remember { mutableStateOf(false) }
    var showBorderSizeDialog by remember { mutableStateOf(false) }
    var showLayoutModeDialog by remember { mutableStateOf(false) }
    var showLinesDialog by remember { mutableStateOf(false) }
    var showTextAlignDialog by remember { mutableStateOf(false) }
    var showBubbleTapDialog by remember { mutableStateOf(false) }
    var showDefaultModeDialog by remember { mutableStateOf(false) }
    var showMenuItemsDialog by remember { mutableStateOf(false) }
    val totalMenuModes = CaptureMode.entries.size
    val enabledMenuModes = parseMenuModes(bubbleSettings.menuModes)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ReelTheme.spacing.screenH,
            end = ReelTheme.spacing.screenH,
            top = ReelTheme.spacing.xl,
            bottom = ReelTheme.spacing.screenBottom,
        ),
        verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.m),
    ) {
        item {
            ReelScreenHeader(
                title = stringResource(R.string.settings_title),
                modifier = Modifier.padding(bottom = ReelTheme.spacing.s),
            )
        }

        item {
            SettingsSectionHeader(text = stringResource(R.string.settings_section_cloud))
        }
        item {
            CardSurface {
                Text(
                    text = stringResource(R.string.settings_ai_title),
                    style = ReelTheme.type.titleM,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(ReelTheme.spacing.xs))
                Text(
                    text = stringResource(R.string.settings_ai_summary),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
            }
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_cloud_toggle),
                value = stringResource(
                    if (cloud.enabled) {
                        R.string.settings_cloud_on
                    } else {
                        R.string.settings_cloud_off
                    },
                ),
                onClick = onCloudChange?.let { change ->
                    { change(cloud.copy(enabled = !cloud.enabled)) }
                },
            )
        }

        item {
            SettingsSectionHeader(text = stringResource(R.string.settings_section_plan))
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_plan_label),
                value = stringResource(R.string.settings_plan_value),
            )
        }

        item {
            SettingsSectionHeader(text = stringResource(R.string.settings_section_appearance))
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_appearance_label),
                value = stringResource(themeMode.labelRes),
                onClick = if (onThemeModeChange != null) {
                    { showThemePicker = true }
                } else {
                    null
                },
            )
        }

        item {
            SettingsSectionHeader(text = stringResource(R.string.settings_section_capture))
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_floating_capture_label),
                value = stringResource(R.string.settings_floating_capture_value),
                onClick = onEnableFloatingCapture,
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_overlay_label),
                value = stringResource(
                    if (overlayAvailable) {
                        R.string.settings_overlay_allowed
                    } else {
                        R.string.settings_overlay_blocked
                    },
                ),
                onClick = onOpenOverlaySettings,
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_word_mode_label),
                value = stringResource(wordMode.labelRes),
                onClick = if (onWordModeChange != null) {
                    { showWordPicker = true }
                } else {
                    null
                },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_crop_overlay_label),
                value = stringResource(
                    if (cropOverlayEnabled) {
                        R.string.settings_crop_overlay_on
                    } else {
                        R.string.settings_crop_overlay_off
                    },
                ),
                onClick = onToggleCropOverlay,
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_crop_style_label),
                value = stringResource(
                    if (cropStyle == "drag") {
                        R.string.settings_crop_style_drag
                    } else {
                        R.string.settings_crop_style_swipe
                    },
                ),
                onClick = onCropStyleChange?.let { change ->
                    { change(if (cropStyle == "drag") "swipe" else "drag") }
                },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_crop_mask_label),
                value = stringResource(
                    if (cropMaskEnabled) {
                        R.string.settings_crop_overlay_on
                    } else {
                        R.string.settings_crop_overlay_off
                    },
                ),
                onClick = onToggleCropMask,
            )
        }
        if (cropMaskEnabled) {
            item {
                CardSurface {
                    Text(
                        text = stringResource(R.string.settings_crop_mask_help),
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        item {
            SettingsSectionHeader(text = stringResource(R.string.settings_section_bubble))
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_sleep_opacity_label),
                value = "${(bubbleSettings.sleepOpacity * 100).toInt()}%",
                onClick = { onBubbleSettingsChange?.let { showSleepOpacityDialog = true } },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_auto_sleep_label),
                value = when (bubbleSettings.autoSleepSeconds) {
                    0 -> stringResource(R.string.settings_bubble_auto_sleep_off)
                    5 -> "5s"
                    10 -> "10s"
                    30 -> "30s"
                    else -> "Off"
                },
                onClick = { onBubbleSettingsChange?.let { showAutoSleepDialog = true } },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_recording_opacity_label),
                value = "${(bubbleSettings.recordingOpacity * 100).toInt()}%",
                onClick = { onBubbleSettingsChange?.let { showRecordingOpacityDialog = true } },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_watermark_label),
                value = if (bubbleSettings.watermarkMode == "icon") {
                    stringResource(R.string.settings_bubble_watermark_icon)
                } else {
                    bubbleSettings.watermarkText.ifBlank { "Custom" }
                },
                onClick = { onBubbleSettingsChange?.let { showWatermarkDialog = true } },
            )
        }
        item {
            CardSurface {
                Text(
                    text = stringResource(R.string.settings_bubble_watermark_help),
                    style = ReelTheme.type.bodyM,
                    color = ReelTheme.colors.textSecondary,
                )
            }
        }
        if (bubbleSettings.watermarkMode == "text") {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_bubble_font_size_label),
                    value = "${bubbleSettings.watermarkFontSize.toInt()}sp",
                    onClick = { onBubbleSettingsChange?.let { showFontSizeDialog = true } },
                )
            }
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_border_size_label),
                value = if (bubbleSettings.bubbleBorderSize == 0f) "Off" else "${bubbleSettings.bubbleBorderSize}dp",
                onClick = { onBubbleSettingsChange?.let { showBorderSizeDialog = true } },
            )
        }
        if (bubbleSettings.watermarkMode == "text") {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_bubble_layout_mode_label),
                    value = if (bubbleSettings.watermarkLayoutMode == "stacked") {
                        stringResource(R.string.settings_bubble_watermark_stacked)
                    } else {
                        stringResource(R.string.settings_bubble_watermark_linear)
                    },
                    onClick = { onBubbleSettingsChange?.let { showLayoutModeDialog = true } },
                )
            }
        }
        if (bubbleSettings.watermarkMode == "text") {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_bubble_lines_label),
                    value = "${bubbleSettings.watermarkLines}",
                    onClick = { onBubbleSettingsChange?.let { showLinesDialog = true } },
                )
            }
        }
        if (bubbleSettings.watermarkMode == "text") {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_bubble_text_align_label),
                    value = when (bubbleSettings.watermarkTextAlign) {
                        "left" -> stringResource(R.string.settings_bubble_text_align_left)
                        "right" -> stringResource(R.string.settings_bubble_text_align_right)
                        else -> stringResource(R.string.settings_bubble_text_align_center)
                    },
                    onClick = { onBubbleSettingsChange?.let { showTextAlignDialog = true } },
                )
            }
        }
        if (bubbleSettings.watermarkMode == "image") {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_bubble_watermark_image),
                    value = if (bubbleSettings.watermarkImageUri.isBlank()) "None" else "Selected",
                    onClick = { watermarkImagePicker.launch("image/*") },
                )
            }
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_bubble_image_size_label),
                    value = "${bubbleSettings.watermarkImageSize.toInt()}dp",
                    onClick = { onBubbleSettingsChange?.let { showImageSizeDialog = true } },
                )
            }
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_tap_label),
                value = if (bubbleSettings.bubbleTap == "menu") {
                    stringResource(R.string.settings_bubble_tap_menu)
                } else {
                    stringResource(R.string.settings_bubble_tap_default)
                },
                onClick = { onBubbleSettingsChange?.let { showBubbleTapDialog = true } },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_default_mode_label),
                value = when (bubbleSettings.defaultMode) {
                    "smart_copy" -> stringResource(R.string.settings_word_mode_smart_copy)
                    "smart_ok" -> stringResource(R.string.settings_word_mode_smart_ok)
                    "guided_lines" -> stringResource(R.string.settings_word_mode_guided)
                    "quick_words" -> stringResource(R.string.settings_word_mode_quick)
                    "video" -> stringResource(R.string.settings_default_mode_video)
                    "audio" -> stringResource(R.string.settings_default_mode_audio)
                    else -> "Unknown"
                },
                onClick = { onBubbleSettingsChange?.let { showDefaultModeDialog = true } },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_bubble_menu_items_label),
                value = if (enabledMenuModes.size >= totalMenuModes) {
                    stringResource(R.string.settings_bubble_menu_all)
                } else {
                    stringResource(
                        R.string.settings_bubble_menu_count,
                        enabledMenuModes.size,
                        totalMenuModes,
                    )
                },
                onClick = { onBubbleSettingsChange?.let { showMenuItemsDialog = true } },
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && onRequestAddTile != null) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_bubble_add_tile_label),
                    value = null,
                    onClick = onRequestAddTile,
                )
            }
        }

        item {
            SettingsSectionHeader(text = stringResource(R.string.settings_section_reminders))
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_reminder_label),
                value = stringResource(
                    if (reminderEnabled) {
                        R.string.settings_reminder_on
                    } else {
                        R.string.settings_reminder_off
                    },
                ),
                onClick = onToggleReminder,
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_reminder_time_label),
                value = reminderTimeLabel(reminderHour, reminderMinute, reminderIs24Hour),
                onClick = if (onReminderTimeChange != null) {
                    { showTimePicker = true }
                } else {
                    null
                },
            )
        }
        item {
            SettingsRow(
                label = stringResource(R.string.settings_full_screen_label),
                value = stringResource(
                    if (fullScreenAlarm) {
                        R.string.settings_reminder_on
                    } else {
                        R.string.settings_reminder_off
                    },
                ),
                onClick = onToggleFullScreenAlarm,
            )
        }
        if (fullScreenAlarm && !fullScreenAlarmAvailable) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_full_screen_allow_label),
                    value = stringResource(R.string.settings_full_screen_blocked),
                    onClick = onOpenFullScreenAlarmSettings,
                )
            }
        }
        if (fullScreenAlarm) {
            item {
                CardSurface {
                    Text(
                        text = stringResource(R.string.settings_full_screen_summary),
                        style = ReelTheme.type.bodyM,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        item {
            SettingsSectionHeader(text = stringResource(R.string.settings_section_about))
        }
        if (appVersion.isNotEmpty()) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_version_label),
                    value = appVersion,
                )
            }
            if (appVersionConfig > 0) {
                item {
                    SettingsRow(
                        label = "Build Config",
                        value = "Config $appVersionConfig",
                    )
                }
            }
        }
            if (onOpenDiag != null) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_diag_title),
                    value = null,
                    onClick = onOpenDiag,
                )
            }
        }

        if (onOpenDebugStats != null) {
            item {
                SettingsRow(
                    label = "Study stats (debug)",
                    value = null,
                    onClick = onOpenDebugStats,
                )
            }
        }
        if (onAddSampleNotification != null) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_debug_add_notification_label),
                    value = null,
                    onClick = onAddSampleNotification,
                )
            }
        }
        if (onResetGuideState != null) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_debug_reset_guide_label),
                    value = null,
                    onClick = onResetGuideState,
                )
            }
        }

        item {
            SettingsRow(
                label = stringResource(R.string.settings_licenses_label),
                value = null,
                onClick = onOpenLicenses,
            )
        }
        if (onOpenDesignSystem != null) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_design_system_label),
                    value = null,
                    onClick = onOpenDesignSystem,
                )
            }
        }
        if (onOpenDictionaryProbe != null) {
            item {
                SettingsRow(
                    label = stringResource(R.string.settings_dictionary_probe_label),
                    value = null,
                    onClick = onOpenDictionaryProbe,
                )
            }
        }

        item {
            CardSurface(modifier = Modifier.padding(top = ReelTheme.spacing.s)) {
                Text(
                    text = stringResource(R.string.settings_privacy_title),
                    style = ReelTheme.type.titleM,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.height(ReelTheme.spacing.s))
                Text(
                    text = stringResource(R.string.settings_privacy_body),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
            }
        }
    }

    if (showTimePicker && onReminderTimeChange != null) {
        ReminderTimePickerDialog(
            initialHour = reminderHour,
            initialMinute = reminderMinute,
            initialIs24Hour = reminderIs24Hour,
            onConfirm = { hour, minute, is24Hour ->
                onReminderTimeChange(hour, minute, is24Hour)
                showTimePicker = false
            },
            onDismiss = { showTimePicker = false },
        )
    }

    if (showWordPicker && onWordModeChange != null) {
        WordModePickerDialog(
            selected = wordMode,
            onSelect = { mode ->
                onWordModeChange(mode)
                showWordPicker = false
            },
            onDismiss = { showWordPicker = false },
        )
    }

    if (showThemePicker && onThemeModeChange != null) {
        ThemePickerDialog(
            selected = themeMode,
            onSelect = { mode ->
                onThemeModeChange(mode)
                showThemePicker = false
            },
            onDismiss = { showThemePicker = false },
        )
    }

    if (showSleepOpacityDialog && onBubbleSettingsChange != null) {
        SleepOpacityDialog(
            selected = bubbleSettings.sleepOpacity,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(sleepOpacity = value))
                showSleepOpacityDialog = false
            },
            onDismiss = { showSleepOpacityDialog = false },
        )
    }

    if (showAutoSleepDialog && onBubbleSettingsChange != null) {
        AutoSleepDialog(
            selected = bubbleSettings.autoSleepSeconds,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(autoSleepSeconds = value))
                showAutoSleepDialog = false
            },
            onDismiss = { showAutoSleepDialog = false },
        )
    }

    if (showRecordingOpacityDialog && onBubbleSettingsChange != null) {
        RecordingOpacityDialog(
            selected = bubbleSettings.recordingOpacity,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(recordingOpacity = value))
                showRecordingOpacityDialog = false
            },
            onDismiss = { showRecordingOpacityDialog = false },
        )
    }

    if (showFontSizeDialog && onBubbleSettingsChange != null) {
        FontSizeDialog(
            selected = bubbleSettings.watermarkFontSize,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(watermarkFontSize = value))
                showFontSizeDialog = false
            },
            onDismiss = { showFontSizeDialog = false },
        )
    }

    if (showBorderSizeDialog && onBubbleSettingsChange != null) {
        BorderSizeDialog(
            selected = bubbleSettings.bubbleBorderSize,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(bubbleBorderSize = value))
                showBorderSizeDialog = false
            },
            onDismiss = { showBorderSizeDialog = false },
        )
    }

    if (showWatermarkDialog && onBubbleSettingsChange != null) {
        WatermarkDialog(
            mode = bubbleSettings.watermarkMode,
            text = bubbleSettings.watermarkText,
            onSelect = { mode, text ->
                onBubbleSettingsChange(bubbleSettings.copy(watermarkMode = mode, watermarkText = text))
                showWatermarkDialog = false
            },
            onDismiss = { showWatermarkDialog = false },
        )
    }

    if (showLayoutModeDialog && onBubbleSettingsChange != null) {
        LayoutModeDialog(
            selected = bubbleSettings.watermarkLayoutMode,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(watermarkLayoutMode = value, watermarkLines = 1))
                showLayoutModeDialog = false
            },
            onDismiss = { showLayoutModeDialog = false },
        )
    }

    if (showLinesDialog && onBubbleSettingsChange != null) {
        LinesDialog(
            selected = bubbleSettings.watermarkLines,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(watermarkLines = value))
                showLinesDialog = false
            },
            onDismiss = { showLinesDialog = false },
        )
    }

    if (showTextAlignDialog && onBubbleSettingsChange != null) {
        TextAlignDialog(
            selected = bubbleSettings.watermarkTextAlign,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(watermarkTextAlign = value))
                showTextAlignDialog = false
            },
            onDismiss = { showTextAlignDialog = false },
        )
    }

    if (showImageSizeDialog && onBubbleSettingsChange != null) {
        ImageSizeDialog(
            selected = bubbleSettings.watermarkImageSize,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(watermarkImageSize = value))
                showImageSizeDialog = false
            },
            onDismiss = { showImageSizeDialog = false },
        )
    }

    if (showBubbleTapDialog && onBubbleSettingsChange != null) {
        BubbleTapDialog(
            selected = bubbleSettings.bubbleTap,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(bubbleTap = value))
                showBubbleTapDialog = false
            },
            onDismiss = { showBubbleTapDialog = false },
        )
    }

    if (showDefaultModeDialog && onBubbleSettingsChange != null) {
        DefaultModeDialog(
            selected = bubbleSettings.defaultMode,
            onSelect = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(defaultMode = value))
                showDefaultModeDialog = false
            },
            onDismiss = { showDefaultModeDialog = false },
        )
    }

    if (showMenuItemsDialog && onBubbleSettingsChange != null) {
        BubbleMenuItemsDialog(
            selected = bubbleSettings.menuModes,
            defaultMode = bubbleSettings.defaultMode,
            onSave = { value ->
                onBubbleSettingsChange(bubbleSettings.copy(menuModes = value))
                showMenuItemsDialog = false
            },
            onDismiss = { showMenuItemsDialog = false },
        )
    }
}

@Composable
private fun BubbleMenuItemsDialog(
    selected: String,
    defaultMode: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val defaultCaptureMode = CaptureMode.fromStorage(defaultMode)
    val groups = remember { groupCaptureModes(CaptureMode.entries) }
    var enabled by remember(selected) { mutableStateOf(parseMenuModes(selected).toSet()) }
    val sectionLabels = mapOf(
        MenuGroup.Words to R.string.settings_menu_words,
        MenuGroup.Record to R.string.settings_menu_record,
        MenuGroup.More to R.string.settings_menu_more,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.settings_bubble_menu_items_label),
                style = ReelTheme.type.titleM,
            )
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                MenuGroup.entries.forEach { group ->
                    Text(
                        text = stringResource(sectionLabels.getValue(group)),
                        style = ReelTheme.type.label,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(
                            top = ReelTheme.spacing.s,
                            bottom = ReelTheme.spacing.xs,
                        ),
                    )
                    groups[group].orEmpty().forEach { mode ->
                        val isDefault = mode == defaultCaptureMode
                        val checked = isDefault || mode in enabled
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isDefault) {
                                    enabled = if (mode in enabled) enabled - mode else enabled + mode
                                }
                                .padding(vertical = ReelTheme.spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                enabled = !isDefault,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = colors.accent,
                                    uncheckedColor = colors.textTertiary,
                                    disabledCheckedColor = colors.accent,
                                ),
                            )
                            Text(
                                text = menuModeLabel(mode),
                                style = ReelTheme.type.bodyL,
                                color = colors.textPrimary,
                                modifier = Modifier.padding(start = ReelTheme.spacing.s),
                            )
                            if (isDefault) {
                                Text(
                                    text = stringResource(R.string.settings_default_tag),
                                    style = ReelTheme.type.label,
                                    color = colors.accent,
                                    modifier = Modifier.padding(start = ReelTheme.spacing.s),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(encodeMenuModes(enabled + listOfNotNull(defaultCaptureMode))) },
            ) {
                Text(text = stringResource(R.string.settings_save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_close), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun menuModeLabel(mode: CaptureMode): String = when (mode) {
    CaptureMode.SmartCopy -> stringResource(R.string.settings_word_mode_smart_copy)
    CaptureMode.SmartOk -> stringResource(R.string.settings_word_mode_smart_ok)
    CaptureMode.GuidedLines -> stringResource(R.string.settings_word_mode_guided)
    CaptureMode.QuickWords -> stringResource(R.string.settings_word_mode_quick)
    CaptureMode.Video -> stringResource(R.string.settings_default_mode_video)
    CaptureMode.Audio -> stringResource(R.string.settings_default_mode_audio)
    CaptureMode.Dictionary -> stringResource(R.string.settings_menu_dictionary)
    CaptureMode.CaptureSettings -> stringResource(R.string.settings_menu_capture_settings)
}

@Composable
private fun WordModePickerDialog(
    selected: WordMode,
    onSelect: (WordMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.settings_word_mode_title),
                style = ReelTheme.type.titleM,
            )
        },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.settings_word_mode_summary),
                    style = ReelTheme.type.bodyM,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.height(ReelTheme.spacing.s))
                WordMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(mode) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = mode == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = colors.accent,
                                unselectedColor = colors.textTertiary,
                            ),
                        )
                        Text(
                            text = stringResource(mode.labelRes),
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_close),
                    style = ReelTheme.type.label,
                    color = colors.textSecondary,
                )
            }
        },
    )
}

@Composable
private fun ThemePickerDialog(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.settings_theme_title),
                style = ReelTheme.type.titleM,
            )
        },
        text = {
            Column {
                ThemeMode.entries.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(mode) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = mode == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(
                                selectedColor = colors.accent,
                                unselectedColor = colors.textTertiary,
                            ),
                        )
                        Text(
                            text = stringResource(mode.labelRes),
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_close),
                    style = ReelTheme.type.label,
                    color = colors.textSecondary,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    initialHour: Int,
    initialMinute: Int,
    initialIs24Hour: Boolean,
    onConfirm: (Int, Int, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var is24Hour by remember { mutableStateOf(initialIs24Hour) }
    var hour by remember { mutableIntStateOf(initialHour) }
    var minute by remember { mutableIntStateOf(initialMinute) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = {
            Text(
                text = stringResource(R.string.settings_reminder_time_title),
                style = ReelTheme.type.titleM,
            )
        },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(ReelTheme.spacing.s),
                ) {
                    TextButton(onClick = { is24Hour = false }) {
                        Text(
                            text = stringResource(R.string.settings_time_format_12),
                            style = ReelTheme.type.label,
                            color = if (!is24Hour) colors.accent else colors.textSecondary,
                        )
                    }
                    TextButton(onClick = { is24Hour = true }) {
                        Text(
                            text = stringResource(R.string.settings_time_format_24),
                            style = ReelTheme.type.label,
                            color = if (is24Hour) colors.accent else colors.textSecondary,
                        )
                    }
                }
                key(is24Hour) {
                    val picker = rememberTimePickerState(
                        initialHour = hour,
                        initialMinute = minute,
                        is24Hour = is24Hour,
                    )
                    LaunchedEffect(picker.hour, picker.minute) {
                        hour = picker.hour
                        minute = picker.minute
                    }
                    TimePicker(state = picker)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(hour, minute, is24Hour) }) {
                Text(
                    text = stringResource(R.string.settings_time_save),
                    style = ReelTheme.type.label,
                    color = colors.accent,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.settings_time_cancel),
                    style = ReelTheme.type.label,
                    color = colors.textSecondary,
                )
            }
        },
    )
}

private fun reminderTimeLabel(hour: Int, minute: Int, is24Hour: Boolean): String {
    val safeHour = hour.coerceIn(0, 23)
    val safeMinute = minute.coerceIn(0, 59)
    if (is24Hour) return String.format(Locale.US, "%02d:%02d", safeHour, safeMinute)
    val suffix = if (safeHour < 12) "AM" else "PM"
    val displayHour = when (val twelve = safeHour % 12) {
        0 -> 12
        else -> twelve
    }
    return String.format(Locale.US, "%d:%02d %s", displayHour, safeMinute, suffix)
}

@Composable
private fun SleepOpacityDialog(
    selected: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var currentPercent by remember { mutableFloatStateOf((selected * 100f).roundToInt().toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_sleep_opacity_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                Text(
                    text = "${currentPercent.roundToInt()}%",
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Slider(
                    value = currentPercent,
                    onValueChange = { currentPercent = it.roundToInt().toFloat() },
                    valueRange = 0f..30f,
                    steps = 29,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(currentPercent / 100f) }) {
                Text(text = stringResource(R.string.settings_time_save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_time_cancel), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun AutoSleepDialog(
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val options = listOf(0 to stringResource(R.string.settings_bubble_auto_sleep_off), 5 to "5s", 10 to "10s", 30 to "30s")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_auto_sleep_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                        )
                        Text(
                            text = label,
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_close), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun RecordingOpacityDialog(
    selected: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var currentPercent by remember { mutableFloatStateOf((selected * 100f).roundToInt().toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_recording_opacity_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                Text(
                    text = "${currentPercent.roundToInt()}%",
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Slider(
                    value = currentPercent,
                    onValueChange = { currentPercent = it.roundToInt().toFloat() },
                    valueRange = 0f..100f,
                    steps = 99,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(currentPercent / 100f) }) {
                Text(text = stringResource(R.string.settings_time_save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_time_cancel), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun FontSizeDialog(
    selected: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var currentSize by remember { mutableFloatStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_font_size_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                Text(
                    text = "${currentSize.roundToInt()}sp",
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Slider(
                    value = currentSize,
                    onValueChange = { currentSize = it.roundToInt().toFloat() },
                    valueRange = 8f..24f,
                    steps = 15,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(currentSize) }) {
                Text(text = stringResource(R.string.settings_time_save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_time_cancel), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun BorderSizeDialog(
    selected: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var currentSize by remember { mutableFloatStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_border_size_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                Text(
                    text = if (currentSize == 0f) "Off" else "${String.format(Locale.US, "%.1f", currentSize)}dp",
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Slider(
                    value = currentSize,
                    onValueChange = { currentSize = (it * 2).roundToInt() / 2f },
                    valueRange = 0f..5f,
                    steps = 9,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(currentSize) }) {
                Text(text = stringResource(R.string.settings_time_save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_time_cancel), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun ImageSizeDialog(
    selected: Float,
    onSelect: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var currentSize by remember { mutableFloatStateOf(selected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_image_size_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                Text(
                    text = "${currentSize.roundToInt()}dp",
                    style = ReelTheme.type.bodyL,
                    color = colors.textPrimary,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
                Slider(
                    value = currentSize,
                    onValueChange = { currentSize = it.roundToInt().toFloat() },
                    valueRange = 24f..96f,
                    steps = 35,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(currentSize) }) {
                Text(text = stringResource(R.string.settings_time_save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_time_cancel), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun WatermarkDialog(
    mode: String,
    text: String,
    onSelect: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    var currentText by remember { mutableStateOf(text) }
    var currentMode by remember { mutableStateOf(mode) }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_watermark_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentMode = "icon" }
                        .padding(vertical = ReelTheme.spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentMode == "icon",
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                    )
                    Text(
                        text = stringResource(R.string.settings_bubble_watermark_icon),
                        style = ReelTheme.type.bodyL,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(start = ReelTheme.spacing.s),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentMode = "text" }
                        .padding(vertical = ReelTheme.spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentMode == "text",
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                    )
                    Text(
                        text = "Custom text",
                        style = ReelTheme.type.bodyL,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(start = ReelTheme.spacing.s),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { currentMode = "image" }
                        .padding(vertical = ReelTheme.spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = currentMode == "image",
                        onClick = null,
                        colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                    )
                    Text(
                        text = "Custom image",
                        style = ReelTheme.type.bodyL,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(start = ReelTheme.spacing.s),
                    )
                }
                if (currentMode == "text") {
                    OutlinedTextField(
                        value = currentText,
                        onValueChange = { if (it.length <= 100) currentText = it },
                        label = { Text("Watermark text") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        maxLines = 1,
                    )
                    Text(
                        text = "${currentText.length}/100",
                        style = ReelTheme.type.label,
                        color = colors.textSecondary,
                        modifier = Modifier.align(Alignment.End).padding(top = 4.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSelect(currentMode, if (currentMode == "icon") "" else currentText) }) {
                Text(text = stringResource(R.string.settings_time_save), color = colors.accent)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_time_cancel), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun BubbleTapDialog(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val options = listOf("menu" to stringResource(R.string.settings_bubble_tap_menu), "default" to stringResource(R.string.settings_bubble_tap_default))
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_tap_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                        )
                        Text(
                            text = label,
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_close), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun DefaultModeDialog(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val options = listOf(
        "smart_copy" to stringResource(R.string.settings_word_mode_smart_copy),
        "smart_ok" to stringResource(R.string.settings_word_mode_smart_ok),
        "guided_lines" to stringResource(R.string.settings_word_mode_guided),
        "quick_words" to stringResource(R.string.settings_word_mode_quick),
        "video" to stringResource(R.string.settings_default_mode_video),
        "audio" to stringResource(R.string.settings_default_mode_audio)
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_default_mode_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                        )
                        Text(
                            text = label,
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_close), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun LayoutModeDialog(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val options = listOf(
        "stacked" to stringResource(R.string.settings_bubble_watermark_stacked),
        "linear" to stringResource(R.string.settings_bubble_watermark_linear),
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_layout_mode_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                        )
                        Text(
                            text = label,
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_close), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun LinesDialog(
    selected: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val options = listOf(1, 2, 3, 4, 5)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_lines_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                options.forEach { value ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                        )
                        Text(
                            text = "$value ${if (value == 1) "line" else "lines"}",
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_close), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun TextAlignDialog(
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ReelTheme.colors
    val options = listOf("left" to stringResource(R.string.settings_bubble_text_align_left), "center" to stringResource(R.string.settings_bubble_text_align_center), "right" to stringResource(R.string.settings_bubble_text_align_right))
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.elevated,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textSecondary,
        title = { Text(text = stringResource(R.string.settings_bubble_text_align_label), style = ReelTheme.type.titleM) },
        text = {
            Column {
                options.forEach { (value, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(value) }
                            .padding(vertical = ReelTheme.spacing.s),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = value == selected,
                            onClick = null,
                            colors = RadioButtonDefaults.colors(selectedColor = colors.accent),
                        )
                        Text(
                            text = label,
                            style = ReelTheme.type.bodyL,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(start = ReelTheme.spacing.s),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_close), color = colors.textSecondary)
            }
        },
    )
}

@Composable
private fun SettingsSectionHeader(text: String) {
    ReelSectionLabel(
        text = text,
        modifier = Modifier.padding(top = ReelTheme.spacing.xl),
    )
}

@Composable
private fun SettingsRow(
    label: String,
    value: String?,
    onClick: (() -> Unit)? = null,
) {
    ReelListRow(
        label = label,
        value = value,
        showChevron = onClick != null,
        onClick = onClick,
    )
}
