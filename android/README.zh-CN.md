# SwitchOS Android（Kotlin + Jetpack Compose + C++17 NDK）

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **简体中文**

与 Web 原型一起生成的 Android Studio 原生项目。

## Eden

- `switchui/`：我们用 Compose 编写的 Switch 界面（主菜单和设置）。
- `switchui-demo/`：使用示例数据展示这些界面的最小应用。
- 原先以补丁形式应用的改动已经应用到代码树中（保留在 `main` 上直到标签 `v1.1.2`）。
- `scripts/`：`build-kuro-apk.sh` 从仓库根目录（Eden 和 Kuro）构建完整的 Kuro APK，`build-kuro-apk-fast.sh` 复用已经编译好的原生库，`release-kuro.sh` 准备版本、APK 和 SHA256SUMS（加 `--upload` 会发布到 GitHub）。
- `BUILD_KURO_APK.md`：从零构建 Kuro APK 的完整步骤（西班牙语）。

## 构建 UI 演示（`switchui-demo`）

此文件夹的 `settings.gradle.kts` 只包含 `:app`。演示在 `demo-build/` 中有自己的构建，不依赖 Eden，包含 `switchui` 和 `switchui-demo`。

在仓库根目录运行：

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

不设置 `GRADLE_USER_HOME` 也能运行；只需指向有空间的磁盘。

脚本使用 `android/` 的 wrapper 和以下固定配置：

- Kotlin 1.9.24 和 Compose 1.5.14，位于 `demo-build/build.gradle.kts`。这些版本与模块中的 `kotlinCompilerExtensionVersion = "1.5.14"` 匹配。
- Android Gradle Plugin 8.7.2 和 Gradle 8.9。
- JDK：优先使用 `JAVA_HOME`，否则使用 `vendor/jdk21/jdk-*`，否则使用 `PATH` 中的 `java`。
- SDK：优先使用 `ANDROID_HOME`，否则使用各系统的默认路径。

输出：`android/demo-build/build/outputs/apk/Kuro-debug.apk`（包名 `com.switchos.switchui.demo`，标签 “Kuro UI demo”）。

Gradle 按模块名（`switchui-demo`）命名 APK。有一个 `kuroApk` 任务会将其复制为 `Kuro-debug.apk`；它位于 `demo-build/build.gradle.kts`。

不用脚本手动执行：

```bash
cd android
./gradlew -p demo-build kuroApk
```

如果以后从 Eden 构建演示（Eden 的 settings 已包含这两个模块），Eden 会传给它们自己的 Kotlin 1.9.20。不要把模块版本改为 2.0：这会破坏 Eden 的构建。

## 结构
- `app/src/main/cpp/`：C++17 核心（`chip8_core.cpp`、`rom_parser.cpp`、`native_bridge.cpp`、`CMakeLists.txt`）。
- `app/src/main/cpp/emulator_core.hpp`：`IEmulatorCore` 接口。所有核心都实现它，UI 只通过该接口通信。
- `app/src/main/cpp/core_registry.cpp`：核心注册表。它是未来 Switch 核心的入口。
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`：Kotlin 中的同一接口，`Chip8Core` 的桥接以及 `EmulatorCores` 注册表。核心列表不再写死在 Kotlin 中：它通过 JNI 从 `availableCores()` 获取。
- `app/src/main/java/com/switchos/emulator/`：Jetpack Compose 编写的 Switch 界面（`MainActivity.kt`、`SwitchScreens.kt`、`SwitchTheme.kt`）、JNI 桥接（`NativeBridge.kt`）、PCM 音频（`SwitchAudio.kt`）以及手柄/陀螺仪/电池的真实读取（`ControllerSensorManager.kt`）。

## 如何在 Android Studio 中构建
1. 下载或复制整个 `android/` 文件夹。
2. 使用 **Android Studio**（Ladybug / Meerkat 或更高版本）打开 `android/` 文件夹。
3. 在 **SDK Manager -> SDK Tools** 中，确保已安装 **NDK (Side by side)** 和 **CMake 3.22.1**。
4. 等待 Gradle 同步完成，然后点击 **Run** 或 **Build > Build APK(s)**。
