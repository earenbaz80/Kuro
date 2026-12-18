# 在 Kuro 中从 Android 无 root 实现 Joy-Con 真实震动

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | **简体中文**

应用：Kuro。日期：2026 年 12 月 16 日。状态：**针对当前设备的研究已结束**。

## 1. 结论

在当前手机（Samsung SM-F971B，Android 17，SDK 37，构建 `CP2A.260605.016`）上，**无法从 Kuro 或普通无 root 应用让原装 Joy-Con 震动**。原因不在 Kuro，而在 Samsung 内核：它编译 `hid-nintendo` 时没有 force feedback 支持（`# CONFIG_NINTENDO_FF is not set`）。Android 在这些 Joy-Con 上看不到任何振动器，因此手柄振动的公共 API 没有可用的对象。

Android 的公共蓝牙 API 也无法打开 Joy-Con 的 HID 通道来发送震动报告。厂商 API 也没有替代方案：Samsung 没有为外部手柄记录任何震动 API。

有一条新的官方途径可能在无 root 下实现：带 `ACCESS_HID` 权限的 **`android.hardware.hid`**（`HidManager` / `HidDevice`，API level 37.1，Android 17 QPR1）。它允许打开蓝牙 HID 并发送输出报告，这正是 Joy-Con 震动需要的。但该 API 属于 Android 17 QPR1：发布时只有 Pixel，其余厂商在 QPR2（2026 年 12 月起）获得。此 Samsung 构建还不包含它，也无法在兼容设备上测试。

## 2. Kuro 当前的行为

当前流程：

1. `YuzuInputDevice.kt` 通过 `InputDevice.getVibratorManager()`（API 31+）创建 `YuzuVibrator.getControllerVibrator(device)`。
2. `YuzuVibratorManager.supportsVibration()` 返回 `vibratorManager.vibratorIds.isNotEmpty()`。
3. `YuzuPhysicalDevice` 仅在 `!useSystemVibrator && controllerVibrator.supportsVibration()` 时选择手柄振动器。如果手柄没有振动器，将始终退回手机振动器。

在这台手机上，两个 Joy-Con 都返回 `vibratorIds=[]` 和 `hasVibrator=false`（通过针对 `InputDevice.getVibratorManager()` 的 `app_process` 探测确认）：

| 设备 | ID | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch 左 Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch 右 Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

结果：**Kuro 让手机振动，而不是 Joy-Con**，即使关闭了“使用系统振动”选项。

## 3. 为什么 Android API 看不到振动器

Android 从输入设备的 evdev 能力获取手柄振动器（`FF_RUMBLE` / `VIBRATOR` 类）。在 `EventHub.cpp` 中，只有设备具有 `VIBRATOR` 类时 `getVibratorIds()` 才返回 ID，而 `vibrate()` 会通过 evdev 发送 `FF_RUMBLE`。

在 Linux 中，`drivers/hid/hid-nintendo.c` 只有在编译 `CONFIG_NINTENDO_FF` 时才注册 `EV_FF` / `FF_RUMBLE`：

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

此手机内核的实际配置（`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`）：

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

驱动会加载，Joy-Con 作为输入设备（按键、摇杆、传感器）工作，但没有 `NINTENDO_FF` 就没有 Android 可枚举的 force feedback 电机。

补充：Android 通用内核（GKI）在 2026 年 6 月将 `CONFIG_NINTENDO_FF=y` 加入 `gki_defconfig`（提交 `d7374923010474091e1c41c1f7b910f97ca0e4c9`）。同月的这个 Samsung 构建没有启用它；内核属于厂商，没有 root 或自定义内核无法修改。

设置 `Settings.System.VIBRATE_INPUT_DEVICES`（`vibrate_input_devices`，默认 0）只决定系统是否将一般振动委托给输入设备振动器。它不能在不存在振动器的地方创建振动器，普通应用没有 `WRITE_SECURE_SETTINGS` 也不能写入它。

## 4. 蓝牙 HID 和 raw 访问：能做什么，不能做什么

原装 Joy-Con 使用 Bluetooth Classic HID：控制通道 L2CAP PSM `0x11`，中断通道 PSM `0x13`。震动通过输出报告 `0x01`（震动 + 子命令；例如子命令 `0x48 0x01` 启用振动）和 `0x10`（仅震动，左/右各 8 字节）发送。

普通无 root 的 Android 应用：

- **`BluetoothHidDevice`** 是 HID *Device* 配置文件（手机充当键盘或手柄）。它不能作为 HID *Host* 向 Joy-Con 发送报告。
- **`BluetoothDevice.createL2capChannel(int)`** 仅适用于 Bluetooth LE（LE CoC 通道）。原装 Joy-Con 使用经典 BR/EDR；没有作为 host 打开 PSM `0x11`/`0x13` 的公共 API。
- **WebHID** 用于浏览器，不适用于原生应用。此外在 Android 上它依赖系统的 HID 支持（见第 5 节）。
- **`/dev/hidraw0` 和 `/dev/hidraw1`** 存在，但权限为 `system:system 0600`；`shell` 用户（uid 2000）不在 `system` 组中，且 SELinux 处于 enforcing 模式。
- Joy-Con 出现在 `/sys/devices/virtual/misc/uhid/0005:057E:...` 下：系统的 Bluetooth HID 栈通过 UHID 注册它们，然后由 `hid-nintendo` 使用。打开 `/dev/uhid` 只能创建新的虚拟设备，不能打开已存在的设备。

### Shizuku / shell / ADB（无 root）

`shell` 用户确实属于 `uhid` 组（3011），因此可以打开 `/dev/uinput` 和 `/dev/uhid`。这允许创建带 `FF_RUMBLE` 的虚拟 gamepad，并把震动转发给应用能直接通信的手柄（例如通过 BLE GATT 的 Joy-Con 2，如 `joycon2android` 所做）。

但对于作为系统 HID 连接的原装 Joy-Con 还不够：无法打开 `hidraw`（属于 `system`），无法通过 `/dev/uhid` 打开现有 HID，也没有对 host L2CAP HID 的公共访问。此外 Shizuku 需要 ADB 或无线调试才能启动，不是普通应用。

## 5. 新途径：`android.hardware.hid`（API 37.1）

Android 17 QPR1（API level 37.1）添加了 `android.hardware.hid` 包：

- `HidManager`：枚举已连接的 HID（`getDevices()`、`canEnumerateDevices()`）。
- `HidDevice`：`open()`、`sendOutputReport()`、`sendFeatureReport()`、`getReportDescriptor()`；包含 `TRANSPORT_BLUETOOTH` 和 `TRANSPORT_USB`。
- 权限 `android.permission.ACCESS_HID`，保护级别 `internal|appop`：通过系统的选择器/对话框按设备授予，而不是普通安装权限。后台访问受限。

通过 `sendOutputReport()`，应用可以在无 root 下向 Joy-Con 发送启用振动的 `0x01` 报告和震动的 `0x10` 报告。这是找到的唯一合理官方途径。

截至本文档日期的限制：

- 该 API 属于 **API 37.1（Android 17 QPR1）**，发布时只有 Pixel；代码随 QPR2 发布到 AOSP，其他厂商从 2026 年 12 月起获得，前提是其构建包含它。
- 这台 Samsung SM-F971B 是 SDK 37 / 2026 年 6 月构建。它有一个部分的 `HidManager` 类（只有 `canEnumerateDevices()`），但缺少 `HidDevice`、`Report`、`Context.HID_SERVICE` 和系统 HID 服务。无法使用。
- 已安装 Chrome 159 并声明 `ACCESS_HID`，但 Chrome 在 Android 上的 WebHID 支持依赖系统的 `HidManager`；没有 HID 服务时选择器为空。此外 WebHID 只适用于网页（Android WebView 不支持它）。
- 由于手边没有 API 37.1 设备，无法用真实 Joy-Con 测试 `HidManager`。在集成到 Kuro 之前，仍需在运行 Android 17 QPR1 的 Pixel（或带 QPR2 的 OEM 设备）上验证。

## 6. 厂商 API

没有找到 Samsung 的公共 API 来让外部蓝牙手柄振动。Game Booster / Game Launcher 也没有记录该功能。Android Game Controller Library（Paddleboat）以及其他 Android 触觉 API 使用同一个 `InputDevice.getVibratorManager()`，因此也受同样的内核限制。搜索结果中出现的 Samsung 手柄 SDK 面向电视（Tizen），而不是 Galaxy 手机。

## 7. 实际替代方案

1. **使用手机振动器**（Kuro 已经通过自动回退到系统振动器做到）。
2. **使用 Android 驱动暴露 `FF_RUMBLE` 的手柄**（许多 USB 或蓝牙手柄如 DualSense/Xbox，取决于型号和驱动）。使用该手柄时，`InputDevice.getVibratorManager()` 会返回 ID，Kuro 会振动手柄；这不是 Joy-Con 震动。
3. **使用带 `CONFIG_NINTENDO_FF=y` 的内核或 root**：可让 Android 看到 Joy-Con 电机，Kuro 无需修改即可工作。但这不符合“无 root”要求。
4. **等待带 `HidManager` 的 Android 17 QPR1/QPR2**：如果最终设备有完整 API，可在 Kuro 中添加基于 `ACCESS_HID` 和 `HidDevice.sendOutputReport()` 的可选路径。接入前应先在兼容设备上做最小测试验证。

## 8. 如何重新检查

在任何连接了 Joy-Con 的手机上：

```bash
# 1. 内核中的震动支持
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Android 看到的振动器（Joy-Con 应显示非空 vibratorIds）
#    使用调用以下内容的应用/探测：
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. 新 HID API 和系统服务
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

在当前手机上，第 1 步输出 `# CONFIG_NINTENDO_FF is not set`，第 2 步输出 `vibratorIds=[]`，第 3 步不显示任何 HID 服务。

## 参考

- Android `InputDevice`：<https://developer.android.com/reference/android/view/InputDevice>
- 手柄触觉反馈：<https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp`（输入设备振动器）：<https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`：<https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI：`gki_defconfig` 中的 `CONFIG_NINTENDO_FF=y`：<https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`：<https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`：<https://developer.android.com/reference/android/hardware/hid/HidDevice>
- 权限 `ACCESS_HID`：<https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`：<https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice`（`createL2capChannel`）：<https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID（Joy-Con 震动示例）：<https://developer.chrome.com/docs/capabilities/hid>
- Chrome Android 上的 WebHID：<https://chromestatus.com/feature/5172464636133376>
- 根据 `HidManager` 可用性限制 WebHID：<https://issues.chromium.org/issues/40628009>
- Chrome Android HID 权限指南：<https://support.google.com/chrome/answer/12576972>
- Joy-Con HID 报告：<https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android`（通过 Shizuku 使用 uinput）：<https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
