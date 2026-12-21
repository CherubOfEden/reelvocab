# Redesign API Notes

## R0.1 — DataStore Preferences (1.1.1)
- Artifact: `androidx.datastore:datastore-preferences`, version pinned at `datastore = "1.1.1"` in `gradle/libs.versions.toml`; already used by `app/src/main/kotlin/app/reelvocab/data/OnboardingStore.kt`.
- Added `implementation(libs.androidx.datastore.preferences)` to `core/data/build.gradle.kts`.
- Compile-only probes added in `core/data/src/main/kotlin/app/reelvocab/core/data/probe/ApiProbe.kt` (`probeDataStoreHandle`, `probeDataStoreRead`, `probeDataStoreWrite`). Never called at runtime.
- Signatures verified by compile probes:
  - `Context.preferencesDataStore(name: String, corruptionHandler: ReplaceFileCorruptionHandler<Preferences>? = null)` extension delegate returning `DataStore<Preferences>`
  - `ReplaceFileCorruptionHandler { emptyPreferences() }`, `emptyPreferences()`
  - `DataStore<Preferences>.data.first()`
  - `DataStore<Preferences>.edit(transform: suspend (MutablePreferences) -> Unit)`
  - `stringPreferencesKey(name: String): Preferences.Key<String>`
  - `intPreferencesKey(name: String): Preferences.Key<Int>`
