# Build-Patches für Kuro

[Español](README.md) | [English](README.en.md) | **Deutsch** | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Eden braucht mehrere Korrekturen, um auf dieser Maschine für Android zu kompilieren und gut zu funktionieren.
Die Patches 0001 und 0002 betreffen Build und Diagnose; 0003, 0004, 0005, 0007 und 0008 betreffen Leistung,
Profilname, native Schicht und Optimierung. `0009-kuro-app.patch` fügt die vollständige Kuro-App zu Eden
hinzu.

Alle Patches sind für den Eden-Commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` erstellt.

## `0001-build-fixes.patch`

1. `CMakeLists.txt`: Die vier Zeilen, die den Zielen `boost_heap`, `boost_icl`, `boost_asio` und
   `boost_process` Kompilieroptionen setzen, stehen jetzt innerhalb von `if (TARGET ...)`. Ohne das bricht
   CMake ab, wenn das Boost-Paket diese Ziele nicht erzeugt.
2. `CMakeModules/CPMUtil.cmake`: Nach dem Entpacken eines Pakets benennt Eden den entpackten Ordner um. Unter
   Windows scheitert diese Umbenennung mit `Access is denied`, und das Paket bleibt leer. Sie wurde durch
   eine Kopie ersetzt.

## `0002-crash-handler.patch` — Diagnose-APK

Für die normale APK nicht nötig: Der Handler bleibt aus, wenn nicht mit `-DKURO_CRASH_HANDLER=ON` kompiliert
wird (aktiviert von `android/scripts/build-kuro-diagnostic.sh`). Die Ausnahme ist die Korrektur in
`arm_nce.cpp`: Sie wird immer kompiliert.

1. `src/android/app/src/main/jni/crash_handler.cpp` (neue Datei): Signal-Handler, der den Trace in logcat mit
   dem Tag `KuroCrash` und in `kuro_crash.log` im Datenordner der App schreibt. Er wird über einen Konstruktor
   der Bibliothek installiert und ruft `sigaction` direkt aus libc auf, weil ART `sigaction` ersetzt und Eden
   diese Ersetzung umgeht. Er leitet auch Abstürze, die nicht seine eigenen sind, an den vorherigen Handler
   weiter (ART oder debuggerd).
2. `src/android/app/src/main/jni/CMakeLists.txt`: Fügt die Datei hinzu und definiert `KURO_CRASH_HANDLER` für
   `yuzu-android` und `core`, wenn die Option eingeschaltet ist.
3. `src/core/arm/nce/arm_nce.cpp`: Wenn Eden seinen Handler für Ausrichtungsfehler installiert, speichert er
   jetzt die vorherige Aktion von `SIGBUS` (`&g_orig_bus_action`). Früher übergab er `nullptr`, sodass der
   Ausrichtungs-Handler einen Nullzeiger aufrief und der Prozess mit `SIGSEGV` starb. Das ist eine echte
   Korrektur und wird auch in die normale APK kompiliert.

## `0003-upload-subblock.patch` — schnelles Laden

Leistungskorrektur in `src/video_core/engines/engine_upload.cpp`. Bei Uploads von „block linear“-Texturen
(nicht linearen) las und schrieb Eden die ganze Oberfläche, obwohl der Upload nur eine Zeile enthielt.
Police Stories lädt eine 64-MB-Textur Zeile für Zeile hoch: Mit dem alten Code kopierte jede Zeile 64 MB hin
und zurück (mehr als 500 GB insgesamt). Jetzt werden nur die Blöcke gelesen und geschrieben, die der Upload
berührt (2 MB pro Zeile). Das Laden sinkt auf dem Smartphone von etwa 100 s auf etwa 20 s. Das gezeichnete
Ergebnis ändert sich nicht. Wird immer kompiliert.

## `0004-kuro-profile-name.patch` — Standardprofil

Bei einer neuen Installation erzeugte der native Code das Profil bis zum Öffnen der Profilverwaltung mit dem
Namen `Eden`. Jetzt verwenden die vier Aufrufe, die das Standardprofil erzeugen (`native.cpp`,
`acc/profile_manager.cpp` und `acc/acc.cpp`), `Kuro`. Wird immer kompiliert.

## `0005-kuro-native-fixes.patch` — Robustheit der Android-Schicht

1. `native.cpp`: Beim Umbenennen eines Profils werden höchstens 32 UTF-8-Bytes in `profile.username`
   kopiert, ohne das Array zu überlaufen.
2. `native.cpp`: `EmulationSession` gibt das vorherige native Fenster frei, bevor die Oberfläche wechselt, und
   die Abfragen zu Treiber/Modell geben ihr temporäres `ANativeWindow` frei, auch wenn sie scheitern.
3. `native.cpp`: Vulkan-Eigenschaften und Frame-Generation-Unterstützung werden einmal abgefragt und geteilt;
   außerdem werden Treiberinformationen und GPU-Modell pro Treiberpfad zwischengespeichert.
4. `native_input.cpp`: Die JNI-Arrays von `onReadNfcTag` und `connectControllersImpl` sowie die lokalen
   Referenzen von `getInputDevices` und `getInputProfileNames` werden freigegeben.
5. `AndroidManifest.xml` und Backup-Regeln: Das Backup wird deaktiviert und alle Kopier-/Übertragungsdomänen
   werden ausgeschlossen, weil sie Schlüssel, Profile, Spielstände und Einstellungen enthalten.

## `0007-kuro-media-android-perf.patch` — Shader, Texturen und Audio auf Android

1. `audio_core/sink/sdl3_sink.cpp`: Unter Android wird der AAudio-Treiber von SDL3 verwendet (mit Spiel-Rolle),
   und OpenSL ES sowie der Standardtreiber bleiben als Rückfall erhalten.
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` und `vulkan_device.cpp`: Die Puffer des Pipeline-Caches
   werden ohne Initialisierung reserviert, vor dem Schließen wird auf ausstehende Serialisierung gewartet und
   die Ladehinweise werden auf etwa 100 Meldungen begrenzt; außerdem wird die Meldung zum Laden des
   Vulkan-Pipeline-Caches korrigiert.
3. `android/app/src/main/jni/android_settings.h`: Der Standardwert für Pipeline-Worker steigt von 2 auf 4.
4. `texture_cache/texture_cache.h` und `vk_texture_cache.{h,cpp}`: Unter Android werden die Arbeitsspeichergrenzen
   für Texturen gesenkt, die Aufbewahrung temporärer MSAA-Bilder verkürzt, der temporäre Farbcache gemischter
   Samples beim Zerstören des Bildes freigegeben und Speicheransichten nur bei Bedarf erzeugt.

## `0008-debug-native-optimization.patch` — Leistung der Debug-APK

`src/android/app/build.gradle.kts`: Der Build-Typ `debug` kompilierte den C++-Code ohne Optimierung (`-O0`).
Jetzt übergibt er `-DCMAKE_CXX_FLAGS_DEBUG=-O2` und `-DCMAKE_C_FLAGS_DEBUG=-O2` an CMake; der Build `release`
nutzt bereits Optimierungen. Mit `-O0` lief Rabbids mit 5 FPS und Zelda schloss sich mit SIGSEGV nach etwa
60 s; mit `-O2` erreicht Rabbids 30 FPS und Zelda kommt am Logo vorbei, ohne sich zu schließen.

Die Leistungsänderungen am Kern (Fiber-Stapel, `CoreTiming` und Warten in Dynarmic) sowie die Joy-Con-
Unterstützung sind bereits in `vendor/eden` integriert und haben daher keinen separaten Patch.

## `0009-kuro-app.patch` — vollständige Kuro-App

Wendet alle Kuro-Änderungen auf Eden an, die die veröffentlichte APK nutzt: `Home Menu`, Einstellungen in
Compose, Geräteprofile, Galerie für Screenshots, Onboarding, Controller-Tests, Controller und Joy-Con,
Overlays, Übersetzungen, Verbesserungen bei Audio/Texturen/Leistung und Anpassungen der Oberfläche.

Der Patch ist inkrementell über Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` mit bereits angewendeten
Patches `0001`–`0008`. Er enthält Binärdateien (Icons und animierte Hintergründe), daher muss er mit `git apply`
angewendet werden, nicht mit `patch`.

## Anwendung

```bash
android/scripts/patch-kuro.sh              # nutzt vendor/eden
android/scripts/patch-kuro.sh /anderer/pfad   # oder einen Checkout in einem anderen Ordner
```

Das Skript überspringt einen Patch, wenn er bereits angewendet ist, daher kann man es beliebig oft ausführen.

`android/scripts/build-kuro-apk.sh` klont Eden bei Bedarf, wendet diese Patches an und baut die APK mit den
beiden anderen Dingen, die auf dieser Maschine nötig sind: `glslangValidator` im `PATH` und
`-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`, um die Validierungsschichten zu überspringen, die nicht heruntergeladen
werden.

## Wenn sich Eden ändert

Ein Patch, der nicht passt, lässt das Skript mit einem Fehler enden, ohne den Checkout halbfertig zu
hinterlassen. In diesem Fall muss der Patch auf das neue Eden angepasst werden.
