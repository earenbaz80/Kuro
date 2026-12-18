# Kuro 빌드 패치

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | **한국어** | [简体中文](README.zh-CN.md)

Eden은 이 컴퓨터에서 Android용으로 잘 컴파일되고 동작하기 위해 여러 수정이 필요합니다. 패치 0001과
0002는 빌드와 진단용이고, 0003, 0004, 0005, 0007, 0008은 성능, 프로필 이름, 네이티브 계층,
최적화를 다룹니다. `0009-kuro-app.patch`는 Eden 위에 Kuro 앱 전체를 추가합니다.

모든 패치는 Eden 커밋 `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`용입니다.

## `0001-build-fixes.patch`

1. `CMakeLists.txt`: `boost_heap`, `boost_icl`, `boost_asio`, `boost_process` 타깃에 컴파일 옵션을
   설정하는 네 줄이 이제 `if (TARGET ...)` 안에 있습니다. 이것이 없으면 Boost 패키지가 해당 타깃을
   만들지 않을 때 CMake가 중단합니다.
2. `CMakeModules/CPMUtil.cmake`: 패키지 압축을 풀고 나면 Eden은 압축이 풀린 폴더의 이름을 바꿉니다.
   Windows에서는 이 이름 변경이 `Access is denied`로 실패하고 패키지가 비어 있게 됩니다. 복사로
   대체했습니다.

## `0002-crash-handler.patch` — 진단 APK

일반 APK에는 필요하지 않습니다. `-DKURO_CRASH_HANDLER=ON`으로 컴파일하지 않으면 핸들러가 꺼져
있습니다(`android/scripts/build-kuro-diagnostic.sh`가 활성화함). `arm_nce.cpp` 수정은 예외로 항상
컴파일됩니다.

1. `src/android/app/src/main/jni/crash_handler.cpp` (새 파일): `KuroCrash` 태그로 logcat에, 앱 폴더의
   `kuro_crash.log`에 추적을 기록하는 신호 핸들러. 라이브러리 생성자에서 설치되며 libc의 `sigaction`을
   직접 호출합니다. ART가 `sigaction`을 대체하고 Eden이 그 대체를 우회하기 때문입니다. 자신이
   처리하지 않는 오류는 이전 핸들러(ART 또는 debuggerd)로 전달합니다.
2. `src/android/app/src/main/jni/CMakeLists.txt`: 파일을 추가하고 옵션이 켜져 있으면 `yuzu-android`와
   `core`에 `KURO_CRASH_HANDLER`를 정의합니다.
3. `src/core/arm/nce/arm_nce.cpp`: Eden이 정렬 오류 핸들러를 설치할 때 이제 이전 `SIGBUS` 동작
   (`&g_orig_bus_action`)을 저장합니다. 이전에는 `nullptr`를 전달하여 정렬 핸들러가 null 포인터를
   호출하고 프로세스가 `SIGSEGV`로 종료됐습니다. 실제 수정이며 일반 APK에도 컴파일됩니다.

## `0003-upload-subblock.patch` — 빠른 로딩

`src/video_core/engines/engine_upload.cpp`의 성능 수정입니다. "block linear"(비선형) 텍스처
업로드에서 Eden은 업로드가 한 행만 포함해도 표면 전체를 읽고 썼습니다. Police Stories는 64 MB
텍스처를 한 행씩 업로드합니다. 이전 코드에서는 각 행이 64 MB를 왕복 복사했습니다(총 500 GB 이상).
이제 업로드가 건드리는 블록만 읽고 씁니다(행당 2 MB). 휴대폰에서 로딩이 약 100초에서 약 20초로
줄어듭니다. 그려지는 결과는 바뀌지 않습니다. 항상 컴파일됩니다.

## `0004-kuro-profile-name.patch` — 기본 프로필

새 설치에서 기본 프로필을 만드는 네 호출(`native.cpp`, `acc/profile_manager.cpp`,
`acc/acc.cpp`)은 이제 `Kuro`를 사용합니다. 항상 컴파일됩니다.

## `0005-kuro-native-fixes.patch` — Android 계층 견고성

1. `native.cpp`: 프로필 이름을 바꿀 때 `profile.username`에 UTF-8 바이트를 최대 32개까지
   복사하여 배열을 넘치지 않습니다.
2. `native.cpp`: `EmulationSession`은 표면을 바꾸기 전에 이전 네이티브 창을 해제하고,
   드라이버/모델 조회는 실패해도 임시 `ANativeWindow`를 해제합니다.
3. `native.cpp`: Vulkan 속성과 frame generation 지원은 한 번만 조회하여 공유합니다. 드라이버
   정보와 GPU 모델도 드라이버 경로별로 캐시합니다.
4. `native_input.cpp`: `onReadNfcTag`와 `connectControllersImpl`의 JNI 배열, `getInputDevices`와
   `getInputProfileNames`의 로컬 참조를 해제합니다.
5. `AndroidManifest.xml`과 백업 규칙: 키, 프로필, 세이브, 설정이 포함되므로 백업을 비활성화하고
   모든 복사/전송 도메인을 제외합니다.

## `0007-kuro-media-android-perf.patch` — Android의 셰이더, 텍스처, 오디오

1. `audio_core/sink/sdl3_sink.cpp`: Android에서는 SDL3의 AAudio 드라이버(게임 역할)를 사용하고
   OpenSL ES와 기본 드라이버를 대비책으로 유지합니다.
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp`와 `vulkan_device.cpp`: 파이프라인 캐시
   버퍼를 초기화 없이 예약하고, 닫기 전에 대기 중인 직렬화를 기다리며, 로딩 진행 알림을 약 100개로
   제한합니다. Vulkan 파이프라인 캐시 로딩 메시지도 수정합니다.
3. `android/app/src/main/jni/android_settings.h`: 파이프라인 워커 기본값을 2에서 4로 올립니다.
4. `texture_cache/texture_cache.h`와 `vk_texture_cache.{h,cpp}`: Android에서 텍스처 메모리 한도를
   낮추고, 임시 MSAA 이미지 보존 시간을 줄이고, 이미지 파괴 시 혼합 샘플 임시 색상 캐시를
   해제하고, 스토리지 뷰를 사용할 때만 만듭니다.

## `0008-debug-native-optimization.patch` — Debug APK 성능

`src/android/app/build.gradle.kts`: `debug` 빌드 유형은 C++를 최적화 없이(`-O0`) 컴파일했습니다.
이제 CMake에 `-DCMAKE_CXX_FLAGS_DEBUG=-O2`와 `-DCMAKE_C_FLAGS_DEBUG=-O2`를 전달합니다. `release`
빌드는 이미 최적화를 사용합니다. `-O0`에서는 Rabbids가 5 FPS로 실행되고 Zelda가 약 60초에
SIGSEGV로 종료됐습니다. `-O2`에서는 Rabbids가 30 FPS에 도달하고 Zelda가 로고를 지나 종료되지
않습니다.

코어 성능 변경(파이버 스택, `CoreTiming`, Dynarmic 대기)과 Joy-Con 지원은 이미 `vendor/eden`에
통합되어 있으므로 별도 패치가 없습니다.

## `0009-kuro-app.patch` — 전체 Kuro 애플리케이션

공개 APK가 사용하는 Eden 위의 Kuro 변경 사항 전체를 적용합니다: `Home Menu`, Compose 설정,
기기 프로필, 스크린샷 갤러리, 온보딩, 컨트롤러 테스트, 컨트롤러와 Joy-Con, 오버레이, 번역,
오디오/텍스처/성능 개선, 인터페이스 조정.

패치는 `0001`–`0008` 패치가 이미 적용된 Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` 위에
증분으로 적용됩니다. 바이너리 파일(아이콘과 애니메이션 배경)이 포함되므로 `patch`가 아니라
`git apply`로 적용해야 합니다.

## 적용 방법

```bash
android/scripts/patch-kuro.sh              # vendor/eden 사용
android/scripts/patch-kuro.sh /otra/ruta   # 또는 다른 폴더의 체크아웃
```

스크립트는 이미 적용된 패치는 건너뛰므로 필요한 만큼 여러 번 실행할 수 있습니다.

`android/scripts/build-kuro-apk.sh`는 필요하면 Eden을 클론하고, 이 패치들을 적용하고, 이 컴퓨터에
필요한 다른 두 가지(`PATH`의 `glslangValidator`와 다운로드되지 않는 검증 계층을 건너뛰는
`-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`)로 APK를 빌드합니다.

## Eden이 바뀌면

적용되지 않는 패치가 있으면 스크립트는 체크아웃을 중간 상태로 남기지 않고 오류로 종료합니다.
그럴 때는 새 Eden에 맞춰 패치를 다시 만들어야 합니다.
