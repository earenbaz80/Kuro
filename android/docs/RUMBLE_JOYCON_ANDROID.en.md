# Real Joy-Con rumble from Android without root in Kuro

[Español](RUMBLE_JOYCON_ANDROID.md) | **English** | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

App: Kuro. Date: December 16, 2026. Status: **investigation closed for the current device**.

## 1. Conclusion

On the current phone (Samsung SM-F971B, Android 17, SDK 37, build `CP2A.260605.016`), **it is not
possible to make original Joy-Con controllers vibrate from Kuro or from a normal app without root**.
The reason is not in Kuro: it is in Samsung's kernel, which builds `hid-nintendo` without force
feedback support (`# CONFIG_NINTENDO_FF is not set`). Android sees no vibrator on those Joy-Con, so
the public controller vibration API has nothing to use.

Android's public Bluetooth APIs also do not allow opening the Joy-Con HID channel to send it rumble
reports. Manufacturer APIs do not offer an alternative: Samsung does not document any rumble API for
external controllers.

There is a new official path that could allow it without root: **`android.hardware.hid`**
(`HidManager` / `HidDevice`, API level 37.1, Android 17 QPR1) with the `ACCESS_HID` permission. It
allows opening a Bluetooth HID and sending output reports, which is exactly what Joy-Con rumble
needs. But that API is from Android 17 QPR1: on launch it was only on Pixel, and other
manufacturers receive it with QPR2 (starting in December 2026). This Samsung build does not include
it yet, and it could not be tested on a compatible device.

## 2. What Kuro does today

Current flow:

1. `YuzuInputDevice.kt` creates `YuzuVibrator.getControllerVibrator(device)` from
   `InputDevice.getVibratorManager()` (API 31+).
2. `YuzuVibratorManager.supportsVibration()` returns `vibratorManager.vibratorIds.isNotEmpty()`.
3. `YuzuPhysicalDevice` picks the controller vibrator only if
   `!useSystemVibrator && controllerVibrator.supportsVibration()`. If the controller exposes no
   vibrator, it always falls back to the phone vibrator.

On this phone, both Joy-Con return `vibratorIds=[]` and `hasVibrator=false` (checked with an
`app_process` probe on `InputDevice.getVibratorManager()`):

| Device | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

Result: **Kuro vibrates the phone, not the Joy-Con**, even when the "Use system vibration" option is
disabled.

## 3. Why Android's API does not see the vibrator

Android gets a controller's vibrators from the input device's evdev capabilities (`FF_RUMBLE` /
`VIBRATOR` class). In `EventHub.cpp`, `getVibratorIds()` only returns IDs if the device has the
`VIBRATOR` class, and `vibrate()` sends an `FF_RUMBLE` over evdev.

On Linux, `drivers/hid/hid-nintendo.c` only registers `EV_FF` / `FF_RUMBLE` when `CONFIG_NINTENDO_FF`
is built:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

Actual kernel config on this phone (`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`):

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

The driver loads and the Joy-Con work as input (buttons, sticks, sensors), but without
`NINTENDO_FF` there is no force feedback motor for Android to enumerate.

Note: the common Android kernel (GKI) added `CONFIG_NINTENDO_FF=y` to `gki_defconfig` in June 2026
(commit `d7374923010474091e1c41c1f7b910f97ca0e4c9`). This Samsung build, from that same month, does
not enable it; the kernel is from the manufacturer and cannot be changed without root or a custom
kernel.

The `Settings.System.VIBRATE_INPUT_DEVICES` setting (`vibrate_input_devices`, 0 by default) only
decides whether the system delegates general vibrations to input device vibrators. It does not
create a vibrator where there is none, and a normal app cannot write it without
`WRITE_SECURE_SETTINGS`.

## 4. Bluetooth HID and raw access: what is possible and what is not

Original Joy-Con controllers use Bluetooth Classic HID: L2CAP control channel PSM `0x11`,
interruption channel PSM `0x13`. Rumble is sent with output reports `0x01` (rumble + subcommand;
for example subcommand `0x48 0x01` enables vibration) and `0x10` (rumble only, 8 bytes for
left/right).

From a normal Android app, without root:

- **`BluetoothHidDevice`** is the HID *Device* profile (the phone acts as a keyboard or controller).
  It cannot act as a HID *Host* and send reports to a Joy-Con.
- **`BluetoothDevice.createL2capChannel(int)`** is only for Bluetooth LE (LE CoC channels). The
  original Joy-Con uses classic BR/EDR; there is no public API to open PSM `0x11`/`0x13` as a host.
- **WebHID** works in a browser, not inside a native app. Also, on Android it depends on system HID
  support (see section 5).
- **`/dev/hidraw0` and `/dev/hidraw1`** exist, but they are `system:system 0600`; the `shell` user
  (uid 2000) is not in the `system` group and SELinux is enforcing.
- The Joy-Con appear under `/sys/devices/virtual/misc/uhid/0005:057E:...`: the system Bluetooth HID
  stack registers them through UHID and `hid-nintendo` consumes them. Opening `/dev/uhid` only
  allows creating new virtual devices, not opening an existing one.

### Shizuku / shell / ADB (without root)

The `shell` user is in the `uhid` group (3011), so it can open `/dev/uinput` and `/dev/uhid`. That
allows creating a virtual gamepad with `FF_RUMBLE` and forwarding rumble to a controller the app
talks to directly on its own (for example a Joy-Con 2 over BLE GATT, as `joycon2android` does).

But for original Joy-Con connected as system HID it is not enough: `hidraw` cannot be opened (it
belongs to `system`), the existing HID cannot be opened through `/dev/uhid`, and there is no public
access to the host's L2CAP HID either. Shizuku also requires ADB or wireless debugging to start; it
is not a normal app.

## 5. The new path: `android.hardware.hid` (API 37.1)

Android 17 QPR1 (API level 37.1) added the `android.hardware.hid` package:

- `HidManager`: enumerates connected HID devices (`getDevices()`, `canEnumerateDevices()`).
- `HidDevice`: `open()`, `sendOutputReport()`, `sendFeatureReport()`, `getReportDescriptor()`;
  includes `TRANSPORT_BLUETOOTH` and `TRANSPORT_USB`.
- Permission `android.permission.ACCESS_HID`, with `internal|appop` protection: it is granted per
  device through a system selector/dialog, not as a normal install permission. Background access is
  restricted.

With `sendOutputReport()` an app could send the Joy-Con the `0x01` report to enable vibration and
the `0x10` rumble report, without root. It is the only official and reasonable path found.

Limits as of this document:

- The API is **API 37.1 (Android 17 QPR1)** and on release it was only on Pixel; the code is
  published in AOSP with QPR2, and other manufacturers receive it starting in December 2026, if
  their build includes it.
- This Samsung SM-F971B is SDK 37 / June 2026 build. It has a partial `HidManager` class (only
  `canEnumerateDevices()`), but lacks `HidDevice`, `Report`, `Context.HID_SERVICE` and the system
  HID service. It cannot be used.
- Chrome 159 is installed and declares `ACCESS_HID`, but Chrome's WebHID support on Android relies
  on the system `HidManager`; without the HID service the selector stays empty. WebHID also only
  applies to web pages (Android WebView does not support it).
- `HidManager` could not be tested with real Joy-Con because no API 37.1 device was available. It
  remains a path to validate on a Pixel with Android 17 QPR1 (or an OEM with QPR2) before integrating
  it into Kuro.

## 6. Manufacturer APIs

No public Samsung API was found to make external Bluetooth controllers vibrate. Game Booster /
Game Launcher do not document that function. The Android Game Controller Library (Paddleboat) and
the rest of Android's haptics APIs use the same `InputDevice.getVibratorManager()`, so they inherit
the same kernel limitation. The Samsung gamepad SDK that appears in searches is for TV (Tizen), not
for Galaxy phones.

## 7. Practical alternatives

1. **Use the phone vibrator** (what Kuro already does through the automatic fallback to the system
   vibrator).
2. **Use a controller whose Android driver exposes `FF_RUMBLE`** (many USB or Bluetooth controllers
   such as DualSense/Xbox, depending on model and driver). With that controller,
   `InputDevice.getVibratorManager()` does return IDs and Kuro vibrates the controller; it is not
   Joy-Con rumble.
3. **Kernel with `CONFIG_NINTENDO_FF=y` or root**: it would let Android see the Joy-Con motors and
   make Kuro work unchanged. It falls outside the "without root" requirement.
4. **Wait for Android 17 QPR1/QPR2 with `HidManager`**: if the final device has the full API, an
   optional path with `ACCESS_HID` and `HidDevice.sendOutputReport()` could be added to Kuro. Before
   that, validate it with a minimal test on a compatible device.

## 8. How to check again

On any phone with Joy-Con connected:

```bash
# 1. Kernel rumble support
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Vibrators Android sees (must show non-empty vibratorIds for the Joy-Con)
#    Use an app/probe that calls:
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. New HID API and system service
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

On the current phone, step 1 returns `# CONFIG_NINTENDO_FF is not set`, step 2 returns
`vibratorIds=[]`, and step 3 shows no HID service.

## References

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- Controller haptics: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp` (input device vibrators): <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `CONFIG_NINTENDO_FF=y` in `gki_defconfig`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- `ACCESS_HID` permission: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice` (`createL2capChannel`): <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID (Joy-Con rumble example): <https://developer.chrome.com/docs/capabilities/hid>
- WebHID on Chrome Android: <https://chromestatus.com/feature/5172464636133376>
- WebHID restriction based on `HidManager` availability: <https://issues.chromium.org/issues/40628009>
- Chrome HID permissions guide on Android: <https://support.google.com/chrome/answer/12576972>
- Joy-Con HID reports: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android` (uinput via Shizuku): <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
