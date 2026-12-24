package app.reelvocab.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.reelvocab.R
import app.reelvocab.core.data.shell.MenuItemId

private data class MenuInfoContent(
    val title: String,
    val sections: List<InfoSection>,
)

@Composable
fun MenuInfoPage(
    menuId: MenuItemId,
    onBack: () -> Unit,
    onStartGuide: (() -> Unit)? = null,
    onResetGuideState: (() -> Unit)? = null,
) {
    val content = menuInfoContent(menuId)
    val startGuideLabel = stringResource(R.string.guide_start)
    val showStartGuide = menuId == MenuItemId.Guide && onStartGuide != null
    val showDebugReset = menuId == MenuItemId.Guide && onResetGuideState != null
    InfoPage(
        title = content.title,
        sections = content.sections,
        onBack = onBack,
        actionLabel = if (showStartGuide) startGuideLabel else null,
        onAction = if (showStartGuide) onStartGuide else null,
        debugActionLabel = if (showDebugReset) {
            stringResource(R.string.guide_debug_reset_state)
        } else {
            null
        },
        onDebugAction = if (showDebugReset) onResetGuideState else null,
    )
}

@Composable
private fun menuInfoContent(menuId: MenuItemId): MenuInfoContent {
    val title = stringResource(menuId.labelRes())
    val sections = when (menuId) {
        MenuItemId.Overview -> listOf(
            InfoSection(
                heading = stringResource(R.string.info_overview_what_title),
                body = stringResource(R.string.info_overview_what_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_overview_day_title),
                body = stringResource(R.string.info_overview_day_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_overview_capture_title),
                body = stringResource(R.string.info_overview_capture_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_overview_saved_title),
                body = stringResource(R.string.info_overview_saved_body),
            ),
        )
        MenuItemId.Privacy -> listOf(
            InfoSection(
                heading = stringResource(R.string.info_privacy_local_title),
                body = stringResource(R.string.info_privacy_local_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_privacy_ai_title),
                body = stringResource(R.string.info_privacy_ai_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_privacy_lookup_title),
                body = stringResource(R.string.info_privacy_lookup_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_privacy_audio_title),
                body = stringResource(R.string.info_privacy_audio_body),
            ),
        )
        MenuItemId.CaptureMethods -> listOf(
            InfoSection(
                heading = stringResource(R.string.info_capture_lookup_title),
                body = stringResource(R.string.info_capture_lookup_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_capture_phrase_title),
                body = stringResource(R.string.info_capture_phrase_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_capture_lines_title),
                body = stringResource(R.string.info_capture_lines_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_capture_words_title),
                body = stringResource(R.string.info_capture_words_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_capture_video_title),
                body = stringResource(R.string.info_capture_video_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_capture_audio_title),
                body = stringResource(R.string.info_capture_audio_body),
            ),
        )
        MenuItemId.Guide -> listOf(
            InfoSection(
                heading = stringResource(R.string.info_guide_getting_started_title),
                body = stringResource(R.string.info_guide_getting_started_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_guide_controls_title),
                body = stringResource(R.string.info_guide_controls_body),
            ),
        )
        MenuItemId.Help -> listOf(
            InfoSection(
                heading = stringResource(R.string.info_help_capture_title),
                body = stringResource(R.string.info_help_capture_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_help_reviews_title),
                body = stringResource(R.string.info_help_reviews_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_help_problems_title),
                body = stringResource(R.string.info_help_problems_body),
            ),
            InfoSection(
                heading = stringResource(R.string.info_help_data_title),
                body = stringResource(R.string.info_help_data_body),
            ),
        )
        MenuItemId.Transcription -> listOf(
            InfoSection(body = stringResource(R.string.info_transcription_coming_soon)),
        )
        MenuItemId.SmartListener -> listOf(
            InfoSection(body = stringResource(R.string.info_smart_listener_coming_soon)),
        )
        MenuItemId.Movies -> listOf(
            InfoSection(body = stringResource(R.string.info_movies_coming_soon)),
        )
        MenuItemId.Games -> listOf(
            InfoSection(body = stringResource(R.string.info_games_coming_soon)),
        )
        MenuItemId.BackupAndStorage -> listOf(
            InfoSection(body = stringResource(R.string.info_backup_storage_coming_soon)),
        )
        MenuItemId.PlanAndAiUsage -> listOf(
            InfoSection(body = stringResource(R.string.info_plan_ai_usage_coming_soon)),
        )
        MenuItemId.Notes -> emptyList()
        MenuItemId.Reminders -> emptyList()
        MenuItemId.Settings -> emptyList()
    }
    return MenuInfoContent(title = title, sections = sections)
}
