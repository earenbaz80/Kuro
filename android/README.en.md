# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

[Español](README.md) | **English** | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Native Android Studio project generated alongside the web prototype.

## Eden

- `switchui/`: our Switch screens in Compose (Home Menu and Settings).
- `switchui-demo/`: minimal app to view those screens with sample data.
- The changes that used to be applied as patches are already applied to the tree (they stayed in `main` up to tag `v1.1.2`).
- `scripts/`: `build-kuro-apk.sh` builds the full Kuro APK from the repository root (Eden and Kuro), `build-kuro-apk-fast.sh` reuses the native libraries already compiled, and `release-kuro.sh` prepares version, APK and `SHA256SUMS` (with `--upload` it publishes on GitHub).
- `BUILD_KURO_APK.md`: complete steps to build the Kuro APK from scratch (in Spanish).

## Build the UI demo (`switchui-demo`)

This folder's `settings.gradle.kts` only includes `:app`. The demo has its own build in
`demo-build/`, which includes `switchui` and `switchui-demo` without Eden.

Command, from the repository root:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

It also works without `GRADLE_USER_HOME`; just point it to a disk with free space.

The script uses the wrapper in `android/` and these fixed values:

- Kotlin 1.9.24 and Compose 1.5.14, in `demo-build/build.gradle.kts`. These are the versions
  that match the `kotlinCompilerExtensionVersion = "1.5.14"` in the modules.
- Android Gradle Plugin 8.7.2 and Gradle 8.9.
- JDK: `JAVA_HOME`, otherwise `vendor/jdk21/jdk-*`, otherwise the `java` on `PATH`.
- SDK: `ANDROID_HOME`, otherwise the usual path for each system.

Output: `android/demo-build/build/outputs/apk/Kuro-debug.apk`
(package `com.switchos.switchui.demo`, label "Kuro UI demo").

Gradle names the APK after the module (`switchui-demo`). A `kuroApk` task copies it as
`Kuro-debug.apk`; it is in `demo-build/build.gradle.kts`.

The same by hand, without the script:

```bash
cd android
./gradlew -p demo-build kuroApk
```

If the demo is ever built from Eden (Eden's settings already includes both modules), Eden passes its
Kotlin 1.9.20. Do not change the modules' version to 2.0: it breaks Eden's build.

## Structure
- `app/src/main/cpp/`: C++17 core (`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp`: `IEmulatorCore` interface. Every core implements it, and the UI only talks to it.
- `app/src/main/cpp/core_registry.cpp`: core table. It is the entry point for the future Switch core.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: the same interface in Kotlin, the bridge for `Chip8Core` and the `EmulatorCores` registry. The core list is no longer written in Kotlin: it comes from `availableCores()` through JNI.
- `app/src/main/java/com/switchos/emulator/`: Switch interface in Jetpack Compose (`MainActivity.kt`, `SwitchScreens.kt`, `SwitchTheme.kt`), JNI bridge (`NativeBridge.kt`), PCM audio (`SwitchAudio.kt`) and real controller/gyroscope/battery reading (`ControllerSensorManager.kt`).

## How to build in Android Studio
1. Download or copy the entire `android/` folder.
2. Open the `android/` folder with **Android Studio** (Ladybug / Meerkat or newer).
3. In **SDK Manager -> SDK Tools**, make sure **NDK (Side by side)** and **CMake 3.22.1** are installed.
4. Wait for Gradle to sync and press **Run** or **Build > Build APK(s)**.
