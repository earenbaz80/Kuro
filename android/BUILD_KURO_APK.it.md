# Compilare l'APK di Kuro da zero

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | **Italiano** | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

Passaggi completi per costruire l'APK di Kuro con la nostra Home Menu su un'altra macchina. Funziona su Windows, Linux e macOS. I comandi vanno eseguiti in bash.

## 1. Requisiti

| Elemento | Versione | Nota |
| --- | --- | --- |
| JDK | 21 | Il Gradle di Eden rifiuta Java 25 e 26. Interrompe la compilazione mostrando la versione come messaggio. |
| Android SDK | `platforms;android-36` | È il `compileSdk` del progetto. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | È quello richiesto da `app/build.gradle.kts`. |
| CMake | `3.31.6` | Lo richiede `app/build.gradle.kts`. |
| glslangValidator | qualsiasi versione recente | Vedi il passaggio 4. |
| Disco | circa 20 GB | Il clone, le dipendenze e la build nativa occupano spazio. |

Installazione dei pacchetti dell'SDK. `sdkmanager` si trova in `cmdline-tools/latest/bin` dell'SDK:

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # una sola volta; accetta tutte
```

JDK 21 con Temurin. Scarica lo zip del tuo sistema da Adoptium e scompattalo in `vendor/jdk21`:

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

Rimane in `vendor/jdk21/jdk-21.../`. Il `.gitignore` lo esclude già.

## 2. Clonare Eden nel commit fissato

Le patch sono fatte per il commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` di Eden. Clonalo così:

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

La cartella `vendor/` è nel `.gitignore` del progetto: è un altro repository e non si mescola con il nostro.

## 3. Applicare le patch

```bash
android/scripts/patch-kuro.sh
```

Lo script applica tutte le patch di `android/patches/kuro/` in ordine e salta quelle già applicate:

- `0001`–`0002`: correzioni di build (Boost e `CPMUtil.cmake`) e gestore di diagnostica.
- `0003`–`0008`: caricamento rapido, profilo predefinito, livello nativo, prestazioni multimediali e ottimizzazione della build Debug.
- `0009-kuro-app.patch`: tutte le modifiche dell'app Kuro su Eden (`Home Menu`, Impostazioni Compose, profili del dispositivo, galleria, onboarding, controller, overlay, traduzioni e prestazioni).

Se una patch non si applica, lo script si interrompe senza lasciare il checkout a metà. Succede quando Eden non è il commit fissato: bisogna rifare le patch sul nuovo Eden.

## 4. Installare glslang

CMake compila gli shader Vulkan con `glslangValidator` e lo cerca nel `PATH`. Ci sono due strade:

**A. Vulkan SDK.** Installalo da LunarG. Include `glslangValidator` e lo aggiunge al `PATH`.

**B. Solo i binari.** Scarica la release 16.7.0 di Khronos e scompattala in `tools/glslang`, dalla radice del progetto. Lo script di build la cerca lì se non è nel `PATH`.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

La release contiene il programma come `glslang` (o `glslang.exe`). Eden lo chiama `glslangValidator`, per questo serve la copia. Su Linux o macOS scarica `...-linux-x86_64-release.zip` o `...-macos-universal-release.zip` e fai la stessa copia senza `.exe`.

## 5. Opzione CMake obbligatoria

Il pacchetto dei livelli di validazione Vulkan non si scarica correttamente e CMake si interrompe durante la copia. Si salta con questa opzione, che va passata come argomento a Gradle:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

Si passa così: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

I livelli sono solo un aiuto per il debug. Disattivarli non cambia l'emulatore.

## 6. Compilare

Tutto insieme:

```bash
android/scripts/build-kuro-apk.sh
```

Lo script scarica il commit fissato di Eden se manca, applica le patch, scrive `local.properties` con il percorso dell'SDK, cerca glslang, il JDK 21 e l'SDK, e compila. Accetta `EDEN_DIR`, `GLSLANG_DIR`, `JAVA_HOME` e `ANDROID_HOME` se i percorsi non sono quelli abituali.

A mano si fa così:

```bash
cd vendor/eden/src/android          # quattro livelli sotto la radice
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

Su Windows, se `ANDROID_HOME` è un percorso di Git Bash (`/c/...`), passalo con `cygpath -m` quando scrivi `local.properties`. Gradle non capisce quel formato.

Usa `assembleMainlineRelease` e non `assembleRelease`. `assembleRelease` compila le quattro varianti di Eden, e una è `chromeOS`, che è x86_64. Quella variante fallisce durante il collegamento della libreria `core` e interrompe tutta la build.

La patch `0008-debug-native-optimization.patch` fa compilare il C++ con `-O2` nella build Debug; la build Release usa già le ottimizzazioni. L'APK pubblicato è Release e la prima compilazione richiede circa 20 minuti.

Compila circa 3000 file C++. La prima volta richiede tra 40 e 90 minuti secondo la macchina.

L'APK si trova in:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Build rapida riutilizzando le librerie native

Se hai già compilato il C++ almeno una volta e hai cambiato solo Kotlin, Compose o le risorse, puoi usare:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Questo script non ricompila il C++. Copia le librerie da
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` nell'APK e verifica che `libyuzu-android.so` sia inclusa prima di terminare. Se quella cartella non esiste, si interrompe e chiede di eseguire `build-kuro-apk.sh`.

Non usare `-x buildCMakeRelease` a mano con `assembleMainlineRelease`: Gradle lascia un APK senza `libyuzu-android.so` che va in crash all'apertura. Se lo fai, subito dopo bisogna copiare le librerie, eseguire `stripMainlineReleaseDebugSymbols` e `packageMainlineRelease`; lo script rapido fa già tutto questo e valida il risultato.

Accanto resta una copia con il nome dell'app, `Kuro.apk`. È lo stesso file: Gradle lo chiama con il nome del modulo e lo script lo copia alla fine. Se compili a mano, la copia non viene creata; falla tu con `cp app-mainline-release.apk Kuro.apk`.

Percorsi dei due file, dalla radice del progetto:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. Installare

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` è in `platform-tools` dell'SDK. Se non è nel `PATH`, usa il suo percorso completo.

L'APK è solo `arm64-v8a` e richiede Android 13 o successivo (`minSdk 33` della variante `mainline`). Non include firmware né chiavi. L'APK Release usa `versionName` `1.0.0`, non è debug e viene firmato con `debug.keystore` se non definisci `ANDROID_KEYSTORE_FILE`.

**Tempo di caricamento di Police Stories.** Con la correzione dei caricamenti della patch
`0003-upload-subblock.patch`, all'apertura del gioco compaiono i loghi e il menu del titolo a circa 60 FPS in circa 20 secondi da quando premi Start (misurato su un telefono con Adreno 840). Prima ci voleva tra 1,5 e 2 minuti. Durante il caricamento lo schermo può restare nero per qualche secondo: aspetta senza chiudere l'app né toccare lo schermo.

**Fallo intermittente dell'audio (0x1a80a).** A volte il gioco termina da solo dopo circa 95 s, prima che compaia il titolo, con l'errore `0x1a80a` (`InvalidCmifOutHeader`: modulo 10, descrizione 212). Torna alla schermata iniziale di Eden. Per catturare la traccia quando succede, installa l'APK di diagnostica e leggi questi due file:

```bash
adb logcat -c
# aprire il gioco e aspettare il fallo
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

La traccia dell'abort (`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!` e gli indirizzi di `nnSdk`) resta anche in `files/log/eden_log.txt`, dentro `/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/`.

## 8. Se qualcosa non funziona

- **Errore del compilatore Compose su `:switchui`**: `app/build.gradle.kts` fissa `kotlinCompilerExtensionVersion = "1.5.14"`. Non cambiarlo da solo: il compilatore Compose deve corrispondere alla versione di Kotlin.
- **`Cannot specify compile options for target "boost_..."`**: la patch del passaggio 3 non è applicata.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: manca l'opzione del passaggio 5.
- **`Required program glslangValidator not found`**: non è nel `PATH` né in `tools/glslang/bin`, oppure il file non si chiama così.
- **`Il JDK di ... è Java 26. Eden necesita Java 21.`**: cambia `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`**: stai compilando la variante `chromeOS`. Usa `assembleMainlineRelease`.
- **Un pacchetto rimane vuoto in `vendor/eden/.cache/cpm/`**: cancella quella cartella del pacchetto e ricompila per farlo scaricare di nuovo.

## 9. APK di diagnostica (traccia dei falli nativi senza root)

Serve a vedere dove muore Eden in un fallo nativo (per esempio, all'uscita da un gioco) su un telefono senza root. È lo stesso APK con un gestore di segnali extra, disattivato nella build normale.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

Il gestore viene installato al caricamento di `libyuzu-android.so` e scrive ogni fallo in logcat con l'etichetta `KuroCrash` e in `kuro_crash.log`, dentro la cartella dati dell'app:

```bash
adb logcat -c
# aprire il gioco, uscire, ecc.
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

Per trasformare gli indirizzi (`libyuzu-android.so+0x...`) in nomi di funzione:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

La patch si applica solo con `android/scripts/patch-kuro.sh` (è in `android/patches/kuro/0002-crash-handler.patch`). Oltre al gestore, la patch corregge una riga di `arm_nce.cpp`: il gestore dei falli di allineamento di Eden ora salva l'azione precedente di `SIGBUS` (prima la chiamava con un puntatore nullo e il processo moriva). Anche questa correzione viene compilata nell'APK normale.
