package app.reelvocab

import android.app.AlertDialog
import android.app.Application
import android.content.ClipData
import android.content.Context
import android.content.pm.PackageManager
import app.reelvocab.reminders.ReminderCoordinator
import app.reelvocab.reminders.ReminderScheduler
import app.reelvocab.core.common.DiagLog
import app.reelvocab.core.data.feed.FeedScheduler
import app.reelvocab.core.data.theme.ThemeLabStore
import app.reelvocab.core.designsystem.theme.Combos
import app.reelvocab.core.designsystem.theme.ReelDarkColors
import app.reelvocab.core.designsystem.theme.ReelThemeRuntime
import app.reelvocab.core.designsystem.theme.comboReelColors
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@HiltAndroidApp
class ReelVocabApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var reminderCoordinator: ReminderCoordinator
    @Inject lateinit var themeLabStore: ThemeLabStore
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        DiagLog.init(this)
        reminderCoordinator.start()
        ReminderScheduler.scheduleIfEnabled(this)
        FeedScheduler.schedulePeriodic(this)
        appScope.launch {
            themeLabStore.state.collect { state ->
                val id = state.activeComboId
                val combo = id?.let { comboId ->
                    Combos.firstOrNull { it.id == comboId }?.let { base ->
                        val edited = state.editedColors[id]
                        if (edited.isNullOrEmpty()) base else base.copy(colors = edited)
                    }
                }
                ReelThemeRuntime.colors = if (combo != null) {
                    comboReelColors(combo, dark = true)
                } else {
                    ReelDarkColors
                }
            }
        }
        
        if (BuildConfig.DEBUG) {
            val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val crashFile = File(filesDir, "crash_$timestamp.txt")
                crashFile.writeText(throwable.stackTraceToString())
                // Set flag in preferences to show dialog
                getSharedPreferences("crash_report", MODE_PRIVATE)
                    .edit()
                    .putBoolean("pending_crash_dialog", true)
                    .putString("crash_file_name", crashFile.name)
                    .apply()
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    /** Check for pending crash dialog and show if needed. Call from MainActivity onCreate. */
    fun showPendingCrashDialog(activity: android.app.Activity) {
        val prefs = getSharedPreferences("crash_report", Context.MODE_PRIVATE)
        val hasPendingCrash = prefs.getBoolean("pending_crash_dialog", false)
        if (!hasPendingCrash) return
        
        val crashFileName = prefs.getString("crash_file_name", null) ?: run {
            prefs.edit().clear().apply()
            return
        }
        val crashFile = File(filesDir, crashFileName)
        if (!crashFile.exists()) {
            prefs.edit().clear().apply()
            return
        }
        
        val crashLog = crashFile.readText()
        val clipboard = activity.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        
        AlertDialog.Builder(activity)
            .setTitle("Something went wrong")
            .setMessage("An error occurred while recording. The full video was saved.")
            .setPositiveButton("Copy") { _, _ ->
                clipboard.setPrimaryClip(ClipData.newPlainText("Crash log", crashLog))
            }
            .setNegativeButton("Delete") { _, _ ->
                crashFile.delete()
            }
            .setNeutralButton("OK") { _, _ ->
                crashFile.delete()
            }
            .show()
        
        prefs.edit().clear().apply()
    }
}
