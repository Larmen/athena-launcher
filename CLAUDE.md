# Android Launcher

A minimalist, OLauncher-inspired Android home launcher (Kotlin + Jetpack Compose).

## Spec-driven workflow
Read in this order before changing anything:
1. `.specify/memory/constitution.md` – principles that always apply
2. `specs/001-launcher-core/spec.md` – what and why (user stories, requirements)
3. `specs/001-launcher-core/plan.md` – how (architecture, APIs, decisions)
4. `specs/001-launcher-core/tasks.md` – ordered work; tick items when done

Rules:
- Do not implement behaviour that is not in `spec.md`. If something is missing or ambiguous, update the spec (or add to "Open questions") first.
- Work task by task, in order; each task should leave the app building.
- Requirement IDs (FR-xxx, NFR-xxx) are referenced from tasks and tests. Keep them stable.
- Mark spec items `[NEEDS CLARIFICATION]` rather than guessing.

## Targets
- minSdk 36 (Android 16), target/compile 37 (Android 17).
- Kotlin, Compose, single activity, DataStore for settings. No network permission.

## Conventions
- App name: Athena Launcher. Package / application id: `com.anderslarm.athenalauncher`. Licence: MIT.
- Search never auto-launches an app; apps open on tap only.
- Don't copy code from OLauncher (GPL-3.0); use it only as a design reference.
