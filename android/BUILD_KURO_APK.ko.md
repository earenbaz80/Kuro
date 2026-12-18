# Kuro APK를 처음부터 빌드하기

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | **한국어** | [简体中文](BUILD_KURO_APK.zh-CN.md)

다른 컴퓨터에서 Home Menu가 포함된 Kuro APK를 만들기 위한 전체 단계입니다. Windows, Linux, macOS에서
사용할 수 있습니다. 명령은 bash에서 실행합니다.

## 1. 요구 사항

| 항목 | 버전 | 비고 |
| --- | --- | --- |
| JDK | 21 | Eden의 Gradle은 Java 25와 26을 거부합니다. 버전을 메시지로 출력하고 중단합니다. |
| Android SDK | `platforms;android-36` | 프로젝트의 `compileSdk`입니다. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | `app/build.gradle.kts`가 요구하는 버전입니다. |
| CMake | `3.31.6` | `app/build.gradle.kts`가 요구하는 버전입니다. |
| glslangValidator | 최신 버전 아무거나 | 4단계를 참고하세요. |
| 디스크 | 약 20 GB | 클론, 의존성, 네이티브 빌드가 공간을 차지합니다. |

SDK 패키지 설치. `sdkmanager`는 SDK의 `cmdline-tools/latest/bin`에 있습니다:

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # 한 번만; 모두 수락
```

Temurin의 JDK 21. Adoptium에서 사용 중인 시스템의 zip을 내려받아 `vendor/jdk21`에 압축을 풉니다:

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

`vendor/jdk21/jdk-21.../`에 설치됩니다. `.gitignore`가 이미 이 폴더를 제외합니다.

## 2. 고정된 커밋에서 Eden 클론하기

패치는 Eden의 커밋 `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`용으로 만들어졌습니다. 다음처럼
클론하세요:

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

`vendor/` 폴더는 프로젝트의 `.gitignore`에 있습니다. 별도의 저장소이며 이 저장소와 섞이지
않습니다.

## 3. 패치 적용하기

```bash
android/scripts/patch-kuro.sh
```

스크립트는 `android/patches/kuro/`의 모든 패치를 순서대로 적용하고 이미 적용된 패치는
건너뜁니다:

- `0001`–`0002`: 빌드 수정(Boost 및 `CPMUtil.cmake`)과 진단 핸들러.
- `0003`–`0008`: 빠른 로딩, 기본 프로필, 네이티브 계층, 멀티미디어 성능, Debug 빌드 최적화.
- `0009-kuro-app.patch`: Eden 위에 적용되는 Kuro 앱의 모든 변경 사항(`Home Menu`, Compose 설정,
  기기 프로필, 갤러리, 온보딩, 컨트롤러, 오버레이, 번역, 성능).

패치가 적용되지 않으면 스크립트는 체크아웃을 중간 상태로 남기지 않고 중단합니다. Eden이 고정된
커밋이 아닐 때 발생합니다. 새 Eden에 맞춰 패치를 다시 만들어야 합니다.

## 4. glslang 설치하기

CMake는 Vulkan 셰이더를 `glslangValidator`로 컴파일하며, 이를 `PATH`에서 찾습니다. 두 가지 방법이
있습니다:

**A. Vulkan SDK.** LunarG에서 설치합니다. `glslangValidator`가 포함되어 있고 `PATH`에 등록됩니다.

**B. 바이너리만 사용.** Khronos의 16.7.0 릴리스를 내려받아 프로젝트 루트의 `tools/glslang`에
압축을 풉니다. 빌드 스크립트는 `PATH`에 없으면 그곳을 찾습니다.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

릴리스에는 프로그램이 `glslang`(또는 `glslang.exe`)으로 들어 있습니다. Eden은 이를
`glslangValidator`라고 부르므로 복사합니다. Linux 또는 macOS에서는
`...-linux-x86_64-release.zip` 또는 `...-macos-universal-release.zip`을 받아 `.exe` 없이 같은
복사를 하세요.

## 5. 필수 CMake 옵션

Vulkan 검증 계층 패키지가 제대로 다운로드되지 않고 CMake가 복사 중에 중단됩니다. Gradle 인자로
전달하는 다음 옵션으로 건너뜁니다:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

이렇게 전달합니다: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

검증 계층은 디버깅에만 도움이 됩니다. 이를 끄더라도 에뮬레이터 동작은 달라지지 않습니다.

## 6. 빌드하기

전체 빌드:

```bash
android/scripts/build-kuro-apk.sh
```

스크립트는 없으면 고정된 Eden 커밋을 내려받고, 패치를 적용하고, SDK 경로로 `local.properties`를
작성하고, glslang, JDK 21, SDK를 찾아 빌드합니다. 경로가 일반적이지 않으면 `EDEN_DIR`,
`GLSLANG_DIR`, `JAVA_HOME`, `ANDROID_HOME`을 설정할 수 있습니다.

직접 실행하려면:

```bash
cd vendor/eden/src/android          # 프로젝트 루트에서 네 단계 아래
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

Windows에서 `ANDROID_HOME`이 Git Bash 경로(`/c/...`)라면 `local.properties`를 쓸 때
`cygpath -m`으로 변환하세요. Gradle은 그 형식을 이해하지 못합니다.

`assembleRelease`가 아니라 `assembleMainlineRelease`를 사용하세요. `assembleRelease`는 Eden의 네
가지 flavor를 모두 빌드하며, 그중 하나인 `chromeOS`는 x86_64입니다. 이 flavor는 `core` 라이브러리를
링크하다가 실패하여 전체 빌드를 중단시킵니다.

`0008-debug-native-optimization.patch` 패치는 Debug 빌드가 C++를 `-O2`로 컴파일하게 합니다.
Release 빌드는 이미 최적화를 사용합니다. 공개 APK는 Release 빌드이며 첫 컴파일은 약 20분
걸립니다.

약 3000개의 C++ 파일을 컴파일합니다. 컴퓨터에 따라 첫 빌드는 40~90분 걸립니다.

APK는 다음 위치에 생성됩니다:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### 네이티브 라이브러리를 재사용하는 빠른 빌드

C++를 한 번 이상 빌드했고 Kotlin, Compose, 리소스만 변경했다면 다음을 사용할 수 있습니다:

```bash
android/scripts/build-kuro-apk-fast.sh
```

이 스크립트는 C++를 다시 컴파일하지 않습니다.
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/`의 라이브러리를
APK에 복사하고, 완료 전에 `libyuzu-android.so`가 포함됐는지 확인합니다. 그 폴더가 없으면 중단하고
`build-kuro-apk.sh`를 실행하라고 알려줍니다.

`assembleMainlineRelease`와 함께 직접 `-x buildCMakeRelease`를 사용하지 마세요. Gradle이
`libyuzu-android.so`가 없는 APK를 만들어 실행 시 충돌합니다. 그렇게 했다면 라이브러리를 복사하고
`stripMainlineReleaseDebugSymbols`와 `packageMainlineRelease`를 실행해야 합니다. 빠른 스크립트가 이
모든 작업을 수행하고 결과를 검증합니다.

같은 폴더에 앱 이름을 딴 `Kuro.apk` 복사본이 생깁니다. 같은 파일입니다. Gradle은 모듈 이름으로
파일을 만들고 스크립트가 마지막에 복사합니다. 직접 빌드하면 복사본이 생기지 않으므로
`cp app-mainline-release.apk Kuro.apk`로 직접 복사하세요.

프로젝트 루트 기준 두 파일의 경로:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. 설치하기

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb`는 SDK의 `platform-tools`에 있습니다. `PATH`에 없으면 전체 경로를 사용하세요.

APK는 `arm64-v8a` 전용이며 Android 13 이상(`mainline` flavor의 `minSdk 33`)을 요구합니다. 펌웨어와
키는 포함하지 않습니다. Release APK는 `versionName` `1.0.0`을 사용하고, 디버그할 수 없으며,
`ANDROID_KEYSTORE_FILE`을 정의하지 않으면 `debug.keystore`로 서명됩니다.

**Police Stories 로딩 시간.** `0003-upload-subblock.patch` 패치의 업로드 수정으로 게임을 열면
Adreno 840이 있는 휴대폰에서 Start를 누른 뒤 약 20초 만에 60 FPS로 로고와 타이틀 메뉴가
나타납니다. 이전에는 1.5~2분 걸렸습니다. 로딩 중 몇 초 동안 화면이 검게 보일 수
있습니다. 앱을 닫거나 화면을 만지지 말고 기다리세요.

**간헐적인 오디오 오류(0x1a80a).** 가끔 타이틀이 나타나기 전 약 95초에 게임이 스스로 중단되며
`0x1a80a`(`InvalidCmifOutHeader`: 모듈 10, 설명 212) 오류가 발생합니다. Eden 홈 화면으로
돌아갑니다. 오류 추적을 저장하려면 진단 APK를 설치하고 다음 두 파일을 읽으세요:

```bash
adb logcat -c
# 게임을 열고 오류를 기다림
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

중단 추적(`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!`, `nnSdk` 주소)은
`/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/` 안의 `files/log/eden_log.txt`에도
남습니다.

## 8. 문제가 생기면

- **`:switchui`의 Compose 컴파일러 오류**: `app/build.gradle.kts`가
  `kotlinCompilerExtensionVersion = "1.5.14"`를 고정합니다. 혼자 바꾸지 마세요. Compose 컴파일러 버전이
  Kotlin 버전과 맞아야 합니다.
- **`Cannot specify compile options for target "boost_..."`**: 3단계의 패치가 적용되지 않았습니다.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: 5단계의 옵션이
  빠졌습니다.
- **`Required program glslangValidator not found`**: `PATH`나 `tools/glslang/bin`에 없거나 파일
  이름이 다릅니다.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: `JAVA_HOME`을 바꾸세요.
- **`llvm-ar.exe: error: ... No such file or directory`**: `chromeOS` flavor를 빌드하고 있습니다.
  `assembleMainlineRelease`를 사용하세요.
- **`vendor/eden/.cache/cpm/`의 패키지가 비어 있음**: 해당 패키지 폴더를 삭제하고 다시 빌드하여
  다시 내려받게 하세요.

## 9. 진단 APK(root 없이 네이티브 오류 추적)

root가 없는 휴대폰에서 네이티브 오류(예: 게임 종료 시)로 Eden이 어디에서 종료되는지 확인할 때
사용합니다. 일반 빌드에서는 꺼져 있는 추가 신호 핸들러가 들어간 같은 APK입니다.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

핸들러는 `libyuzu-android.so`를 로드할 때 설치되며, 각 오류를 `KuroCrash` 태그와 함께 logcat과
앱 데이터 폴더의 `kuro_crash.log`에 기록합니다:

```bash
adb logcat -c
# 게임을 열고 종료하는 등
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

주소(`libyuzu-android.so+0x...`)를 함수 이름으로 바꾸려면:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

패치는 `android/scripts/patch-kuro.sh`만으로 적용됩니다(`android/patches/kuro/0002-crash-handler.patch`에
있습니다). 핸들러 외에도 패치는 `arm_nce.cpp`의 한 줄을 수정합니다. Eden의 정렬 오류 핸들러가 이제
이전 `SIGBUS` 동작을 저장합니다(이전에는 null 포인터로 호출하여 프로세스가 종료됐습니다). 이 수정은
일반 APK에도 컴파일됩니다.
