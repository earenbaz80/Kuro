# Kuro HID probe

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | **Italiano** | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Sonda Android minima e isolata per validare su Android 17 QPR1 (API 37.1):

- `android.hardware.hid.HidManager`, `HidDevice` e `Report`.
- Servizio `getSystemService("hid")`, permesso `android.permission.ACCESS_HID` e `canEnumerateDevices()`.
- Enumerazione dei Joy-Con tramite `getDevices()` in un thread worker.
- Apertura con `open(Executor, OutcomeReceiver)`.
- Invio di report di output `0x01` (sottocomando `0x48 0x01` per abilitare la vibrazione) e `0x10` (solo rumble, con dati neutri e un impulso di prova di 1 s).

Non usa codice di Kuro né modifica Kuro; il progetto Gradle è indipendente.

## Perché usa la riflessione

L'SDK locale (`compileSdk = 36`) non contiene ancora `android.hardware.hid.*`. La sonda compila contro l'SDK 36 e invoca le classi dell'API 37.1 tramite riflessione. Sul dispositivo deve esistere l'implementazione reale di Android 17 QPR1 e il servizio HID; `SDK_INT` alto da solo non basta.

## Compilare e installare

Dalla radice del repository, con JDK 17+ e Android SDK:

```bash
export JAVA_HOME="/percorso/al/jdk"
export ANDROID_HOME="/percorso/ad/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

APK di output: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## Uso sul dispositivo

1. Apri **Kuro HID probe**.
2. Tocca **Validar HidManager + ACCESS_HID + Joy-Con**. Il test controlla in un solo passaggio:
   - Classi `HidManager`, `HidDevice` e `Report`.
   - Servizio `getSystemService("hid")`.
   - Permesso `ACCESS_HID` dichiarato e suo stato a runtime.
   - `canEnumerateDevices()==true`.
   - `getDevices()` in un thread worker.
   - Almeno un Joy-Con `0x057E:0x2006` o `0x057E:0x2007` via Bluetooth.
   Il risultato finale viene mostrato come `RESULTADO VALIDACIÓN: PASS` o `FAIL`.
   Se fallisce per un permesso, continua con il passaggio 3.
3. Tocca **2. Pedir permiso ACCESS_HID**. Se il sistema mostra una finestra di dialogo, accettala. Se non c'è dialogo o viene negato, `ACCESS_HID` ha protezione `internal|appop` e può richiedere ADB:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   Tocca di nuovo **Validar HidManager + ACCESS_HID + Joy-Con** e conferma `RESULTADO VALIDACIÓN: PASS`. Se vuoi vedere il dettaglio, usa anche **1. Revisar soporte / permiso**. I nomi esatti degli appop possono variare secondo la build; se `pm grant` fallisce, controlla l'output di errore nella console.
4. Con il Joy-Con accoppiato via Bluetooth, tocca **3. Enumerar HID**. Vengono elencati tutti gli HID e, per i dispositivi Nintendo `vendor 0x057E`, compaiono pulsanti per aprirli:
   - Joy-Con sinistro: `0x057E:0x2006`
   - Joy-Con destro: `0x057E:0x2007`
   - Trasporto Bluetooth atteso: `5`.
5. Tocca il pulsante **Abrir Joy-Con ...**. Il log mostra `open() OK` o l'errore esatto.
6. Tocca **Probar rumble (0x01 + 0x10, 1 s)**. La sonda:
   - Invia `Report(0x01, ...)` con `counter`, rumble neutro di 8 byte, sottocomando `0x48` e dato `0x01`.
   - Invia `Report(0x10, ...)` con `counter` + rumble di prova ogni 50 ms per 1 s.
   - Alla fine invia un pacchetto neutro `0x10` per fermare il motore.
7. Usa **Enviar neutral (0x10)** per fermare manualmente e **Cerrar dispositivo** al termine.

Il log completo appare sullo schermo e in logcat:

```bash
adb logcat -s KuroHidProbe
```

## Validazione dei report

I byte vengono registrati in esadecimale. La sonda usa la forma documentata dall'API:

- `Report(int reportId, ByteBuffer data)`: il report ID va separato dal payload.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

Payload attesi (senza il report ID, come vengono passati al costruttore di `Report`):

- `0x01` abilita la vibrazione (`48` byte): `[counter] + [8B rumble] + [48 01] + 37 byte a zero`.
- `0x10` solo rumble (`9` byte): `[counter] + [8B rumble]`.
- Rumble neutro: `00 01 40 40 00 01 40 40`.
- Impulso di prova: `80 88 20 62 80 88 20 62` (160 Hz + 80 Hz, ampiezza 0,5 per banda, duplicato per entrambi i lati), derivato da `rumble.cpp` del nucleo attuale.

Se il Joy-Con non vibra ma `sendOutputReport` restituisce OK, controlla in quest'ordine:

1. Che `Report` non si aspetti il report ID dentro `ByteBuffer` in quella build (confronta con il log).
2. Che il Joy-Con sia realmente accoppiato e sia `0x2006`/`0x2007`.
3. Che il dispositivo non sia riservato da un altro processo o dal sistema.
4. Prova prima un impulso più lungo o una frequenza/ampiezza diversa modificando `RUMBLE_STRONG` in `MainActivity.kt`.

## Ambito e limiti

- Non è stato provato su hardware Android 17 QPR1 reale da questo ambiente; la compilazione è la verifica disponibile qui.
- Non implementa il rumble dentro Kuro né modifica `android/patches/kuro/`.
- Non gestisce la riconnessione, i callback di disconnessione né la lettura dei report di input; l'obiettivo è isolare l'API HID e l'invio del rumble.
- `ACCESS_HID` è un permesso con protezione interna/appop: il flusso di concessione può cambiare tra build di Android 17 QPR1. La sonda mostra sempre lo stato reale di `canEnumerateDevices()` e gli errori di `getDevices()`/`open()`/`sendOutputReport()`.
