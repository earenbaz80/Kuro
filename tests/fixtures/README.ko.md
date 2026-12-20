# F0 fixtures

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | **한국어** | [简体中文](README.zh-CN.md)

로컬 폴더. 테스트용 `.nro`가 여기에 있으며 **커밋하지 않습니다**.

- 루트 `.gitignore`가 `*.nro`, `*.elf`, `*.nacp`, `build/`, `manifest.txt`를 무시합니다.
- 폴더가 `android/` 밖에 있으므로 Gradle은 절대 APK에 넣지 않습니다.

## runbook을 실행한 뒤 예상 내용

| 파일 | 출처 |
| --- | --- |
| `Cpp-Snake-NX.nro` | `CompSciOrBust/Cpp-Snake-NX` 빌드 |
| `hello-world.nro` | `switchbrew/switch-examples/graphics/printing/hello-world` 빌드 |
| `EXPECTED.txt` | 측정된 해시와 toolchain 버전. 이 파일은 커밋합니다 |

전체 단계: `android/docs/F0_BANCO_DE_PRUEBAS.ko.md`.
