# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | **Italiano** | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Progetto nativo di Android Studio generato insieme al prototipo web.

## Eden

- `switchui/`: le nostre schermate Switch in Compose (Home Menu e Impostazioni).
- `switchui-demo/`: app minima per vedere quelle schermate con dati di esempio.
- Le modifiche che prima venivano applicate come patch sono già applicate nell'albero (sono rimaste in `main` fino al tag `v1.1.2`).
- `scripts/`: `build-kuro-apk.sh` costruisce l'APK completo di Kuro dalla radice del repository (Eden e Kuro), `build-kuro-apk-fast.sh` riutilizza le librerie native già compilate e `release-kuro.sh` prepara versione, APK e `SHA256SUMS` (con `--upload` pubblica su GitHub).
- `BUILD_KURO_APK.md`: passaggi completi per compilare l'APK di Kuro da zero (in spagnolo).

## Compilare la demo dell'interfaccia (`switchui-demo`)

Il `settings.gradle.kts` di questa cartella include solo `:app`. La demo ha la propria build in `demo-build/`, che include `switchui` e `switchui-demo` senza Eden.

Comando, dalla radice del repository:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

Funziona anche senza `GRADLE_USER_HOME`; puntalo solo a un disco con spazio.

Lo script usa il wrapper di `android/` e questi dati fissi:

- Kotlin 1.9.24 e Compose 1.5.14, in `demo-build/build.gradle.kts`. Sono le versioni compatibili con `kotlinCompilerExtensionVersion = "1.5.14"` dei moduli.
- Android Gradle Plugin 8.7.2 e Gradle 8.9.
- JDK: `JAVA_HOME`, altrimenti `vendor/jdk21/jdk-*`, altrimenti il `java` del PATH.
- SDK: `ANDROID_HOME`, altrimenti il percorso normale di ogni sistema.

Output: `android/demo-build/build/outputs/apk/Kuro-debug.apk` (pacchetto `com.switchos.switchui.demo`, etichetta "Kuro UI demo").

Gradle chiama l'APK come il modulo (`switchui-demo`). Un task `kuroApk` lo copia come `Kuro-debug.apk`; è in `demo-build/build.gradle.kts`.

Lo stesso a mano, senza lo script:

```bash
cd android
./gradlew -p demo-build kuroApk
```

Se un giorno la demo viene compilata da Eden (le impostazioni di Eden includono già i due moduli), Eden le passa il suo Kotlin 1.9.20. Non cambiare la versione dei moduli a 2.0: rompe la build di Eden.

## Struttura
- `app/src/main/cpp/`: nucleo C++17 (`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp`: interfaccia `IEmulatorCore`. Ogni nucleo la implementa e l'interfaccia utente comunica solo con essa.
- `app/src/main/cpp/core_registry.cpp`: tabella dei nuclei. È il punto di ingresso del futuro nucleo Switch.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: la stessa interfaccia in Kotlin, il ponte di `Chip8Core` e il registro `EmulatorCores`. La lista dei nuclei non è più scritta in Kotlin: arriva da `availableCores()` via JNI.
- `app/src/main/java/com/switchos/emulator/`: interfaccia Switch in Jetpack Compose (`MainActivity.kt`, `SwitchScreens.kt`, `SwitchTheme.kt`), ponte JNI (`NativeBridge.kt`), audio PCM (`SwitchAudio.kt`) e lettura reale di controller/giroscopio/batteria (`ControllerSensorManager.kt`).

## Come compilare in Android Studio
1. Scarica o copia l'intera cartella `android/`.
2. Apri la cartella `android/` con **Android Studio** (Ladybug / Meerkat o successivo).
3. In **SDK Manager -> SDK Tools**, assicurati di avere installati **NDK (Side by side)** e **CMake 3.22.1**.
4. Aspetta che Gradle sincronizzi e premi **Run** o **Build > Build APK(s)**.
