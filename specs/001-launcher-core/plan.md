# Plan 001 – Launcher Core

Implements `spec.md`. Constrained by `.specify/memory/constitution.md`.

## 1. Stack
| Concern | Choice | Why |
|---|---|---|
| Language/UI | Kotlin, Jetpack Compose (Material 3) | Constitution §6 |
| Build | Gradle Kotlin DSL, version catalog, AGP current stable | |
| SDK | minSdk 36, target/compile 37 | Constitution §4 |
| State | ViewModel + StateFlow, unidirectional | |
| Persistence | Jetpack DataStore (Preferences) | Typed, async, no SQL needed |
| DI | Manual constructor injection (`AppContainer`) | Small app; avoids Hilt/KSP cost |
| Images | Own `IconCache` (LruCache of ImageBitmap) | `LauncherApps` icons are Drawables; no need for Coil |
| Tests | JUnit5 + Turbine (unit), AndroidX Test + Compose UI test (instrumented) | |

## 2. Module layout
Single Gradle module `app` at first; packages enforce boundaries so it can be split later.

```
se.anders.athenalauncher
├─ MainActivity            (HOME, singleTask, edge-to-edge)
├─ core/        AppContainer, dispatchers, Result types
├─ data/
│   ├─ apps/    AppRepository (LauncherApps + LauncherApps.Callback), AppInfo, IconCache
│   ├─ settings/ SettingsRepository (DataStore Preferences)
│   ├─ widgets/ WidgetRepository (slot ↔ widgetId)
│   └─ dnd/     DndRepository (NotificationManager wrapper)
├─ domain/      SearchEngine, DndUseCases (favourites live in SettingsRepository)
├─ ui/
│   ├─ home/    HomeScreen, FavouritesList, ClockHeader, DndPill, WidgetSlot
│   ├─ search/  SearchScreen, AppRow
│   ├─ drawer/  DrawerScreen
│   ├─ settings/
│   ├─ onboarding/ SetDefaultHome
│   └─ theme/
└─ system/      GestureDetector, WidgetHostController
```

## 3. Key technical decisions

### 3.1 Home launcher registration (FR-001..003)
- `MainActivity` with intent-filter `MAIN` + `HOME` + `DEFAULT`, `launchMode="singleTask"`, `excludeFromRecents` false.
- Detect default via `RoleManager` (`ROLE_HOME`); request with `createRequestRoleIntent`.
- Back on home: `OnBackPressedCallback` consuming the event. Home intent while open → `onNewIntent` resets to home state.

### 3.2 App list and icons (FR-020..025)
- `LauncherApps.getActivityList(null, userHandle)` for each `UserManager.userProfiles`; `LauncherApps.Callback` keeps the list live on install/uninstall/update/suspend.
- Icons via `LauncherActivityInfo.getIcon(0)` / `getBadgedIcon`, full colour in v1. Rendering sits behind an `IconStyle` seam with three implementations (FR-026): Original, Themed (`AdaptiveIconDrawable.monochrome` tinted with the text colour, grayscale fallback) and Grayscale (`ColorMatrix`: saturation 0, contrast 0.75). `IconCache` keys include the style id, and the active style is switched at runtime when the setting or the theme changes. Render to bitmap once at row size, cache keyed by `(ComponentName, UserHandle, sizePx, themed)`; invalidate on package change.
- Permission: avoid `QUERY_ALL_PACKAGES`. **Spike result (T2.1, API 37 emulator):** `LauncherApps.getActivityList` alone returned only 3 of ~20 launchable apps, even with Athena as the home role holder, so package visibility filtering applies. Declaring `<queries><intent>` MAIN + LAUNCHER in the manifest fixed it (full list returned). **Verify on the API 37 emulator (task T2.1).**
- Search: results are display-only until tapped (FR-024); no auto-launch path exists in the code. Normalise labels (NFD, strip diacritics, lowercase) once into an index; rank per FR-020; run on `Dispatchers.Default`, debounced to 0 ms (per keystroke) with `collectLatest`.

### 3.3 Widgets (FR-030..034)
- `AppWidgetHost(context, HOST_ID)`; `startListening()` in `onStart`, `stopListening()` in `onStop`.
- Flow: `allocateAppWidgetId()` → `bindAppWidgetIdIfAllowed()`; if false → `ACTION_APPWIDGET_BIND` activity result → if provider has `configure` → `ACTION_APPWIDGET_CONFIGURE` via `startAppWidgetConfigureActivityForResult` → persist slot.
- Picker: v1 uses own Compose list built from `AppWidgetManager.getInstalledProviders()` (with preview images, grouped by app) – avoids the restricted system picker intent.
- Rendering: `AndroidView { AppWidgetHostView }` inside a Compose slot; size via `updateAppWidgetSize` using provider min/max in dp.
- Cleanup: on load, drop slots whose widgetId is invalid or provider was removed; `host.deleteAppWidgetId`.
- Risk: widgets inside Compose scrolling/gesture contexts. Mitigation: widget slots are non-scrolling; home-level swipe gestures are disabled over widget bounds.
- **Spike result (T4.1, API 37 emulator):**
  - `AndroidView` + `AppWidgetHost.createView` renders widgets live inside the Compose home screen; taps are delivered to the widget (Calendar opened the account flow, Clock opened the Clock app).
  - `getInstalledProviders()` lists every widget with no extra manifest `<queries>`, and `bindAppWidgetIdIfAllowed` returns false for a new host, so the system "Create widget" consent dialog always appears first. No manifest permission is needed.
  - Configure flow works through `startAppWidgetConfigureActivityForResult` and `onActivityResult` (Clock face picker).
  - Sizing: provider sizes are in pixels. The widget is given the slot size via `updateAppWidgetSize(Bundle, List<SizeF>)` (the old four-int overload is deprecated). Widgets render at the slot size we choose; the Clock widget stayed small and centred inside a full-width slot.
  - Long-press on a widget is consumed by the widget itself (it would open its app). Resolved by `Modifier.interceptLongPress`, which detects the long press in Compose's Initial pointer pass, shows our Replace/Remove menu and consumes the rest of the gesture so the widget gets a cancel. Taps and drags still reach the widget.
  - Resize: `AppWidgetProviderInfo.minResizeHeight` / `maxResizeHeight` / `resizeMode` give the bounds; the chosen height is stored per slot and the widget is told the new size, and re-lays itself out (Analog clock verified).
  - Process death: the pending widget (slot + id) is kept in `SavedStateHandle`. Verified by killing the process while the Clock widget's full-screen configure screen was open. If the process dies while the translucent consent dialog is open, Android has not saved Athena's state (it is paused, not stopped) and the result is dropped. That cannot be fixed from our side and is unlikely, since a visible activity's process is not normally killed.
  - Uninstalled or disabled provider: the slot is cleared at start-up (verified by disabling the Clock app).
  - Not verified: a widget with real, scrolling data (Calendar had no account on the emulator), and the widget service after a real reboot.

### 3.4 Do Not Disturb (FR-040..044)
- `DndSystem` / `DndRepository`: `NotificationManager.isNotificationPolicyAccessGranted` gate (else `ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS`); `setInterruptionFilter(PRIORITY | ALARMS | NONE)` ↔ `ALL`; the live status comes from `ACTION_INTERRUPTION_FILTER_CHANGED` and `..._ACCESS_GRANTED_CHANGED` broadcasts, no polling.
- `DndController` ties the system state, the stored timer end (settings) and the alarm together; `reconcile()` runs at start-up, on resume and when the alarm fires, and is safe to repeat. Pure rules (mode mapping, timer end times, what to do with a stored timer) live in `domain/Dnd.kt` and are unit-tested.
- **Modes (Android 15+) change what "off" means.** An app's `setInterruptionFilter` creates an implicit mode named after the app. DND is on while any mode is on, so Athena can only end its own. `turnOff()` therefore re-reads the effective state and returns `StillOnElsewhere` when something else keeps it on, and the UI explains that.
- **Timers (spike T5.3, decided):** the Modes API (`AutomaticZenRule`) has no duration or end time; its state is set by the owning app through `setAutomaticZenRuleState`, so the app would still need its own scheduler, and it would add a second mode next to the system's DND. So: `AlarmManager`. `setExactAndAllowWhileIdle` when the user has granted the optional `SCHEDULE_EXACT_ALARM` access, otherwise `setAndAllowWhileIdle`. Measured on the emulator: without exact access a 2-minute timer ended ~90 s late (the alarm's window is ~75 % of its length: +22 min for a 30-minute timer); with it a 60-second timer ended within 10 s; short (8 s) timers are prompt either way. Alarms do not survive a reboot, so a running timer is re-armed on start-up.
- Placement: `DndPill` under the clock/date, or between Search and All apps. Beside a full-size time it made the time wrap.

### 3.5 Gestures (FR-050/051)
- Compose `pointerInput` with a custom fling detector at the home root; thresholds from `ViewConfiguration`.
- Notification shade: no public API for non-system apps without accessibility; treat as optional / hidden if unavailable.
- Lock screen: out of scope (no AccessibilityService).

### 3.6 Settings & state (FR-060/061, §6 of spec)
- A `Settings` data class stored in DataStore Preferences; `SettingsRepository` exposes `Flow<Settings>`, typed setters and `replaceAll` (used by import; leaves the DND timer alone). Preferences, not Proto: a flat set of keys needs no schema compiler.
- Export/import: Storage Access Framework (`CreateDocument`/`OpenDocument`), JSON via kotlinx-serialization (dependency justified: stable, small).

### 3.8 Appearance bridge (FR-070)
- `AppearanceProvider : ContentProvider`, `exported=true`, guarded by `readPermission` = `com.anderslarm.athenalauncher.permission.READ_APPEARANCE` (declared in the manifest with `protectionLevel="signature"`). `query()` returns a one-row `MatrixCursor` built by the pure `appearanceRow(Settings)`; the settings come from the existing DataStore through `runBlocking` on the binder thread (a single small read). `insert`/`update`/`delete` throw `UnsupportedOperationException`; any other URI returns no rows.
- Change notifications: `AthenaApplication` collects the three values (`distinctUntilChanged`) and calls `contentResolver.notifyChange(APPEARANCE_URI, null)`, so a client's `ContentObserver` fires when the user changes theme, typeface or text size.
- Decision: a content provider, not a shared file or `Settings.System` (those need storage or WRITE_SETTINGS permissions). Same-key signing is automatic for debug builds made on one machine; release builds of both apps must use one keystore (T8.5).
- Client side lives in the Athena Podcasts project (its plan §3.7).

### 3.7 Edge cases to handle
- Work profile apps (badge overlay, quiet mode → disabled rows).
- Locale/24h change, font scale 200 %, dark/light switching.
- Process death during widget bind flow.

## 4. Dependencies (justify each)
androidx.core, activity-compose, lifecycle-viewmodel-compose, compose BOM + material3, datastore (preferences), kotlinx-serialization-json, junit5, turbine. Nothing else without a plan amendment.

## 5. Testing strategy
- Unit: SearchEngine ranking/normalisation, favourite-slot encoding, DND state mapping, settings migrations.
- Instrumented: set-as-home role flow, widget bind/config/persist (use a test widget), DND toggle with policy access granted via `adb shell cmd notification allow_dnd`, work-profile listing.
- Manual checklist `docs/manual-qa.md`: reboot persistence, rotation, TalkBack, 200 % font, gesture conflicts, Android 17 emulator only (decision 2026-11-04).
- **Test tooling on Android 17 (found 2026-11-04):** (1) `cmd appwidget grantbind` does not exist on the API 37 image, so tests bind widgets with `UiAutomation.adoptShellPermissionIdentity(BIND_APPWIDGET)` around the call. (2) The Compose UI test rule (`ui-test-junit4` 1.12.1) fails to start (`InputManager.getInstance` missing), so Compose tests host content in a plain `ComponentActivity`, inject touches with `UiAutomation.injectInputEvent`, and read/click menus through the accessibility tree (Compose does not implement `findAccessibilityNodeInfosByText`, so the tree is walked by hand). Revisit when a newer Compose test library supports API 37.
- Performance: Macrobenchmark for cold start and search scroll jank.

## 6. Risks
| Risk | Impact | Mitigation |
|---|---|---|
| Widget hosting in Compose quirks | High | Spike early (T3.1) before building polish |
| App visibility rules (verified on 17 only) | Med | Verify in T2.1; fall back to documented launcher exemption |
| Inexact alarms end DND timers late | Med | Optional exact-alarm access, UI hint, measured (§3.4) |
| Untested behaviour on Android 16 (minSdk 36) | Med | Accepted: all testing is on the Android 17 emulator only; revisit before any public release |
