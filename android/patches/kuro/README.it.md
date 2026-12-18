# Patch di build per Kuro

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | **Italiano** | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Eden necessita diverse correzioni per compilare e funzionare bene su Android su questa macchina. Le patch 0001 e 0002 riguardano build e diagnostica; 0003, 0004, 0005, 0007 e 0008 toccano prestazioni, nome del profilo, livello nativo e ottimizzazione. `0009-kuro-app.patch` aggiunge l'app Kuro completa su Eden.

Tutte le patch sono fatte per il commit Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`.

## `0001-build-fixes.patch`

1. `CMakeLists.txt`: le quattro righe che impostano le opzioni di compilazione sui target `boost_heap`, `boost_icl`, `boost_asio` e `boost_process` ora sono dentro `if (TARGET ...)`. Senza questo, CMake si interrompe quando il pacchetto Boost non crea quei target.
2. `CMakeModules/CPMUtil.cmake`: al termine dell'estrazione di un pacchetto, Eden rinomina la cartella estratta. Su Windows questa rinomina fallisce con `Access is denied` e il pacchetto resta vuoto. È stata sostituita con una copia.

## `0002-crash-handler.patch` — APK di diagnostica

Non serve per l'APK normale: il gestore resta disattivato se non si compila con `-DKURO_CRASH_HANDLER=ON` (lo attiva `android/scripts/build-kuro-diagnostic.sh`). La correzione di `arm_nce.cpp` è l'eccezione: viene sempre compilata.

1. `src/android/app/src/main/jni/crash_handler.cpp` (file nuovo): gestore di segnali che scrive la traccia in logcat con l'etichetta `KuroCrash` e in `kuro_crash.log` nella cartella dell'app. Si installa da un costruttore della libreria e chiama `sigaction` di libc direttamente, perché ART sostituisce `sigaction` ed Eden evita quel sostituto. Inoltre inoltra i falli che non sono suoi al gestore precedente (ART o debuggerd).
2. `src/android/app/src/main/jni/CMakeLists.txt`: aggiunge il file e definisce `KURO_CRASH_HANDLER` per `yuzu-android` e `core` quando l'opzione è attiva.
3. `src/core/arm/nce/arm_nce.cpp`: quando Eden installa il suo gestore dei falli di allineamento, ora salva l'azione precedente di `SIGBUS` (`&g_orig_bus_action`). Prima passava `nullptr`, quindi il gestore di allineamento chiamava un puntatore nullo e il processo moriva con `SIGSEGV`. È una correzione reale e viene compilata anche nell'APK normale.

## `0003-upload-subblock.patch` — caricamento rapido

Correzione di prestazioni in `src/video_core/engines/engine_upload.cpp`. Nei caricamenti di texture "block linear" (non lineari), Eden leggeva e scriveva l'intera superficie anche se il caricamento portava una sola riga. Police Stories carica una texture da 64 MB riga per riga: con il codice precedente ogni riga copiava 64 MB andata e ritorno (oltre 500 GB in totale). Ora si leggono e scrivono solo i blocchi toccati dal caricamento (2 MB per riga). Il caricamento scende da ~100 s a ~20 s sul telefono. Non cambia il risultato disegnato. Viene sempre compilata.

## `0004-kuro-profile-name.patch` — profilo predefinito

In un'installazione nuova, il codice nativo creava il profilo con il nome `Eden` fino all'apertura della gestione dei profili. Ora le quattro chiamate che creano il profilo predefinito (`native.cpp`, `acc/profile_manager.cpp` e `acc/acc.cpp`) usano `Kuro`. Viene sempre compilata.

## `0005-kuro-native-fixes.patch` — robustezza del livello Android

1. `native.cpp`: rinominando un profilo si copiano al massimo 32 byte UTF-8 in `profile.username`, senza superare l'array.
2. `native.cpp`: `EmulationSession` libera la finestra nativa precedente quando cambia superficie e le query di driver/modello liberano il loro `ANativeWindow` temporaneo, anche se falliscono.
3. `native.cpp`: le proprietà di Vulkan e il supporto di frame generation vengono interrogati una sola volta e condivisi; si mettono in cache anche le info del driver e il modello di GPU per percorso del driver.
4. `native_input.cpp`: si liberano gli array JNI di `onReadNfcTag` e `connectControllersImpl`, e i riferimenti locali di `getInputDevices` e `getInputProfileNames`.
5. `AndroidManifest.xml` e regole di backup: si disattiva il backup e si escludono tutti i domini di copia/trasferimento, perché includono chiavi, profili, salvataggi e configurazione.

## `0007-kuro-media-android-perf.patch` — shader, texture e audio su Android

1. `audio_core/sink/sdl3_sink.cpp`: su Android si usa il driver AAudio di SDL3 (con ruolo di gioco) e si conservano OpenSL ES e il driver predefinito come riserve.
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` e `vulkan_device.cpp`: i buffer della cache di pipeline vengono riservati senza inizializzazione, si attende la serializzazione pendente prima di chiudere e si limita l'avviso di avanzamento del caricamento a circa 100 avvisi; inoltre si corregge il messaggio di caricamento della cache di pipeline Vulkan.
3. `android/app/src/main/jni/android_settings.h`: il valore predefinito dei worker di pipeline sale da 2 a 4.
4. `texture_cache/texture_cache.h` e `vk_texture_cache.{h,cpp}`: su Android si abbassano i limiti di memoria delle texture, si accorcia la conservazione delle immagini MSAA temporanee, si libera la cache colore temporanea dei campioni misti quando l'immagine viene distrutta e si creano le viste di storage solo quando vengono usate.

## `0008-debug-native-optimization.patch` — prestazioni dell'APK Debug

`src/android/app/build.gradle.kts`: la build `debug` compilava il codice C++ senza ottimizzazione (`-O0`). Ora passa `-DCMAKE_CXX_FLAGS_DEBUG=-O2` e `-DCMAKE_C_FLAGS_DEBUG=-O2` a CMake; la build `release` usa già le ottimizzazioni. Con `-O0`, Rabbids girava a 5 FPS e Zelda si chiudeva con SIGSEGV dopo circa 60 s; con `-O2`, Rabbids arriva a 30 FPS e Zelda supera il logo senza chiudersi.

Le modifiche di prestazioni del nucleo (stack di fiber, `CoreTiming` e attesa di Dynarmic) e il supporto Joy-Con sono già integrati in `vendor/eden`, quindi non hanno una patch separata.

## `0009-kuro-app.patch` — applicazione Kuro completa

Applica tutte le modifiche di Kuro su Eden usate dall'APK pubblicato: `Home Menu`, Impostazioni in Compose, profili del dispositivo, galleria di screenshot, onboarding, test dei controller, controller e Joy-Con, overlay, traduzioni, miglioramenti di audio/texture/prestazioni e impostazioni dell'interfaccia.

La patch è incrementale su Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` con le patch `0001`–`0008` già applicate. Include file binari (icone e sfondi animati), quindi va applicata con `git apply`, non con `patch`.

## Come si applica

```bash
android/scripts/patch-kuro.sh              # usa vendor/eden
android/scripts/patch-kuro.sh /altra/rotta # o un checkout in un'altra cartella
```

Lo script salta la patch se è già applicata, quindi si può eseguire tutte le volte necessarie.

`android/scripts/build-kuro-apk.sh` clona Eden se manca, applica queste patch e compila l'APK con le altre due cose necessarie su questa macchina: `glslangValidator` nel `PATH` e `-DYUZU_DOWNLOAD_ANDROID_VVL=OFF` per saltare i livelli di validazione, che non si scaricano.

## Se Eden cambia

Una patch che non si applica fa terminare lo script con errore, senza lasciare il checkout a metà. In quel caso bisogna rifare la patch sul nuovo Eden.
