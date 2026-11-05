# Launcher Constitution

Non-negotiable principles. Specs, plans and code must comply; if one cannot, amend this file first.

## 1. Calm by default
The home screen is quiet: no badges, no feeds, no ads, no animations that exist only to decorate. Anything that adds visual noise must be opt-in.

## 2. Fast and light
- Cold start to interactive home screen: < 500 ms on a mid-range device.
- App drawer/search results respond to a keystroke in < 100 ms with 300+ apps installed.
- No background services beyond what Android requires for the features the user has enabled.

## 3. Private and offline
- No analytics, no crash-reporting SDKs, no network permission in v1.
- All settings and state stay on device. Backup is user-initiated export only.
- If a future feature needs network (e.g. built-in weather), it is opt-in and documented in the spec first.

## 4. Latest two Android versions only
- `minSdk` = API 36 (Android 16), `targetSdk`/`compileSdk` = API 37 (Android 17).
- Bump these when a new Android release ships; drop the oldest. No compatibility shims for older versions.

## 5. Minimal permissions, asked just in time
Request a permission only when the user triggers the feature that needs it, with a one-screen explanation. Never at first launch. Launcher must be fully usable without any optional permission.

## 6. Modern, boring Android
Kotlin, Jetpack Compose, single-activity, unidirectional data flow, AndroidX/Jetpack libraries over third-party ones. Every new dependency needs a one-line justification in `plan.md`.

## 7. Spec first
No feature code without a spec section and tasks. Changes in behaviour update `spec.md` in the same commit.

## 8. Own the code
Fresh implementation. OLauncher (GPL-3.0) is inspiration only: do not copy its source, assets or strings. Third-party libraries must have licences compatible with the project's chosen licence.

## 9. Tested where it hurts
Unit tests for domain logic (search ranking, hidden apps, DND state mapping). Instrumented tests for launcher-specific flows (set as home, widget bind, work profile). Manual checklist for device-specific behaviour.
