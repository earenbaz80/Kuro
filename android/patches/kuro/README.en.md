# Build patches for Kuro

[Español](README.md) | **English** | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Eden needs several fixes to build and work well on Android on this machine. Patches 0001 and 0002
are for build and diagnostics; 0003, 0004, 0005, 0007 and 0008 cover performance, profile name,
native layer and optimization. `0009-kuro-app.patch` adds the full Kuro app on top of Eden.

All patches are made for Eden commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`.

## `0001-build-fixes.patch`

1. `CMakeLists.txt`: the four lines that set compile options on the `boost_heap`, `boost_icl`,
   `boost_asio` and `boost_process` targets now live inside `if (TARGET ...)`. Without that, CMake
   stops when the Boost package does not create those targets.
2. `CMakeModules/CPMUtil.cmake`: after extracting a package, Eden renames the extracted folder. On
   Windows that rename fails with `Access is denied` and the package stays empty. It was replaced
   with a copy.

## `0002-crash-handler.patch` — diagnostic APK

It is not needed for the normal APK: the handler is off unless built with `-DKURO_CRASH_HANDLER=ON`
(`android/scripts/build-kuro-diagnostic.sh` enables it). The `arm_nce.cpp` fix is the exception: it
is always compiled.

1. `src/android/app/src/main/jni/crash_handler.cpp` (new file): signal handler that writes the
   trace to logcat with the `KuroCrash` tag and to `kuro_crash.log` in the app folder. It is
   installed from a library constructor and calls libc's `sigaction` directly, because ART replaces
   `sigaction` and Eden bypasses that replacement. It also forwards crashes it does not own to the
   previous handler (ART or debuggerd).
2. `src/android/app/src/main/jni/CMakeLists.txt`: adds the file and defines `KURO_CRASH_HANDLER`
   for `yuzu-android` and `core` when the option is on.
3. `src/core/arm/nce/arm_nce.cpp`: when Eden installs its alignment fault handler, it now saves the
   previous `SIGBUS` action (`&g_orig_bus_action`). Before, it passed `nullptr`, so the alignment
   handler called a null pointer and the process died with `SIGSEGV`. It is a real fix and is also
   compiled into the normal APK.

## `0003-upload-subblock.patch` — fast loading

Performance fix in `src/video_core/engines/engine_upload.cpp`. On "block linear" (nonlinear)
texture uploads, Eden read and wrote the whole surface even though the upload brought a single row.
Police Stories uploads a 64 MB texture row by row: with the old code, each row copied 64 MB back and
forth (more than 500 GB in total). Now only the blocks touched by the upload are read and written
(2 MB per row). Loading drops from ~100 s to ~20 s on the phone. It does not change the rendered
result. It is always compiled.

## `0004-kuro-profile-name.patch` — default profile

On a fresh install, the native code created the profile named `Eden` until profile management was
opened. Now the four calls that create the default profile (`native.cpp`, `acc/profile_manager.cpp`
and `acc/acc.cpp`) use `Kuro`. It is always compiled.

## `0005-kuro-native-fixes.patch` — Android layer robustness

1. `native.cpp`: when renaming a profile, at most 32 UTF-8 bytes are copied into
   `profile.username`, without overflowing the array.
2. `native.cpp`: `EmulationSession` releases the previous native window when switching surfaces,
   and driver/model queries release their temporary `ANativeWindow`, even if they fail.
3. `native.cpp`: Vulkan properties and frame generation support are queried once and shared; driver
   info and GPU model are also cached by driver path.
4. `native_input.cpp`: JNI arrays from `onReadNfcTag` and `connectControllersImpl` are released, as
   are the local references from `getInputDevices` and `getInputProfileNames`.
5. `AndroidManifest.xml` and backup rules: backup is disabled and all backup/transfer domains are
   excluded, because they include keys, profiles, saves and configuration.

## `0007-kuro-media-android-perf.patch` — shaders, textures and audio on Android

1. `audio_core/sink/sdl3_sink.cpp`: on Android, SDL3's AAudio driver is used (with the game role),
   and OpenSL ES and the default driver are kept as fallbacks.
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` and `vulkan_device.cpp`: pipeline cache
   buffers are reserved without initialization, pending serialization is awaited before closing,
   and the loading progress notice is limited to about 100 notices; the Vulkan pipeline cache
   loading message is also fixed.
3. `android/app/src/main/jni/android_settings.h`: the default pipeline workers value goes from 2 to
   4.
4. `texture_cache/texture_cache.h` and `vk_texture_cache.{h,cpp}`: on Android, texture memory limits
   are lowered, retention of temporary MSAA images is shortened, the temporary color cache of mixed
   samples is freed when the image is destroyed, and storage views are created only when used.

## `0008-debug-native-optimization.patch` — Debug APK performance

`src/android/app/build.gradle.kts`: the `debug` build type compiled C++ code without optimization
(`-O0`). Now it passes `-DCMAKE_CXX_FLAGS_DEBUG=-O2` and `-DCMAKE_C_FLAGS_DEBUG=-O2` to CMake; the
`release` build already uses optimizations. With `-O0`, Rabbids ran at 5 FPS and Zelda crashed with
SIGSEGV at ~60 s; with `-O2`, Rabbids reaches 30 FPS and Zelda gets past the logo without crashing.

The core performance changes (fiber stacks, `CoreTiming` and Dynarmic waiting) and Joy-Con support
are already integrated in `vendor/eden`, so they have no separate patch.

## `0009-kuro-app.patch` — full Kuro application

Applies all Kuro changes on top of Eden used by the published APK: `Home Menu`, Compose settings,
device profiles, screenshot gallery, onboarding, controller tests, controllers and Joy-Con,
overlays, translations, audio/texture/performance improvements and interface tweaks.

The patch is incremental on top of Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` with patches
`0001`–`0008` already applied. It includes binary files (icons and animated backgrounds), so it must
be applied with `git apply`, not `patch`.

## How it is applied

```bash
android/scripts/patch-kuro.sh              # uses vendor/eden
android/scripts/patch-kuro.sh /other/path  # or a checkout in another folder
```

The script skips a patch if it is already applied, so it can be run as many times as needed.

`android/scripts/build-kuro-apk.sh` clones Eden if missing, applies these patches and builds the APK
with the other two things needed on this machine: `glslangValidator` on `PATH` and
`-DYUZU_DOWNLOAD_ANDROID_VVL=OFF` to skip the validation layers, which do not download.

## If Eden changes

A patch that does not apply makes the script stop with an error, without leaving the checkout
half-patched. In that case the patch must be redone against the new Eden.
