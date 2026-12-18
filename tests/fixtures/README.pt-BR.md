# Fixtures de F0

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | **Português (Brasil)** | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Pasta local. Os `.nro` de teste vivem aqui e **não são commitados**.

- O `.gitignore` da raiz ignora `*.nro`, `*.elf`, `*.nacp`, `build/` e `manifest.txt`.
- A pasta está fora de `android/`, então o Gradle nunca a coloca no APK.

## Conteúdo esperado depois de rodar o runbook

| Arquivo | Origem |
| --- | --- |
| `Cpp-Snake-NX.nro` | build de `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | build de `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | hashes medidos e versão do toolchain. Este SIM é commitado |

Passos completos: `android/docs/F0_BANCO_DE_PRUEBAS.pt-BR.md`.
