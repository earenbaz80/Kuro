# Kuro

Kuro ist ein Nintendo-Switch-Emulator für Android auf Basis von Eden/yuzu mit einer eigenen, von Nintendo Switch inspirierten Oberfläche.

[Español](README.md) | [English](README.en.md) | **Deutsch** | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## Funktionen

- Eigene Home-Menü-Oberfläche mit Spielkarussell, Controller-Anzeigen und Schnellzugriffen.
- Eigene Icons und eigene visuelle Identität im Home-Menü und in den Einstellungen statt der Material-Icons.
- Einstellungen und Spielersteuerungs-Bildschirme auf Jetpack Compose umgestellt.
- Einstellungen im Nintendo-Switch-Stil: Darstellung, Sprache, Controller, Emulation, Grafik, Audio und Daten.
- Geräteprofile zur automatischen Leistungsoptimierung für dein Smartphone.
- Verwaltung von GPU-Treibern, einschließlich Turnip-Unterstützung auf Adreno-GPUs.
- Grafikeinstellungen: GPU-Genauigkeit, Auflösung, Skalierungsfilter, FSR/SGSR, Kantenglättung und Shader-Cache.
- Unterstützung für Controller und Joy-Con, Vibration, Gyroskop und Eingabe-Overlay.
- Leistungs-Overlay, Post-Processing-Effekte, Frame-Generierung und Hochskalierung.
- Integrierte Galerie für die von Kuro gespeicherten Screenshots.
- Diagnose-Export (Version, Gerät, GPU, Konfiguration und Protokolle, einschließlich des Hauptprotokolls `kuro_log.txt`) zum Melden von Fehlern.
- Übersetzungen in Spanisch, Deutsch, Englisch und weitere Sprachen.

## Voraussetzungen

- Android 13 oder neuer.
- Gerät mit `arm64-v8a`.
- Eigene `prod.keys`- und Nintendo-Switch-Firmware-Dateien. Kuro enthält keine Schlüssel, Firmware oder Spiele.

## Installation

Lade die neueste APK aus dem Bereich [Releases](https://github.com/earenbaz80/Kuro/releases/latest) herunter und installiere sie auf deinem Smartphone.

## Build

Die vollständige Anleitung zum Erstellen der Kuro-APK steht in [`android/BUILD_KURO_APK.de.md`](android/BUILD_KURO_APK.de.md).

Schnellstart:

```bash
android/scripts/build-kuro-apk.sh
```

Wenn die nativen Bibliotheken bereits gebaut wurden und du nur Kotlin, Ressourcen oder die Oberfläche geändert hast:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Dieses Repo ist ein Fork von Eden: Edens Code und die App sind bereits enthalten, du musst Eden also nicht klonen und keine Patches anwenden. Die APK wird unter `src/android/app/build/outputs/apk/mainline/release/Kuro.apk` abgelegt. Release v1.1.2 verwendet die Version `1.1.2`.

## Struktur

- `android/BUILD_KURO_APK.de.md`: vollständige Anleitung zum Bauen der APK.
- `android/scripts/`: Skripte zum Bauen der APK, für eine Release und für die Diagnosewerkzeuge.
- `android/switchui/`: Compose-Bibliothek mit den Oberflächen von Kuro.
- `android/switchui-demo/`: Oberflächendemo mit Beispieldaten.
- `android/hid-probe/`: Diagnosewerkzeug für HID-Controller.
- `src/`: Code von Eden; `src/android/app` ist die Kuro-App.
- `README.eden.md`: ursprüngliche Eden-README.
- `web/`: früherer Web-Prototyp der Oberfläche.

## Dokumentation

- [Android-Dokumentation](android/README.de.md)
- [Anleitung zum Bauen der Kuro-APK](android/BUILD_KURO_APK.de.md)
- [Kuro HID-Sonde](android/hid-probe/README.de.md)
- [Echtes Joy-Con-Rumble unter Android](android/docs/RUMBLE_JOYCON_ANDROID.de.md)
- [F0-Testbank](android/docs/F0_BANCO_DE_PRUEBAS.de.md)
- [F0-Fixtures](tests/fixtures/README.de.md)

## Credits und Lizenz

Kuro wird unter der Lizenz **GPL-3.0** verbreitet. Die Lizenzen und Credits von Eden/yuzu sowie der Open-Source-Projekte, die den Emulator ermöglichen, bleiben erhalten. Edens Code ist als Fork enthalten; Lizenz und Credits stehen in `LICENSE.txt`, `LICENSES/` und `README.eden.md`.

Den vollständigen Lizenztext findest du in [`LICENSE`](LICENSE).
