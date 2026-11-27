# Tasks 001 – Launcher Core

Order matters. Each task leaves the app building. `[P]` = can run in parallel with siblings. Tick when done.

## Phase 0 – Decisions & scaffold
- [x] T0.1 Resolve open questions (done 2026-11-04, see spec §9). No open questions remain.
- [x] T0.1b Add MIT `LICENSE` file
- [ ] T0.1c Re-check Play Store for "Athena Launcher" before any publication
- [x] T0.2 Create Gradle project: Kotlin DSL, version catalog, minSdk 36 / target 37, Compose, empty `MainActivity` — builds (see T0.5)
- [~] T0.3 CI: build + unit tests + lint on push written (`.github/workflows/ci.yml`); emulator tests (API 37 only) still commented out (NFR-001)
- [~] T0.4 `AppContainer` (empty) and edge-to-edge scaffold done; theme is system light/dark + dynamic colour, "black" option comes with T6.3
- [x] T0.5 First real build (2026-11-04): Android 17 SDK installed, versions bumped (AGP 9.5.0, Kotlin 2.4.21, Compose BOM 2026.09.00), Gradle wrapper generated; `assembleDebug testDebugUnitTest lintDebug` pass. Not yet run on a device/emulator.
- [~] T0.6 Emulator images installed and AVDs created (`Athena_API36`, `Athena_API37`). API 37: app installs, can be set as home role holder, and renders (verified 2026-11-04). Testing is on API 37 only (decision 2026-11-04); the `Athena_API36` AVD is unused.
- [x] T1.3b (done 2026-11-04: white text + shadow + 25 % scrim, light system-bar icons; only checked on one dark wallpaper) Legibility over the wallpaper: on the API 37 emulator the "Athena" text was black on a dark wallpaper (theme follows the system light/dark setting, not the wallpaper). Pick text/status-bar colours that stay readable over any wallpaper (e.g. light text + scrim, or wallpaper-luminance-aware).
- [x] T1.5 Light/dark theme (2026-11-04): black on white in light, white on pure black in dark, following the system setting; custom colour schemes (no dynamic colour), themed window background and system bars, every screen on theme colours. Checked on the API 37 emulator in both modes (home, menus, Settings, drawer, search); onboarding and widget picker use the same tokens but were not viewed in dark. The system splash colour is set to the same background (cold start showed a black first frame).

## Phase 1 – Be a launcher (US1 base) · FR-001..003
- [x] T1.1 Manifest HOME intent-filter, singleTask, back-consuming callback (verified on API 37 emulator)
- [x] T1.2 Onboarding screen: explain + `RoleManager` request for `ROLE_HOME`, with a system-settings fallback after a denied request (role dialog verified on API 37; fallback button not exercised)
- [x] T1.3 Home shell: clock/date header (FR-011) updated from time broadcasts, locale and 12/24 h aware; 3 unit tests. Favourites list arrives with T3.1.
- [~] T1.4 State restore (FR-002): current state is derived (role check on resume, clock recomputed), so nothing to restore yet; rotation/process-death not yet exercised. Revisit when search/widget/search state exists.

## Phase 2 – Apps, icons, search (US2) · FR-020..025
- [x] T2.1 Spike: app enumeration without `QUERY_ALL_PACKAGES` needs a `<queries>` MAIN/LAUNCHER entry (result recorded in plan §3.2)
- [x] T2.2 `AppRepository` with live `LauncherApps.Callback`, multi-profile support (profiles iterated, but only the single main profile was tested; live install/uninstall updates not yet exercised)
- [x] T2.3 `IconCache` + full-colour icon rendering behind an `IconStyle` seam (FR-021, FR-025)
- [ ] T2.3b (Later) Monochromatic/themed `IconStyle` option
- [x] T2.4 `SearchEngine` + unit tests (normalisation, ranking, recents) (FR-020)
- [x] T2.5 `SearchScreen` with `AppRow` (icon + label), auto keyboard; launch on tap only, never automatically (FR-023, FR-024)
- [x] T2.6 `DrawerScreen` alphabetical list, shared row (FR-022)
- [x] T2.7 Launch app + record launch count (local only); launching returns Athena to the home state
- [ ] T2.8 Perf check: 300-app list scroll + keystroke latency (NFR-002) — not done; the emulator only has ~20 apps

## Phase 3 – App actions and settings base (US1, US6) · FR-012
_Favourites were dropped, then restored, on 2026-11-04._
- [x] T3.0 `SettingsRepository` (DataStore Preferences, not Proto) with home alignment and hidden apps; persists across process restart (verified)
- [x] T3.2 Long-press menu on app rows in search and drawer: app info / uninstall / hide (FR-012). Verified: menu, Hide, App info. Uninstall opens the system flow but was not exercised.
- [x] T3.1 (verified on API 37 emulator: fill/replace/remove slots, tap launches, persists across restart, count stepper 5→3; unit tests for slot encoding; known cosmetic issue: the long-press menu is anchored to the row's left edge even in centre alignment) Favourites on home: icon + label rows (reuse `AppRow`), count 0–8 (default 5), empty-slot placeholder, tap launches; Replace/Remove via long-press, drawer pick mode, count stepper in Settings (FR-010, 012, 013)
- [x] T3.3 Long-press on empty home space → menu with Settings (Add widget joins in Phase 4); first Settings screen (alignment, hidden apps with Unhide). The menu is long-press only, so not yet accessible without touch gestures (revisit in T8.1).

## Phase 4 – Widgets (US3) · FR-030..034
- [x] T4.1 Spike (2026-11-04, API 37 emulator): hosting works. Findings in plan §3.3.
- [x] T4.2 `WidgetRepository` slot↔id mapping (2 slots, persists across force-stop; encoding unit-tested). Stale-id cleanup is coded in the ViewModel but not exercised (no provider was uninstalled).
- [x] T4.3 Own widget picker from `getInstalledProviders()` (FR-031): list with provider preview image, widget name and app name
- [x] T4.4 Bind-permission and configure-activity flows (system consent dialog, Clock's configure screen verified). The pending widget survives process death while a full-screen configure screen is open (verified by killing the process). Limit: if the process dies while the translucent consent dialog is showing, the result is dropped and the allocated id leaks (see plan §3.3).
- [x] T4.5 Widget slot UI: add, replace and remove (from the home menu, the widget's own long-press menu, or Settings), per-widget height slider in Settings for widgets that allow vertical resize, height cap per FR-034. Stale widgets are dropped when their app is gone (verified by disabling the Clock app). Not exercised: widgets with large or scrolling content, and the cap with two tall widgets.
- [x] T4.6 Widget tests (2026-11-04): 7 JVM tests (`WidgetRepositoryTest`: storage, height reset, stale cleanup, against a temporary DataStore) and 16 on-device tests on the API 37 emulator (`WidgetHostControllerTest` with a test-only provider, `WidgetSlotTest`, `InterceptLongPressTest`). Mutation-checked: removing the gesture consume makes the long-press tests fail. Not covered: the add/configure activity flow in `MainActivity` (system dialogs) and Settings UI, which stay manual.
- [x] T4.7 Widget picker shows each widget's grid size, e.g. 4×2 (FR-031). Unit-tested; the sizes on real providers are not yet checked on the phone.

## Phase 5 – Do Not Disturb (US4) · FR-040..044
- [x] T5.1 `DndRepository` (+ `DndSystem` interface), `DndController`, `DndTimer` (+ `DndAlarm`), `DndTimerReceiver`; settings for mode, placement and timer end
- [x] T5.2 `DndPill` + tap toggle + needs-access state and dialog (FR-040, 041, 044); also the "still on, another mode keeps it on" dialog (FR-043)
- [x] T5.3 Spike (2026-11-04): Modes API has no timer, AlarmManager chosen; measured inexact lateness led to optional exact-alarm access (plan §3.4)
- [x] T5.4 Long-press dialog: mode + timer, with the exact-timing hint (FR-042); Settings section for mode, position and timer accuracy
- [x] T5.5 Tests: 31 JVM tests (mode mapping, timer end times incl. DST and time zones, stored-timer rules, controller with a fake system/alarm incl. "another mode keeps DND on") and 10 on-device tests, one of which skips itself (real `NotificationManager`, truly external changes via `cmd notification set_dnd`, access loss, alarm registration, end-to-end alarm → receiver → DND off, exact timing when access is granted from outside)
- Verified on the API 37 emulator: no-access state and dialog, system access page, tap on/off, long-press dialog, 30-minute alarms-only timer (alarm registered), DND turned on elsewhere, Open settings (Modes page), exact-alarm page, Settings section, Top and Bottom placement, Left and Centre alignment, light and dark. Not verified: the QS tile itself (shell commands stood in), an alarm firing while the device is in Doze, a reboot with a running timer, and a real device.
- 2026-11-18: timers removed for the Play Store (no `SCHEDULE_EXACT_ALARM`): `DndTimer`, `DndTimerReceiver`, the timer dialog section, the accuracy hint and the e2e timer test are gone; see FR-042. (Earlier notes above describe the old design.) Old known gap: the on-device e2e test for exact timing skips itself unless access is granted from outside (changing it in-process kills the test process); changing the mode with a timer running only applies via the dialog; the CI job for on-device tests is still not wired.

## Phase 6 – Gestures & settings (US5) · FR-050, FR-060, FR-061
- [x] T6.1 Gesture detector (swipe up/down/L/R, double-tap) with widget-bounds exclusion — JVM `GesturesTest`, on-device `HomeGesturesTest` (9), checked by hand on the emulator
- [x] T6.2 Gesture action picker (open app/search/drawer/none) — verified on the emulator
- [x] T6.3 Full settings screen (FR-060), including the light/dark override — verified on the emulator (cap stepper clamps 30–60, keyboard toggle, live theme change)
- [x] T6.4 Export/import settings JSON via SAF (FR-061) — JVM `SettingsBackupTest`; export, rejected foreign file and confirmed import checked through the system picker on the emulator

## Phase 7 – Hidden apps & profiles (US6)
- [x] T7.1 Hidden apps list + management screen (done early, in Settings)
- [ ] T7.2 Work-profile badge, quiet-mode handling

## Phase 8 – Polish & release
- [~] T8.1 Accessibility pass (NFR-005): done — roles and long-press labels on rows, flexible row heights, muted-text contrast raised to ≥ 4.5:1, search field label, home-menu label; 200 % font and 48 dp targets checked on every screen on the emulator (only the Chrome widget's own controls are smaller). Not done: a spoken TalkBack walkthrough (TalkBack is installed on the emulator but was not run)
- [x] T8.2 Predictive back + edge-to-edge verification (NFR-007) — target 37 enables predictive back by default; back from search, drawer and Settings returns home and back on home stays; bars checked in both themes
- [~] T8.3 Macrobenchmark: cold start < 500 ms (NFR-002) — paused: emulator timings are unusable (2.8–5.9 s Displayed with the host under heavy load); measure on a real phone instead (`am start -W` or the logcat `Displayed` line), plus search latency with ~300 apps
- [~] T8.6 Icon styles Original / Themed / Grayscale (FR-026), as a setting — built, settings and backup covered by JVM tests, installed on the Pixel; waiting for a visual check of how Themed and Grayscale look on a real screen
- [~] T8.7 Typeface and text-size settings (FR-027, FR-028) — built; settings and backup covered by JVM tests; installed on the Pixel, not yet looked at on screen
- [x] T8.8 "Set wallpaper" button in Settings (FR-029) — confirm dialog and result checked on the emulator; installed on the Pixel (not tapped there, its wallpaper is already black)
- [x] T8.9 Bundled typefaces (FR-027): VT323, IBM Plex Mono, Space Mono, JetBrains Mono, Inter, Atkinson Hyperlegible, fetched from the google/fonts repository on 2026-11-04; Swedish-letter coverage checked. Checked on the Pixel: all six render, with bold headings. VT323 draws small, so it gets a 1.3× size correction.
- [x] T8.10 Licences screen (FR-062) with the licence texts in `assets/licenses/`; a JVM test checks every listed licence file exists and none is unlisted. Licence text is reflowed for the phone. Checked on the Pixel. The Do Not Disturb, theme and icon chip rows now wrap instead of breaking words.
- [ ] T8.4 `docs/manual-qa.md` run on the Android 17 emulator
- [ ] T8.5 Signed release APK for sideloading + README (Play Store packaging deferred)
  - README note: on Pixels with gesture navigation the Pixel Launcher still plays the "go home" animation over the wallpaper, which can flash briefly before Athena appears. A solid black wallpaper hides it (confirmed on a Pixel 10 Pro, Android 17).

## Phase 9 – Appearance bridge (FR-070)
- [x] T9.1 Spec (FR-070), plan §3.8 and tasks for the bridge (2026-11-05)
- [x] T9.2 (2026-11-05) `AppearanceProvider`, signature permission and manifest entries; pure `appearanceRow` with 3 JVM tests
- [x] T9.3 (2026-11-05) Change notifications from `AthenaApplication`
- [~] T9.4 (2026-11-05) Verified end to end on the API 37 emulator: Athena Podcasts read the launcher's values and followed a typeface change live (permission granted by the shared debug key). Installed on the Pixel together with Athena Podcasts (permission granted there); not yet looked at on the phone

## Suggested MVP cut
Phases 0–3 = usable launcher with icons and search. Then 5 (DND, small and high value), then 4 (widgets, highest risk – the T4.1 spike is done and succeeded).
- [x] T8.11 Clock size setting (FR-015), Settings → Home. Checked at 150 % and 50 % on the emulator; installed on the Pixel but not viewed there (it was locked). Font sizes are scaled directly because a density override barely enlarges large text (Android's non-linear font scaling).
