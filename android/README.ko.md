# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | **한국어** | [简体中文](README.zh-CN.md)

웹 프로토타입과 함께 생성된 네이티브 Android Studio 프로젝트입니다.

## Eden

- `switchui/`: Compose로 만든 자체 Switch 화면(Home Menu와 설정).
- `switchui-demo/`: 샘플 데이터로 그 화면을 보여주는 최소 앱.
- 이전에 패치로 적용하던 변경은 이미 트리에 적용되어 있습니다(`main`의 태그 `v1.1.2`까지 남아 있습니다).
- `scripts/`: `build-kuro-apk.sh`는 저장소 루트(Eden과 Kuro)에서 완전한 Kuro APK를 빌드하고, `build-kuro-apk-fast.sh`는 이미 컴파일된 네이티브 라이브러리를 재사용하며, `release-kuro.sh`는 버전, APK, SHA256SUMS를 준비합니다(`--upload`로 GitHub에 게시).
- `BUILD_KURO_APK.md`: Kuro APK를 처음부터 빌드하는 전체 단계(스페인어).

## UI 데모 빌드(`switchui-demo`)

이 폴더의 `settings.gradle.kts`는 `:app`만 포함합니다. 데모는 `demo-build/`에 별도 빌드가
있으며, Eden 없이 `switchui`와 `switchui-demo`를 포함합니다.

저장소 루트에서 실행하는 명령:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

`GRADLE_USER_HOME` 없이도 동작합니다. 공간이 있는 디스크로 지정하면 됩니다.

스크립트는 `android/`의 wrapper와 다음 고정 데이터를 사용합니다:

- Kotlin 1.9.24와 Compose 1.5.14, `demo-build/build.gradle.kts`에 있음. 두 값은 모듈의
  `kotlinCompilerExtensionVersion = "1.5.14"`와 맞는 버전입니다.
- Android Gradle Plugin 8.7.2와 Gradle 8.9.
- JDK: `JAVA_HOME`, 없으면 `vendor/jdk21/jdk-*`, 없으면 PATH의 `java`.
- SDK: `ANDROID_HOME`, 없으면 각 시스템의 기본 경로.

출력: `android/demo-build/build/outputs/apk/Kuro-debug.apk`
(패키지 `com.switchos.switchui.demo`, 라벨 "Kuro UI demo").

Gradle은 모듈 이름(`switchui-demo`)으로 APK를 만듭니다. `kuroApk` 작업이 이를
`Kuro-debug.apk`로 복사합니다. `demo-build/build.gradle.kts`에 있습니다.

스크립트 없이 직접 실행:

```bash
cd android
./gradlew -p demo-build kuroApk
```

나중에 데모를 Eden에서 빌드하면(Eden 설정은 이미 두 모듈을 포함함) Eden은 Kotlin 1.9.20을
넘깁니다. 모듈 버전을 2.0으로 바꾸지 마세요. Eden 빌드가 깨집니다.

## 구조
- `app/src/main/cpp/`: C++17 코어(`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp`: `IEmulatorCore` 인터페이스. 모든 코어가 이를 구현하고 UI는 오직 이와 통신합니다.
- `app/src/main/cpp/core_registry.cpp`: 코어 표. 향후 Switch 코어의 진입점입니다.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: Kotlin의 같은 인터페이스, `Chip8Core` 브리지, `EmulatorCores` 레지스트리. 코어 목록은 더 이상 Kotlin에 하드코딩되지 않고 JNI의 `availableCores()`에서 가져옵니다.
- `app/src/main/java/com/switchos/emulator/`: Jetpack Compose Switch UI(`MainActivity.kt`, `SwitchScreens.kt`, `SwitchTheme.kt`), JNI 브리지(`NativeBridge.kt`), PCM 오디오(`SwitchAudio.kt`), 컨트롤러/자이로스코프/배터리 실제 읽기(`ControllerSensorManager.kt`).

## Android Studio에서 빌드하는 방법
1. `android/` 폴더 전체를 다운로드하거나 복사합니다.
2. **Android Studio**(Ladybug / Meerkat 이상)에서 `android/` 폴더를 엽니다.
3. **SDK Manager → SDK Tools**에서 **NDK (Side by side)**와 **CMake 3.22.1**이 설치되어 있는지 확인합니다.
4. Gradle 동기화를 기다린 후 **Run** 또는 **Build > Build APK(s)**를 누릅니다.
