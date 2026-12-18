# Kuro HID probe

[Español](README.md) | **English** | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Minimal, isolated Android probe to validate on Android 17 QPR1 (API 37.1):

- `android.hardware.hid.HidManager`, `HidDevice` and `Report`.
- Service `getSystemService("hid")`, permission `android.permission.ACCESS_HID` and
  `canEnumerateDevices()`.
- Joy-Con enumeration with `getDevices()` on a worker thread.
- Opening with `open(Executor, OutcomeReceiver)`.
- Sending output reports `0x01` (subcommand `0x48 0x01` to enable vibration) and `0x10`
  (rumble only, with neutral data and a 1 s test pulse).

It does not use Kuro code or modify Kuro; the Gradle project is independent.

## Why it uses reflection

The local SDK (`compileSdk = 36`) does not yet contain `android.hardware.hid.*`. The probe compiles
against SDK 36 and invokes the API 37.1 classes through reflection. The device must have the real
Android 17 QPR1 implementation and the HID service; a high `SDK_INT` alone is not enough.

## Build and install

From the repository root, with JDK 17+ and the Android SDK:

```bash
export JAVA_HOME="/path/to/jdk"
export ANDROID_HOME="/path/to/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

Output APK: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## Use on the device

1. Open **Kuro HID probe**.
2. Tap **Validate HidManager + ACCESS_HID + Joy-Con**. The test checks in a single step:
   - `HidManager`, `HidDevice` and `Report` classes.
   - Service `getSystemService("hid")`.
   - Permission `ACCESS_HID` declared and its runtime state.
   - `canEnumerateDevices()==true`.
   - `getDevices()` on a worker thread.
   - At least one Joy-Con `0x057E:0x2006` or `0x057E:0x2007` over Bluetooth.
   The final result is shown as `RESULTADO VALIDACIÓN: PASS` or `FAIL`.
   If it fails because of permission, continue with step 3.
3. Tap **2. Request ACCESS_HID permission**. If the system shows a dialog, accept it. If there is
   no dialog or it stays denied, `ACCESS_HID` has `internal|appop` protection and may require ADB:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   Tap **Validate HidManager + ACCESS_HID + Joy-Con** again and confirm
   `RESULTADO VALIDACIÓN: PASS`. If you want to see the details, also use
   **1. Check support / permission**. The exact appop names may vary by build; if `pm grant` fails,
   check the error output in the console.
4. With the Joy-Con paired over Bluetooth, tap **3. Enumerate HID**. All HIDs are listed and, for
   Nintendo devices `vendor 0x057E`, buttons appear to open them:
   - Left Joy-Con: `0x057E:0x2006`
   - Right Joy-Con: `0x057E:0x2007`
   - Expected Bluetooth transport: `5`.
5. Tap the **Open Joy-Con ...** button. The log shows `open() OK` or the exact error.
6. Tap **Test rumble (0x01 + 0x10, 1 s)**. The probe:
   - Sends `Report(0x01, ...)` with `counter`, 8-byte neutral rumble, subcommand `0x48` and data
     `0x01`.
   - Sends `Report(0x10, ...)` with `counter` + test rumble every 50 ms for 1 s.
   - When finished, sends a neutral `0x10` packet to stop the motor.
7. Use **Send neutral (0x10)** to stop manually and **Close device** when done.

The full log appears on screen and in logcat:

```bash
adb logcat -s KuroHidProbe
```

## Report validation

The bytes are logged in hexadecimal. The probe uses the documented API form:

- `Report(int reportId, ByteBuffer data)`: the report ID is separate from the payload.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

Expected payloads (without the report ID, as passed to the `Report` constructor):

- `0x01` enable vibration (`48` bytes): `[counter] + [8B rumble] + [48 01] + 37 zero bytes`.
- `0x10` rumble only (`9` bytes): `[counter] + [8B rumble]`.
- Neutral rumble: `00 01 40 40 00 01 40 40`.
- Test pulse: `80 88 20 62 80 88 20 62` (160 Hz + 80 Hz, amplitude 0.5 per band, duplicated for
  both sides), derived from `rumble.cpp` in the current core.

If the Joy-Con does not vibrate but `sendOutputReport` returns OK, check in this order:

1. That `Report` does not expect the report ID inside `ByteBuffer` in that build (compare with the
   log).
2. That the Joy-Con is actually paired and is `0x2006`/`0x2007`.
3. That the device is not reserved by another process or by the system.
4. Try a longer pulse or a different frequency/amplitude first by modifying `RUMBLE_STRONG` in
   `MainActivity.kt`.

## Scope and limits

- It was not tested on real Android 17 QPR1 hardware from this environment; compilation is the
  verification available here.
- It does not implement rumble inside Kuro or modify `android/patches/kuro/`.
- It does not handle reconnection, disconnect callbacks or input report reading; the goal is to
  isolate the HID API and rumble sending.
- `ACCESS_HID` is a permission with internal/appop protection: the grant flow can change between
  Android 17 QPR1 builds. The probe always shows the real state of `canEnumerateDevices()` and the
  errors from `getDevices()`/`open()`/`sendOutputReport()`.
