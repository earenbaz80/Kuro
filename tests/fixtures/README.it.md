# Fixture di F0

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | **Italiano** | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Cartella locale. I `.nro` di prova vivono qui e **non vengono committati**.

- Il `.gitignore` della radice ignora `*.nro`, `*.elf`, `*.nacp`, `build/` e `manifest.txt`.
- La cartella è fuori da `android/`, quindi Gradle non la mette mai nell'APK.

## Contenuto atteso dopo il runbook

| File | Origine |
| --- | --- |
| `Cpp-Snake-NX.nro` | build di `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | build di `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | hash misurati e versione del toolchain. Questo SÌ viene committato |

Passaggi completi: `android/docs/F0_BANCO_DE_PRUEBAS.it.md`.
