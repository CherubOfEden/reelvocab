package app.reelvocab.reminders

import androidx.work.WorkInfo
import androidx.work.WorkManager

internal object ReminderDiagnosticsApiProbe {
    fun probeNextScheduleTime(workInfo: WorkInfo): Long = workInfo.nextScheduleTimeMillis

    fun probeWorkInfos(workManager: WorkManager, name: String): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(name).get()
}
