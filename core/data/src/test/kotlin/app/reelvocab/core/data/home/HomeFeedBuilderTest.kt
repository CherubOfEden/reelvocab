package app.reelvocab.core.data.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeFeedBuilderTest {

    private fun inputs(
        isOnline: Boolean = true,
        deckWordCount: Int = 5,
        dueCount: Int = 3,
        dueNext24HoursCount: Int = 2,
        newToday: Int = 0,
        streak: Int = 1,
        reviewedToday: Int = 1,
        currentHourLocal: Int = 10,
        recentCapturesCount: Int = 0,
        remindersEnabled: Boolean = true,
        reminderPromptDismissed: Boolean = false,
        reminderPromptDismissedForGood: Boolean = false,
        hasOpenedOnMultipleStudyDays: Boolean = false,
        backupNudgeDismissed: Boolean = false,
        lastBackupAtMs: Long? = null,
        hasWordOfTheDay: Boolean = false,
        hasCinemaContent: Boolean = false,
        nextDueAtMs: Long? = null,
        announcementText: String? = null,
        goal: Int = 10,
        nowMs: Long = 0L,
    ) = HomeFeedInputs(
        isOnline = isOnline,
        deckWordCount = deckWordCount,
        dueCount = dueCount,
        dueNext24HoursCount = dueNext24HoursCount,
        newToday = newToday,
        streak = streak,
        reviewedToday = reviewedToday,
        currentHourLocal = currentHourLocal,
        recentCapturesCount = recentCapturesCount,
        remindersEnabled = remindersEnabled,
        reminderPromptDismissed = reminderPromptDismissed,
        reminderPromptDismissedForGood = reminderPromptDismissedForGood,
        hasOpenedOnMultipleStudyDays = hasOpenedOnMultipleStudyDays,
        backupNudgeDismissed = backupNudgeDismissed,
        lastBackupAtMs = lastBackupAtMs,
        hasWordOfTheDay = hasWordOfTheDay,
        hasCinemaContent = hasCinemaContent,
        nextDueAtMs = nextDueAtMs,
        announcementText = announcementText,
        goal = goal,
        nowMs = nowMs,
    )

    private fun build(i: HomeFeedInputs) = HomeFeedBuilder.buildHomeFeed(i)

    @Test
    fun offlineChip_first_whenNotOnline() {
        val cards = build(inputs(isOnline = false))
        assertEquals(HomeCard.OfflineChip, cards.first())
    }

    @Test
    fun emptyDeck_withWordAndCinema_hasExpectedCards() {
        val cards = build(inputs(deckWordCount = 0, hasWordOfTheDay = true, hasCinemaContent = true))
        assertTrue(cards.contains(HomeCard.Onboarding))
        assertTrue(cards.contains(HomeCard.WordOfTheDay))
        assertTrue(cards.contains(HomeCard.CinemaCard))
        assertFalse(cards.contains(HomeCard.RestoreCard))
        assertFalse(cards.contains(HomeCard.GamesMenu))
        assertFalse(cards.any { it is HomeCard.DueWords })
        assertFalse(cards.any { it is HomeCard.DailyGoal })
        assertFalse(cards.any { it is HomeCard.AllCaughtUp })
    }

    @Test
    fun emptyDeck_withoutWordOrCinema_hasNoThoseCards() {
        val cards = build(inputs(deckWordCount = 0, hasWordOfTheDay = false, hasCinemaContent = false))
        assertFalse(cards.contains(HomeCard.WordOfTheDay))
        assertFalse(cards.contains(HomeCard.CinemaCard))
    }

    @Test
    fun wordsExist_duePositive_hour10_streak2_hasDueAndGoalNoRisk() {
        val cards = build(inputs(deckWordCount = 5, dueCount = 3, currentHourLocal = 10, streak = 2, reviewedToday = 1))
        assertTrue(cards.contains(HomeCard.DueWords(3, 2)))
        assertTrue(cards.contains(HomeCard.DailyGoal(1, 4)))
        assertFalse(cards.any { it is HomeCard.StreakAtRisk })
    }

    @Test
    fun streakAtRisk_appearsBeforeDueWords() {
        val cards = build(inputs(deckWordCount = 5, dueCount = 3, streak = 3, reviewedToday = 0, currentHourLocal = 19))
        val riskIdx = cards.indexOfFirst { it is HomeCard.StreakAtRisk }
        val dueIdx = cards.indexOfFirst { it is HomeCard.DueWords }
        assertTrue(riskIdx >= 0)
        assertTrue(dueIdx >= 0)
        assertTrue(riskIdx < dueIdx)
    }

    @Test
    fun streakAtRisk_notTriggered_atHour17() {
        val cards = build(inputs(deckWordCount = 5, streak = 3, reviewedToday = 0, currentHourLocal = 17))
        assertFalse(cards.any { it is HomeCard.StreakAtRisk })
    }

    @Test
    fun streakAtRisk_notTriggered_whenStreak2() {
        val cards = build(inputs(deckWordCount = 5, streak = 2, reviewedToday = 0, currentHourLocal = 19))
        assertFalse(cards.any { it is HomeCard.StreakAtRisk })
    }

    @Test
    fun streakAtRisk_notTriggered_whenReviewedToday() {
        val cards = build(inputs(deckWordCount = 5, streak = 5, reviewedToday = 1, currentHourLocal = 19))
        assertFalse(cards.any { it is HomeCard.StreakAtRisk })
    }

    @Test
    fun dueZero_reviewedZero_hasAllCaughtUp_noDailyGoal() {
        val cards = build(inputs(deckWordCount = 5, dueCount = 0, reviewedToday = 0))
        assertTrue(cards.any { it is HomeCard.AllCaughtUp })
        assertFalse(cards.any { it is HomeCard.DailyGoal })
    }

    @Test
    fun dueZero_withNewTodayAndNextDue_passesBothIntoAllCaughtUp() {
        val nextDue = 1_800_000_000_000L
        val cards = build(
            inputs(
                deckWordCount = 5,
                dueCount = 0,
                newToday = 2,
                nextDueAtMs = nextDue,
            ),
        )
        assertTrue(cards.contains(HomeCard.AllCaughtUp(nextDueAtMs = nextDue, newToday = 2)))
    }

    @Test
    fun dueZero_reviewedFive_hasAllCaughtUpAndDailyGoal() {
        val cards = build(inputs(deckWordCount = 5, dueCount = 0, reviewedToday = 5))
        assertTrue(cards.any { it is HomeCard.AllCaughtUp })
        assertTrue(cards.contains(HomeCard.DailyGoal(5, 5)))
    }

    @Test
    fun effectiveDailyGoal_capsAtRemainingWork() {
        assertEquals(4, effectiveDailyGoal(dailyGoal = 10, reviewedToday = 1, dueNow = 3))
    }

    @Test
    fun effectiveDailyGoal_keepsDailyGoalWhenWorkIsHigher() {
        assertEquals(10, effectiveDailyGoal(dailyGoal = 10, reviewedToday = 8, dueNow = 5))
    }

    @Test
    fun effectiveDailyGoal_isNeverZero() {
        assertEquals(1, effectiveDailyGoal(dailyGoal = 10, reviewedToday = 0, dueNow = 0))
    }

    @Test
    fun dailyGoal_duePositive_reviewedZero_usesDueCountAsGoal() {
        val cards = build(inputs(deckWordCount = 5, dueCount = 3, reviewedToday = 0))
        assertTrue(cards.contains(HomeCard.DailyGoal(0, 3)))
    }

    @Test
    fun dailyGoal_reviewedAboveDailyGoal_keepsDailyGoal() {
        val cards = build(inputs(deckWordCount = 5, dueCount = 0, reviewedToday = 12, goal = 10))
        assertTrue(cards.contains(HomeCard.DailyGoal(12, 10)))
    }

    @Test
    fun recentCaptures_presentWhenPositive_absentWhenZero() {
        assertTrue(build(inputs(recentCapturesCount = 2)).contains(HomeCard.RecentCaptures(2)))
        assertFalse(build(inputs(recentCapturesCount = 0)).any { it is HomeCard.RecentCaptures })
    }

    @Test
    fun backupNudge_absentAtDeck29() {
        assertFalse(build(inputs(deckWordCount = 29, lastBackupAtMs = null)).any { it is HomeCard.BackupNudge })
    }

    @Test
    fun backupNudge_hiddenAtDeck30_neverBackedUp() {
        assertFalse(build(inputs(deckWordCount = 30, lastBackupAtMs = null)).any { it is HomeCard.BackupNudge })
    }

    @Test
    fun backupNudge_hiddenAtDeck30_lastBackup20DaysAgo() {
        val now = 100L * 24L * 60L * 60L * 1000L
        val last = now - 20L * 24L * 60L * 60L * 1000L
        assertFalse(build(inputs(deckWordCount = 30, lastBackupAtMs = last, nowMs = now)).any { it is HomeCard.BackupNudge })
    }

    @Test
    fun backupNudge_absentAtDeck30_lastBackup5DaysAgo() {
        val now = 100L * 24L * 60L * 60L * 1000L
        val last = now - 5L * 24L * 60L * 60L * 1000L
        assertFalse(build(inputs(deckWordCount = 30, lastBackupAtMs = last, nowMs = now)).any { it is HomeCard.BackupNudge })
    }

    @Test
    fun backupNudge_absentWhenDismissed() {
        assertFalse(build(inputs(deckWordCount = 30, backupNudgeDismissed = true, lastBackupAtMs = null)).any { it is HomeCard.BackupNudge })
    }

    @Test
    fun reminderPrompt_presentWhenRemindersOffAndDeckPositive() {
        val cards = build(inputs(deckWordCount = 5, remindersEnabled = false))
        assertTrue(cards.contains(HomeCard.ReminderPrompt))
    }

    @Test
    fun reminderPrompt_absentWhenDismissed() {
        val cards = build(inputs(deckWordCount = 5, remindersEnabled = false, reminderPromptDismissed = true))
        assertFalse(cards.contains(HomeCard.ReminderPrompt))
    }

    @Test
    fun reminderPrompt_absentWhenDismissedForGood() {
        val cards = build(inputs(deckWordCount = 5, remindersEnabled = false, reminderPromptDismissedForGood = true))
        assertFalse(cards.contains(HomeCard.ReminderPrompt))
    }

    @Test
    fun reminderPrompt_presentForReturningUser_emptyDeck_remindersOff() {
        val cards = build(
            inputs(
                deckWordCount = 0,
                hasOpenedOnMultipleStudyDays = true,
                remindersEnabled = false,
            ),
        )
        assertTrue(cards.contains(HomeCard.ReminderPrompt))
    }

    @Test
    fun announcement_presentOnlyWhenTextProvided() {
        assertTrue(build(inputs(announcementText = "Hello")).contains(HomeCard.Announcement("Hello")))
        assertFalse(build(inputs(announcementText = null)).any { it is HomeCard.Announcement })
    }

    @Test
    fun gamesMenu_hiddenWhenFlagFalse() {
        val words = build(inputs(deckWordCount = 5, dueCount = 3, announcementText = "Hi"))
        assertFalse(words.contains(HomeCard.GamesMenu))
        val empty = build(inputs(deckWordCount = 0))
        assertFalse(empty.contains(HomeCard.GamesMenu))
    }
}
