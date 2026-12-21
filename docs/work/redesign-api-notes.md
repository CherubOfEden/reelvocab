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

## R1.2 — Material3 navigation drawer (Compose BOM 2024.12.01 / material3-android 1.3.1)
- Verified against `material3-android-1.3.1-sources.jar` (`commonMain/androidx/compose/material3/NavigationDrawer.kt`) and compile-only probes in `app/src/main/kotlin/app/reelvocab/navigation/AppShellApiProbe.kt` (never called at runtime).
- `enum class DrawerValue { Closed, Open }`
- `@Composable fun rememberDrawerState(initialValue: DrawerValue, confirmStateChange: (DrawerValue) -> Boolean = { true }): DrawerState`
- `DrawerState.isOpen: Boolean`; `suspend fun DrawerState.open()`; `suspend fun DrawerState.snapTo(targetValue: DrawerValue)`; `suspend fun DrawerState.close()`
- `@Composable fun ModalNavigationDrawer(drawerContent: @Composable () -> Unit, modifier: Modifier = Modifier, drawerState: DrawerState = rememberDrawerState(DrawerValue.Closed), gesturesEnabled: Boolean = true, scrimColor: Color = DrawerDefaults.scrimColor, content: @Composable () -> Unit)`
- `@Composable fun ModalDrawerSheet(drawerState: DrawerState, modifier: Modifier = Modifier, drawerShape: Shape = DrawerDefaults.shape, drawerContainerColor: Color = DrawerDefaults.modalContainerColor, drawerContentColor: Color = contentColorFor(drawerContainerColor), drawerTonalElevation: Dp = DrawerDefaults.ModalDrawerElevation, windowInsets: WindowInsets = DrawerDefaults.windowInsets, content: @Composable ColumnScope.() -> Unit)`

## R1.3 — Material3 drawer item (Compose BOM 2024.12.01 / material3-android 1.3.1)
- Verified against `material3-android-1.3.1-sources.jar` (`commonMain/androidx/compose/material3/NavigationDrawer.kt`) and compile-only probe `AppShellApiProbe.probeNavigationDrawerItem` (never called at runtime).
- `@Composable fun NavigationDrawerItem(label: @Composable () -> Unit, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, icon: (@Composable () -> Unit)? = null, badge: (@Composable () -> Unit)? = null, shape: Shape = NavigationDrawerTokens.ActiveIndicatorShape.value, colors: NavigationDrawerItemColors = NavigationDrawerItemDefaults.colors(), interactionSource: MutableInteractionSource? = null)`
- `@Composable fun NavigationDrawerItemDefaults.colors(selectedContainerColor: Color = ..., unselectedContainerColor: Color = Color.Transparent, selectedIconColor: Color = ..., unselectedIconColor: Color = ..., selectedTextColor: Color = ..., unselectedTextColor: Color = ..., selectedBadgeColor: Color = selectedTextColor, unselectedBadgeColor: Color = unselectedTextColor): NavigationDrawerItemColors`

## R1.4 — Notifications
- No new external library APIs were added for R1.4. The notification center reuses existing Material3, Compose, Room, Hilt, Coroutines Flow and java.time APIs already verified in earlier slices; no new compile-only probe is required.

## R1.5 — Spotlight guide
- Compile-only probes added in `app/src/main/kotlin/app/reelvocab/guide/SpotlightApiProbe.kt` (`probeSpotlightLayer`, `probeClearCutout`, `probeTouchBlocking`); never called at runtime.
- Signatures verified by the probes:
  - `Modifier.graphicsLayer(compositingStrategy: CompositingStrategy = ...)` with `CompositingStrategy.Offscreen`
  - `DrawScope.drawRoundRect(color, topLeft, size, cornerRadius, blendMode = BlendMode.Clear)`
  - `Modifier.semantics { liveRegion = LiveRegionMode.Polite; contentDescription = ... }`
  - `CompositionLocalProvider(LocalGuideTargetRegistry provides registry)`
  - `PointerInputScope.awaitPointerEventScope { awaitPointerEvent(); PointerInputChange.consume() }`
