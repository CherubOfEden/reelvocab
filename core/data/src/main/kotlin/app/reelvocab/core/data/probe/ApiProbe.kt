package app.reelvocab.core.data.probe

import android.content.Context
import android.content.pm.ServiceInfo
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import android.os.Build
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first

/**
 * Compile-only API probe for Phase 6.
 * Never called at runtime.
 *
 * Blockers found during trace (not added to core/data/build.gradle.kts per X0 scope):
 * - WorkManager (`androidx.work:work-runtime-ktx`) and Hilt-Work (`androidx.hilt:hilt-work`)
 *   are NOT declared in gradle/libs.versions.toml or core/data/build.gradle.kts.
 * - `androidx.activity:activity-compose` / `androidx.compose.material3:material3` are NOT
 *   declared in core/data/build.gradle.kts (Compose Material3 TimePicker is in feature:settings/app).
 * - Core library desugaring (`isCoreLibraryDesugaringEnabled = true` + `desugar_jdk_libs`)
 *   is NOT enabled in app/build.gradle.kts or core/data/build.gradle.kts. Note that minSdk = 29
 *   already includes java.time (added in API 26), so java.time.* compiles natively on minSdk 29
 *   without desugaring.
 *
 * DataStore path pattern:
 * - `context.dataStoreFile("<name>").absolutePath` -> `files/datastore/<name>.preferences_pb`
 *   (requires `androidx.datastore:datastore-preferences` in the module; currently in app/build.gradle.kts).
 *
 * SQLite VACUUM INTO constraint:
 * - `VACUUM INTO` requires SQLite 3.27.0+, which ships on Android 11 (API 30+) only.
 *   Since minSdk = 29 (Android 10 ships SQLite 3.22), `VACUUM INTO` cannot be used unconditionally
 *   on API 29 without a file-copy fallback (checkpoint WAL + copy DB file).
 */
private val Context.apiProbeDataStore by preferencesDataStore(
    name = "api_probe",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

internal object ApiProbe {

    // 1. BLOCKER: WorkManager not in gradle/libs.versions.toml or core/data dependencies yet.
    //    Target signature: WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(name, ExistingPeriodicWorkPolicy.KEEP, request)
    fun probeWorkManagerPeriodicMissing() = Unit

    // 2. BLOCKER: WorkManager not in gradle/libs.versions.toml or core/data dependencies yet.
    //    Target signature: WorkManager.getInstance(ctx).enqueueUniqueWork(name, ExistingWorkPolicy.REPLACE, request)
    fun probeWorkManagerUniqueMissing() = Unit

    // 3. BLOCKER: WorkManager not in core/data yet; ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC probed here.
    fun probeDataSyncServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }

    // 4. BLOCKER in core:data (no Compose/Material3 dependency in core:data).
    //    Verified already compiling in app/feature:settings (Compose BOM 2024.12.01 / Material3 1.3.1):
    //    ReminderTimePickerDialog uses rememberTimePickerState(initialHour, initialMinute, is24Hour) + TimePicker(state).
    fun probeTimePickerInSettingsOnly() = Unit

    // 5. BLOCKER in core:data (androidx.activity not in core:data; pinned 1.9.3 in libs.versions.toml, used in feature:settings).
    //    Signature: ActivityResultContracts.CreateDocument("application/zip")
    fun probeCreateDocumentInFeatureSettingsOnly() = Unit

    // 6. java.time compiles natively on minSdk 29 (API 26+ platform APIs; no desugaring configured).
    fun probeJavaTime(): Triple<LocalDate, ZonedDateTime, ZoneId> {
        val utc = ZoneId.of("UTC")
        return Triple(LocalDate.now(), ZonedDateTime.now(utc), utc)
    }

    // 7. SQLite VACUUM INTO requires API 30+ (SQLite 3.27+); minSdk 29 has SQLite 3.22. Do NOT run at runtime.
    fun probeVacuumIntoNote(): String = "VACUUM INTO requires API 30+ (SQLite 3.27+)"

    // 8. DataStore file pattern: context.dataStoreFile("<name>").absolutePath -> files/datastore/<name>.preferences_pb
    fun probeDataStorePathPattern(name: String): String = "files/datastore/$name.preferences_pb"

    // 9. HTTP client: standard library java.net.HttpURLConnection (no Retrofit/OkHttp/Ktor in project).
    fun probeHttpClient(url: String): HttpURLConnection =
        URL(url).openConnection() as HttpURLConnection

    // 10. DataStore Preferences 1.1.1 (pinned in gradle/libs.versions.toml; same API as app OnboardingStore).
    fun probeDataStoreHandle(context: Context): DataStore<Preferences> = context.apiProbeDataStore

    suspend fun probeDataStoreRead(context: Context): String? =
        context.apiProbeDataStore.data.first()[stringPreferencesKey("probe")]

    suspend fun probeDataStoreWrite(context: Context, value: String) {
        context.apiProbeDataStore.edit { prefs ->
            prefs[stringPreferencesKey("probe")] = value
            prefs[intPreferencesKey("probe_count")] = 1
        }
    }
}
