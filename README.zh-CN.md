# Kuro

Kuro 是一款基于 Eden/yuzu 的 Android 版 Nintendo Switch 模拟器，拥有受 Nintendo Switch 启发的独立界面。

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **简体中文**

## 功能

- 独立主菜单，包含游戏轮播、手柄状态指示和快捷操作。
- 主菜单和设置使用自有图标和自有视觉风格，不再使用 Material 图标。
- 设置和玩家控制屏幕已迁移到 Jetpack Compose。
- Nintendo Switch 风格设置：外观、语言、控制、模拟、图形、音频和数据。
- 设备配置可根据手机自动优化性能。
- GPU 驱动管理，包括在 Adreno GPU 上支持 Turnip。
- 图形设置：GPU 精度、分辨率、缩放滤镜、FSR/SGSR、抗锯齿和着色器缓存。
- 支持手柄和 Joy-Con、震动、陀螺仪和按键叠加层。
- 性能叠加层、后处理效果、帧生成和画面放大。
- 内置图库，用于查看 Kuro 保存的截图。
- 诊断导出（版本、设备、GPU、配置和日志，含主日志 `kuro_log.txt`）用于报告问题。
- 支持西班牙语、德语、英语等多种语言。

## 系统要求

- Android 13 或更高版本。
- `arm64-v8a` 设备。
- 您自己的 `prod.keys` 和 Nintendo Switch 固件文件。Kuro 不包含密钥、固件或游戏。

## 安装

从 [Releases](https://github.com/earenbaz80/Kuro/releases/latest) 下载最新 APK，并安装到手机上。

## 构建

完整的 Kuro APK 构建步骤见 [`android/BUILD_KURO_APK.zh-CN.md`](android/BUILD_KURO_APK.zh-CN.md)。

快速开始：

```bash
android/scripts/build-kuro-apk.sh
```

如果已构建原生库，只修改了 Kotlin、资源或界面：

```bash
android/scripts/build-kuro-apk-fast.sh
```

本仓库是 Eden 的 fork：Eden 代码和应用已包含在内，无需克隆 Eden 或应用补丁。APK 输出到 `src/android/app/build/outputs/apk/mainline/release/Kuro.apk`。v1.1.2 发布版使用版本 `1.1.2`。

## 目录结构

- `android/BUILD_KURO_APK.zh-CN.md`：完整 APK 构建指南。
- `android/scripts/`：构建 APK、准备发布和诊断工具的脚本。
- `android/switchui/`：包含 Kuro 界面屏幕的 Compose 库。
- `android/switchui-demo/`：使用示例数据的界面演示。
- `android/hid-probe/`：HID 手柄诊断工具。
- `src/`：Eden 代码；`src/android/app` 是 Kuro 应用。
- `README.eden.md`：Eden 原始 README。
- `web/`：早期的网页原型。

## 文档

- [Android 文档](android/README.zh-CN.md)
- [Kuro APK 构建指南](android/BUILD_KURO_APK.zh-CN.md)
- [Kuro HID probe](android/hid-probe/README.zh-CN.md)
- [在 Android 上实现 Joy-Con 真实震动](android/docs/RUMBLE_JOYCON_ANDROID.zh-CN.md)
- [F0 测试台](android/docs/F0_BANCO_DE_PRUEBAS.zh-CN.md)
- [F0 fixtures](tests/fixtures/README.zh-CN.md)

## 致谢与许可

Kuro 根据 **GPL-3.0** 许可证分发，并保留 Eden/yuzu 及使模拟器成为可能的各种开源项目的许可证和致谢信息。Eden 代码作为 fork 包含在内，其许可证和致谢信息见 `LICENSE.txt`、`LICENSES/` 和 `README.eden.md`。

完整许可证文本请参阅 [`LICENSE`](LICENSE)。
