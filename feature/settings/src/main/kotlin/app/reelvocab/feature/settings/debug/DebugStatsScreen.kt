package app.reelvocab.feature.settings.debug

import app.reelvocab.core.data.stats.StudyStatsRepository
import app.reelvocab.core.data.stats.NetworkMonitor
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
) : ViewModel() {
    private val _stats = MutableStateFlow<app.reelvocab.core.data.stats.StudyStats?>(null)
    val stats = _stats.asStateFlow()

    private val _isOnline = MutableStateFlow(false)
    val isOnline = _isOnline.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            networkMonitor.isOnline.collect { online ->
                _isOnline.value = online
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            _stats.value = statsRepository.currentStats()
        }
    }
}

@Composable
fun DebugStatsScreen(
    viewModel: DebugStatsViewModel = hiltViewModel(),
) {
    val stats by viewModel.stats.collectAsState()
    val isOnline by viewModel.isOnline.collectAsState()

    Column(modifier = Modifier.padding(16.dp)) {
        Text("Study stats (debug)")
        LazyColumn {
            items(
                listOfNotNull(
                    stats?.let { "Due: ${it.dueCount}" },
                    stats?.let { "Total: ${it.totalWords}" },
                    stats?.let { "New today: ${it.newToday}" },
                    stats?.let { "Reviewed today: ${it.reviewedToday}" },
                    stats?.let { "Streak: ${it.streak}" },
                    stats?.let { "Longest: ${it.longest}" },
                    stats?.let { "Goal %: ${it.goalProgress}" },
                    stats?.let { "Last review: ${it.lastReviewAtMs?.let { "$it" } ?: "never"}" },
                    "Network: ${if (isOnline) "Online" else "Offline"}"
                )
            ) { textItem ->
                Text(textItem, modifier = Modifier.padding(vertical = 4.dp))
            }
        }
    }
}