# Build DiPlay Geely 0.2.21-geely.1

Current `main` source integrates official `0.2.21` (`0.2.21-geely.1` / `versionCode 40001`), preserving the Geely safety boundaries documented in [GEELY-UPSTREAM-0.2.21.md](GEELY-UPSTREAM-0.2.21.md) and the adaptation plan in [GEELY-ROADMAP.md](GEELY-ROADMAP.md). The official release entry remains `:mobile:assembleRelease`; this fork refuses release builds without complete external authentication and signing inputs. The [owner-controlled cloud workflow](OWNER-CLOUD-RELEASE.md) (`.github/workflows/owner-release.yml` and `scripts/owner_release.py`) remains separately pinned to historical commit `75d45016f7a0cba1b5d01050c517066ea245c218` (`0.2.19-geely.1` / `38001`) and the locked official `0.2.18` APK identity input until updated in a separate review; updating source does not switch that input, execute an identity build, or establish CarPlay authentication or vehicle compatibility. No automatic public release-upload workflow is supplied.

Source-only validation outputs are unsigned and contain no accessory identity. They are not installable standalone CarPlay deliveries. Do not publish them as the finished Geely release.

Use this procedure to build the DiPlay app for an Android head unit.
Run the commands from the repository root, where `gradlew` and `settings.gradle.kts` are located.

## Select the application

This repository contains several Android applications.
Select `mobile` to build the main DiPlay app.

| Gradle module | Purpose | Debug APK |
| --- | --- | --- |
| `:mobile` | Main DiPlay app for Android head units | `mobile/build/outputs/apk/debug/mobile-debug.apk` |
| `:maphost` | Sample application that displays a map from DiPlay | `samples/maphost/build/outputs/apk/debug/maphost-debug.apk` |
| `:home` | Optional DiPlay Home launcher | `samples/home/build/outputs/apk/debug/home-debug.apk` |
| `:automotive` | Separate Android Automotive application inherited from xcertplay | `automotive/build/outputs/apk/debug/automotive-debug.apk` |

The `:common` and `:shared` modules are libraries.
The applications use these libraries.

If the installed app is **DiPlay map host**, you selected `:maphost` or its APK.
Build `:mobile` and select `mobile-debug.apk` to install the main app.
A command such as `./gradlew assembleDebug` can build more than one application.
Use the module name in each build command to select the required application.

## Prepare the build environment

Install these tools:

- JDK 25.
- Android SDK Platform 37 (`platforms;android-37.0`).
- Android SDK Build-Tools 36.0.0.
- Android SDK Platform-Tools.
- Android NDK 28.2.13676358.

Use the Gradle wrapper included in this repository.
The first build needs an internet connection to download dependencies.

1. Open the repository root in Android Studio.
2. Install the Android SDK packages with **Tools → SDK Manager**.
3. Set **Gradle JDK** to JDK 25 in the Android Studio Gradle settings.
4. Wait for Gradle sync to finish.

For a terminal build, set `JAVA_HOME` to your JDK 25 directory.
Set `ANDROID_HOME` to your Android SDK directory.
You can also specify the SDK directory in the root `local.properties` file:

```properties
sdk.dir=/absolute/path/to/Android/sdk
```

Keep `local.properties` outside Git.
Check the Java version before the build:

```sh
java -version
```

The output must identify Java 25.
On Windows, use `gradlew.bat` in place of `./gradlew` in the commands below.

## Build the main app

For a source build without runtime authentication assets:

```sh
./gradlew -I scripts/source-only.init.gradle :mobile:assembleDebug
```

Check that this file exists:

```text
mobile/build/outputs/apk/debug/mobile-debug.apk
```

The debug application ID is `io.github.xiaoshengwpp.diplay.geely.hudtest`.
The release application ID is `io.github.xiaoshengwpp.diplay.geely`.

The source APK contains no accessory identity unless you supply runtime authentication assets.
Standalone CarPlay needs these assets to connect to an iPhone.
Use the car-test procedure below for that purpose.
Tests generate synthetic identities at runtime.
Keep test private keys outside Git.

### Use Android Studio

1. Open **Run → Edit Configurations**.
2. Select an **Android App** configuration, or create one.
3. Set **Module** to `mobile`.
4. Select this configuration in the toolbar.
5. Select the Android device.
6. Click **Run** to install the main debug app.

To build an APK without installation, run `:mobile:assembleDebug` in the Android Studio terminal.
Select the APK from the `mobile` output directory.

## Check the source build

Run the unit tests, lint checks, and main debug build:

```sh
./gradlew :shared:testDebugUnitTest :common:testDebugUnitTest :mobile:lintDebug :mobile:assembleDebug
```

Check that Gradle reports `BUILD SUCCESSFUL`.
For the complete CI procedure, see [the Android workflow](../.github/workflows/android.yml).
That workflow also checks and builds the `home` and `maphost` applications, and runs the Python public-tree and Geely contract suites (`check_public_tree.py`, `scripts/test_*.py`, `common/src/test/python/test_geely_0216_ui_boundary.py`, and `shared/src/test/python/test_*.py`).
`.github/workflows/android.yml` and `pages.yml` are set to manual `workflow_dispatch`-only to avoid consuming free GitHub Actions quota; routine Gradle unit tests and builds can be run in an external cloud Linux environment (such as Codex Cloud) using the same command.
On macOS, set `TMPDIR=/private/tmp` when running `scripts/test_owner_release.py` because `/var` is a symlink to `/private/var` and `owner_release.py` rejects symlinked paths.

## Build a standalone car-test APK

Prepare an external directory with these runtime authentication files:

```text
runtime-assets/
└── offline-mfi/
    ├── identity.pk8
    └── certificate.p7b
```

Use only the intended runtime files in this directory.
Keep the directory and its private key outside Git.
The build rejects unexpected credential containers in APK assets.

1. Set `DIPLAY_AUTH_ASSETS_DIR` to the absolute directory path.
2. Run the standalone debug task.

```sh
DIPLAY_AUTH_ASSETS_DIR=/absolute/path/to/runtime-assets ./gradlew :mobile:assembleStandaloneDebug
```

The task stops if either required file is absent or empty.
Its APK output is `mobile/build/outputs/apk/debug/mobile-debug.apk`.
Check both files in the APK against your selected local inputs:

- `assets/offline-mfi/identity.pk8`.
- `assets/offline-mfi/certificate.p7b`.

Use this APK for a standalone connection test.
Update the existing test app with the same signing key to keep its settings.
Different signing keys cannot update the same installed application.

## Build a release APK

Prepare the runtime assets as described in the car-test procedure.
Set these environment variables locally:

| Variable | Value |
| --- | --- |
| `DIPLAY_AUTH_ASSETS_DIR` | Absolute path to the runtime assets directory |
| `ANDROID_KEYSTORE_PATH` | Path to your Android signing keystore |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Signing key alias |
| `ANDROID_KEY_PASSWORD` | Signing key password |

Keep the keystore and passwords outside Git.
Run the release checks and build:

```sh
./gradlew :shared:testDebugUnitTest :common:testDebugUnitTest :mobile:lintRelease :mobile:assembleRelease
```

The output is `mobile/build/outputs/apk/release/mobile-release.apk`.
The APK contains the runtime identity you supplied.
Recipients can extract that identity from the APK.
The APK excludes the Android signing key.
See [the project notices](THIRD_PARTY_NOTICES.md) for the experimental identity used in public releases.

The public source archive matches the release tag.
It excludes runtime identities, signing keys, local configuration, and build output.
The retired `build-beta.py` helper is no longer part of the build procedure.

## Owner-controlled Geely release and publication

The five variable names above are configuration inputs, not materials supplied by this source archive. The owner must provision legitimate runtime authentication and an existing stable Android signing key in a secure build environment, outside the checkout. Do not paste their contents or passwords into issues, logs, source files or chat. The runtime directory is restricted to `offline-mfi/identity.pk8` and `offline-mfi/certificate.p7b`; additional files, symlinks and paths inside the source tree fail preflight. Do not use the source-only init script for this owner-controlled release build, because that script intentionally refuses these inputs and disables debug signing.

After `:mobile:assembleRelease`, the owner must verify the package/version, intended signing-certificate fingerprint, three supported ABIs and release artifact checksum. Validate installation and core iPhone/vehicle behavior before describing the APK as compatible. Preserve the same signing key for subsequent updates.

The pinned official repository exposes source-check CI, not an authenticated full-APK publication workflow. Publishing the finished APK to `xiaoshengwpp/DiPlay-Geely` Releases additionally requires repository/release-upload access through an authorized owner-controlled channel. No upload was performed by this source integration. Upload only the reviewed release APK and safe provenance/checksum information, never a keystore, password, loose authentication asset or raw build environment. The authentication identity is extractable from a full APK; the owner must control and authorize that release. Current source-validation success does not satisfy these outstanding authentication, signing, device-validation and publication steps.

## Correct build problems

| Symptom | Action |
| --- | --- |
| Installed app is DiPlay map host | Select `mobile` in Android Studio. Build and install the APK from the `mobile` output directory. |
| Gradle cannot find the Android SDK | Set `ANDROID_HOME` or the `sdk.dir` value in `local.properties`. |
| A required SDK or NDK package is absent | Install the listed package with SDK Manager. |
| Java or Gradle JDK version is incorrect | Set the terminal JDK and Android Studio Gradle JDK to Java 25. |
| Source APK cannot start standalone CarPlay | Supply runtime authentication assets. Use `:mobile:assembleStandaloneDebug`. |
| Standalone task reports missing authentication files | Check the external directory path and both required files. |
| Android rejects an app update | Use the same application ID and signing key as the installed app. |

