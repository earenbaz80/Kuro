# Kuro 的构建补丁

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **简体中文**

Eden 需要多项修复，才能在这台机器上的 Android 中编译并正常运行。补丁 0001 和 0002 用于构建和诊断；0003、0004、0005、0007 和 0008 涉及性能、配置名称、原生层和优化。`0009-kuro-app.patch` 在 Eden 上添加完整的 Kuro 应用。

所有补丁都针对 Eden 提交 `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` 制作。

## `0001-build-fixes.patch`

1. `CMakeLists.txt`：为 `boost_heap`、`boost_icl`、`boost_asio` 和 `boost_process` 目标设置编译选项的四行代码，现在位于 `if (TARGET ...)` 内部。否则当 Boost 包没有创建这些目标时，CMake 会中止。
2. `CMakeModules/CPMUtil.cmake`：Eden 在解压完一个包后，会重命名解压出来的文件夹。在 Windows 上该重命名会以 `Access is denied` 失败，导致包为空。现在改为复制。

## `0002-crash-handler.patch` — 诊断 APK

普通 APK 不需要它：如果没有使用 `-DKURO_CRASH_HANDLER=ON` 编译（由 `android/scripts/build-kuro-diagnostic.sh` 启用），处理器会保持关闭。`arm_nce.cpp` 的修复是例外：它始终会被编译。

1. `src/android/app/src/main/jni/crash_handler.cpp`（新文件）：信号处理器，会把追踪信息以 `KuroCrash` 标签写入 logcat，并写入应用文件夹中的 `kuro_crash.log`。它在库的构造函数中安装，并直接调用 libc 的 `sigaction`，因为 ART 会替换 `sigaction`，而 Eden 会绕过该替换。它还会把不属于自己的崩溃转发给之前的处理器（ART 或 debuggerd）。
2. `src/android/app/src/main/jni/CMakeLists.txt`：添加该文件，并在选项开启时为 `yuzu-android` 和 `core` 定义 `KURO_CRASH_HANDLER`。
3. `src/core/arm/nce/arm_nce.cpp`：Eden 安装自己的对齐故障处理器时，现在会保存之前的 `SIGBUS` 动作（`&g_orig_bus_action`）。以前传入的是 `nullptr`，导致对齐处理器调用空指针，进程以 `SIGSEGV` 死亡。这是真实修复，也会编译进普通 APK。

## `0003-upload-subblock.patch` — 快速加载

`src/video_core/engines/engine_upload.cpp` 中的性能修复。在“block linear”（非线性）纹理上传中，即使上传只有一行，Eden 也会读写整个表面。Police Stories 会逐行上传一个 64 MB 的纹理：旧代码每处理一行都要来回复制 64 MB（总计超过 500 GB）。现在只读写上传实际涉及的块（每行 2 MB）。手机上的加载时间从约 100 秒降到约 20 秒。绘制结果不变。始终编译。

## `0004-kuro-profile-name.patch` — 默认配置

在全新安装中，原生代码会创建名为 `Eden` 的配置，直到打开配置管理为止。现在创建默认配置的四处调用（`native.cpp`、`acc/profile_manager.cpp` 和 `acc/acc.cpp`）都使用 `Kuro`。始终编译。

## `0005-kuro-native-fixes.patch` — Android 原生层的健壮性

1. `native.cpp`：重命名配置时最多向 `profile.username` 复制 32 个 UTF-8 字节，不会溢出数组。
2. `native.cpp`：`EmulationSession` 在切换表面时释放之前的原生窗口，驱动/型号查询也会释放临时 `ANativeWindow`，即使查询失败。
3. `native.cpp`：Vulkan 属性和帧生成支持只查询一次并共享；驱动信息和 GPU 型号也按驱动路径缓存。
4. `native_input.cpp`：释放 `onReadNfcTag` 和 `connectControllersImpl` 的 JNI 数组，以及 `getInputDevices` 和 `getInputProfileNames` 的局部引用。
5. `AndroidManifest.xml` 和备份规则：禁用备份并排除所有复制/传输域，因为它们包含密钥、配置、存档和设置。

## `0007-kuro-media-android-perf.patch` — Android 上的着色器、纹理和音频

1. `audio_core/sink/sdl3_sink.cpp`：在 Android 上使用 SDL3 的 AAudio 驱动（游戏角色），并保留 OpenSL ES 和默认驱动作为后备。
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` 和 `vulkan_device.cpp`：管道缓存缓冲区分配时不初始化，关闭前等待挂起的序列化完成，并把加载进度通知限制在约 100 条；同时修正 Vulkan 管道缓存加载消息。
3. `android/app/src/main/jni/android_settings.h`：管道 worker 的默认值从 2 提高到 4。
4. `texture_cache/texture_cache.h` 和 `vk_texture_cache.{h,cpp}`：在 Android 上降低纹理内存限制，缩短临时 MSAA 图像的保留时间，销毁图像时释放混合采样临时颜色缓存，并且只在需要时创建存储视图。

## `0008-debug-native-optimization.patch` — Debug APK 性能

`src/android/app/build.gradle.kts`：`debug` 构建类型原来以未优化方式（`-O0`）编译 C++。现在向 CMake 传递 `-DCMAKE_CXX_FLAGS_DEBUG=-O2` 和 `-DCMAKE_C_FLAGS_DEBUG=-O2`；`release` 构建本身已使用优化。使用 `-O0` 时，Rabbids 只有 5 FPS，Zelda 在约 60 秒时以 SIGSEGV 崩溃；使用 `-O2` 后，Rabbids 达到 30 FPS，Zelda 能通过标志画面而不会崩溃。

核心性能改动（fiber 栈、`CoreTiming` 和 Dynarmic 等待）以及 Joy-Con 支持已经集成在 `vendor/eden` 中，因此没有单独的补丁。

## `0009-kuro-app.patch` — 完整的 Kuro 应用

应用已发布 APK 使用的全部 Kuro 改动：`Home Menu`、Compose 设置、设备配置、截图图库、引导流程、控制测试、手柄和 Joy-Con、叠加层、翻译、音频/纹理/性能改进以及界面调整。

该补丁是在已应用 `0001`–`0008` 的 Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` 上制作的增量补丁。它包含二进制文件（图标和动态背景），因此必须使用 `git apply` 而不是 `patch`。

## 如何应用

```bash
android/scripts/patch-kuro.sh              # 使用 vendor/eden
android/scripts/patch-kuro.sh /otra/ruta   # 或另一个文件夹中的检出目录
```

如果补丁已经应用，脚本会跳过它，因此可以反复运行。

`android/scripts/build-kuro-apk.sh` 会在缺少 Eden 时克隆它，应用这些补丁，并在本机还需要以下两项才能编译 APK：`PATH` 中的 `glslangValidator`，以及用于跳过无法下载的验证层的 `-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`。

## 如果 Eden 发生变化

无法应用的补丁会让脚本报错退出，而不会留下半修改的检出目录。此时需要在新的 Eden 上重新制作补丁。
