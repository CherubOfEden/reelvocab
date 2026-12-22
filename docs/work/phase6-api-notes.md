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

## WorkManager (H4a — pinned 2.9.1)

| API | Verified signature | Notes |
|---|---|---|
| PeriodicWorkRequest.Builder | `(Class<out ListenableWorker>, long repeatInterval, TimeUnit repeatIntervalTimeUnit, long flexInterval, TimeUnit flexIntervalTimeUnit)` | flex set via this 5-arg constructor; there is NO `setFlexPeriod` and NO 4-arg `(Class, long, long, TimeUnit)` form |
| PeriodicWorkRequest.Builder | `(Class<out ListenableWorker>, long repeatInterval, TimeUnit)` | basic periodic |
| PeriodicWorkRequest.Builder | `(Class<out ListenableWorker>, Duration)`, `(Class, Duration repeatInterval, Duration flexInterval)` | Duration overloads exist |
| Constraints.Builder | `.setRequiredNetworkType(NetworkType).setRequiresBatteryNotLow(Boolean).build()` | `NetworkType.CONNECTED` |
| WorkRequest.Builder.setBackoffCriteria | `(BackoffPolicy, long, TimeUnit)` | `BackoffPolicy.EXPONENTIAL` |
| WorkManager.enqueueUniquePeriodicWork | `(String, ExistingPeriodicWorkPolicy, PeriodicWorkRequest)` | `ExistingPeriodicWorkPolicy.KEEP` |
| OneTimeWorkRequest.Builder.setInitialDelay | `(long, TimeUnit)` | |
| WorkManager.enqueueUniqueWork | `(String, ExistingWorkPolicy, OneTimeWorkRequest)` | `ExistingWorkPolicy.REPLACE` |
| ForegroundInfo | `(int notificationId, Notification, int serviceType)` | `ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC` (API 29+) |
| @HiltWorker + assisted | `androidx.hilt.work.HiltWorker`, `dagger.assisted.Assisted`, `dagger.assisted.AssistedInject` | types compile; ProbeWorker intentionally NOT annotated |
| WorkManager.getWorkInfosForUniqueWork | `(String) -> ListenableFuture<List<WorkInfo>>` | `.get()` used on IO dispatcher; `ReminderDiagnosticsApiProbe.probeWorkInfos` |
| WorkInfo.getNextScheduleTimeMillis | `() -> long` | Added in WorkManager 2.9.0; returns `Long.MAX_VALUE` unless `ENQUEUED`; `ReminderDiagnosticsApiProbe.probeNextScheduleTime` |
