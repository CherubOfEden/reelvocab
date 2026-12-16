package app.reelvocab.feature.settings.debug

import app.reelvocab.core.data.stats.StudyStatsRepository
import app.reelvocab.core.data.stats.NetworkMonitor
import app.reelvocab.core.data.stats.DebugMutableClock
import app.reelvocab.core.data.stats.studyDayOf
import app.reelvocab.core.data.stats.streakOf
import app.reelvocab.core.data.db.ReviewLogEntity
import app.reelvocab.core.data.db.CardEntity
import app.reelvocab.core.data.db.CardDao
import app.reelvocab.core.data.db.ReviewDao
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object DebugStatsRoute

@HiltViewModel
class DebugStatsViewModel @Inject constructor(
    private val statsRepository: StudyStatsRepository,
    private val networkMonitor: NetworkMonitor,
    private val debugClock: DebugMutableClock,
    private val reviewDao: ReviewDao,
    private val cardDao: CardDao,
) : ViewModel() {
    companion object {
        const val DEBUG_FAKE_CARD_ID: Long = -999L
    }

    private val zone: ZoneId = ZoneId.systemDefault()

    private val _stats = MutableStateFlow<app.reelvocab.core.data.stats.StudyStats?>(null)
    val stats = _stats.asStateFlow()

    private val _isOnline = MutableStateFlow(false)
    val isOnline = _isOnline.asStateFlow()

    private val _currentOverrideLabel = MutableStateFlow("Live")
    val currentOverrideLabel = _currentOverrideLabel.asStateFlow()

    private val _fakeReviewCount = MutableStateFlow(0)
    val fakeReviewCount = _fakeReviewCount.asStateFlow()

    private val _diagInfo = MutableStateFlow("")
    val diagInfo = _diagInfo.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _isOnline.value = online
            }
        }
    }

    private fun activeStudyDay(): LocalDate =
        studyDayOf(debugClock.instant(), zone)

    fun refresh() {
        viewModelScope.launch {
            _stats.value = statsRepository.currentStats()
            val logs = reviewDao.getAllLogs()
            _fakeReviewCount.value = logs.count { it.cardId == DEBUG_FAKE_CARD_ID }

            val todayStudyDay = activeStudyDay()
            val reviewDays = logs.map { studyDayOf(Instant.ofEpochMilli(it.reviewedAtEpochMs), zone) }.toSet()
            val streakInfo = streakOf(reviewDays, todayStudyDay)
            val firstLog = logs.minByOrNull { it.reviewedAtEpochMs }
            val lastLog = logs.maxByOrNull { it.reviewedAtEpochMs }

            _diagInfo.value = buildString {
                appendLine("Today (study day): $todayStudyDay")
                appendLine("Reviewed days: $reviewDays")
                appendLine("reviewedToday: ${streakInfo.reviewedToday}")
                appendLine("atRisk: ${streakInfo.atRisk}")
                appendLine("First log ts: ${firstLog?.reviewedAtEpochMs ?: "none"}")
                appendLine("Last log ts: ${lastLog?.reviewedAtEpochMs ?: "none"}")
            }
        }
    }

    fun simulateToday(date: LocalDate) {
        val ms = date.atTime(4, 0).atZone(zone).toInstant().toEpochMilli()
        debugClock.setOverride(ms)
        _currentOverrideLabel.value = "Simulating: ${date.format(DateTimeFormatter.ISO_LOCAL_DATE)}"
        statsRepository.triggerRefresh()
        refresh()
    }

    fun simulateTomorrow() {
        simulateToday(activeStudyDay().plusDays(1))
    }

    fun simulatePlus7Days() {
        simulateToday(activeStudyDay().plusDays(7))
    }

    fun clearSimulatedDate() {
        debugClock.clearOverride()
        _currentOverrideLabel.value = "Live"
        statsRepository.triggerRefresh()
        refresh()
    }

    fun addFakeReviewToday() {
        addFakeReview(activeStudyDay())
    }

    fun addFakeReviewYesterday() {
        addFakeReview(activeStudyDay().minusDays(1))
    }

    private fun addFakeReview(date: LocalDate) {
        viewModelScope.launch {
            val ms = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
            if (cardDao.byId(DEBUG_FAKE_CARD_ID) == null) {
                cardDao.insert(
                    CardEntity(
                        id = DEBUG_FAKE_CARD_ID,
                        wordId = null,
                        headword = "debug",
                        ipa = null,
                        meaning = "debug",
                        example = null,
                        wordClass = null,
                        contextLine = null,
                        filmId = null,
                        sourceTitle = null,
                        sourceTimestampMs = null,
                        hasAudio = false,
                        createdAtEpochMs = ms,
                    )
                )
            }
            reviewDao.insertLog(
                ReviewLogEntity(
                    cardId = DEBUG_FAKE_CARD_ID,
                    grade = "Good",
                    reviewedAtEpochMs = ms,
                    repetitions = 1,
                    easeFactor = 2.5,
                    intervalDays = 1,
                )
            )
            refresh()
        }
    }

    fun clearFakeReviews() {
        viewModelScope.launch {
            cardDao.delete(DEBUG_FAKE_CARD_ID)
            refresh()
        }
    }
}

@Composable
fun DebugStatsScreen(
    viewModel: DebugStatsViewModel = hiltViewModel(),
) {
    val stats by viewModel.stats.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()
    val overrideLabel by viewModel.currentOverrideLabel.collectAsState()
    val fakeCount by viewModel.fakeReviewCount.collectAsState()
    val diagInfo by viewModel.diagInfo.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Text("Study stats (debug)")
        Spacer(Modifier.height(8.dp))
        Text("Clock: $overrideLabel")
        Text("Fake reviews: $fakeCount")
        Spacer(Modifier.height(8.dp))

        Button(onClick = { viewModel.simulateTomorrow() }) {
            Text("Simulate tomorrow")
        }
        Button(onClick = { viewModel.simulatePlus7Days() }) {
            Text("Simulate +7 days")
        }
        Button(onClick = { viewModel.clearSimulatedDate() }) {
            Text("Clear simulated date")
        }
        Button(onClick = { viewModel.addFakeReviewToday() }) {
            Text("Add fake review (today)")
        }
        Button(onClick = { viewModel.addFakeReviewYesterday() }) {
            Text("Add fake review (yesterday)")
        }
        Button(onClick = { viewModel.clearFakeReviews() }) {
            Text("Clear all fake reviews")
        }

        Spacer(Modifier.height(12.dp))
        Text("Stats")
        Text("Due: ${stats?.dueCount ?: "-"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("Total: ${stats?.totalWords ?: "-"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("New today: ${stats?.newToday ?: "-"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("Reviewed today: ${stats?.reviewedToday ?: "-"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("Streak: ${stats?.streak ?: "-"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("Longest: ${stats?.longest ?: "-"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("Goal %: ${stats?.goalProgress ?: "-"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("Last review: ${stats?.lastReviewAtMs?.let { "$it" } ?: "never"}", modifier = Modifier.padding(vertical = 4.dp))
        Text("Network: ${if (isOnline) "Online" else "Offline"}", modifier = Modifier.padding(vertical = 4.dp))

        Spacer(Modifier.height(12.dp))
        Text("Diagnostic info")
        Text(diagInfo, modifier = Modifier.padding(vertical = 4.dp))
    }
}
