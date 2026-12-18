# F0-Fixtures

[Español](README.md) | [English](README.en.md) | **Deutsch** | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Lokaler Ordner. Die Test-`.nro` liegen hier und werden **nicht committet**.

- Die `.gitignore` der Wurzel ignoriert `*.nro`, `*.elf`, `*.nacp`, `build/` und `manifest.txt`.
- Der Ordner liegt außerhalb von `android/`, daher packt Gradle ihn nie in die APK.

## Erwarteter Inhalt nach dem Ausführen des Runbooks

| Datei | Herkunft |
| --- | --- |
| `Cpp-Snake-NX.nro` | Build von `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | Build von `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | Gemessene Hashes und Toolchain-Version. Dieses wird committet |

Vollständige Schritte: `android/docs/F0_BANCO_DE_PRUEBAS.de.md`.
