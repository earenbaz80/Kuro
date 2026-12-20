# Fixtures F0

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | **Français** | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Dossier local. Les `.nro` de test vivent ici et **ne sont pas commités**.

- Le `.gitignore` de la racine ignore `*.nro`, `*.elf`, `*.nacp`, `build/` et `manifest.txt`.
- Le dossier est hors de `android/`, donc Gradle ne le met jamais dans l'APK.

## Contenu attendu après avoir exécuté le runbook

| Fichier | Origine |
| --- | --- |
| `Cpp-Snake-NX.nro` | build de `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | build de `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | hashes mesurés et version de la chaîne d'outils. Celui-ci EST commité |

Étapes complètes : `android/docs/F0_BANCO_DE_PRUEBAS.fr.md`.
