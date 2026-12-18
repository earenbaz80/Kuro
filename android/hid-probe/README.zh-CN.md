# Kuro HID probe

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **简体中文**

用于在 Android 17 QPR1（API 37.1）上验证的最小、独立 Android 探测应用：

- `android.hardware.hid.HidManager`、`HidDevice` 和 `Report`。
- 服务 `getSystemService("hid")`、权限 `android.permission.ACCESS_HID` 和 `canEnumerateDevices()`。
- 在工作线程中通过 `getDevices()` 枚举 Joy-Con。
- 使用 `open(Executor, OutcomeReceiver)` 打开设备。
- 发送输出报告 `0x01`（子命令 `0x48 0x01` 用于启用振动）和 `0x10`（仅震动，包含中性数据和 1 秒测试脉冲）。

它不使用 Kuro 的代码，也不修改 Kuro；Gradle 项目是独立的。

## 为什么使用反射

本地 SDK（`compileSdk = 36`）还不包含 `android.hardware.hid.*`。探测应用针对 SDK 36 编译，并通过反射调用 API 37.1 的类。设备上必须存在 Android 17 QPR1 的真实实现和 HID 服务；只有较高的 `SDK_INT` 还不够。

## 编译和安装

在仓库根目录，使用 JDK 17+ 和 Android SDK：

```bash
export JAVA_HOME="/ruta/al/jdk"
export ANDROID_HOME="/ruta/al/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

输出 APK：`android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`。

## 在设备上使用

1. 打开 **Kuro HID probe**。
2. 点击 **Validar HidManager + ACCESS_HID + Joy-Con**。测试会一次性检查：
   - `HidManager`、`HidDevice` 和 `Report` 类。
   - `getSystemService("hid")` 服务。
   - 已声明的 `ACCESS_HID` 权限及其运行时状态。
   - `canEnumerateDevices()==true`。
   - 工作线程中的 `getDevices()`。
   - 至少一个通过蓝牙连接的 Joy-Con `0x057E:0x2006` 或 `0x057E:0x2007`。
   最终结果显示为 `RESULTADO VALIDACIÓN: PASS` 或 `FAIL`。如果因权限失败，继续第 3 步。
3. 点击 **2. Pedir permiso ACCESS_HID**。如果系统弹出对话框，请接受。如果没有对话框或请求被拒绝，`ACCESS_HID` 具有 `internal|appop` 保护，可能需要 ADB：

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   再次点击 **Validar HidManager + ACCESS_HID + Joy-Con**，确认显示 `RESULTADO VALIDACIÓN: PASS`。如果想查看详情，也可以使用 **1. Revisar soporte / permiso**。appop 的准确名称可能因构建而异；如果 `pm grant` 失败，请查看控制台的错误输出。
4. 在 Joy-Con 已通过蓝牙配对的情况下，点击 **3. Enumerar HID**。会列出所有 HID，对于 Nintendo 设备 `vendor 0x057E`，会出现打开它们的按钮：
   - 左 Joy-Con：`0x057E:0x2006`
   - 右 Joy-Con：`0x057E:0x2007`
   - 预期的蓝牙传输方式：`5`。
5. 点击 **Abrir Joy-Con ...** 按钮。日志会显示 `open() OK` 或具体错误。
6. 点击 **Probar rumble (0x01 + 0x10, 1 s)**。探测应用会：
   - 发送带 `counter`、8 字节中性震动数据、子命令 `0x48` 和数据 `0x01` 的 `Report(0x01, ...)`。
   - 在 1 秒内每 50 ms 发送带 `counter` 和测试震动数据的 `Report(0x10, ...)`。
   - 结束时发送中性包 `0x10` 停止电机。
7. 使用 **Enviar neutral (0x10)** 手动停止，并在结束时使用 **Cerrar dispositivo**。

完整日志会显示在屏幕上，也会输出到 logcat：

```bash
adb logcat -s KuroHidProbe
```

## 报告验证

字节以十六进制记录。探测应用使用 API 的文档化形式：

- `Report(int reportId, ByteBuffer data)`：报告 ID 与负载分开。
- `sendOutputReport(report, executor, OutcomeReceiver)`。

预期负载（不包含报告 ID，即传给 `Report` 构造函数的数据）：

- `0x01` 启用振动（`48` 字节）：`[counter] + [8B rumble] + [48 01] + 37 个零字节`。
- `0x10` 仅震动（`9` 字节）：`[counter] + [8B rumble]`。
- 中性震动：`00 01 40 40 00 01 40 40`。
- 测试脉冲：`80 88 20 62 80 88 20 62`（160 Hz + 80 Hz，每个频段振幅 0.5，两侧重复），来自当前核心的 `rumble.cpp`。

如果 Joy-Con 不振动，但 `sendOutputReport` 返回 OK，请按以下顺序检查：

1. 在该构建中，`Report` 是否不在 `ByteBuffer` 内等待报告 ID（与日志对比）。
2. Joy-Con 是否确实已配对，且型号为 `0x2006`/`0x2007`。
3. 设备是否未被其他进程或系统占用。
4. 先尝试修改 `MainActivity.kt` 中的 `RUMBLE_STRONG`，发送更长的脉冲或不同频率/振幅。

## 范围与限制

- 当前环境未在真实的 Android 17 QPR1 硬件上测试；编译是该环境下唯一可用的验证。
- 它不在 Kuro 内实现震动，也不修改 `android/patches/kuro/`。
- 它不处理重新连接、断开回调或读取输入报告；目标是隔离 HID API 和震动发送。
- `ACCESS_HID` 是具有内部/appop 保护的权限：授权流程可能因 Android 17 QPR1 构建而异。探测应用始终显示 `canEnumerateDevices()` 的真实状态以及 `getDevices()`/`open()`/`sendOutputReport()` 的错误。
