# Fixtures F0

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | **Русский** | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Локальная папка. Тестовые `.nro` находятся здесь и **не коммитятся**.

- `.gitignore` корня игнорирует `*.nro`, `*.elf`, `*.nacp`, `build/` и `manifest.txt`.
- Папка находится вне `android/`, поэтому Gradle никогда не кладёт её в APK.

## Ожидаемое содержимое после запуска runbook

| Файл | Источник |
| --- | --- |
| `Cpp-Snake-NX.nro` | сборка `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | сборка `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | измеренные хэши и версия toolchain. Этот файл ДА коммитится |

Полные шаги: `android/docs/F0_BANCO_DE_PRUEBAS.ru.md`.
