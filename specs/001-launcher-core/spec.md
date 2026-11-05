# Spec 001 – Launcher Core

Status: Draft · Owner: Anders · Date: 2026-11-03

## 1. Summary
A minimalist Android home launcher in the spirit of OLauncher: a calm home screen with a short list of favourite apps (clock, date, widgets and Do Not Disturb alongside), fast search over all apps, and gesture shortcuts. Differences from OLauncher: app **icons** in search and the drawer, **1–2 hosted Android widgets** on the home screen, and a one-tap **Do Not Disturb** control.

## 2. Goals / Non-goals
**Goals**
- Replace the default home screen on Android 16 and 17.
- Be faster and quieter than a stock launcher.
- Let the user surface a little useful info (widgets) without clutter.

**Non-goals (v1)**
- Support for Android 15 or older.
- Built-in weather/clock data providers (use widgets instead; see §7).
- Icon packs, themes marketplace, folders, multiple home pages, wallpaper picker.
- Network access of any kind.
- Play Store distribution in v1 (sideload for testing first; Play Store is a possible future step if it works out).
- Double-tap to lock, web-search fallback, auto-launching apps from search.

## 3. User stories

### US1 – Home screen (P1)
As a user I see a clean home screen with my chosen favourite apps, the time/date, and my widgets, so I can launch what I use most with one tap.
- Acceptance: favourites list shows 0–8 apps (configurable), tapping launches the app; long-press opens a menu (see FR-012). Search and All apps are one tap away (later also by gesture, FR-050).

### US2 – Search and launch any app, with icons (P1)
As a user I can open search (swipe up or tap a search affordance), type a few letters, and see matching apps **with icons**, then launch one.
- Acceptance: results update per keystroke; keyboard opens automatically; an app only launches when the user taps its row, even if exactly one app matches (no auto-open).

### US3 – Widgets (P2)
As a user I can place one or two Android widgets (e.g. weather, calendar) on the home screen and remove or replace them.
- Acceptance: widget picker lists installed widgets; chosen widget renders, is interactive, survives reboot and launcher restart.

### US4 – Do Not Disturb toggle (P2)
As a user I can toggle Do Not Disturb with one tap from the home screen.
- Acceptance: control shows current state; tapping toggles; first use guides me to grant Notification Policy access; works without the permission being a blocker for other features.

### US5 – Gestures and shortcuts (P3)
As a user I can configure swipe-left / swipe-right / double-tap (and optionally swipe-down) to open an app or action.

### US6 – Hide apps and manage profiles (P3)
As a user I can hide apps from the drawer/search and see work-profile apps (if any) clearly marked.

## 4. Functional requirements

**Launcher basics**
- FR-001 App registers as a HOME launcher and can be chosen via the system default-home setting; a first-run screen explains and deep-links to it.
- FR-002 Home does not rotate-crash and survives configuration changes and process death with state restored.
- FR-003 Back on home does nothing (stays home); Home button returns to home and closes search/drawer.

**Home screen**
- FR-010 Show N favourite apps (0–8, default 5) as rows with the app's icon and label, left- or centre-aligned (setting). An empty slot shows a muted "Choose app" row; tapping it opens the app picker. A favourite whose app was uninstalled becomes an empty slot. Icons are full colour in v1; we should probably make them monochromatic later (see FR-021, §8). (Dropped and restored on 2026-11-04.)
- FR-011 Show clock and date (system locale/24h preference).
- FR-015 Clock size (setting, Settings → Home): 50–150 % in 10 % steps, default 100. Scales the time and date on the home screen only (the date never drops below 12 sp), on top of the text size (FR-028) and typeface size. Included in settings export/import.
- FR-014 Colours follow the system light/dark setting on every screen, including onboarding and menus: light is black text on a white background; dark is white text on a pure black background. System-bar icons switch to match, and the window background matches so nothing flashes on start. Widgets keep their own colours. Showing the system wallpaper is deferred and needs its own legibility handling. (Requested 2026-11-04; replaces the earlier "always white" rule.)
- FR-012 Long-press on a favourite: Replace, Remove, App info, Uninstall, Hide (hides from search/drawer only; the favourite stays). Long-press on an app row in search or the drawer: App info, Uninstall, Hide.
- FR-013 Edit favourites by tapping an empty slot, long-pressing a favourite → Replace, or the favourites count in Settings. Long-press on empty home space opens Settings (and "Add widget", FR-031, once widgets exist). Replace and empty-slot taps open the drawer in pick mode.

**Search & drawer**
- FR-020 Search over all launchable apps (user + work profiles), case-insensitive, diacritic-insensitive; ranks prefix > word-prefix > substring; ties by launch count (most used first) then alphabetical. A blank query shows no results.
- FR-021 Every result shows the app's icon (the app's own adaptive icon, full colour in v1) and label. Note: we should probably move to monochromatic/themed icons later (see §8); keep icon rendering behind a single `IconStyle` seam so this is a small change.
- FR-022 Full drawer is a scrollable alphabetical list with icons; same row component as search results.
- FR-023 Setting: auto-open keyboard on search (default on).
- FR-024 Search never launches an app automatically and has no web-search fallback; apps open only on tap. A query with no matches shows an empty state.
- FR-025 Icons load lazily and are cached; scrolling stays at the display refresh rate.
- FR-026 Icon style (setting, Appearance; default Original): **Original** = the app's own icon. **Themed** = the app's monochrome layer (Android themed-icon support, `AdaptiveIconDrawable.monochrome`) drawn in the text colour (black on light, white on dark) with no background; apps that do not provide one fall back to Grayscale. **Grayscale** = the app's own icon with colour removed and contrast reduced. The style applies everywhere icons appear (favourites, search, drawer, pickers) and follows the light/dark theme live. Widgets are not affected. Included in settings export/import (FR-061).
- FR-027 Typeface (setting, Appearance; default System): the system's built-in families (System default, Condensed, Serif, Monospace, Cursive, Casual) plus six bundled open-licence fonts: VT323, IBM Plex Mono, Space Mono, JetBrains Mono, Inter and Atkinson Hyperlegible (all SIL Open Font License 1.1). Bundled fonts live in the app (about 1.7 MB); nothing is downloaded at run time. Each must cover Swedish letters (å ä ö) and common punctuation. Applies to all launcher text and updates live; a system family the device lacks falls back to the system default. Included in settings export/import (unknown names fall back to System).
- FR-028 Text size (setting, Appearance): 80–140 % in 10 % steps, default 100 %, applied on top of the system font size (NFR-005 still holds at the system's 200 %, but the two multiply). Applies to all launcher text and updates live. Included in settings export/import.
- FR-029 Background button (Settings → Appearance): "Set wallpaper to black" in dark theme / "to white" in light theme. It asks for confirmation (it replaces the current home-screen wallpaper and Athena cannot restore the old one), then sets a solid colour matching the theme as the home-screen wallpaper (not the lock screen), and reports success or failure. Needs the install-time `SET_WALLPAPER` permission (no prompt, no network). Purpose: the system's go-home animation shows the wallpaper behind our launcher, which flashes unless it matches. Not automatic: it never changes the wallpaper unless the user taps it.

**Widgets**
- FR-030 Up to 2 widget slots; each slot is empty, or hosts one AppWidget.
- FR-031 Long-press empty home → "Add widget" → system/own picker (each entry shows the widget's grid size as columns×rows, e.g. 4×2, from the provider's declared target cells, else derived from its minimum size) → bind permission flow → optional widget configure activity → placed.
- FR-032 Long-press a widget → Replace / Remove. Settings lists each widget with Replace and Remove, plus a height slider for widgets that allow vertical resizing, within the provider's min/max and the FR-034 cap. Width always fills the screen. The long-press is intercepted before the widget sees it (plan §3.3).
- FR-033 Widgets persist across reboot, launcher update and process death; stale IDs (uninstalled provider) are cleaned up gracefully with a placeholder.
- FR-034 Layout: widgets sit between the clock and the favourites; combined widget height is capped (setting, default ≈ 40 % of screen) so the favourites remain visible.

**Do Not Disturb**
- FR-040 A Do Not Disturb pill is visible on the home screen without scrolling or opening a menu. By default it sits directly under the clock and date (it does not fit beside a full-size time on a phone-width screen); it can instead sit between Search and All apps (setting). Outlined when off, filled when on, and it names the mode and any timer end ("DND · Alarms only · until 11:40 AM").
- FR-041 Tap turns Do Not Disturb on in the selected mode (Priority only [default], Alarms only, Total silence) until turned off, or turns it off. The mode chosen in the long-press dialog becomes the selected mode.
- FR-042 Long-press opens a dialog: choose the mode and a timer (30 minutes / 1 hour / until tomorrow morning [07:00 local time] / until I turn it off). Timers end on time only with the optional "Alarms & reminders" access (`SCHEDULE_EXACT_ALARM`); without it Android may end them late, by up to about three quarters of their length (measured: a 2-minute timer ended ~90 s late). The dialog says so and links to the system page when a timer is chosen without that access, and Settings shows the state.
- FR-043 The pill shows the effective system state, including Do Not Disturb turned on elsewhere (quick settings, a schedule). Changes arrive by system broadcast, typically within a second (measured). Android gives each app its own Do Not Disturb mode ("Do Not Disturb (Athena Launcher)"), so Athena can only turn off what it started: if another mode keeps it on, the pill explains that instead of silently doing nothing.
- FR-044 Without Notification Policy access the pill reads "DND · set up"; tapping explains why and opens the system page where access is granted. No crash, and nothing else in the launcher depends on it.

**Gestures**
- FR-050 Configurable actions for swipe up, down, left, right and double-tap. Actions: open app, open search, open drawer, none. Defaults: up = drawer, down = search, double-tap = search, left/right = none. A gesture that starts inside a widget is left to the widget. Gestures never replace the on-screen buttons unless the user hides them in Settings (default: shown). No notification-shade action (no public API).
- FR-051 Double-tap to lock the screen is explicitly out of scope (no AccessibilityService or device-admin).

**Settings**
- FR-060 Settings screen with sections Home (alignment, favourites count, clock size, show home buttons), Gestures, Search (open keyboard automatically), Appearance (theme: follow system / light / dark; default follow system, FR-014), Do Not Disturb (mode, placement, exact timing), Widgets (height cap 30–60 % of the screen, default 40 %, plus per-widget replace/remove/height) and Hidden apps.
- FR-061 Export/import settings to a local JSON file (user-picked via system file picker). The file carries `app` = "athena-launcher" and a `version`; files from another app or a newer version are rejected with a message. Unknown keys are ignored and bad values fall back to defaults or are clamped. Widgets, launch counts and a running DND timer are not exported. Import asks for confirmation before replacing settings and applies at once.
- FR-062 Licences screen, opened from a "Open-source licences" entry in Settings (About): lists Athena Launcher (MIT), each bundled font with its copyright line and licence, and the Android/Kotlin libraries (Apache 2.0). Each entry expands to the full licence text, which ships in the app. Back returns to Settings. Any font or library added later must be listed here with its licence before it ships.

**Appearance bridge (shared with other Athena apps)**
- FR-070 The launcher publishes its appearance settings to sibling Athena apps (first user: Athena Podcasts) through a read-only content provider: authority `se.anders.athenalauncher.appearance`, one URI `content://se.anders.athenalauncher.appearance/appearance`, one row with `version` (1), `themeMode` (`System`/`Light`/`Dark`), `typeface` (the FR-027 names) and `textScalePercent` (FR-028). Nothing else is exposed: no apps, favourites, widgets, gestures or DND state. Access needs the custom permission `se.anders.athenalauncher.permission.READ_APPEARANCE` with `signature` protection, so only apps signed with the same key can read it (locally, the debug key shared by every project on this Mac). The provider is read-only: insert, update and delete are rejected. Observers are notified whenever one of the three values changes, so other apps can follow live. Values travel only between apps on the device (constitution §3), and nothing in the launcher depends on any other app being present.

## 5. Non-functional requirements
- NFR-001 Platforms: minSdk 36, target/compile 37. All testing runs on the Android 17 (API 37) emulator only (decision 2026-11-04); Android 16 is supported by `minSdk` but not tested in this project's workflow.
- NFR-002 Cold start to interactive < 500 ms; search keystroke latency < 100 ms with 300 apps.
- NFR-003 No `INTERNET` permission in v1; no third-party analytics/crash SDKs.
- NFR-004 Permissions requested only just-in-time (Constitution §5); install-time permissions with no prompt and no data access (`SET_WALLPAPER`, FR-029) are acceptable. Optional: Notification Policy access (DND), widget bind (system dialog), `REQUEST_DELETE_PACKAGES` (install-time, no prompt; needed for the Uninstall action), `ACCESS_NOTIFICATION_POLICY` (Do Not Disturb access, granted on a system page) and optional `SCHEDULE_EXACT_ALARM` (on-time DND timers), `QUERY_ALL_PACKAGES` is **avoided**: `LauncherApps` plus a `<queries>` entry for MAIN/LAUNCHER activities lists all apps (verified on the Android 17 emulator, 2026-11-04).
- NFR-005 Accessibility: TalkBack labels on all controls, touch targets ≥ 48 dp, font scaling to 200 % without clipping, sufficient contrast.
- NFR-006 Battery: no wake locks; no polling; DND state via listener/broadcast, not timers.
- NFR-007 Predictive back and edge-to-edge handled correctly.

## 6. Data & state
- Settings, favourites (ordered slots → app key), hidden apps, widget slot → widgetId mapping, launch counts: Jetpack DataStore (Proto or Preferences). Launch counts are local only and can be cleared.
- Apps are identified by `ComponentName` + `UserHandle` (so work-profile clones are distinct).

## 7. Weather & other info – recommendation
Do **not** build a weather provider in v1. Hosting real widgets gives weather, calendar, and more with zero network code and no API keys, and keeps NFR-003 intact. If we later want a native glanceable row (e.g. temp + icon), make it an opt-in feature in its own spec (002) with an explicit network permission and a keyless provider.

## 8. Out of scope but kept in mind
Monochromatic/themed app icons (likely wanted after v1, to match the calm aesthetic), icon packs, notification dots, folders, per-app rename, multiple pages, wallpaper, backup to cloud.

## 9. Decisions (resolved 2026-11-04)
- Name: **Athena Launcher**. A web search found no launcher of that name on Google Play (only unrelated icon packs and a device-info app); re-check the Play Store before any future publication. Fallback name: Hephaestus Launcher.
- Application id: `se.anders.athenalauncher` (proposal; only matters for signing/publishing, easy to change before first release).
- Licence: MIT.
- Distribution: sideload for testing; Play Store later, if it works out.
- No double-tap lock; no web-search fallback; no auto-open from search.
- DND default mode: Priority only.
- Do Not Disturb timers: keep the optional exact-alarm access (`SCHEDULE_EXACT_ALARM`) so timers end on time (decided 2026-11-04). Revisit before any Play Store release: Google Play restricts this permission and asks for a declaration, and timers still work approximately without it.
- Icons: the apps' own icons everywhere for now (home favourites, search, drawer); monochromatic icons are a likely follow-up.

## 10. Open questions
None currently.
