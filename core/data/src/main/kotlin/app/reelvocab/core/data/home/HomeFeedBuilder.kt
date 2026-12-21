package app.reelvocab.core.data.home

object HomeFeedBuilder {

    private const val BACKUP_NUDGE_INTERVAL_MS = 14L * 24L * 60L * 60L * 1000L
    private const val BACKUP_NUDGE_MIN_DECK = 30

    fun buildHomeFeed(inputs: HomeFeedInputs): List<HomeCard> {
        val cards = mutableListOf<HomeCard>()

        if (!inputs.isOnline) {
            cards += HomeCard.OfflineChip
        }

        if (inputs.deckWordCount == 0) {
            cards += HomeCard.Greeting(streak = 0, reviewedToday = false)
            cards += HomeCard.Onboarding
            if (inputs.hasWordOfTheDay) cards += HomeCard.WordOfTheDay
            if (inputs.hasCinemaContent) cards += HomeCard.CinemaCard
            if (BACKUP_AVAILABLE) cards += HomeCard.RestoreCard
            inputs.announcementText?.let { cards += HomeCard.Announcement(it) }
            if (reminderPromptEligible(inputs)) cards += HomeCard.ReminderPrompt
            cards += HomeCard.GamesMenu
            return cards
        }

        cards += HomeCard.Greeting(streak = inputs.streak, reviewedToday = inputs.reviewedToday > 0)

        val streakAtRisk = inputs.streak >= 3 &&
            inputs.reviewedToday <= 0 &&
            inputs.currentHourLocal >= 18
        if (streakAtRisk) {
            cards += HomeCard.StreakAtRisk(inputs.streak)
        }

        if (inputs.dueCount > 0) {
            cards += HomeCard.DueWords(inputs.dueCount, inputs.dueNext24HoursCount)
            cards += HomeCard.DailyGoal(inputs.reviewedToday, inputs.goal)
        } else {
            cards += HomeCard.AllCaughtUp(inputs.nextDueAtMs, inputs.newToday)
            if (inputs.reviewedToday > 0) {
                cards += HomeCard.DailyGoal(inputs.reviewedToday, inputs.goal)
            }
        }

        if (inputs.hasWordOfTheDay) cards += HomeCard.WordOfTheDay
        if (inputs.hasCinemaContent) cards += HomeCard.CinemaCard
        if (inputs.recentCapturesCount > 0) cards += HomeCard.RecentCaptures(inputs.recentCapturesCount)

        if (reminderPromptEligible(inputs)) cards += HomeCard.ReminderPrompt
        if (BACKUP_AVAILABLE && backupNudgeEligible(inputs)) cards += HomeCard.BackupNudge
        inputs.announcementText?.let { cards += HomeCard.Announcement(it) }

        cards += HomeCard.GamesMenu
        return cards
    }

    private fun reminderPromptEligible(inputs: HomeFeedInputs): Boolean =
        !inputs.remindersEnabled &&
            !inputs.reminderPromptDismissed &&
            !inputs.reminderPromptDismissedForGood &&
            (inputs.deckWordCount >= 1 || inputs.hasOpenedOnMultipleStudyDays)

    private fun backupNudgeEligible(inputs: HomeFeedInputs): Boolean {
        if (inputs.deckWordCount < BACKUP_NUDGE_MIN_DECK) return false
        if (inputs.backupNudgeDismissed) return false
        val last = inputs.lastBackupAtMs ?: return true
        return (inputs.nowMs - last) > BACKUP_NUDGE_INTERVAL_MS
    }
}
