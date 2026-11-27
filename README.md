# Athena Launcher

A minimalist Android home launcher inspired by OLauncher. Android 16 and 17 only. MIT licensed.

Development is spec-driven: start with [CLAUDE.md](CLAUDE.md) and `specs/001-launcher-core/`.

## Screenshots

<table>
<tr>
<td align="center"><img src="docs/screenshots/home.png" width="200" alt="Home screen"><br>Home screen</td>
<td align="center"><img src="docs/screenshots/all-apps.png" width="200" alt="All apps"><br>All apps</td>
</tr>
</table>

## Building

Requirements: a JDK 17+ (Android Studio's bundled JDK works) and the Android 17 (API 37) SDK platform plus build-tools 37.0.0.

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties   # gitignored
./gradlew assembleDebug testDebugUnitTest lintDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. Install it on the Android 17 emulator (the only tested target) and choose Athena as the default home app.

## Tests

```bash
./gradlew testDebugUnitTest                      # JVM tests
./gradlew assembleDebug assembleDebugAndroidTest # build both APKs
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.anderslarm.athenalauncher.test/androidx.test.runner.AndroidJUnitRunner
```

Use `am instrument` rather than `connectedDebugAndroidTest`: Gradle uninstalls the app afterwards, which would wipe the emulator's home-app setting and your widgets. Reinstalling the app clears its home-app role, so set it again afterwards. The tests use their own widget provider and temporary storage, so they do not touch your widgets or settings.

Toolchain notes: AGP 9.x has built-in Kotlin (no separate `kotlin-android` plugin), and AGP 8.x does not work with Gradle 9.6+.
