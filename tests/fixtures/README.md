# Fixtures de F0

**Español** | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Carpeta local. Los `.nro` de prueba viven acá y **no se commitean**.

- `.gitignore` de la raíz ignora `*.nro`, `*.elf`, `*.nacp`, `build/` y `manifest.txt`.
- La carpeta está fuera de `android/`, así que Gradle nunca la mete en el APK.

## Contenido esperado después de correr el runbook

| Archivo | Origen |
| --- | --- |
| `Cpp-Snake-NX.nro` | build de `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | build de `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | hashes medidos y versión del toolchain. Este SÍ se commitea |

Pasos completos: `android/docs/F0_BANCO_DE_PRUEBAS.md`.
