# 从零构建 Kuro APK

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | **简体中文**

在另一台机器上使用我们的 Home Menu 构建 Kuro APK 的完整步骤。适用于 Windows、Linux 和 macOS。所有命令都在 bash 中执行。

## 1. 环境要求

| 项目 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 21 | Eden 的 Gradle 不接受 Java 25 和 26，并会直接报出当前版本后退出。 |
| Android SDK | `platforms;android-36` | 项目的 `compileSdk`。 |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | `app/build.gradle.kts` 要求的版本。 |
| CMake | `3.31.6` | `app/build.gradle.kts` 要求的版本。 |
| glslangValidator | 任意较新版本 | 见第 4 步。 |
| 磁盘空间 | 约 20 GB | 克隆、依赖和原生构建会占用空间。 |

安装 SDK 包。`sdkmanager` 位于 SDK 的 `cmdline-tools/latest/bin`：

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # 只需执行一次；接受全部许可
```

使用 Temurin 安装 JDK 21。从 Adoptium 下载对应系统的 zip，并解压到 `vendor/jdk21`：

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS（Apple Silicon）
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

解压后位于 `vendor/jdk21/jdk-21.../`。`.gitignore` 已将其排除。

## 2. 将 Eden 克隆到固定提交

补丁针对 Eden 提交 `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` 制作。按以下方式克隆：

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

`vendor/` 文件夹在项目的 `.gitignore` 中：它是另一个仓库，不会与本仓库混合。

## 3. 应用补丁

```bash
android/scripts/patch-kuro.sh
```

脚本会按顺序应用 `android/patches/kuro/` 中的所有补丁，并跳过已经应用的补丁：

- `0001`–`0002`：构建修复（Boost 和 `CPMUtil.cmake`）以及诊断处理器。
- `0003`–`0008`：快速加载、默认配置、原生层、媒体性能以及 Debug 构建优化。
- `0009-kuro-app.patch`：Kuro 应用在 Eden 上的全部改动（`Home Menu`、Compose 设置、设备配置、图库、引导流程、手柄、叠加层、翻译和性能）。

如果某个补丁无法应用，脚本会中止，不会让检出目录停留在半成品状态。这通常发生在 Eden 不是固定提交时：需要在新的 Eden 上重新制作补丁。

## 4. 安装 glslang

CMake 使用 `glslangValidator` 编译 Vulkan 着色器，并在 `PATH` 中查找它。有两种方式：

**A. Vulkan SDK。** 从 LunarG 安装。它包含 `glslangValidator` 并将其加入 `PATH`。

**B. 仅使用二进制文件。** 下载 Khronos 的 16.7.0 release，并解压到项目根目录的 `tools/glslang`。如果 `PATH` 中没有，构建脚本会在这里查找。

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

该 release 中的程序名为 `glslang`（或 `glslang.exe`）。Eden 需要它叫 `glslangValidator`，所以要复制一份。在 Linux 或 macOS 上，下载 `...-linux-x86_64-release.zip` 或 `...-macos-universal-release.zip`，并做同样的复制，但不需要 `.exe`。

## 5. 必需的 CMake 选项

Vulkan 验证层包无法正常下载，CMake 在复制时会中止。使用以下 Gradle 参数跳过它：

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

传递方式：`-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`。

这些验证层只是调试辅助。关闭它们不会改变模拟器的行为。

## 6. 构建

一次完成：

```bash
android/scripts/build-kuro-apk.sh
```

如果缺少 Eden 的固定提交，脚本会下载它，应用补丁，将 SDK 路径写入 `local.properties`，查找 glslang、JDK 21 和 SDK，然后进行编译。如果路径不是默认位置，可设置 `EDEN_DIR`、`GLSLANG_DIR`、`JAVA_HOME` 和 `ANDROID_HOME`。

手动构建如下：

```bash
cd vendor/eden/src/android          # 位于仓库根目录下四层
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

在 Windows 上，如果 `ANDROID_HOME` 是 Git Bash 路径（`/c/...`），写入 `local.properties` 时要用 `cygpath -m` 转换。Gradle 不接受这种路径格式。

使用 `assembleMainlineRelease`，不要使用 `assembleRelease`。`assembleRelease` 会构建 Eden 的四个口味，其中 `chromeOS` 是 x86_64。该口味在链接 `core` 库时会失败，并中断整个构建。

补丁 `0008-debug-native-optimization.patch` 让 Debug 构建以 `-O2` 编译 C++；Release 构建本身已使用优化。发布的 APK 是 Release，首次编译大约需要 20 分钟。

需要编译约 3000 个 C++ 文件。首次构建视机器不同，大约需要 40 到 90 分钟。

APK 输出到：

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### 复用原生库的快速构建

如果你至少编译过一次 C++，并且只修改了 Kotlin、Compose 或资源，可以使用：

```bash
android/scripts/build-kuro-apk-fast.sh
```

这个脚本不会重新编译 C++。它会把
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` 中的库复制到 APK，并在结束前检查是否包含 `libyuzu-android.so`。如果该文件夹不存在，脚本会中止并提示运行 `build-kuro-apk.sh`。

不要在 `assembleMainlineRelease` 中手动使用 `-x buildCMakeRelease`：Gradle 会生成一个缺少 `libyuzu-android.so` 的 APK，打开时会崩溃。如果这样做了，之后需要复制库，运行 `stripMainlineReleaseDebugSymbols` 和 `packageMainlineRelease`；快速脚本已经包含这些步骤并会验证结果。

旁边还会生成一个以应用名命名的副本 `Kuro.apk`。它们是同一个文件：Gradle 按模块名命名，脚本最后进行复制。如果手动编译，不会自动生成该副本；请自行执行 `cp app-mainline-release.apk Kuro.apk`。

两个文件相对项目根目录的路径：

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. 安装

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` 位于 SDK 的 `platform-tools` 中。如果不在 `PATH` 中，请使用完整路径。

APK 仅支持 `arm64-v8a`，要求 Android 13 或更高版本（`mainline` 口味的 `minSdk 33`）。它不包含固件或密钥。Release APK 使用 `versionName` `1.0.0`，不可调试；如果没有设置 `ANDROID_KEYSTORE_FILE`，会使用 `debug.keystore` 签名。

**Police Stories 的加载时间。** 使用 `0003-upload-subblock.patch` 的块上传修复后，打开游戏后约 20 秒即可看到标志和标题菜单，约 60 FPS（在 Adreno 840 手机上测得）。之前需要约 1.5 到 2 分钟。加载期间画面可能黑屏几秒：请等待，不要关闭应用或触摸屏幕。

**间歇性音频故障（0x1a80a）。** 有时游戏会在标题出现前约 95 秒自行中止，错误为 `0x1a80a`（`InvalidCmifOutHeader`：模块 10，描述 212），之后回到 Eden 主界面。要捕获发生时的追踪信息，请安装诊断 APK 并读取以下两个文件：

```bash
adb logcat -c
# 打开游戏并等待故障
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

中止的追踪信息（`SetTerminateResult: result=0x1a80a`、`Break: Userspace PANIC!` 以及 `nnSdk` 地址）也会保存在 `/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/` 下的 `files/log/eden_log.txt` 中。

## 8. 如果出错

- **`:switchui` 中的 Compose 编译器错误**：`app/build.gradle.kts` 固定了 `kotlinCompilerExtensionVersion = "1.5.14"`。不要单独修改它：Compose 编译器版本必须与 Kotlin 版本匹配。
- **`Cannot specify compile options for target "boost_..."`**：第 3 步的补丁未应用。
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**：缺少第 5 步的选项。
- **`Required program glslangValidator not found`**：它不在 `PATH` 或 `tools/glslang/bin` 中，或者文件名不是这样。
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**：修改 `JAVA_HOME`。
- **`llvm-ar.exe: error: ... No such file or directory`**：你正在编译 `chromeOS` 口味。请使用 `assembleMainlineRelease`。
- **`vendor/eden/.cache/cpm/` 中的某个包为空**：删除该包对应的文件夹并重新构建，让它重新下载。

## 9. 诊断 APK（无 root 的原生崩溃追踪）

用于在无 root 的手机上查看 Eden 在原生崩溃时（例如退出游戏时）死在哪里。它与普通 APK 相同，只是多了一个信号处理器；普通构建中该功能关闭。

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

处理器会在加载 `libyuzu-android.so` 时安装，并把每次崩溃写入 logcat（标签 `KuroCrash`）以及应用数据文件夹中的 `kuro_crash.log`：

```bash
adb logcat -c
# 打开游戏、退出等
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

要把地址（`libyuzu-android.so+0x...`）转换为函数名：

```bash
android/scripts/symbolize-crash.sh crash.txt
```

该补丁只通过 `android/scripts/patch-kuro.sh` 应用（位于 `android/patches/kuro/0002-crash-handler.patch`）。除了处理器之外，补丁还修复了 `arm_nce.cpp` 中的一行：Eden 的对齐故障处理器现在会保存 `SIGBUS` 之前的动作（以前传入空指针，导致进程死亡）。这个修复也会编译进普通 APK。
