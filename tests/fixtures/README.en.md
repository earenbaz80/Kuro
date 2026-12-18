# F0 fixtures

[Español](README.md) | **English** | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Local folder. The test `.nro` files live here and **are not committed**.

- The root `.gitignore` ignores `*.nro`, `*.elf`, `*.nacp`, `build/` and `manifest.txt`.
- The folder is outside `android/`, so Gradle never puts it into the APK.

## Expected contents after running the runbook

| File | Source |
| --- | --- |
| `Cpp-Snake-NX.nro` | build of `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | build of `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | measured hashes and toolchain version. This one IS committed |

Full steps: `android/docs/F0_BANCO_DE_PRUEBAS.en.md`.
