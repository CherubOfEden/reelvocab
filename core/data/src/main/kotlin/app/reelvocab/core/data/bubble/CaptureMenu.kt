package app.reelvocab.core.data.bubble

enum class CaptureMode(val storage: String) {
    SmartCopy("smart_copy"),
    SmartOk("smart_ok"),
    GuidedLines("guided_lines"),
    QuickWords("quick_words"),
    Video("video"),
    Audio("audio"),
    Dictionary("dictionary"),
    CaptureSettings("capture_settings"),
    ;

    companion object {
        fun fromStorage(value: String?): CaptureMode? =
            entries.firstOrNull { it.storage == value }
    }
}

enum class MenuGroup {
    Words,
    Record,
    More,
}

const val DEFAULT_MENU_MODES =
    "smart_copy,smart_ok,guided_lines,quick_words,video,audio,dictionary,capture_settings"

fun parseMenuModes(value: String): List<CaptureMode> =
    value.split(',')
        .mapNotNull { CaptureMode.fromStorage(it.trim()) }
        .distinct()

fun encodeMenuModes(modes: Collection<CaptureMode>): String {
    val enabled = modes.toSet()
    return CaptureMode.entries.filter { it in enabled }.joinToString(",") { it.storage }
}

enum class BubbleTap(val storage: String) {
    OpenMenu("menu"),
    StartDefaultMode("default"),
    ;

    companion object {
        fun fromStorage(value: String?): BubbleTap =
            entries.firstOrNull { it.storage == value } ?: OpenMenu
    }
}

sealed interface TapAction {
    data object OpenMenu : TapAction
    data class LaunchMode(val mode: CaptureMode) : TapAction
    data object DoNothing : TapAction
}

fun groupCaptureModes(modes: List<CaptureMode>): Map<MenuGroup, List<CaptureMode>> {
    val groups = linkedMapOf(
        MenuGroup.Words to mutableListOf(
            CaptureMode.SmartCopy,
            CaptureMode.SmartOk,
            CaptureMode.GuidedLines,
            CaptureMode.QuickWords,
        ),
        MenuGroup.Record to mutableListOf(
            CaptureMode.Video,
            CaptureMode.Audio,
        ),
        MenuGroup.More to mutableListOf(
            CaptureMode.Dictionary,
            CaptureMode.CaptureSettings,
        ),
    )
    return groups.mapValues { (_, groupModes) -> groupModes.filter { it in modes } }
}

fun resolveTapAction(
    bubbleTapSetting: BubbleTap,
    defaultMode: CaptureMode,
    bubbleState: BubbleState,
): TapAction = when {
    bubbleState == BubbleState.Sleeping -> TapAction.DoNothing
    bubbleState == BubbleState.Recording -> TapAction.OpenMenu
    bubbleState == BubbleState.Awake && bubbleTapSetting == BubbleTap.StartDefaultMode ->
        TapAction.LaunchMode(defaultMode)
    else -> TapAction.OpenMenu
}
