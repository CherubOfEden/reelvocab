

            }
        }

        if (inputs.hasWordOfTheDay) cards += HomeCard.WordOfTheDay
        if (inputs.hasCinemaContent) cards += HomeCard.CinemaCard
        if (inputs.recentCapturesCount > 0) cards += HomeCard.RecentCaptures(inputs.recentCapturesCount)

        if (reminderPromptEligible(inputs)) cards += HomeCard.ReminderPrompt
        if (BACKUP_AVAILABLE && backupNudgeEligible(inputs)) cards += HomeCard.BackupNudge
        inputs.announcementText?.let { cards += HomeCard.Announcement(it) }

        if (GAMES_AVAILABLE) cards += HomeCard.GamesMenu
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
