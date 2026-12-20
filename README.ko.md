# Kuro

Kuro는 Eden/yuzu를 기반으로 한 Android용 Nintendo Switch 에뮬레이터이며, Nintendo Switch에서 영감을 받은 자체 인터페이스를 갖추고 있습니다.

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | **한국어** | [简体中文](README.zh-CN.md)

## 기능

- 게임 캐러셀, 컨트롤러 표시, 빠른 바로가기가 있는 자체 홈 메뉴.
- Material 아이콘 대신 자체 아이콘과 자체 시각 디자인을 홈 메뉴와 설정에 적용.
- 설정과 플레이어 조작 화면을 Jetpack Compose로 이전.
- Nintendo Switch 스타일 설정: 화면, 언어, 컨트롤러, 에뮬레이션, 그래픽, 오디오, 데이터.
- 스마트폰에 맞춰 성능을 자동으로 최적화하는 기기 프로필.
- Adreno GPU의 Turnip 지원을 포함한 GPU 드라이버 관리.
- 그래픽 설정: GPU 정밀도, 해상도, 스케일링 필터, FSR/SGSR, 안티앨리어싱, 셰이더 캐시.
- 컨트롤러와 Joy-Con, 진동, 자이로스코프, 입력 오버레이 지원.
- 성능 오버레이, 후처리 효과, 프레임 생성, 업스케일링.
- Kuro가 저장한 스크린샷을 위한 내장 갤러리.
- 버전, 기기, GPU, 설정과 기본 로그 `kuro_log.txt`를 포함한 로그를 ZIP으로 내보내 문제 보고.
- 스페인어, 독일어, 영어 및 기타 언어로 번역.

## 요구 사항

- Android 13 이상.
- `arm64-v8a` 기기.
- 사용자 본인의 `prod.keys` 및 Nintendo Switch 펌웨어 파일. Kuro에는 키, 펌웨어, 게임이 포함되지 않습니다.

## 설치

[Releases](https://github.com/earenbaz80/Kuro/releases/latest)에서 최신 APK를 다운로드하여 휴대폰에 설치하세요.

## 빌드

Kuro APK 빌드에 대한 자세한 안내는 [`android/BUILD_KURO_APK.ko.md`](android/BUILD_KURO_APK.ko.md)에 있습니다.

빠른 시작:

```bash
android/scripts/build-kuro-apk.sh
```

네이티브 라이브러리가 이미 빌드되어 있고 Kotlin, 리소스 또는 인터페이스만 변경한 경우:

```bash
android/scripts/build-kuro-apk-fast.sh
```

이 저장소는 Eden의 포크이며 Eden 코드와 앱이 이미 포함되어 있어 Eden을 클론하거나 패치를 적용할 필요가 없습니다. APK는 `src/android/app/build/outputs/apk/mainline/release/Kuro.apk`에 생성됩니다. 릴리스 v1.1.2는 버전 `1.1.2`를 사용합니다.

## 구조

- `android/BUILD_KURO_APK.ko.md`: 전체 APK 빌드 안내.
- `android/scripts/`: APK 빌드, 릴리스 준비, 진단 도구용 스크립트.
- `android/switchui/`: Kuro 인터페이스 화면이 포함된 Compose 라이브러리.
- `android/switchui-demo/`: 샘플 데이터가 있는 인터페이스 데모.
- `android/hid-probe/`: HID 컨트롤러용 진단 도구.
- `src/`: Eden 코드이며 `src/android/app`이 Kuro 앱입니다.
- `README.eden.md`: Eden의 원래 README.
- `web/`: 이전 웹 프로토타입.

## 문서

- [Android 문서](android/README.ko.md)
- [Kuro APK 빌드 가이드](android/BUILD_KURO_APK.ko.md)
- [Kuro HID probe](android/hid-probe/README.ko.md)
- [Android에서 Joy-Con 실제 rumble 제어](android/docs/RUMBLE_JOYCON_ANDROID.ko.md)
- [F0 테스트 벤치](android/docs/F0_BANCO_DE_PRUEBAS.ko.md)
- [F0 fixtures](tests/fixtures/README.ko.md)

## 크레딧 및 라이선스

Kuro는 **GPL-3.0** 라이선스로 배포됩니다. Eden/yuzu 및 에뮬레이터를 가능하게 하는 오픈 소스 프로젝트의 라이선스와 크레딧을 유지합니다. Eden 코드는 포크로 포함되어 있으며 라이선스와 크레딧은 `LICENSE.txt`, `LICENSES/`, `README.eden.md`에 있습니다.

전체 라이선스 텍스트는 [`LICENSE`](LICENSE)를 참조하세요.
