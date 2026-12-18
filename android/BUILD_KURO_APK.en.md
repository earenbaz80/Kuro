# Build the Kuro APK from scratch

[Español](BUILD_KURO_APK.md) | **English** | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

Complete steps to build the Kuro APK with our Home Menu on another machine. It works on Windows,
Linux and macOS. The commands run in bash.

## 1. Requirements

| Item | Version | Note |
| --- | --- | --- |
| JDK | 21 | Eden's Gradle rejects Java 25 and 26. It stops with the version as the message. |
| Android SDK | `platforms;android-36` | This is the project's `compileSdk`. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | This is the one `app/build.gradle.kts` requests. |
| CMake | `3.31.6` | Requested by `app/build.gradle.kts`. |
| glslangValidator | any recent version | See step 4. |
| Disk | about 20 GB | The clone, dependencies and native build take up space. |

Installing the SDK packages. `sdkmanager` is in the SDK's `cmdline-tools/latest/bin`:

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # once; accept all
```

JDK 21 from Temurin. Download the zip for your system from Adoptium and extract it into `vendor/jdk21`:

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

It ends up in `vendor/jdk21/jdk-21.../`. `.gitignore` already excludes it.

## 2. Clone Eden at the pinned commit

The patches are made for Eden commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`. Clone it like
this:

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

The `vendor/` folder is in the project's `.gitignore`: it is another repository and is not mixed with
ours.

## 3. Apply the patches

```bash
android/scripts/patch-kuro.sh
```

The script applies every patch in `android/patches/kuro/` in order and skips the ones already
applied:

- `0001`–`0002`: build fixes (Boost and `CPMUtil.cmake`) and the diagnostic handler.
- `0003`–`0008`: fast loading, default profile, native layer, media performance and Debug build
  optimization.
- `0009-kuro-app.patch`: all Kuro app changes on top of Eden (`Home Menu`, Compose settings, device
  profiles, gallery, onboarding, controllers, overlays, translations and performance).

If a patch does not apply, the script stops without leaving the checkout half-patched. That happens
when Eden is not the pinned commit: the patches must be redone against the new Eden.

## 4. Install glslang

CMake compiles the Vulkan shaders with `glslangValidator` and looks for it in `PATH`. There are two
ways:

**A. Vulkan SDK.** Install it from LunarG. It includes `glslangValidator` and adds it to `PATH`.

**B. Binaries only.** Download the Khronos 16.7.0 release and extract it into `tools/glslang`, from
the project root. The build script looks there if it is not in `PATH`.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

The release ships the program as `glslang` (or `glslang.exe`). Eden calls it `glslangValidator`, so
the copy is needed. On Linux or macOS, download `...-linux-x86_64-release.zip` or
`...-macos-universal-release.zip` and make the same copy without `.exe`.

## 5. Required CMake option

The Vulkan validation layers package does not download correctly and CMake stops while copying it.
Skip it with this option, passed as a Gradle argument:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

Pass it like this: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

The layers are only a debugging aid. Turning them off does not change the emulator.

## 6. Build

All at once:

```bash
android/scripts/build-kuro-apk.sh
```

The script downloads the pinned Eden commit if it is missing, applies the patches, writes
`local.properties` with the SDK path, finds glslang, JDK 21 and the SDK, and builds. It accepts
`EDEN_DIR`, `GLSLANG_DIR`, `JAVA_HOME` and `ANDROID_HOME` when the paths are not the usual ones.

By hand it works like this:

```bash
cd vendor/eden/src/android          # four levels below the root
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

On Windows, if `ANDROID_HOME` is a Git Bash path (`/c/...`), pass it through `cygpath -m` when
writing `local.properties`. Gradle does not understand that form.

Use `assembleMainlineRelease`, not `assembleRelease`. `assembleRelease` builds all four Eden
flavors, and one of them is `chromeOS`, which is x86_64. That flavor fails while linking the `core`
library and stops the whole build.

The `0008-debug-native-optimization.patch` patch makes the Debug build compile C++ with `-O2`; the
Release build already uses optimizations. The published APK is Release, and the first build takes
about 20 minutes.

It compiles about 3000 C++ files. The first time takes 40 to 90 minutes depending on the machine.

The APK is written to:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Fast build reusing the native libraries

If you have already built C++ at least once and only changed Kotlin, Compose or resources, you can
use:

```bash
android/scripts/build-kuro-apk-fast.sh
```

This script does not rebuild C++. It copies the libraries from
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` into the APK
and checks that `libyuzu-android.so` is included before finishing. If that folder does not exist, it
stops and asks you to run `build-kuro-apk.sh`.

Do not pass `-x buildCMakeRelease` by hand with `assembleMainlineRelease`: Gradle leaves an APK
without `libyuzu-android.so` that crashes on launch. If you do, you must then copy the libraries, run
`stripMainlineReleaseDebugSymbols` and `packageMainlineRelease`; the fast script already does all of
that and validates the result.

Next to it is a copy with the app name, `Kuro.apk`. It is the same file: Gradle names it after the
module, and the script copies it at the end. If you build manually, the copy is not made; create it
yourself with `cp app-mainline-release.apk Kuro.apk`.

Paths of both files, from the project root:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. Install

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` is the one from the SDK's `platform-tools`. If it is not in `PATH`, use its full path.

The APK is `arm64-v8a` only and requires Android 13 or newer (`minSdk 33` from the `mainline` flavor).
It does not include firmware or keys. The Release APK uses `versionName` `1.0.0`, is not debuggable,
and is signed with `debug.keystore` if you do not set `ANDROID_KEYSTORE_FILE`.

**Police Stories loading time.** With the upload fix from
`0003-upload-subblock.patch`, when the game opens the logos and title menu appear at about 60 FPS in
about 20 seconds after pressing Start (measured on a phone with Adreno 840). Before, it took 1.5 to
2 minutes. During loading the screen can stay black for a few seconds: wait without closing the app
or touching the screen.

**Intermittent audio failure (0x1a80a).** Sometimes the game aborts on its own at about 95 s, before
the title appears, with error `0x1a80a` (`InvalidCmifOutHeader`: module 10, description 212). It
returns to Eden's home screen. To capture the trace when it happens, install the diagnostic APK and
read these two files:

```bash
adb logcat -c
# open the game and wait for the failure
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

The abort trace (`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!` and the `nnSdk`
addresses) is also stored in `files/log/eden_log.txt`, inside
`/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/`.

## 8. Troubleshooting

- **Compose compiler error in `:switchui`**: `app/build.gradle.kts` pins
  `kotlinCompilerExtensionVersion = "1.5.14"`. Do not change it alone: the Compose compiler must
  match the Kotlin version.
- **`Cannot specify compile options for target "boost_..."`**: the patch from step 3 is not applied.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: the option from
  step 5 is missing.
- **`Required program glslangValidator not found`**: it is not in `PATH` or `tools/glslang/bin`, or
  the file is not named that way.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: change `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`**: you are building the `chromeOS` flavor.
  Use `assembleMainlineRelease`.
- **A package is empty in `vendor/eden/.cache/cpm/`**: delete that package folder and build again
  so it downloads again.

## 9. Diagnostic APK (native crash trace without root)

It shows where Eden dies on a native crash (for example, when leaving a game) on a phone without
root. It is the same APK with an extra signal handler, disabled in the normal build.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

The handler is installed when `libyuzu-android.so` loads and writes every crash to logcat with the
`KuroCrash` tag and to `kuro_crash.log`, inside the app data folder:

```bash
adb logcat -c
# open the game, exit, etc.
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

To turn addresses (`libyuzu-android.so+0x...`) into function names:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

The patch is applied only by `android/scripts/patch-kuro.sh` (it is in
`android/patches/kuro/0002-crash-handler.patch`). Besides the handler, the patch fixes one line of
`arm_nce.cpp`: Eden's alignment fault handler now saves the previous `SIGBUS` action (before, it
called it with a null pointer and the process died). That fix is also compiled into the normal APK.
