package app.reelvocab.feature.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import app.reelvocab.core.data.home.HomeCard
import app.reelvocab.core.data.stats.StudyStats
import app.reelvocab.core.designsystem.component.DictionaryDetailLabels
import app.reelvocab.core.designsystem.component.DictionaryDetailModel
import app.reelvocab.core.designsystem.component.DictionaryDetailSheet
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.feature.today.home.CinemaCard
import app.reelvocab.feature.today.home.CinemaCardUi
import app.reelvocab.feature.today.home.DailyGoalCard
import app.reelvocab.feature.today.home.DueNowCard
import app.reelvocab.feature.today.home.HomeHeader
import app.reelvocab.feature.today.home.OfflineChipCard
import app.reelvocab.feature.today.home.OnboardingCard
import app.reelvocab.feature.today.home.PreviewRow
import app.reelvocab.feature.today.home.RecentWordsSection
import app.reelvocab.feature.today.home.ReminderPromptCard
import app.reelvocab.feature.today.home.WordOfTheDayCard
import app.reelvocab.feature.today.home.WordOfDayUi
import kotlinx.serialization.Serializable

@Serializable
data object TodayRoute

@Immutable
data class TodayUiState(
    val streakDays: Int = 0,
    val dueCount: Int = 0,
    val dueRows: List<PreviewRow> = emptyList(),
    val dueMoreCount: Int = 0,
    val recentRows: List<PreviewRow> = emptyList(),
    val cardCount: Int = 0,
    val loading: Boolean = true,
    val stats: StudyStats? = null,
    val homeCards: List<HomeCard> = emptyList(),
    val wordOfTheDay: WordOfDayUi? = null,
    val cinemaCard: CinemaCardUi? = null,
    val cinemaCyclesAvailable: Boolean = true,
    val dateLabel: String = "",
    val goal: Int = 10,
    val goalCelebrationToken: Int = 0,
    val goalCelebrationVisible: Boolean = false,
    val wordDetail: DictionaryDetailModel? = null,
    val wordDetailLoading: Boolean = false,
    val wordDetailMissingWord: String? = null,
)

@Composable
fun TodayScreen(
    state: TodayUiState,
    pipActive: Boolean,
    onTogglePip: () -> Unit,
    onOpenAlarm: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDeck: () -> Unit,
    onStartReview: () -> Unit,
    onOpenMenu: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    remindersEnabled: Boolean = false,
    onEnableReminders: () -> Unit = {},
    onDismissReminderPrompt: () -> Unit = {},
    unreadCount: Int = 0,
    onExploreWord: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val viewModel: TodayViewModel = hiltViewModel()
    val visibleCards = if (remindersEnabled) {
        state.homeCards.filterNot { it == HomeCard.ReminderPrompt }
    } else {
        state.homeCards
    }
    LaunchedEffect(state.wordDetailMissingWord) {
        state.wordDetailMissingWord?.let { word ->
            onExploreWord(word)
            viewModel.consumeWordDetailMissing()
        }
    }
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            HomeHeader(
                deckWordCount = state.cardCount,
                streak = state.stats?.streak ?: 0,
                dateLabel = state.dateLabel,
                pipActive = pipActive,
                unreadCount = unreadCount,
                onOpenMenu = onOpenMenu,
                onTogglePip = onTogglePip,
                onOpenAlarm = onOpenAlarm,
                onOpenNotifications = onOpenNotifications,
            )
            val showOfflineChip = visibleCards.any { it == HomeCard.OfflineChip }
            val showReminderPrompt = visibleCards.any { it == HomeCard.ReminderPrompt }
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(
                    start = ReelTheme.spacing.l,
                    top = ReelTheme.spacing.m,
                    end = ReelTheme.spacing.l,
                    bottom = ReelTheme.spacing.screenBottom,
                ),
                verticalArrangement = Arrangement.spacedBy(ReelTheme.spacing.l),
            ) {
                if (showOfflineChip) {
                    item(key = "offline") { OfflineChipCard() }
                }
                if (state.cardCount == 0) {
                    item(key = "onboarding") { OnboardingCard() }
                } else {
                    item(key = "due-now") {
                        DueNowCard(
                            dueCount = state.dueCount,
                            rows = state.dueRows,
                            moreCount = state.dueMoreCount,
                            nextDueAtMs = state.stats?.nextDueAtMs,
                            newToday = state.stats?.newToday ?: 0,
                            onStartReview = onStartReview,
                            onRowClick = { row ->
                                viewModel.openWordDetail(row.word, row.fullMeaning)
                            },
                        )
                    }
                }
                if (state.cardCount > 0) {
                    state.stats?.let { stats ->
                        item(key = "daily-goal") {
                            DailyGoalCard(
                                reviewedToday = stats.reviewedToday,
                                goal = state.goal,
                                celebrationToken = if (state.goalCelebrationVisible) {
                                    state.goalCelebrationToken
                                } else {
                                    0
                                },
                                onCelebrationFinished = viewModel::clearGoalCelebration,
                            )
                        }
                    }
                }
                if (state.recentRows.isNotEmpty()) {
                    item(key = "recent-words") {
                        RecentWordsSection(
                            rows = state.recentRows,
                            onAllWords = onOpenDeck,
                            onRowClick = { row ->
                                viewModel.openWordDetail(row.word, row.fullMeaning)
                            },
                        )
                    }
                }
                state.wordOfTheDay?.let { w ->
                    item(key = "word-of-the-day") {
                        WordOfTheDayCard(
                            word = w.word,
                            level = w.level,
                            ipa = w.ipa,
                            shortDefinition = w.definition,
                            isSaved = w.isSaved,
                            onSave = viewModel::saveWordOfDay,
                            onExplore = viewModel::openWordOfDayDetail,
                            example = w.example,
                        )
                    }
                }
                state.cinemaCard?.let { c ->
                    item(key = "cinema") {
                        CinemaCard(
                            kind = c.kind,
                            title = c.title,
                            subtitle = c.subtitle,
                            body = c.body,
                            listeningPill = c.listeningPill,
                            onAnother = viewModel::cycleCinemaCard,
                            showAnother = state.cinemaCyclesAvailable,
                        )
                    }
                }
                if (showReminderPrompt) {
                    item(key = "reminder-prompt") {
                        ReminderPromptCard(
                            onEnable = onEnableReminders,
                            onDismiss = onDismissReminderPrompt,
                        )
                    }
                }
            }
        }

        if (state.wordDetailLoading || state.wordDetail != null) {
            DictionaryDetailSheet(
                model = state.wordDetail,
                loading = state.wordDetailLoading,
                labels = DictionaryDetailLabels(
                    title = stringResource(R.string.review_dictionary_title),
                    definitions = stringResource(R.string.review_definitions),
                    synonyms = stringResource(R.string.review_synonyms),
                    antonyms = stringResource(R.string.review_antonyms),
                    vulgar = stringResource(R.string.review_vulgar),
                    notFound = stringResource(R.string.review_not_found),
                    loading = stringResource(R.string.review_lookup),
                    close = stringResource(R.string.review_close),
                    playPronunciation = stringResource(R.string.review_play),
                    translate = stringResource(R.string.review_translate),
                    translating = stringResource(R.string.review_translating),
                    translation = stringResource(R.string.review_translation),
                    translationError = stringResource(R.string.review_translation_error),
                ),
                onDismiss = viewModel::closeWordOfDayDetail,
            )
        }
    }
}
