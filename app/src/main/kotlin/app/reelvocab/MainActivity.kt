package app.reelvocab

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.reelvocab.core.common.DiagLog
import app.reelvocab.core.data.db.ReminderHistoryDao
import app.reelvocab.core.data.reminders.ReminderReviewTarget
import app.reelvocab.core.data.theme.ThemeLabState
import app.reelvocab.core.data.theme.ThemeLabStore
import app.reelvocab.core.designsystem.component.AuroraBackground
import app.reelvocab.core.designsystem.component.LoadingState
import app.reelvocab.core.designsystem.theme.ReelTheme
import app.reelvocab.core.designsystem.tts.ProvideReelSpeaker
import app.reelvocab.data.AppearancePrefs
import app.reelvocab.data.FeelPrefs
import app.reelvocab.feature.settings.ThemeMode
import app.reelvocab.navigation.MainScaffold
import app.reelvocab.onboarding.OnboardingScreen
import app.reelvocab.reminders.ReminderDiagnosticKind
import app.reelvocab.reminders.ReminderDiagnosticOutcome
import app.reelvocab.reminders.ReminderDiagnosticsStore
import app.reelvocab.reminders.ReminderSuggestedWordSaver
import dagger.hilt.android.AndroidEntryPoint
import java.time.Clock
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var suggestedWordSaver: ReminderSuggestedWordSaver
    @Inject lateinit var reviewTarget: ReminderReviewTarget
    @Inject lateinit var historyDao: ReminderHistoryDao
    @Inject lateinit var diagnosticsStore: ReminderDiagnosticsStore
    @Inject lateinit var themeLabStore: ThemeLabStore
    @Inject lateinit var clock: Clock

    private val viewModel: MainViewModel by viewModels()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var pendingReview by mutableStateOf(false)
    private var pendingSettings by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Check for pending crash dialog from recording crashes
        (application as? ReelVocabApp)?.showPendingCrashDialog(this)
        
        handleIntent(intent)
        setContent {
            var themeMode by remember { mutableStateOf(AppearancePrefs.themeMode(this)) }
            var hapticsEnabled by remember { mutableStateOf(FeelPrefs.hapticsEnabled(this)) }
            var reduceMotion by remember { mutableStateOf(FeelPrefs.reduceMotion(this)) }
            val labState by themeLabStore.state.collectAsStateWithLifecycle(initialValue = ThemeLabState())
            val darkTheme = when (themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Dark -> true
                ThemeMode.Light -> false
            }
            ReelTheme(
                darkTheme = darkTheme,
                hapticsEnabled = hapticsEnabled,
                reduceMotion = reduceMotion,
                comboId = labState.activeComboId,
                comboEdits = labState.editedColors,
            ) {
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !darkTheme
                        isAppearanceLightNavigationBars = !darkTheme
                    }
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                ProvideReelSpeaker {
                    val state by viewModel.state.collectAsStateWithLifecycle()
                    AuroraBackground(
                        dark = darkTheme,
                        animate = !reduceMotion,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            contentColor = ReelTheme.colors.textPrimary,
                        ) {
                        when (state) {
                            MainUiState.Loading -> Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                LoadingState()
                            }

                            MainUiState.Onboarding -> OnboardingScreen(
                                onFinished = viewModel::completeOnboarding,
                            )

                            MainUiState.Main -> MainScaffold(
                                themeMode = themeMode,
                                onThemeModeChange = { mode ->
                                    AppearancePrefs.setThemeMode(this@MainActivity, mode)
                                    themeMode = mode
                                },
                                hapticsEnabled = hapticsEnabled,
                                onHapticsEnabledChange = { enabled ->
                                    FeelPrefs.setHapticsEnabled(this@MainActivity, enabled)
                                    hapticsEnabled = enabled
                                },
                                reduceMotionEnabled = reduceMotion,
                                onReduceMotionChange = { enabled ->
                                    FeelPrefs.setReduceMotion(this@MainActivity, enabled)
                                    reduceMotion = enabled
                                },
                                openReviewRequest = pendingReview,
                                onReviewRequestHandled = {
                                    pendingReview = false
                                    intent?.removeExtra(EXTRA_OPEN_REVIEW)
                                },
                                openSettingsRequest = pendingSettings,
                                onSettingsRequestHandled = {
                                    pendingSettings = false
                                    intent?.removeExtra(EXTRA_OPEN_SETTINGS)
                                },
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_OPEN_REVIEW, false)) {
            pendingReview = true
            intent.removeExtra(EXTRA_OPEN_REVIEW)
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_SETTINGS, false)) {
            pendingSettings = true
            intent.removeExtra(EXTRA_OPEN_SETTINGS)
        }
        val reminderHistoryType = intent.getStringExtra(EXTRA_REMINDER_HISTORY_TYPE)
        if (!reminderHistoryType.isNullOrBlank()) {
            intent.removeExtra(EXTRA_REMINDER_HISTORY_TYPE)
            scope.launch {
                val id = runCatching {
                    historyDao.latestIdForType(reminderHistoryType)
                }.getOrNull()
                if (id != null) {
                    runCatching {
                        historyDao.markOpened(id, clock.millis())
                        diagnosticsStore.record(
                            ReminderDiagnosticKind.TRACKING,
                            ReminderDiagnosticOutcome.OPENED,
                            reminderHistoryType,
                        )
                    }.onFailure {
                        DiagLog.log("REMINDER open tracking failed ${it.javaClass.simpleName}")
                    }
                }
            }
        }
        val suggestedWordId = intent.getStringExtra(EXTRA_SUGGESTED_WORD_ID)
        if (!suggestedWordId.isNullOrBlank()) {
            intent.removeExtra(EXTRA_SUGGESTED_WORD_ID)
            scope.launch {
                val cardId = runCatching { suggestedWordSaver.save(suggestedWordId) }.getOrNull()
                if (cardId != null) reviewTarget.set(cardId)
                pendingReview = true
            }
        }
    }

    companion object {
        const val EXTRA_OPEN_REVIEW = "app.reelvocab.extra.OPEN_REVIEW"
        const val EXTRA_OPEN_SETTINGS = "app.reelvocab.extra.OPEN_SETTINGS"
        const val EXTRA_SUGGESTED_WORD_ID = "suggested_word_id"
        const val EXTRA_REMINDER_HISTORY_TYPE = "reminder_history_type"
    }
}
