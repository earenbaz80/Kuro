# Kuro HID probe

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | **한국어** | [简体中文](README.zh-CN.md)

Android 17 QPR1(API 37.1)에서 검증하기 위한 최소한의 독립 Android 프로브:

- `android.hardware.hid.HidManager`, `HidDevice`, `Report`.
- `getSystemService("hid")` 서비스, `android.permission.ACCESS_HID` 권한, `canEnumerateDevices()`.
- 작업자 스레드에서 `getDevices()`로 Joy-Con 열거.
- `open(Executor, OutcomeReceiver)`로 열기.
- 출력 보고서 `0x01`(진동 활성화용 하위 명령 `0x48 0x01`)과 `0x10`(중립 데이터와 1초 테스트
  펄스로 rumble만 전송) 보내기.

Kuro 코드를 사용하지 않고 Kuro를 수정하지 않습니다. Gradle 프로젝트는 독립적입니다.

## 왜 리플렉션을 사용하는가

로컬 SDK(`compileSdk = 36`)에는 아직 `android.hardware.hid.*`가 없습니다. 프로브는 SDK 36으로
컴파일하고 API 37.1 클래스를 리플렉션으로 호출합니다. 기기에는 실제 Android 17 QPR1 구현과 HID
서비스가 있어야 합니다. `SDK_INT`가 높은 것만으로는 충분하지 않습니다.

## 빌드 및 설치

저장소 루트에서 JDK 17+와 Android SDK로:

```bash
export JAVA_HOME="/ruta/al/jdk"
export ANDROID_HOME="/ruta/al/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

출력 APK: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## 기기에서 사용하기

1. **Kuro HID probe**를 엽니다.
2. **Validar HidManager + ACCESS_HID + Joy-Con**을 누릅니다. 테스트는 한 번에 다음을 확인합니다:
   - `HidManager`, `HidDevice`, `Report` 클래스.
   - `getSystemService("hid")` 서비스.
   - `ACCESS_HID` 권한 선언과 런타임 상태.
   - `canEnumerateDevices()==true`.
   - 작업자 스레드의 `getDevices()`.
   - Bluetooth로 연결된 Joy-Con `0x057E:0x2006` 또는 `0x057E:0x2007`이 하나 이상.
   최종 결과는 `RESULTADO VALIDACIÓN: PASS` 또는 `FAIL`로 표시됩니다.
   권한 문제로 실패하면 3단계를 계속하세요.
3. **2. Pedir permiso ACCESS_HID**를 누릅니다. 시스템 대화상자가 나타나면 수락하세요. 대화상자가
   없거나 거부되면 `ACCESS_HID`가 `internal|appop` 보호를 갖고 있어 ADB가 필요할 수 있습니다:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   다시 **Validar HidManager + ACCESS_HID + Joy-Con**을 누르고
   `RESULTADO VALIDACIÓN: PASS`를 확인하세요. 자세히 보려면
   **1. Revisar soporte / permiso**도 사용하세요. 정확한 appop 이름은 빌드에 따라 다를 수
   있습니다. `pm grant`가 실패하면 콘솔의 오류 출력을 확인하세요.
4. Joy-Con을 Bluetooth로 페어링한 상태에서 **3. Enumerar HID**를 누릅니다. 모든 HID가 나열되며,
   Nintendo 기기 `vendor 0x057E`에는 여는 버튼이 나타납니다:
   - 왼쪽 Joy-Con: `0x057E:0x2006`
   - 오른쪽 Joy-Con: `0x057E:0x2007`
   - 예상 Bluetooth 전송: `5`.
5. **Abrir Joy-Con ...** 버튼을 누릅니다. 로그에 `open() OK` 또는 정확한 오류가 표시됩니다.
6. **Probar rumble (0x01 + 0x10, 1 s)**을 누릅니다. 프로브는:
   - `counter`, 8바이트 중립 rumble, 하위 명령 `0x48`, 데이터 `0x01`로 `Report(0x01, ...)`를
     보냅니다.
   - 1초 동안 50ms마다 `counter`와 테스트 rumble로 `Report(0x10, ...)`를 보냅니다.
   - 끝나면 모터를 멈추기 위해 중립 `0x10` 패킷을 보냅니다.
7. **Enviar neutral (0x10)**으로 수동으로 멈추고, 끝나면 **Cerrar dispositivo**를 누릅니다.

전체 로그는 화면과 logcat에 나타납니다:

```bash
adb logcat -s KuroHidProbe
```

## 보고서 검증

바이트는 16진수로 기록됩니다. 프로브는 문서화된 API 형식을 사용합니다:

- `Report(int reportId, ByteBuffer data)`: report ID가 payload와 분리됩니다.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

예상 payload(report ID 없이 `Report` 생성자에 넘기는 대로):

- `0x01` 진동 활성화(`48` bytes): `[counter] + [8B rumble] + [48 01] + 37바이트 0`.
- `0x10` rumble만(`9` bytes): `[counter] + [8B rumble]`.
- 중립 rumble: `00 01 40 40 00 01 40 40`.
- 테스트 펄스: `80 88 20 62 80 88 20 62`(160 Hz + 80 Hz, 밴드별 진폭 0.5, 양쪽에 복제).
  현재 코어의 `rumble.cpp`에서 파생.

Joy-Con이 진동하지 않지만 `sendOutputReport`가 OK를 반환하면 이 순서로 확인하세요:

1. 해당 빌드에서 `Report`가 `ByteBuffer` 안의 report ID를 기대하지 않는지(로그와 비교).
2. Joy-Con이 실제로 페어링되어 있고 `0x2006`/`0x2007`이 맞는지.
3. 기기가 다른 프로세스나 시스템에 의해 예약되어 있지 않은지.
4. 먼저 더 긴 펄스나 다른 주파수/진폭으로 `MainActivity.kt`의 `RUMBLE_STRONG`을 바꿔
   시도해 보세요.

## 범위와 한계

- 이 환경에서 실제 Android 17 QPR1 하드웨어로 테스트하지 않았습니다. 이곳에서 가능한 검증은
  컴파일입니다.
- Kuro 내부에 rumble을 구현하지 않으며 `android/patches/kuro/`를 수정하지 않습니다.
- 재연결, 연결 해제 콜백, 입력 보고서 읽기는 처리하지 않습니다. 목표는 HID API와 rumble 전송을
  분리하는 것입니다.
- `ACCESS_HID`는 내부/appop 보호 권한이므로 권한 흐름이 Android 17 QPR1 빌드마다 다를 수
  있습니다. 프로브는 `canEnumerateDevices()`의 실제 상태와
  `getDevices()`/`open()`/`sendOutputReport()` 오류를 항상 표시합니다.
