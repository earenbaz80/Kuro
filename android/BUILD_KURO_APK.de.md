# Kuro-APK von Grund auf bauen

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | **Deutsch** | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

Vollständige Schritte, um die Kuro-APK mit unserem Home Menu auf einem anderen Rechner zu bauen. Funktioniert
unter Windows, Linux und macOS. Die Befehle laufen in bash.

## 1. Voraussetzungen

| Sache | Version | Hinweis |
| --- | --- | --- |
| JDK | 21 | Edens Gradle lehnt Java 25 und 26 ab. Es bricht mit der Version als Meldung ab. |
| Android SDK | `platforms;android-36` | Das ist das `compileSdk` des Projekts. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | Das verlangt `app/build.gradle.kts`. |
| CMake | `3.31.6` | Das verlangt `app/build.gradle.kts`. |
| glslangValidator | eine beliebige neuere Version | Siehe Schritt 4. |
| Speicher | etwa 20 GB | Der Klon, die Abhängigkeiten und der native Build brauchen Platz. |

Installation der SDK-Pakete. `sdkmanager` liegt in `cmdline-tools/latest/bin` des SDK:

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # nur einmal; alle akzeptieren
```

JDK 21 mit Temurin. Lade das ZIP für dein System von Adoptium herunter und entpacke es nach `vendor/jdk21`:

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

Es liegt danach in `vendor/jdk21/jdk-21.../`. Die `.gitignore` schließt es bereits aus.

## 2. Eden im festgelegten Commit klonen

Die Patches sind für den Commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` von Eden erstellt. Klone ihn so:

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

Der Ordner `vendor/` steht in der `.gitignore` des Projekts: Es ist ein anderes Repository und wird nicht mit
unserem vermischt.

## 3. Patches anwenden

```bash
android/scripts/patch-kuro.sh
```

Das Skript wendet alle Patches aus `android/patches/kuro/` der Reihe nach an und überspringt diejenigen, die
bereits angewendet sind:

- `0001`–`0002`: Build-Fixes (Boost und `CPMUtil.cmake`) und der Diagnose-Handler.
- `0003`–`0008`: schnelles Laden, Standardprofil, native Schicht, Multimedia-Leistung und Optimierung
  des Debug-Builds.
- `0009-kuro-app.patch`: alle Kuro-App-Änderungen auf Eden (`Home Menu`, Compose-Einstellungen,
  Geräteprofile, Galerie, Onboarding, Controller, Overlays, Übersetzungen und Leistung).

Wenn ein Patch nicht passt, bricht das Skript ab, ohne den Checkout halbfertig zurückzulassen. Das passiert,
wenn Eden nicht der festgelegte Commit ist: Die Patches müssen dann auf das neue Eden angepasst werden.

## 4. glslang installieren

CMake kompiliert die Vulkan-Shader mit `glslangValidator` und sucht es im `PATH`. Es gibt zwei Wege:

**A. Vulkan SDK.** Installiere es von LunarG. Es bringt `glslangValidator` mit und legt es in den `PATH`.

**B. Nur die Binaries.** Lade die Release 16.7.0 von Khronos herunter und entpacke sie von der Projektwurzel
aus nach `tools/glslang`. Das Build-Skript sucht dort, wenn es nicht im `PATH` liegt.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

Die Release nennt das Programm `glslang` (oder `glslang.exe`). Eden erwartet `glslangValidator`, deshalb die
Kopie. Unter Linux oder macOS lade `...-linux-x86_64-release.zip` oder `...-macos-universal-release.zip` und
mache dieselbe Kopie ohne `.exe`.

## 5. Obligatorische CMake-Option

Das Paket mit den Vulkan-Validierungsschichten lässt sich nicht richtig herunterladen, und CMake bricht beim
Kopieren ab. Diese Option überspringt es; sie wird als Gradle-Argument übergeben:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

So wird sie übergeben: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

Die Schichten sind nur eine Hilfe beim Debuggen. Sie abzuschalten ändert nichts am Emulator.

## 6. Bauen

Alles zusammen:

```bash
android/scripts/build-kuro-apk.sh
```

Das Skript lädt den festgelegten Eden-Commit herunter, falls er fehlt, wendet die Patches an, schreibt
`local.properties` mit dem SDK-Pfad, sucht glslang, das JDK 21 und das SDK und baut dann. Es akzeptiert
`EDEN_DIR`, `GLSLANG_DIR`, `JAVA_HOME` und `ANDROID_HOME`, wenn die Pfade nicht die üblichen sind.

Von Hand geht es so:

```bash
cd vendor/eden/src/android          # vier Ebenen unter der Projektwurzel
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

Unter Windows: Wenn `ANDROID_HOME` als Git-Bash-Pfad (`/c/...`) vorliegt, gib ihn beim Schreiben von
`local.properties` mit `cygpath -m` um. Gradle versteht diese Form nicht.

Verwende `assembleMainlineRelease` und nicht `assembleRelease`. `assembleRelease` baut alle vier Eden-Varianten,
und eine davon ist `chromeOS`, also x86_64. Diese Variante scheitert beim Linken der Bibliothek `core` und
bricht den ganzen Build ab.

Der Patch `0008-debug-native-optimization.patch` sorgt dafür, dass der Debug-Build C++ mit `-O2` kompiliert;
der Release-Build nutzt bereits Optimierungen. Die veröffentlichte APK ist Release, und der erste Build dauert
etwa 20 Minuten.

Er kompiliert etwa 3000 C++-Dateien. Der erste Durchlauf dauert je nach Rechner zwischen 40 und 90 Minuten.

Die APK liegt in:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Schneller Build mit vorhandenen nativen Bibliotheken

Wenn du C++ mindestens einmal gebaut hast und nur Kotlin, Compose oder Ressourcen geändert hast, kannst du
verwenden:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Dieses Skript kompiliert kein C++. Es kopiert die Bibliotheken aus
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` in die APK und prüft
vor dem Ende, dass `libyuzu-android.so` enthalten ist. Wenn dieser Ordner nicht existiert, bricht es ab und
verlangt, `build-kuro-apk.sh` auszuführen.

Verwende nicht `-x buildCMakeRelease` von Hand mit `assembleMainlineRelease`: Gradle hinterlässt dann eine APK
ohne `libyuzu-android.so`, die beim Öffnen abstürzt. Falls du es doch tust, musst du danach die Bibliotheken
kopieren, `stripMainlineReleaseDebugSymbols` und `packageMainlineRelease` ausführen; das schnelle Skript
macht all das und prüft das Ergebnis.

Daneben liegt eine Kopie mit dem App-Namen, `Kuro.apk`. Es ist dieselbe Datei: Gradle nennt sie nach dem
Modul, und das Skript kopiert sie am Ende. Wenn du von Hand baust, entsteht die Kopie nicht; mache sie selbst
mit `cp app-mainline-release.apk Kuro.apk`.

Die Pfade der beiden Dateien von der Projektwurzel aus:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. Installieren

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` kommt aus `platform-tools` des SDK. Wenn es nicht im `PATH` liegt, verwende seinen vollständigen Pfad.

Die APK ist nur für `arm64-v8a` und verlangt Android 13 oder neuer (`minSdk 33` der Variante `mainline`). Sie
enthält keine Firmware und keine Schlüssel. Die Release-APK nutzt `versionName` `1.0.0`, ist nicht debugbar
und wird mit `debug.keystore` signiert, wenn du `ANDROID_KEYSTORE_FILE` nicht definierst.

**Ladezeit von Police Stories.** Mit dem Upload-Fix aus dem Patch `0003-upload-subblock.patch` erscheinen beim
Öffnen des Spiels die Logos und das Titelmenü mit etwa 60 FPS in rund 20 Sekunden, nachdem du Start gedrückt
hast (gemessen auf einem Smartphone mit Adreno 840). Vorher dauerte es 1,5 bis 2 Minuten. Während des Ladens
kann der Bildschirm einige Sekunden schwarz bleiben: Warte, ohne die App zu schließen und ohne den Bildschirm
zu berühren.

**Gelegentlicher Audiofehler (0x1a80a).** Manchmal bricht das Spiel von selbst nach etwa 95 s ab, bevor der
Titel erscheint, mit dem Fehler `0x1a80a` (`InvalidCmifOutHeader`: Modul 10, Beschreibung 212). Es kehrt zum
Startbildschirm von Eden zurück. Um den Trace zu erfassen, wenn es passiert, installiere die Diagnose-APK und
lies diese zwei Dateien:

```bash
adb logcat -c
# Spiel öffnen und auf den Fehler warten
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

Der Trace des Abbruchs (`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!` und die Adressen von
`nnSdk`) steht auch in `files/log/eden_log.txt`, innerhalb von
`/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/`.

## 8. Wenn etwas schiefgeht

- **Fehler des Compose-Compilers in `:switchui`**: `app/build.gradle.kts` legt
  `kotlinCompilerExtensionVersion = "1.5.14"` fest. Ändere das nicht allein: Der Compose-Compiler muss zur
  Kotlin-Version passen.
- **`Cannot specify compile options for target "boost_..."`**: Der Patch aus Schritt 3 ist nicht angewendet.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: Die Option aus Schritt 5
  fehlt.
- **`Required program glslangValidator not found`**: Es liegt nicht im `PATH` und nicht in `tools/glslang/bin`,
  oder die Datei heißt nicht so.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: Ändere `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`**: Du baust die Variante `chromeOS`. Verwende
  `assembleMainlineRelease`.
- **Ein Paket bleibt in `vendor/eden/.cache/cpm/` leer**: Lösche diesen Paketordner und baue erneut, damit es
  noch einmal heruntergeladen wird.

## 9. Diagnose-APK (Trace nativer Abstürze ohne Root)

Sie zeigt, wo Eden bei einem nativen Absturz stirbt (zum Beispiel beim Beenden eines Spiels), auf einem
Smartphone ohne Root. Es ist dieselbe APK mit einem zusätzlichen Signal-Handler, der im normalen Build
ausgeschaltet ist.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

Der Handler wird beim Laden von `libyuzu-android.so` installiert und schreibt jeden Absturz in logcat mit dem
Tag `KuroCrash` und in `kuro_crash.log` im Datenordner der App:

```bash
adb logcat -c
# Spiel öffnen, beenden, usw.
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

Um die Adressen (`libyuzu-android.so+0x...`) in Funktionsnamen umzuwandeln:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

Der Patch wird nur mit `android/scripts/patch-kuro.sh` angewendet (er steht in
`android/patches/kuro/0002-crash-handler.patch`). Neben dem Handler korrigiert der Patch eine Zeile in
`arm_nce.cpp`: Edens Handler für Ausrichtungsfehler speichert jetzt die vorherige Aktion von `SIGBUS`
(früher rief er sie mit einem Nullzeiger auf, und der Prozess starb). Dieser Fix wird auch in die normale APK
kompiliert.
