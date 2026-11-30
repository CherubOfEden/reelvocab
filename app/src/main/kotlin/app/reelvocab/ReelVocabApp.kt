package app.reelvocab

import android.app.Application
import app.reelvocab.reminders.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp

import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@HiltAndroidApp
class ReelVocabApp : Application() {

    override fun onCreate() {
        super.onCreate()
        ReminderScheduler.scheduleIfEnabled(this)
        
        if (BuildConfig.DEBUG) {
            val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val crashFile = File(filesDir, "crash_$timestamp.txt")
                crashFile.writeText(throwable.stackTraceToString())
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
