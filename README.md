# GRUMP — v0.4.0

**General Response Unit for Media Pessimism.** A small, disappointed goblin who lives on your Android home screen and judges humanity when poked.

## Read the news with GRUMP

Open **Sources** to manage publishers or add an HTTPS website or feed. **Home → Refresh news** queues a retrieval. Under **Model**, choose the weights and confirm the download size, or import the matching GGUF. Installation verifies SHA-256 and loads the new file before replacing the previous model. Weights live in the app’s private storage across same-signature updates. Android removes them on uninstall.

The default candidate is Qwen2.5 1.5B Instruct Q4_K_M, a 1.12 GB download. A 491 MB Qwen option is available. Both use local CPU inference. A prepared reaction stays available offline. Tap the character to advance and tap the news bubble to open the matching article. With an empty queue, GRUMP uses his original 100 offline comments.

**Personality** offers a full prompt editor, preview, grumpiness, profanity and length. **Settings** controls refresh, charging, Wi-Fi, battery and session limits. The default refresh interval is four hours. Android chooses when eligible jobs actually run. Widget instances share the prepared stories and remember their own selections. The native app has no ads, account or telemetry. Publisher pages can have their own ads and access requirements.

See the [model comparison](docs/benchmark/README.md) and [Pixel acceptance procedure](docs/GRUMP-004.md).

## Get the APK on your phone

No Android Studio or Pydroid is needed. GitHub builds the app.

1. Open [Actions → Android](https://github.com/TAM-Hiding/GRUMP/actions/workflows/android.yml) in your browser and sign in to GitHub. Use the browser's desktop-site option if artifacts are hidden in the mobile view.
2. Choose a successful run for the feature branch/PR (or `main` after merge). Check the commit matches what you want to install.
3. Scroll to **Artifacts**, download **GRUMP-debug-apk**, and extract the ZIP using Files. Inside is `app-debug.apk`.
4. Tap the APK. If prompted, allow **Install unknown apps** for the browser or Files app used to open it, then install. You may turn that permission off afterward.
5. Open GRUMP once to read its instructions.
6. On the Pixel home screen, long-press empty space → **Widgets** → **GRUMP**. Drag him onto the home screen.
7. Tap him. He has opinions. Long-press and drag the resize handles for more room.

Artifacts expire after GitHub's retention period. Re-run the workflow if necessary. Workflow artifacts require a signed-in GitHub account.

These are debug builds signed with the build runner's disposable debug key. Different runs may have different keys: if Android refuses an update due to a signature mismatch, uninstall the old build first (this removes widgets and saved moods). No signing keys are committed. Stable release signing is future work.

## Build and validation

NDK 27.0.12077973, CMake 3.22.1, JDK 17, Android SDK platform 36 / build tools 36.0.0, AGP 8.13.0, Kotlin 2.2.10, Gradle 8.13. The standard Gradle wrapper is committed with a distribution checksum; no local Gradle installation is required.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

CI runs compilation, lint, unit tests, then Android 15 emulator instrumentation. Tests check widget discovery and binding, real RemoteViews click broadcasts, independent persistent states, expression cycling, comment selection, and all bubbles at the minimum supported size with normal/large fonts. Emulator test reports are separate artifacts. Local emulator testing requires granting the host test permission after installing the app:

```sh
adb shell appwidget grantbind --package dev.strgzr.grump
./gradlew :app:connectedDebugAndroidTest
```

Physical Pixel installation, launcher appearance, resizing, and offline interactions still require device acceptance testing. A successful CI build is not proof of those device checks.

## Architecture and limits

`GrumpWidgetProvider` handles explicit immutable per-widget PendingIntents and RemoteViews. `GrumpPreferences` owns state by widget ID, removes it on deletion, and remaps IDs on restore. `CommentEngine` is a pure local text source, separated from the renderer for later text providers. NewsJob schedules bounded feed retrieval and model sessions. NewsStore persists source state, stories and prepared reactions in SQLite. The widget tap path reads cached data. The reader opens a publisher only on request.

Minimum Android 12 (API 31); compile/target Android 16 (API 36). Android 15–17 are intended, but Android 17 and the Pixel launcher require physical verification. Launcher grid dimensions vary; requested 2×3 sizing is a hint, and the minimum readable dimensions can require more cells on some grids. Bubble text auto-sizes; enlarge the widget if you prefer larger lettering. RTL layout is supported, but text is English only.

The speech bubble stays visible until the next tap. Expressions respond to comment categories, with rare reluctant admiration for three positive comments and no immediate pose repeats. The exasperated portrait supplies the visual sigh; there is no audio or timed animation. Reboot/update retains saved moods; uninstall clears them. Android backup is disabled.

## Approved character assets

See [CHARACTER.md](CHARACTER.md) for the frozen design and
[full-body asset record](art/production/full-body/README.md) for source mapping,
transparency, normalization, and per-pose layout adjustments. Six approved
512×768 full-body PNGs now appear beside a cream speech bubble with a green
outline and seamlessly joined tail. All six v0.2 busts and the old full-body
reference remain available; untouched new uploads are archived separately.

Preferred layout is 2×3 cells, minimum 160×220dp. The character and bubble have
separate regions to preserve the complete silhouette. Narrow upright poses use
transparent-gutter crops to avoid shrinking into oversized padding. The forward
lean is naturally wider and shorter. Text auto-sizes from 7–13sp; longer comments
in a narrow widget require smaller lettering. Widen the widget if needed.

Android 12+ responsive RemoteViews render the launcher-provided sizes, including
orientation changes. The six saved mood IDs remain compatible with previous versions.

CI exports Android-rendered light/dark previews of all six poses at three sizes
inside `GRUMP-widget-test-reports`. Physical Pixel acceptance is still required:
check 2×3 placement, all poses, the longest comments, large system text, resizing,
and independent taps on two widgets. An existing widget may need resizing or
removal/re-addition to adopt the new preferred footprint.
