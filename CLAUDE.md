# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this repo is

Two independent OBD-II car-health loggers that talk to an ELM327 Bluetooth Classic (SPP) adapter:

- **`index.html`**: the original single-file web app ("Figo Health Logger"), served as a GitHub Pages site (`.nojekyll`). It uses the **Web Serial API** (`navigator.serial` with `allowedBluetoothServiceClassIds: [SPP]`), so it runs only in Chromium browsers. It stores settings in `localStorage` (`figoSettings`) and trips in IndexedDB (`figo-obd`). Its HTML, CSS and JS are all inline, with no build step.
- **`android/`**: the newer native app, **CarPulse** (package `com.chetrao.figoobd`). It's a mix of Java and Kotlin, with a Jetpack Compose UI and support for several cars.

## Safety rule

The app is read-only toward the car. Never send OBD commands that clear codes (Mode 04) or write to the ECU.

## Data safety rule

Never lose user data. Every update must keep existing trips, cars, fills and health history. Data migrations must import old data first and keep the old files until import succeeds. Never change the applicationId or signing key without an export/restore path.

## Build

Gradle 9.5.1 wrapper, AGP 9.3.1 (built-in Kotlin, so no `kotlin.android` plugin), Kotlin 2.3.21, versions in `android/gradle/libs.versions.toml`. Needs JDK 17+ (CI uses 21) and an Android SDK with platform 37:

```
cd android
./gradlew assembleDebug             # APK goes to android/app/build/outputs/apk/debug/app-debug.apk
./gradlew recordRoborazziDebug      # renders every @Preview to PNG (see below)
```

- Modules: `:app` and `:core:designsystem` (tokens, theme, components, `@ScreenPreviews`/`@ComponentPreviews`, local copies of the Material icons in use).
- `compileSdk` is 37, `targetSdk` stays 34.
- **Screenshots:** Roborazzi turns every `@Preview` into a Robolectric test. PNGs go to `android/app/screenshots/` and `android/core/designsystem/screenshots/`. Both are git-ignored; CI uploads them as an artifact. Roborazzi 1.81.0 needs ComposablePreviewScanner **0.9.1** (newer versions crash it). Don't put `/` in a preview name, because it becomes a folder.
- **Icons:** don't add `material-icons-extended` (it doubled the APK). Copy the icon's source file from that library into `core/designsystem/.../icon/` instead, and import it from there.
- Screens under `app/.../ui/` take plain models (`ui/model/`) and callbacks; previews pass sample data from `ui/sample/SampleData.kt`. Home, Trips, Health, Car file (fuel) and Garage are live. Service history, documents, the dashboard editor, onboarding beyond the welcome step, and AI chat are previews only (`CarFileDesign`, `GarageDesign` and similar).
- No unit tests or lint config yet, apart from the screenshot tests.
- `versionName` comes from `appVersionName` in `android/gradle.properties`. Builds get a `-test.<run>` suffix unless `RELEASE_BUILD=true`, which only the publish run sets. `versionCode` is the CI run number (`RUN_NUMBER`, default 1), so it always goes up. The app shows both at the bottom of the Garage tab.
- `LoggerService.VERSION` (`carpulse-0.3`) is the **data-format** marker written into every trip file and export. It is not the app version: don't change it without a migration.
- Both build types are signed with the committed `app/figo-debug.keystore` (password `android`). This keeps the signature the same across CI builds, so phones can install updates over the old version.
- CI (`.github/workflows/android.yml`) runs on every push and PR touching `android/**`. It builds a test APK and screenshots and uploads both as 14-day artifacts. Only a **manual run on main** publishes (see below).

## How to release

Branches are for work in progress; **tags and GitHub releases are the versions**. Numbering is `0.MINOR.PATCH`: MINOR for new features, PATCH for fixes only.

1. Merge the feature or fix PRs to main.
2. In a PR, set `appVersionName` in `android/gradle.properties` to the new version (e.g. `0.4.1`) and merge it.
3. Actions → **Build Android app** → **Run workflow** on main (or `gh workflow run android.yml --ref main`). It:
   - stops if tag `v<version>` already exists;
   - builds with the plain version name;
   - creates tag and release `v<version>` with `figo-health-logger-v<version>.apk` and auto-generated notes from the merged PRs;
   - updates the `app-latest` download that users install from.
4. Install over the old app. **Never uninstall first: that deletes the user's data.**
5. Report problems as GitHub Issues with the **Bug or problem** form, which asks for the version.

## Android architecture

The app has two layers. A foreground service does all the Bluetooth and OBD work. The Compose UI polls that service's static state; the two don't use binding or events.

- **`Elm.java`** is the raw RFCOMM link. It tries three socket methods in turn: secure, insecure, then reflective `createRfcommSocket(1)`. `send()` writes a command and reads up to the `>` prompt, or returns `"TIMEOUT"`.
- **`Obd.java`** holds pure-Java OBD parsing and the `PIDS` table (mode 01 PID → name, unit, byte count, decoder lambda). It uses no Android types.
- **`LoggerService.java`** is the core of the app (about 780 lines). It's a `connectedDevice` foreground service holding a partial wake lock, and it runs a single `"obd"` worker thread (`runLoop`):
  - It reconnects on link loss, runs `initElm`, then calls `pollCycle` in a loop.
  - It starts and ends trips automatically: a trip ends after 60 s of engine off or after 3 min without the scanner.
  - It also runs automatic snapshots, O2 tests, Mode 06 reads, and a guided A/C test. The A/C test is a phased state machine (`AC_SECS`, `AC_SAY`).
  - It exposes state to the UI through `static volatile` fields (`status`, `liveText`, `liveMap`, `lastMetrics`, …) and a ring-buffer `LOG`.
  - The UI asks for actions by setting static flags (`snapshotRequested`, `o2Requested`, `acRequested`, `acCancel`), which the worker thread picks up.
- **`Stat.java`** is a running mean/SD accumulator. The service uses it for health metrics such as idle RPM, fuel trims and voltage. **`HealthBoard.java`** turns those metrics into rows with a verdict level of `ok`, `watch` or `bad`.
- **`Store.java`** saves each trip as its own JSON file in `filesDir/trips/<id>.json`. It writes atomically (a `.tmp` file, then rename). `buildExport` writes exports to Downloads through MediaStore.
- **`CarStore.kt`** holds the car profiles (`cars.json`), the fuel log per car (`fills_<carId>.json`), tank-to-tank economy (`tanks`), and trip summaries (cached by file).
  - **Important:** the service never reads the car profiles. It reads flat SharedPreferences (`"s"`: `addr`, `fuel`, `price`, `disp`, `cal`, `odo`, `carId`, …). `CarStore.sync()` copies the active car into those prefs, so any new per-car setting the service needs must be added to `sync()`.
  - `migrate()` turns the old single-car prefs into a car profile.
- **`MainActivity.kt`** only runs `CarStore.migrate` and shows `CarPulseTheme { CarPulseApp() }`.
- **`CarPulseApp.kt`** is the app root: five tabs (Home, Trips, Health, Car file, Garage), trip detail, and the dialogs. It reloads stored data on `Dispatchers.IO` every 10 s and after each change (`dataVersion`), and reads live values from the service every 1 s `tick`. With no car, it shows the welcome step.
- **`AppBridge.kt`** is the only place the new UI touches `CarStore`, `HealthBoard`, `LoggerService`, `Store` and `AskClaude`. It turns their data into `ui/model` types and never changes file formats. It sits in the root package because the Java classes are package-private.
- **`Dialogs.kt`** holds `CarDialog` and `FillDialog`, unchanged from 0.3.
- **`AskClaude.kt`** builds a JSON export plus a ready-made prompt and shares them through `FileProvider` (authority `${applicationId}.files`) to the Claude app (`com.anthropic.claude`, declared in the manifest's `<queries>`). If the Claude app isn't installed, it opens the share chooser instead.

## Conventions

- Bluetooth permissions: the app requests only `BLUETOOTH_CONNECT`, not `BLUETOOTH_SCAN`. The adapter is picked from the phone's paired devices, and `cancelDiscovery()` is wrapped in a `SecurityException` catch. Keep it that way, because a past fix depends on not requiring SCAN.
- `minSdk` is 29 and `targetSdk` is 34.
- Prices are shown in rupees and distances in km.
- Health verdicts are written as plain-English rules of thumb, not diagnoses.
