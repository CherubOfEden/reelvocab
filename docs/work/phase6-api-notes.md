# Phase 6 API Notes

| API | Verified signature | Pinned version | Notes |
|---|---|---|---|
| WorkManager.enqueueUniquePeriodicWork | `(String, ExistingPeriodicWorkPolicy, PeriodicWorkRequest)` | `androidx.work:work-runtime-ktx:2.9.0` | Enum: KEEP, REPLACE, UPDATE |
| WorkManager.enqueueUniqueWork | `(String, ExistingWorkPolicy, OneTimeWorkRequest)` | `androidx.work:work-runtime-ktx:2.9.0` | Enum: KEEP, REPLACE, APPEND, APPEND_OR_REPLACE |
| CoroutineWorker.setForeground | `(ForegroundInfo)` | `androidx.work:work-runtime-ktx:2.9.0` | `ForegroundInfo` uses `serviceType: Int` |
| TimePicker | `(TimePickerState, ...)` | `androidx.compose.material3:material3:1.3.0` | `is24Hour` passed to `rememberTimePickerState` |
| ActivityResultContracts.CreateDocument | `(String)` | `androidx.activity:activity-ktx:1.9.3` | Mime type constructor exists |
| java.time.* | `LocalDate.now()`, `ZonedDateTime.now()` | N/A | Requires core library desugaring |

## Blockers
- None. API probe compiles successfully.
