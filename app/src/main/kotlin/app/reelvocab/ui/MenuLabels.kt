package app.reelvocab.ui

import androidx.annotation.StringRes
import app.reelvocab.R
import app.reelvocab.core.data.shell.MenuItemId

@StringRes
internal fun MenuItemId.labelRes(): Int = when (this) {
    MenuItemId.Overview -> R.string.menu_overview
    MenuItemId.Privacy -> R.string.menu_privacy
    MenuItemId.Guide -> R.string.menu_guide
    MenuItemId.CaptureMethods -> R.string.menu_capture_methods
    MenuItemId.Transcription -> R.string.menu_transcription
    MenuItemId.SmartListener -> R.string.menu_smart_listener
    MenuItemId.Movies -> R.string.menu_movies
    MenuItemId.Games -> R.string.menu_games
    MenuItemId.Notes -> R.string.menu_notes
    MenuItemId.Reminders -> R.string.menu_reminders
    MenuItemId.BackupAndStorage -> R.string.menu_backup_storage
    MenuItemId.PlanAndAiUsage -> R.string.menu_plan_ai_usage
    MenuItemId.Settings -> R.string.menu_settings
    MenuItemId.Help -> R.string.menu_help
}
