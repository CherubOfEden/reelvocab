package app.reelvocab.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import app.reelvocab.core.common.DiagLog
import app.reelvocab.core.data.db.ReminderHistoryDao
import app.reelvocab.core.data.db.ReminderHistoryEntity
import app.reelvocab.core.data.db.ReviewDao
import app.reelvocab.core.data.reminders.AdaptiveState
import app.reelvocab.core.data.reminders.DUE_ALERT_WORK_NAME
import app.reelvocab.core.data.reminders.DailyContent
import app.reelvocab.core.data.reminders.DueAlertDecision
import app.reelvocab.core.data.reminders.DueAlertNotificationState
import app.reelvocab.core.data.reminders.DueAlertSkipReason
import app.reelvocab.core.data.reminders.REMINDER_GUARDIAN_WORK_NAME
import app.reelvocab.core.data.reminders.REMINDER_SNOOZE_WORK_NAME
import app.reelvocab.core.data.reminders.REMINDER_WORK_NAME
import app.reelvocab.core.data.reminders.ReminderArmPlan
import app.reelvocab.core.data.reminders.ReminderDecision
import app.reelvocab.core.data.reminders.ReminderHistory
import app.reelvocab.core.data.reminders.ReminderHistoryType
import app.reelvocab.core.data.reminders.NothingDuePolicy
import app.reelvocab.core.data.reminders.ReminderRuntimeState
import app.reelvocab.core.data.reminders.ReminderSettings
import app.reelvocab.core.data.reminders.ReminderSkipReason
import app.reelvocab.core.data.reminders.ReminderStats
import app.reelvocab.core.data.reminders.ReminderWorkSpec
import app.reelvocab.core.data.reminders.ReviewStartedBus
import app.reelvocab.core.data.reminders.dailyContent
import app.reelvocab.core.data.reminders.dailySummaryTitleStyle
import app.reelvocab.core.data.reminders.decide
import app.reelvocab.core.data.reminders.dueAlertDecision
import app.reelvocab.core.data.reminders.dueAlertNotificationState
import app.reelvocab.core.data.reminders.nextReminderTime
import app.reelvocab.core.data.reminders.reminderArmPlan
import app.reelvocab.core.data.reminders.reminderRuntimeState
import app.reelvocab.core.data.reminders.resolveQuietHours
import app.reelvocab.core.data.reminders.validated
import app.reelvocab.core.data.stats.ReviewCommittedBus
import app.reelvocab.core.data.stats.StudyStatsRepository
import app.reelvocab.core.data.stats.studyDayOf
import app.reelvocab.core.domain.model.DictionaryEntry
import app.reelvocab.core.domain.model.DictionaryRepository
import app.reelvocab.core.domain.model.ReviewRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class ReminderCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val reviewDao: ReviewDao,
    private val historyDao: ReminderHistoryDao,
    private val statsRepository: StudyStatsRepository,
    private val dictionaryRepository: DictionaryRepository,
    private val reviews: ReviewRepository,
    private val reviewCommittedBus: ReviewCommittedBus,
    private val reviewStartedBus: ReviewStartedBus,
    private val clock: Clock,
    private val diagnosticsStore: ReminderDiagnosticsStore,
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val armMutex = Mutex()
    @Volatile private var started = false
    private var reviewDebounceJob: Job? = null

    fun start() {
        if (started) return
        started = true
        scope.launch {
            reviewCommittedBus.events.collect {
                onReviewCommitted()
            }
        }
        scope.launch {
            reviewStartedBus.events.collect {
                ReminderNotifier.cancelAll(context)
                cancelSnooze()
            }
        }
    }

    fun armAsync() {
        scope.launch {
            runCatching { arm() }
                .onFailure { DiagLog.log("REMINDER arm failed ${it.javaClass.simpleName}") }
        }
    }

    fun cancelAllAsync() {
        scope.launch {
            runCatching { cancelAll() }
                .onFailure { DiagLog.log("REMINDER cancel failed ${it.javaClass.simpleName}") }
        }
    }

    suspend fun arm(): ReminderArmPlan = armMutex.withLock {
        armLocked()
    }

    private suspend fun armLocked(): ReminderArmPlan {
        val settings = ReminderPrefs.settings(context).validated()
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val nowMs = now.toEpochMilli()

        when (ReminderNotifier.permissionStatus(context)) {
            ReminderPermissionStatus.NeedsPermission ->
                DiagLog.log("REMINDER permission=NeedsPermission")
            is ReminderPermissionStatus.Denied ->
                DiagLog.log("REMINDER permission=Denied")
            ReminderPermissionStatus.Allowed -> Unit
        }
        cancelLegacyAlarms()
        ReminderNotifier.cancelLegacyNotifications(context)

        val stats = statsRepository.currentStats()
        val rows = historyDao.recentExcludingType(ReminderHistoryType.TEST, HISTORY_READ_LIMIT)
        val runtime = reminderRuntimeState(now, zone, rows)
        val pickedWord = if (stats.totalWords == 0) {
            runCatching { dictionaryRepository.wordOfTheDay()?.lemma }.getOrNull()
        } else {
            null
        }
        val reminderStats = ReminderStats(
            deckWords = stats.totalWords,
            due = stats.dueCount,
            reviewedToday = stats.reviewedToday > 0,
            streak = stats.streak,
            pickedWord = pickedWord,
        )
        val nextDueAtMs = if (settings.enabled && settings.dueAlerts) {
            reviewDao.nextDueAt(nowMs)
        } else {
            null
        }
        val plan = reminderArmPlan(
            now = now,
            zone = zone,
            settings = settings,
            todaysCount = runtime.todaysCount,
            adaptiveState = runtime.adaptiveState,
            nextDueAtMs = nextDueAtMs,
        )
        val workManager = WorkManager.getInstance(context)
        val dailyPlan = plan.daily
        val duePlan = plan.due
        if (settings.enabled) {
            if (dailyPlan != null) enqueueDaily(dailyPlan) else workManager.cancelUniqueWork(REMINDER_WORK_NAME)
            if (duePlan != null) enqueueDue(duePlan) else workManager.cancelUniqueWork(DUE_ALERT_WORK_NAME)
            ensureGuardian()
        } else {
            workManager.cancelUniqueWork(REMINDER_WORK_NAME)
            workManager.cancelUniqueWork(DUE_ALERT_WORK_NAME)
            ReminderNotifier.cancelAll(context)
        }
        ReminderPrefs.recordArmed(context, settings, zone.id)
        DiagLog.log("REMINDER arm daily=${plan.daily?.delayMs ?: -1} due=${plan.due?.delayMs ?: -1}")
        recordDecision(
            ReminderDiagnosticKind.ARM,
            ReminderDiagnosticOutcome.SCHEDULED,
            "dailyDelayMs=${plan.daily?.delayMs ?: -1};dueDelayMs=${plan.due?.delayMs ?: -1}",
        )
        return plan
    }

    suspend fun cancelAll() = armMutex.withLock {
        val settings = ReminderPrefs.settings(context).validated()
        val workManager = WorkManager.getInstance(context)
        workManager.cancelUniqueWork(REMINDER_WORK_NAME)
        workManager.cancelUniqueWork(DUE_ALERT_WORK_NAME)
        workManager.cancelUniqueWork(REMINDER_SNOOZE_WORK_NAME)
        cancelLegacyAlarms()
        ReminderNotifier.cancelAll(context)
        ReminderPrefs.recordArmed(context, settings, ZoneId.systemDefault().id)
        DiagLog.log("REMINDER cancelled")
    }

    suspend fun runDaily(plannedAtMs: Long?) {
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val effectivePlannedAt = plannedAtMs ?: now.toEpochMilli()
        val settings = ReminderPrefs.settings(context).validated()
        val stats = statsRepository.currentStats()
        val rows = historyDao.recentExcludingType(ReminderHistoryType.TEST, HISTORY_READ_LIMIT)
        val runtime = reminderRuntimeState(now, zone, rows)
        val pickedEntry = loadPickedEntry(stats.totalWords, settings)
        val pickedWord = pickedEntry?.lemma
        val reminderStats = ReminderStats(
            deckWords = stats.totalWords,
            due = stats.dueCount,
            reviewedToday = stats.reviewedToday > 0,
            streak = stats.streak,
            pickedWord = pickedWord,
        )
        val history = ReminderHistory(
            sentToday = runtime.todaysCount,
            lastReminderAt = runtime.lastReminderAt,
            adaptiveState = runtime.adaptiveState,
        )
        val decision = decide(now, reminderStats, settings, history, zone)
        when (decision) {
            is ReminderDecision.Notify -> {
                if (!ReminderNotifier.canPostNotifications(context)) {
                    recordDecision(
                        ReminderDiagnosticKind.DAILY,
                        ReminderDiagnosticOutcome.SKIP,
                        "PermissionDenied",
                    )
                    val plan = arm()
                    DiagLog.log(
                        "REMINDER skip reason=PermissionDenied next=${nextDaily(plan, zone)}",
                    )
                    return
                }
                val content = decision.content
                val wasSuggestion = content is DailyContent.SuggestWord
                val count = (content as? DailyContent.DueSummary)?.count ?: 0
                val type = if (wasSuggestion) {
                    ReminderHistoryType.SUGGESTION
                } else {
                    ReminderHistoryType.DAILY
                }
                val suggestionEntry = if (content is DailyContent.SuggestWord) {
                    resolveSuggestionEntry(content.word, pickedEntry)
                } else {
                    null
                }
                val postedAt = clock.millis()
                historyDao.insert(
                    ReminderHistoryEntity(
                        type = type,
                        plannedAtMs = effectivePlannedAt,
                        postedAtMs = postedAt,
                        wasSuggestion = wasSuggestion,
                        count = count,
                    ),
                )
                ReminderNotifier.postDailyContent(
                    context = context,
                    content = content,
                    titleStyle = dailySummaryTitleStyle(studyDayOf(now, zone).toEpochDay()),
                    suggestionEntry = suggestionEntry,
                )
                DiagLog.log("REMINDER notify type=$type count=$count")
                recordDecision(
                    ReminderDiagnosticKind.DAILY,
                    ReminderDiagnosticOutcome.NOTIFY,
                    if (wasSuggestion) "Suggestion" else "Summary",
                )
            }
            is ReminderDecision.Skip -> {
                recordDecision(
                    ReminderDiagnosticKind.DAILY,
                    ReminderDiagnosticOutcome.SKIP,
                    decision.reason.name,
                )
                val plan = arm()
                DiagLog.log(
                    "REMINDER skip reason=${decision.reason} next=${nextDaily(plan, zone)}",
                )
                return
            }
        }
        arm()
    }

    suspend fun runDueAlert(plannedAtMs: Long?) {
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val effectivePlannedAt = plannedAtMs ?: now.toEpochMilli()
        val settings = ReminderPrefs.settings(context).validated()
        val stats = statsRepository.currentStats()
        val rows = historyDao.recentExcludingType(ReminderHistoryType.TEST, HISTORY_READ_LIMIT)
        val runtime = reminderRuntimeState(now, zone, rows)
        val dailyNext = if (settings.enabled) {
            nextReminderTime(
                now,
                zone,
                settings,
                runtime.todaysCount,
                runtime.adaptiveState,
            )?.toInstant()
        } else {
            null
        }
        val decision = dueAlertDecision(
            now = now,
            newlyDue = stats.dueCount,
            lastAlertAt = runtime.lastAlertAt,
            alertsToday = runtime.alertsToday,
            dailyReminderNextAt = dailyNext,
            settings = settings,
            zone = zone,
        )
        when (decision) {
            is DueAlertDecision.Notify -> {
                if (decision.at.toInstant().isAfter(now)) {
                    val atMs = decision.at.toInstant().toEpochMilli()
                    enqueueDue(
                        ReminderWorkSpec(
                            name = DUE_ALERT_WORK_NAME,
                            delayMs = (atMs - now.toEpochMilli()).coerceAtLeast(0L),
                            plannedAtMs = atMs,
                        ),
                    )
                    recordDecision(
                        ReminderDiagnosticKind.DUE,
                        ReminderDiagnosticOutcome.SKIP,
                        "QuietHours",
                    )
                    DiagLog.log("DUE skip reason=QuietHours next=${formatInstant(atMs, zone)}")
                    return
                }
                if (!ReminderNotifier.canPostNotifications(context)) {
                    recordDecision(
                        ReminderDiagnosticKind.DUE,
                        ReminderDiagnosticOutcome.SKIP,
                        "PermissionDenied",
                    )
                    val plan = arm()
                    DiagLog.log(
                        "DUE skip reason=PermissionDenied next=${nextDue(plan, zone)}",
                    )
                    return
                }
                val postedAt = clock.millis()
                val dueWords = runCatching {
                    reviews.dueCards(now.toEpochMilli(), MAX_DUE_WORDS)
                        .map { it.card.headword }
                }.getOrDefault(emptyList())
                historyDao.insert(
                    ReminderHistoryEntity(
                        type = ReminderHistoryType.DUE,
                        plannedAtMs = effectivePlannedAt,
                        postedAtMs = postedAt,
                        count = decision.count,
                    ),
                )
                ReminderNotifier.postDue(context, decision.count, dueWords)
                val plan = arm()
                DiagLog.log(
                    "DUE notify count=${decision.count} next=${nextDue(plan, zone)}",
                )
                recordDecision(
                    ReminderDiagnosticKind.DUE,
                    ReminderDiagnosticOutcome.NOTIFY,
                    "DueAlert",
                )
            }
            is DueAlertDecision.Skip -> {
                recordDecision(
                    ReminderDiagnosticKind.DUE,
                    ReminderDiagnosticOutcome.SKIP,
                    decision.reason.name,
                )
                val retryAt = dueRetryAt(
                    reason = decision.reason,
                    now = now,
                    settings = settings,
                    runtime = runtime,
                    dueCount = stats.dueCount,
                    dailyNext = dailyNext,
                )
                if (retryAt != null) {
                    val atMs = retryAt.toEpochMilli()
                    enqueueDue(
                        ReminderWorkSpec(
                            name = DUE_ALERT_WORK_NAME,
                            delayMs = (atMs - now.toEpochMilli()).coerceAtLeast(0L),
                            plannedAtMs = atMs,
                        ),
                    )
                    DiagLog.log(
                        "DUE skip reason=${decision.reason} next=${formatInstant(atMs, zone)}",
                    )
                    return
                }
                val plan = arm()
                DiagLog.log(
                    "DUE skip reason=${decision.reason} next=${nextDue(plan, zone)}",
                )
            }
        }
    }

    suspend fun sendTestReminder(): Boolean {
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val settings = ReminderPrefs.settings(context).validated()
        if (!ReminderNotifier.canPostNotifications(context)) {
            recordDecision(
                ReminderDiagnosticKind.TEST,
                ReminderDiagnosticOutcome.SKIP,
                "DailyPermissionDenied",
            )
            DiagLog.log("REMINDER test daily skip reason=PermissionDenied")
            return false
        }
        val stats = statsRepository.currentStats()
        val pickedEntry = runCatching { dictionaryRepository.wordOfTheDay() }.getOrNull()
        val pickedWord = pickedEntry?.lemma
        val content = when (
            val base = dailyContent(
                deckWords = stats.totalWords,
                due = stats.dueCount,
                settings = settings,
                pickedWord = pickedWord,
            )
        ) {
            is DailyContent.Skip -> if (stats.dueCount > 0) {
                DailyContent.DueSummary(stats.dueCount)
            } else {
                DailyContent.SuggestWord(pickedWord)
            }
            else -> base
        }
        val suggestionEntry = if (content is DailyContent.SuggestWord) {
            resolveSuggestionEntry(content.word, pickedEntry)
        } else {
            null
        }
        val wasSuggestion = content is DailyContent.SuggestWord
        val count = (content as? DailyContent.DueSummary)?.count ?: 0
        val postedAt = clock.millis()
        historyDao.insert(
            ReminderHistoryEntity(
                type = ReminderHistoryType.TEST,
                plannedAtMs = now.toEpochMilli(),
                postedAtMs = postedAt,
                wasSuggestion = wasSuggestion,
                count = count,
            ),
        )
        ReminderNotifier.postDailyContent(
            context = context,
            content = content,
            titleStyle = dailySummaryTitleStyle(studyDayOf(now, zone).toEpochDay()),
            suggestionEntry = suggestionEntry,
            historyType = ReminderHistoryType.TEST,
        )
        if (settings.enabled) arm()
        DiagLog.log(
            "REMINDER test daily type=${if (wasSuggestion) "suggestion" else "summary"} count=$count",
        )
        recordDecision(
            ReminderDiagnosticKind.TEST,
            ReminderDiagnosticOutcome.NOTIFY,
            if (wasSuggestion) "DailySuggestion" else "DailySummary",
        )
        return true
    }

    suspend fun sendTestDueAlert(): Boolean {
        val now = clock.instant()
        val settings = ReminderPrefs.settings(context).validated()
        if (!ReminderNotifier.canPostNotifications(context)) {
            recordDecision(
                ReminderDiagnosticKind.TEST,
                ReminderDiagnosticOutcome.SKIP,
                "DuePermissionDenied",
            )
            DiagLog.log("DUE test skip reason=PermissionDenied")
            return false
        }
        val dueWords = runCatching {
            reviews.dueCards(now.toEpochMilli(), MAX_DUE_WORDS)
                .map { it.card.headword }
        }.getOrDefault(emptyList())
        val dueCount = runCatching {
            statsRepository.currentStats().dueCount
        }.getOrDefault(0)
        val count = dueCount.coerceAtLeast(1)
        val postedAt = clock.millis()
        historyDao.insert(
            ReminderHistoryEntity(
                type = ReminderHistoryType.TEST,
                plannedAtMs = now.toEpochMilli(),
                postedAtMs = postedAt,
                count = count,
            ),
        )
        ReminderNotifier.postDue(
            context,
            count,
            dueWords,
            historyType = ReminderHistoryType.TEST,
        )
        if (settings.enabled) arm()
        DiagLog.log("DUE test count=$count")
        recordDecision(
            ReminderDiagnosticKind.TEST,
            ReminderDiagnosticOutcome.NOTIFY,
            "DueAlert",
        )
        return true
    }

    suspend fun resetAdaptiveTracking() {
        historyDao.markAllUnopenedAsOpened()
        DiagLog.log("REMINDER adaptive reset")
        if (ReminderPrefs.isEnabled(context)) arm()
    }

    suspend fun performSnooze() {
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val settings = ReminderPrefs.settings(context).validated()
        val stats = statsRepository.currentStats()
        val pickedEntry = loadPickedEntry(stats.totalWords, settings)
        val pickedWord = pickedEntry?.lemma
        val content = when (
            val base = dailyContent(
                deckWords = stats.totalWords,
                due = stats.dueCount,
                settings = settings,
                pickedWord = pickedWord,
            )
        ) {
            is DailyContent.Skip -> if (stats.dueCount > 0) {
                DailyContent.DueSummary(stats.dueCount)
            } else {
                DailyContent.SuggestWord(pickedWord)
            }
            else -> base
        }
        if (!ReminderNotifier.canPostNotifications(context)) {
            recordDecision(
                ReminderDiagnosticKind.SNOOZE,
                ReminderDiagnosticOutcome.SKIP,
                "PermissionDenied",
            )
            DiagLog.log("REMINDER snooze skip reason=PermissionDenied")
            return
        }
        val suggestionEntry = if (content is DailyContent.SuggestWord) {
            resolveSuggestionEntry(content.word, pickedEntry)
        } else {
            null
        }
        val postedAt = clock.millis()
        historyDao.insert(
            ReminderHistoryEntity(
                type = ReminderHistoryType.SNOOZE,
                plannedAtMs = now.toEpochMilli(),
                postedAtMs = postedAt,
                wasSuggestion = content is DailyContent.SuggestWord,
                count = (content as? DailyContent.DueSummary)?.count ?: 0,
            ),
        )
        ReminderNotifier.postDailyContent(
            context = context,
            content = content,
            titleStyle = dailySummaryTitleStyle(studyDayOf(now, zone).toEpochDay()),
            suggestionEntry = suggestionEntry,
        )
        DiagLog.log("REMINDER snooze notify")
        recordDecision(
            ReminderDiagnosticKind.SNOOZE,
            ReminderDiagnosticOutcome.NOTIFY,
            "Snooze",
        )
    }

    fun scheduleSnooze() {
        val settings = ReminderPrefs.settings(context).validated()
        val now = clock.instant()
        val zone = ZoneId.systemDefault()
        val target = now.atZone(zone).plusHours(1)
        val resolved = resolveQuietHours(
            date = target.toLocalDate(),
            time = target.toLocalTime(),
            quietStart = settings.quietStart,
            quietEnd = settings.quietEnd,
        )
        val targetInstant = resolved.atZone(zone).toInstant()
        val delayMs = Duration.between(now, targetInstant).toMillis().coerceAtLeast(0L)
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_SNOOZE to true))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            REMINDER_SNOOZE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun scheduleQuickReminder(minutes: Int) {
        if (!ReminderPrefs.isEnabled(context)) return
        val delayMs = Duration.ofMinutes(minutes.coerceAtLeast(1).toLong()).toMillis()
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_SNOOZE to true))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            REMINDER_SNOOZE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    fun cancelSnooze() {
        WorkManager.getInstance(context).cancelUniqueWork(REMINDER_SNOOZE_WORK_NAME)
    }

    fun onReviewCommitted() {
        reviewDebounceJob?.cancel()
        reviewDebounceJob = scope.launch {
            delay(REVIEW_DEBOUNCE_MS)
            runCatching { handleReviewCommitted() }
                .onFailure { DiagLog.log("REMINDER review hook failed ${it.javaClass.simpleName}") }
        }
    }

    private suspend fun handleReviewCommitted() {
        val dueNow = runCatching { statsRepository.currentStats().dueCount }.getOrDefault(0)
        when (val state = dueAlertNotificationState(dueNow)) {
            is DueAlertNotificationState.Update -> {
                if (ReminderNotifier.isDueNotificationActive(context)) {
                    val dueWords = runCatching {
                        reviews.dueCards(clock.millis(), MAX_DUE_WORDS)
                            .map { it.card.headword }
                    }.getOrDefault(emptyList())
                    ReminderNotifier.postDue(context, state.count, dueWords)
                }
            }
            DueAlertNotificationState.Cancel -> ReminderNotifier.cancelDue(context)
        }
        DiagLog.log("REMINDER reviewCommitted due=$dueNow")
        arm()
    }

    suspend fun guardianCheck() {
        val settings = ReminderPrefs.settings(context)
        if (!settings.enabled) return

        val zoneId = ZoneId.systemDefault().id
        val fingerprint = ReminderPrefs.currentSettingsFingerprint(context)
        val storedFingerprint = ReminderPrefs.armedSettingsFingerprint(context)
        val storedZone = ReminderPrefs.armedZoneId(context)
        val workManager = WorkManager.getInstance(context)
        val dailyInfos = runCatching {
            workManager.getWorkInfosForUniqueWork(REMINDER_WORK_NAME).get()
        }.getOrDefault(emptyList())
        val dueInfos = runCatching {
            workManager.getWorkInfosForUniqueWork(DUE_ALERT_WORK_NAME).get()
        }.getOrDefault(emptyList())
        val dailyPending = dailyInfos.any { !it.state.isFinished }
        val duePending = dueInfos.any { !it.state.isFinished }
        val changed = fingerprint != storedFingerprint || zoneId != storedZone
        if ((!dailyPending && !duePending) || changed) {
            DiagLog.log("REMINDER guardian rearm reason=${if (changed) "changed" else "missing"}")
            recordDecision(
                ReminderDiagnosticKind.GUARDIAN,
                ReminderDiagnosticOutcome.SCHEDULED,
                if (changed) "Changed" else "Missing",
            )
            arm()
        }
    }

    private suspend fun loadPickedEntry(
        totalWords: Int,
        settings: ReminderSettings,
    ): DictionaryEntry? {
        if (totalWords > 0 && settings.whenNothingDue != NothingDuePolicy.SuggestWord) {
            return null
        }
        return runCatching { dictionaryRepository.wordOfTheDay() }.getOrNull()
    }

    private suspend fun resolveSuggestionEntry(
        word: String?,
        pickedEntry: DictionaryEntry?,
    ): DictionaryEntry? {
        if (word != null) {
            if (pickedEntry != null && pickedEntry.lemma.equals(word, ignoreCase = true)) {
                return pickedEntry
            }
            return runCatching { dictionaryRepository.lookupLocal(word) }.getOrNull()
                ?: pickedEntry
        }
        return pickedEntry ?: runCatching { dictionaryRepository.wordOfTheDay() }.getOrNull()
    }

    private fun dueRetryAt(
        reason: DueAlertSkipReason,
        now: Instant,
        settings: ReminderSettings,
        runtime: ReminderRuntimeState,
        dueCount: Int,
        dailyNext: Instant?,
    ): Instant? {
        if (dueCount < settings.dueAlertMin) return null
        val retry = when (reason) {
            DueAlertSkipReason.Gap -> runtime.lastAlertAt?.plusSeconds(
                settings.dueAlertGapHours * 3600L,
            )
            DueAlertSkipReason.NearDailyReminder -> dailyNext?.plusSeconds(60L)
            else -> null
        }
        return retry?.takeIf { it.isAfter(now) }
    }

    private fun enqueueDaily(spec: ReminderWorkSpec) {
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(spec.delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(ReminderWorker.KEY_PLANNED_AT_MS to spec.plannedAtMs))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            REMINDER_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun enqueueDue(spec: ReminderWorkSpec) {
        val request = OneTimeWorkRequestBuilder<DueAlertWorker>()
            .setInitialDelay(spec.delayMs, TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(DueAlertWorker.KEY_PLANNED_AT_MS to spec.plannedAtMs))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            DUE_ALERT_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    private fun ensureGuardian() {
        val request = PeriodicWorkRequestBuilder<ReminderGuardianWorker>(
            GUARDIAN_INTERVAL_HOURS,
            TimeUnit.HOURS,
            GUARDIAN_FLEX_HOURS,
            TimeUnit.HOURS,
        ).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            REMINDER_GUARDIAN_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    private fun cancelLegacyAlarms() {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        for (code in LEGACY_ALARM_REQUEST_CODES) {
            val pending = PendingIntent.getBroadcast(
                context,
                code,
                Intent(context, ReminderReceiver::class.java),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
            ) ?: continue
            manager.cancel(pending)
            pending.cancel()
        }
    }

    private fun nextDaily(plan: ReminderArmPlan, zone: ZoneId): String =
        plan.daily?.plannedAtMs?.let { formatInstant(it, zone) } ?: "none"

    private fun nextDue(plan: ReminderArmPlan, zone: ZoneId): String =
        plan.due?.plannedAtMs?.let { formatInstant(it, zone) } ?: "none"

    private fun recordDecision(kind: String, outcome: String, reason: String) {
        runCatching {
            diagnosticsStore.record(kind, outcome, reason)
        }.onFailure {
            DiagLog.log("REMINDER diagnostics failed ${it.javaClass.simpleName}")
        }
    }

    private fun formatInstant(epochMs: Long, zone: ZoneId): String =
        Instant.ofEpochMilli(epochMs).atZone(zone).format(LOG_TIME_FORMAT)

    private companion object {
        const val HISTORY_READ_LIMIT = 100
        const val MAX_DUE_WORDS = 5
        const val REVIEW_DEBOUNCE_MS = 2_000L
        const val GUARDIAN_INTERVAL_HOURS = 6L
        const val GUARDIAN_FLEX_HOURS = 1L
        val LEGACY_ALARM_REQUEST_CODES = intArrayOf(8001, 8003)
        val LOG_TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mmXXX")
    }
}
