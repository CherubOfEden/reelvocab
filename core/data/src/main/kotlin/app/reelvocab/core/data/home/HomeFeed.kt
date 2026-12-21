package app.reelvocab.core.data.home

const val BACKUP_AVAILABLE = false

sealed class HomeCard {
    object OfflineChip : HomeCard()
    data class Greeting(val streak: Int, val reviewedToday: Boolean) : HomeCard()
    object Onboarding : HomeCard()
    object RestoreCard : HomeCard()
    data class StreakAtRisk(val streak: Int) : HomeCard()
    data class DueWords(val dueCount: Int, val next24Hours: Int) : HomeCard()
    data class DailyGoal(val reviewedToday: Int, val goal: Int) : HomeCard()
    data class AllCaughtUp(val nextDueAtMs: Long?, val newToday: Int) : HomeCard()
    object WordOfTheDay : HomeCard()
    object CinemaCard : HomeCard()
    data class RecentCaptures(val count: Int) : HomeCard()
    object ReminderPrompt : HomeCard()
    object BackupNudge : HomeCard()
    data class Announcement(val text: String) : HomeCard()
    object GamesMenu : HomeCard()
}

data class HomeFeedInputs(
    val isOnline: Boolean,
    val deckWordCount: Int,
    val dueCount: Int,
    val dueNext24HoursCount: Int,
    val newToday: Int,
    val streak: Int,
    val reviewedToday: Int,
    val currentHourLocal: Int,
    val recentCapturesCount: Int,
    val remindersEnabled: Boolean,
    val reminderPromptDismissed: Boolean,
    val reminderPromptDismissedForGood: Boolean,
    val hasOpenedOnMultipleStudyDays: Boolean,
    val backupNudgeDismissed: Boolean,
    val lastBackupAtMs: Long?,
    val hasWordOfTheDay: Boolean,
    val hasCinemaContent: Boolean,
    val nextDueAtMs: Long?,
    val announcementText: String?,
    val goal: Int,
    val nowMs: Long,
)
