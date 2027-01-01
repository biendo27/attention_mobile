# Development

[App guide](README.md) · [Device checks](device-checks.md)

## Linux and Android

Use Git, Bash, Make and Android Studio with a JDK 25 runtime. Install Android SDK Platform 36, Build Tools 36 and Platform Tools from SDK Manager. Set `ANDROID_HOME` to the SDK directory. Use an Android 9 or newer phone with USB debugging authorized, or start an API 36 emulator.

The [development script](../scripts/dev) respects an existing `JAVA_HOME`. On Linux, if it is unset, the script discovers the JBR bundled with the Android Studio snap. Otherwise it uses Java on PATH. To select that JBR explicitly for the current shell, run the export below. Other Android Studio installations can use their equivalent JBR directory.

```sh
export JAVA_HOME=/snap/android-studio/current/jbr
make doctor
make setup
make test
make android
make run
```

Set Android Studio's Gradle JDK to the same runtime. The Gradle wrapper resolves the pinned Kotlin Multiplatform, Compose and Android plugins on the first build. No separate Kotlin or Flutter SDK is needed. Java 25 runs Gradle. The Android modules target Java 17 bytecode. Versions live in [the catalog](../gradle/libs.versions.toml) and [wrapper configuration](../gradle/wrapper/gradle-wrapper.properties).

- `make test` runs shared policy and Android host tests.
- `make android` writes `androidApp/build/outputs/apk/debug/androidApp-debug.apk`.
- `make run` builds, installs and opens the debug app. With more than one device, set `ANDROID_SERIAL` to the chosen ID from `adb devices`.
- `make ci` runs both host test suites and lint, then builds the debug and instrumentation APKs. Inspect `androidApp/build/reports` and `shared/build/reports/tests`.
- On a Linux x86-64 machine with KVM access, use `./scripts/android-ui-test` after `make ci`. It creates a disposable API 36 AVD on port 5580, installs both APKs, runs real interaction tests on a standard phone and a compact phone with larger text, and removes the AVD on exit. Install the SDK command-line tools and emulator first. The script uses the default x86-64 system image and downloads it if missing.
- Run `npm ci --prefix tests --ignore-scripts` and `npm test --prefix tests` with Node 24 and Chrome. Set `CHROME_BIN` when Chrome is outside `/usr/bin/google-chrome`. Chromium exercises the real [viewer script](../filters/attention.js) against controlled documents and history changes. Test current site layouts separately.

## iPhone

Use an Apple silicon Mac with Xcode, an iPhone Simulator runtime, XcodeGen and JDK 25. Run `./scripts/ios-test` from the repository root. Set `SIMULATOR_UDID` to override automatic simulator selection. Use a fresh simulator for the UI test. It exercises a focus session, an overnight schedule draft, weekly insights and the dark theme. The script generates the project, runs the Attention scheme, and writes test bundles with screenshots to `build/ios`.

For interactive development, run `xcodegen generate --spec iosApp/project.yml`, then open `iosApp/Attention.xcodeproj`. Edit [the project specification](../iosApp/project.yml) and regenerate after changes. Xcode's build phase creates the static Shared framework. The simulator can run the Compose UI without Screen Time. It cannot verify device enforcement.

For a signed device build, configure an Apple development team, provision the app and embedded targets, and enable the capabilities declared in the [Screen Time](../iosApp/screen-time.entitlements) and [widget](../iosApp/widget.entitlements) entitlements. If identifiers are unavailable to the team, replace the sample bundle prefix and App Group consistently in the project specification, app Info.plist, both entitlement files and [Vault](../iosApp/Core/Vault.swift). Use an iPhone running iOS 16 or later. Keep signing assets and local settings outside Git.

## Where behavior lives

| Area | Source |
| --- | --- |
| Time, priority, consent boundary and UI | [Shared Kotlin and Compose](../shared/src/commonMain/kotlin/dev/attention) |
| Policy regression tests | [Shared tests](../shared/src/commonTest/kotlin/dev/attention/RulesTest.kt) and [Android tests](../androidApp/src/test/kotlin/dev/attention/AndroidPolicyTest.kt) |
| Private preferences, Accessibility, usage, alerts and widget | [Android](../androidApp/src/main/kotlin/dev/attention) |
| Swift host and Kotlin boundary | [iOS app](../iosApp/App) and [IosAdapter](../shared/src/iosMain/kotlin/dev/attention/IosAdapter.kt) |
| iPhone background behavior | [Shared snapshot](../iosApp/Core/Vault.swift), [Screen Time selection and enforcement](../iosApp/ScreenTime), [monitor](../iosApp/Monitor), [report](../iosApp/Report) and [widget](../iosApp/Widget) |

The Android app serializes updates to one private preferences snapshot. On iPhone, the app atomically replaces a JSON snapshot in the shared App Group. Lightweight extensions read native projections without loading Compose. Update Swift policy tests alongside shared rule changes, especially for time boundaries, default values, consent and precedence.

## Visual resources

The shared [Compose resources](../shared/src/commonMain/composeResources) bundle day and night lake illustrations, [Inter](https://github.com/rsms/inter/releases/tag/v4.1) and [Newsreader](https://github.com/google/fonts/tree/main/ofl/newsreader). The [icons](../shared/src/commonMain/kotlin/dev/attention/Glyph.kt) use [Lucide](https://lucide.dev/) outlines and Attention’s existing mark. The font and icon licenses ship in [files](../shared/src/commonMain/composeResources/files). No fonts or images are fetched when a screen opens.

Keep the Android [native resource loader](../androidApp/src/main/kotlin/dev/attention/NativeStyle.kt) and Swift [extension colors](../iosApp/Brand/LakeColors.swift) aligned with the shared theme. The iPhone and Android home widgets and restriction screens run outside the Compose activity.

## Gitflow

Develop features on `feature/<short-name>` from `develop`. Open a PR back to `develop` with a conventional title such as `feat(timer): support pause`. Use `release/X.Y.Z` from `develop` or `hotfix/X.Y.Z` from `main` for PRs to `main`. Bring released changes back from `main` to `develop`. The [route checker](../scripts/gitflow) defines the supported routes. Run `./scripts/test-gitflow` locally.

[GitHub Actions](../.github/workflows/verify.yml) checks the PR route and title, browser behavior, Android and the iPhone Simulator on standard hosted runners. Inspect the Android and simulator artifacts for the run under review. Obtain an independent review before merging. The workflow does not merge, sign for distribution or publish to a store.
