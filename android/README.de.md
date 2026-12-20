# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

[Español](README.md) | [English](README.en.md) | **Deutsch** | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Natives Android-Studio-Projekt, das zusammen mit dem Web-Prototyp erzeugt wurde.

## Eden

- `switchui/`: unsere Switch-Oberflächen in Compose (Home Menu und Einstellungen).
- `switchui-demo/`: minimale App, um diese Oberflächen mit Beispieldaten anzuzeigen.
- Die Änderungen, die früher als Patches angewendet wurden, sind bereits im Baum angewendet (sie blieben in `main` bis zum Tag `v1.1.2`).
- `scripts/`: `build-kuro-apk.sh` baut die vollständige Kuro-APK aus dem Repository-Stamm (Eden und Kuro), `build-kuro-apk-fast.sh` verwendet bereits kompilierte native Bibliotheken wieder, und `release-kuro.sh` bereitet Version, APK und `SHA256SUMS` vor (mit `--upload` veröffentlicht es auf GitHub).
- `BUILD_KURO_APK.md`: vollständige Schritte, um die Kuro-APK von Grund auf zu bauen (auf Spanisch).

## Die UI-Demo bauen (`switchui-demo`)

Die `settings.gradle.kts` dieses Ordners enthält nur `:app`. Die Demo hat ihren eigenen Build in
`demo-build/`, der `switchui` und `switchui-demo` ohne Eden enthält.

Befehl, von der Repository-Wurzel aus:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

Ohne `GRADLE_USER_HOME` funktioniert es auch; setze es nur auf ein Laufwerk mit Platz.

Das Skript nutzt den Wrapper von `android/` und diese festen Daten:

- Kotlin 1.9.24 und Compose 1.5.14 in `demo-build/build.gradle.kts`. Das sind die Versionen, die mit dem
  `kotlinCompilerExtensionVersion = "1.5.14"` der Module zusammenpassen.
- Android Gradle Plugin 8.7.2 und Gradle 8.9.
- JDK: `JAVA_HOME`, sonst `vendor/jdk21/jdk-*`, sonst `java` aus dem PATH.
- SDK: `ANDROID_HOME`, sonst der übliche Pfad des jeweiligen Systems.

Ausgabe: `android/demo-build/build/outputs/apk/Kuro-debug.apk`
(Paket `com.switchos.switchui.demo`, Label „Kuro UI demo“).

Gradle nennt die APK nach dem Modul (`switchui-demo`). Eine Aufgabe `kuroApk` kopiert sie als
`Kuro-debug.apk`; sie steht in `demo-build/build.gradle.kts`.

Dasselbe von Hand, ohne Skript:

```bash
cd android
./gradlew -p demo-build kuroApk
```

Wenn die Demo irgendwann aus Eden gebaut wird (Eden enthält bereits beide Module), gibt Eden ihr sein Kotlin
1.9.20. Ändere die Modulversion nicht auf 2.0: Das bricht den Eden-Build.

## Struktur
- `app/src/main/cpp/`: C++17-Kern (`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp`: Schnittstelle `IEmulatorCore`. Jeder Kern implementiert sie, und die UI
  spricht nur mit ihr.
- `app/src/main/cpp/core_registry.cpp`: Tabelle der Kerne. Sie ist der Einstiegspunkt für den künftigen
  Switch-Kern.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: dieselbe Schnittstelle in Kotlin, die Brücke zu
  `Chip8Core` und das Register `EmulatorCores`. Die Kernliste steht nicht mehr fest in Kotlin: Sie kommt über
  JNI aus `availableCores()`.
- `app/src/main/java/com/switchos/emulator/`: Switch-Oberfläche in Jetpack Compose (`MainActivity.kt`,
  `SwitchScreens.kt`, `SwitchTheme.kt`), JNI-Brücke (`NativeBridge.kt`), PCM-Audio (`SwitchAudio.kt`) und echtes
  Auslesen von Controllern/Gyroskop/Akku (`ControllerSensorManager.kt`).

## In Android Studio bauen
1. Lade den Ordner `android/` vollständig herunter oder kopiere ihn.
2. Öffne den Ordner `android/` mit **Android Studio** (Ladybug / Meerkat oder neuer).
3. Stelle in **SDK Manager -> SDK Tools** sicher, dass **NDK (Side by side)** und **CMake 3.22.1** installiert
   sind.
4. Warte auf die Gradle-Synchronisierung und drücke **Run** oder **Build > Build APK(s)**.
