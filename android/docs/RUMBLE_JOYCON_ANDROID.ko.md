# Kuro에서 root 없이 Android로 Joy-Con 실제 rumble 제어

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | **한국어** | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

애플리케이션: Kuro. 날짜: 2026년 12월 16일. 상태: **현재 기기에 대한 조사 종료**.

## 1. 결론

현재 휴대폰(Samsung SM-F971B, Android 17, SDK 37, 빌드 `CP2A.260605.016`)에서는 **root 없이
Kuro나 일반 앱에서 원래 Joy-Con을 진동시킬 수 없습니다**. 원인은 Kuro가 아니라 Samsung
커널에 있습니다. 커널이 force feedback 지원 없이 `hid-nintendo`를 컴파일했습니다
(`# CONFIG_NINTENDO_FF is not set`). Android는 해당 Joy-Con에서 진동 장치를 하나도 보지
못하므로 공개 컨트롤러 진동 API가 사용할 대상이 없습니다.

Android의 공개 Bluetooth API도 Joy-Con의 HID 채널을 열어 rumble 보고서를 보내는 것을 허용하지
않습니다. 제조사 API도 대안이 없습니다. Samsung은 외부 컨트롤러용 rumble API를 문서화하지
않았습니다.

root 없이 가능할 수 있는 새로운 공식 경로가 있습니다: **`android.hardware.hid`**
(`HidManager` / `HidDevice`, API level 37.1, Android 17 QPR1)와 `ACCESS_HID` 권한입니다.
Bluetooth HID를 열고 출력 보고서를 보낼 수 있어 Joy-Con rumble에 필요한 바로 그 기능입니다.
하지만 이 API는 Android 17 QPR1의 것이며 출시 시 Pixel에만 있었고, 다른 제조사는 QPR2(2026년
12월부터)로 받습니다. 이 Samsung 빌드에는 아직 없으며 호환 기기에서 테스트하지 못했습니다.

## 2. 현재 Kuro가 하는 일

현재 흐름:

1. `YuzuInputDevice.kt`가 `InputDevice.getVibratorManager()`(API 31+)로
   `YuzuVibrator.getControllerVibrator(device)`를 만듭니다.
2. `YuzuVibratorManager.supportsVibration()`은
   `vibratorManager.vibratorIds.isNotEmpty()`를 반환합니다.
3. `YuzuPhysicalDevice`는 `!useSystemVibrator && controllerVibrator.supportsVibration()`일
   때만 컨트롤러 진동 장치를 고릅니다. 컨트롤러가 진동 장치를 노출하지 않으면 항상 휴대폰
   진동 장치로 넘어갑니다.

이 휴대폰에서 두 Joy-Con은 `vibratorIds=[]`와 `hasVibrator=false`를 반환합니다
(`InputDevice.getVibratorManager()`에 대한 `app_process` 프로브로 확인):

| 기기 | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

결과: "시스템 진동 사용" 옵션이 꺼져 있어도 **Kuro는 휴대폰을 진동시키고 Joy-Con은 진동시키지
않습니다**.

## 3. Android API가 진동 장치를 보지 못하는 이유

Android는 입력 장치의 evdev 기능(`FF_RUMBLE` / `VIBRATOR` 클래스)에서 컨트롤러 진동 장치를
가져옵니다. `EventHub.cpp`의 `getVibratorIds()`는 장치에 `VIBRATOR` 클래스가 있을 때만 ID를
반환하고, `vibrate()`는 evdev로 `FF_RUMBLE`을 보냅니다.

Linux에서 `drivers/hid/hid-nintendo.c`는 `CONFIG_NINTENDO_FF`가 컴파일될 때만 `EV_FF` /
`FF_RUMBLE`을 등록합니다:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

이 휴대폰 커널의 실제 설정(`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`):

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

드라이버는 로드되고 Joy-Con은 입력(버튼, 스틱, 센서)으로 동작하지만 `NINTENDO_FF`가 없으면
Android가 열거할 force feedback 엔진이 없습니다.

참고: Android 공통 커널(GKI)은 2026년 6월 `gki_defconfig`에 `CONFIG_NINTENDO_FF=y`를
추가했습니다(커밋 `d7374923010474091e1c41c1f7b910f97ca0e4c9`). 같은 달의 이 Samsung 빌드는
이를 활성화하지 않았습니다. 커널은 제조사 것이며 root나 별도 커널 없이는 바꿀 수 없습니다.

`Settings.System.VIBRATE_INPUT_DEVICES`(`vibrate_input_devices`, 기본값 0) 설정은 시스템이
일반 진동을 입력 장치 진동 장치로 위임할지만 정합니다. 진동 장치가 없는 곳에 만들지 못하며,
일반 앱은 `WRITE_SECURE_SETTINGS` 없이 쓸 수 없습니다.

## 4. Bluetooth HID와 raw 접근: 가능한 것과 불가능한 것

원래 Joy-Con은 Bluetooth Classic HID를 사용합니다. 제어 채널 L2CAP PSM `0x11`, 인터럽트 채널
PSM `0x13`입니다. rumble은 출력 보고서 `0x01`(rumble + 하위 명령; 예를 들어 하위 명령
`0x48 0x01`로 진동 활성화)과 `0x10`(rumble만, 왼쪽/오른쪽용 8바이트)로 보냅니다.

root 없는 일반 Android 앱에서:

- **`BluetoothHidDevice`**는 HID *Device* 프로필입니다(휴대폰이 키보드나 컨트롤러 역할). HID
  *Host*로 Joy-Con에 보고서를 보내는 데는 쓸 수 없습니다.
- **`BluetoothDevice.createL2capChannel(int)`**는 Bluetooth LE(LE CoC 채널) 전용입니다. 원래
  Joy-Con은 고전 BR/EDR을 사용하며, 호스트로 PSM `0x11`/`0x13`을 여는 공개 API가 없습니다.
- **WebHID**는 브라우저에서 동작하며 네이티브 앱 안에서는 쓸 수 없습니다. 게다가 Android에서는
  시스템 HID 지원에 의존합니다(5절 참고).
- **`/dev/hidraw0`과 `/dev/hidraw1`**은 존재하지만 `system:system 0600`입니다. `shell` 사용자(uid
  2000)는 `system` 그룹이 아니고 SELinux는 enforcing입니다.
- Joy-Con은 `/sys/devices/virtual/misc/uhid/0005:057E:...` 아래에 나타납니다. 시스템 Bluetooth
  HID 스택이 UHID로 등록하고 `hid-nintendo`가 사용합니다. `/dev/uhid`를 여는 것은 새 가상
  장치를 만드는 것만 허용하며 기존 장치를 여는 것은 아닙니다.

### Shizuku / shell / ADB (root 없음)

`shell` 사용자는 `uhid` 그룹(3011)에 있으므로 `/dev/uinput`과 `/dev/uhid`를 열 수 있습니다.
이를 통해 `FF_RUMBLE`이 있는 가상 게임패드를 만들고, 앱이 직접 통신하는 컨트롤러(예:
`joycon2android`처럼 BLE GATT의 Joy-Con 2)로 rumble을 전달할 수 있습니다.

하지만 시스템 HID로 연결된 원래 Joy-Con에는 부족합니다. `hidraw`는 `system` 소유라 열 수 없고,
`/dev/uhid`로 기존 HID를 열 수 없으며, 호스트 L2CAP HID에 공개 접근도 없습니다. Shizuku는
또한 시작하려면 ADB나 무선 디버깅이 필요하며 일반 앱이 아닙니다.

## 5. 새로운 경로: `android.hardware.hid` (API 37.1)

Android 17 QPR1(API level 37.1)은 `android.hardware.hid` 패키지를 추가했습니다:

- `HidManager`: 연결된 HID 열거(`getDevices()`, `canEnumerateDevices()`).
- `HidDevice`: `open()`, `sendOutputReport()`, `sendFeatureReport()`,
  `getReportDescriptor()`; `TRANSPORT_BLUETOOTH`와 `TRANSPORT_USB` 포함.
- `android.permission.ACCESS_HID` 권한, 보호 수준 `internal|appop`: 설치 권한이 아니라 시스템
  선택기/대화상자로 기기별 부여. 백그라운드 접근은 제한됩니다.

`sendOutputReport()`로 앱은 root 없이 Joy-Con에 진동 활성화 `0x01` 보고서와 rumble `0x10`
보고서를 보낼 수 있습니다. 발견한 유일한 공식적이고 합리적인 경로입니다.

이 문서 작성 시점의 한계:

- API는 **API 37.1(Android 17 QPR1)**이며 출시 시 Pixel에만 있었습니다. QPR2에서 AOSP 코드가
  공개되고 다른 제조사는 2026년 12월부터 받으며, 빌드에 포함한 경우에만 해당합니다.
- 이 Samsung SM-F971B는 SDK 37 / 2026년 6월 빌드입니다. 부분 `HidManager` 클래스(일부
  `canEnumerateDevices()`만)가 있지만 `HidDevice`, `Report`, `Context.HID_SERVICE`, 시스템 HID
  서비스가 없습니다. 사용할 수 없습니다.
- Chrome 159가 설치되어 있고 `ACCESS_HID`를 선언하지만, Android Chrome의 WebHID 지원은 시스템
  `HidManager`에 의존합니다. HID 서비스가 없으면 선택기가 비어 있습니다. WebHID는 웹 페이지에만
  적용됩니다(Android WebView는 지원하지 않음).
- 실제 Joy-Con으로 `HidManager`를 테스트하지 못했습니다. API 37.1 기기가 없었습니다. Kuro에
  통합하기 전에 Android 17 QPR1 Pixel(또는 QPR2 OEM)에서 검증해야 할 경로로 남아 있습니다.

## 6. 제조사 API

Samsung이 외부 Bluetooth 컨트롤러를 진동시키는 공개 API를 찾지 못했습니다. Game Booster /
Game Launcher는 그 기능을 문서화하지 않습니다. Android Game Controller Library(Paddleboat)와
다른 Android haptics API는 같은 `InputDevice.getVibratorManager()`를 사용하므로 같은 커널
제약을 물려받습니다. 검색에 나오는 Samsung gamepads SDK는 Galaxy 휴대폰이 아니라 TV(Tizen)
용입니다.

## 7. 실용적인 대안

1. **휴대폰 진동 장치 사용**(Kuro가 이미 시스템 진동 장치로 자동 전환하여 수행).
2. **Android 드라이버가 `FF_RUMBLE`을 노출하는 컨트롤러 사용**(모델과 드라이버에 따라 많은 USB
   또는 DualSense/Xbox형 Bluetooth 컨트롤러). 그 컨트롤러에서는
   `InputDevice.getVibratorManager()`가 ID를 반환하고 Kuro가 컨트롤러를 진동시킵니다. Joy-Con
   rumble은 아닙니다.
3. **`CONFIG_NINTENDO_FF=y` 커널 또는 root**: Android가 Joy-Con 모터를 보고 Kuro가 수정 없이
   동작할 수 있게 합니다. "root 없음" 요구 사항 밖입니다.
4. **`HidManager`가 있는 Android 17 QPR1/QPR2 기다리기**: 최종 기기에 전체 API가 있으면 Kuro에
   `ACCESS_HID`와 `HidDevice.sendOutputReport()`를 사용하는 선택 경로를 추가할 수 있습니다. 먼저
   호환 기기에서 최소 테스트로 검증하는 것이 좋습니다.

## 8. 다시 확인하는 방법

Joy-Con이 연결된 아무 휴대폰에서:

```bash
# 1. 커널의 rumble 지원
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Android가 보는 진동 장치(Joy-Con에 vibratorIds가 비어 있지 않아야 함)
#    다음을 호출하는 앱/프로브 사용:
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. 새 HID API와 시스템 서비스
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

현재 휴대폰에서 1단계는 `# CONFIG_NINTENDO_FF is not set`, 2단계는 `vibratorIds=[]`, 3단계는
HID 서비스 없음입니다.

## 참고

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- 컨트롤러 haptics: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp`(입력 장치 진동 장치): <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `gki_defconfig`의 `CONFIG_NINTENDO_FF=y`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- `ACCESS_HID` 권한: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice`(`createL2capChannel`): <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID(Joy-Con rumble 예제): <https://developer.chrome.com/docs/capabilities/hid>
- Chrome Android의 WebHID: <https://chromestatus.com/feature/5172464636133376>
- `HidManager` 지원에 따른 WebHID 제한: <https://issues.chromium.org/issues/40628009>
- Android Chrome HID 권한 가이드: <https://support.google.com/chrome/answer/12576972>
- Joy-Con HID 보고서: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android`(Shizuku를 통한 uinput): <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
