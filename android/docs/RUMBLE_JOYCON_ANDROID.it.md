# Rumble reale sui Joy-Con da Android senza root in Kuro

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | **Italiano** | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

Applicazione: Kuro. Data: 16 dicembre 2026. Stato: **indagine chiusa per il dispositivo attuale**.

## 1. Conclusione

Sul telefono attuale (Samsung SM-F971B, Android 17, SDK 37, build `CP2A.260605.016`) **non è possibile far vibrare i Joy-Con originali da Kuro né da un'app normale senza root**. Il motivo non è in Kuro: è nel kernel di Samsung, che compila `hid-nintendo` senza supporto force feedback (`# CONFIG_NINTENDO_FF is not set`). Android non vede alcun vibratore in quei Joy-Con, quindi l'API pubblica di vibrazione dei controller non ha nulla da usare.

Le API Bluetooth pubbliche di Android non permettono nemmeno di aprire il canale HID del Joy-Con per inviargli i report di rumble. Le API dei produttori non offrono un'alternativa: Samsung non documenta alcuna API di rumble per controller esterni.

C'è una nuova via ufficiale che potrebbe permetterlo senza root: **`android.hardware.hid`** (`HidManager` / `HidDevice`, API level 37.1, Android 17 QPR1) con permesso `ACCESS_HID`. Permette di aprire un HID Bluetooth e inviare report di output, che è proprio ciò che serve al rumble del Joy-Con. Ma quella API è di Android 17 QPR1: al lancio è rimasta solo su Pixel e gli altri produttori la ricevono con QPR2 (da dicembre 2026). Questa build di Samsung non la include ancora e non si è potuta provare su un dispositivo compatibile.

## 2. Cosa fa Kuro oggi

Flusso attuale:

1. `YuzuInputDevice.kt` crea `YuzuVibrator.getControllerVibrator(device)` a partire da `InputDevice.getVibratorManager()` (API 31+).
2. `YuzuVibratorManager.supportsVibration()` restituisce `vibratorManager.vibratorIds.isNotEmpty()`.
3. `YuzuPhysicalDevice` sceglie il vibratore del controller solo se `!useSystemVibrator && controllerVibrator.supportsVibration()`. Se il controller non espone un vibratore, ricade sempre sul vibratore del telefono.

Su questo telefono i due Joy-Con restituiscono `vibratorIds=[]` e `hasVibrator=false` (verificato con una sonda `app_process` su `InputDevice.getVibratorManager()`):

| Dispositivo | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

Risultato: **Kuro fa vibrare il telefono, non i Joy-Con**, anche se l'opzione "Usar vibración del sistema" è disattivata.

## 3. Perché l'API di Android non vede il vibratore

Android ottiene i vibratori di un controller dalle capacità evdev del dispositivo di input (`FF_RUMBLE` / classe `VIBRATOR`). In `EventHub.cpp`, `getVibratorIds()` restituisce ID solo se il dispositivo ha classe `VIBRATOR`, e `vibrate()` invia un `FF_RUMBLE` via evdev.

In Linux, `drivers/hid/hid-nintendo.c` registra `EV_FF` / `FF_RUMBLE` solo quando viene compilato `CONFIG_NINTENDO_FF`:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

Config reale del kernel di questo telefono (`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`):

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

Il driver si carica e i Joy-Con funzionano come input (pulsanti, stick, sensori), ma senza `NINTENDO_FF` non c'è un motore force feedback che Android possa enumerare.

Nota: il kernel comune di Android (GKI) ha aggiunto `CONFIG_NINTENDO_FF=y` a `gki_defconfig` nel giugno 2026 (commit `d7374923010474091e1c41c1f7b910f97ca0e4c9`). Questa build di Samsung, dello stesso mese, non lo ha abilitato; il kernel è del produttore e non si può cambiare senza root o un kernel proprio.

L'impostazione `Settings.System.VIBRATE_INPUT_DEVICES` (`vibrate_input_devices`, 0 per impostazione predefinita) decide solo se il sistema delega le vibrazioni generali ai vibratori dei dispositivi di input. Non crea un vibratore dove non c'è, e un'app normale non può scriverla senza `WRITE_SECURE_SETTINGS`.

## 4. Bluetooth HID e accesso raw: cosa si può e cosa no

I Joy-Con originali usano Bluetooth Classic HID: canale di controllo L2CAP PSM `0x11`, canale di interrupt PSM `0x13`. Il rumble viene inviato con report di output `0x01` (rumble + sottocomando; per esempio il sottocomando `0x48 0x01` abilita la vibrazione) e `0x10` (solo rumble, 8 byte per sinistro/destro).

Da un'app Android normale, senza root:

- **`BluetoothHidDevice`** è il profilo HID *Device* (il telefono agisce come tastiera o controller). Non serve per agire da HID *Host* e inviare report a un Joy-Con.
- **`BluetoothDevice.createL2capChannel(int)`** è solo per Bluetooth LE (canali CoC LE). Il Joy-Con originale usa BR/EDR classico; non c'è API pubblica per aprire i PSM `0x11`/`0x13` come host.
- **WebHID** serve nel browser, non dentro un'app nativa. Inoltre su Android dipende dal supporto HID del sistema (vedi sezione 5).
- **`/dev/hidraw0` e `/dev/hidraw1`** esistono, ma sono `system:system 0600`; l'utente `shell` (uid 2000) non appartiene al gruppo `system` e SELinux è in enforcing.
- I Joy-Con compaiono sotto `/sys/devices/virtual/misc/uhid/0005:057E:...`: lo stack Bluetooth HID del sistema li registra via UHID e `hid-nintendo` li consuma. Aprire `/dev/uhid` permette solo di creare nuovi dispositivi virtuali, non di aprirne uno esistente.

### Shizuku / shell / ADB (senza root)

L'utente `shell` è nel gruppo `uhid` (3011), quindi può aprire `/dev/uinput` e `/dev/uhid`. Questo permette di creare un gamepad virtuale con `FF_RUMBLE` e inoltrare il rumble a un controller con cui l'app parla direttamente (per esempio un Joy-Con 2 via BLE GATT, come fa `joycon2android`).

Ma per i Joy-Con originali collegati come HID di sistema non basta: non si può aprire `hidraw` (è di `system`), non si può aprire l'HID esistente via `/dev/uhid` e non c'è accesso pubblico al L2CAP HID dell'host. Shizuku inoltre richiede ADB o il debug wireless per avviarsi, non è un'app normale.

## 5. La nuova via: `android.hardware.hid` (API 37.1)

Android 17 QPR1 (API level 37.1) ha aggiunto il pacchetto `android.hardware.hid`:

- `HidManager`: elenca gli HID collegati (`getDevices()`, `canEnumerateDevices()`).
- `HidDevice`: `open()`, `sendOutputReport()`, `sendFeatureReport()`, `getReportDescriptor()`; include `TRANSPORT_BLUETOOTH` e `TRANSPORT_USB`.
- Permesso `android.permission.ACCESS_HID`, con protezione `internal|appop`: si concede per dispositivo tramite un selettore/dialogo di sistema, non come permesso normale di installazione. L'accesso in background è limitato.

Con `sendOutputReport()` un'app potrebbe inviare al Joy-Con il report `0x01` per abilitare la vibrazione e il `0x10` per il rumble, senza root. È l'unica via ufficiale e ragionevole trovata.

Limiti alla data di questo documento:

- L'API è di **API 37.1 (Android 17 QPR1)** e al lancio è stata solo su Pixel; il codice viene pubblicato in AOSP con QPR2 e gli altri produttori la ricevono da dicembre 2026, se la loro build la include.
- Questo Samsung SM-F971B è SDK 37 / build di giugno 2026. Ha una classe `HidManager` parziale (solo `canEnumerateDevices()`), ma gli mancano `HidDevice`, `Report`, `Context.HID_SERVICE` e il servizio HID del sistema. Non si può usare.
- Chrome 159 è installato e dichiara `ACCESS_HID`, ma il supporto WebHID di Chrome su Android si appoggia al `HidManager` del sistema; senza servizio HID il selettore resta vuoto. WebHID inoltre vale solo per pagine web (Android WebView non lo supporta).
- Non si è potuto provare `HidManager` con Joy-Con reali perché non c'era un dispositivo con API 37.1 a disposizione. Resta una via da validare su Pixel con Android 17 QPR1 (o un OEM con QPR2) prima di integrarla in Kuro.

## 6. API dei produttori

Non è stata trovata un'API pubblica di Samsung per far vibrare controller Bluetooth esterni. Game Booster / Game Launcher non documentano quella funzione. La Android Game Controller Library (Paddleboat) e il resto delle API haptics di Android usano lo stesso `InputDevice.getVibratorManager()`, quindi ereditano la stessa limitazione del kernel. L'SDK di gamepad di Samsung che compare nelle ricerche è per TV (Tizen), non per telefoni Galaxy.

## 7. Alternative pratiche

1. **Usare il vibratore del telefono** (ciò che già fa Kuro con la caduta automatica sul vibratore di sistema).
2. **Usare un controller il cui driver Android esponga `FF_RUMBLE`** (molti controller USB o Bluetooth tipo DualSense/Xbox, secondo modello e driver). Con quel controller, `InputDevice.getVibratorManager()` restituisce davvero ID e Kuro fa vibrare il controller; non è il rumble dei Joy-Con.
3. **Kernel con `CONFIG_NINTENDO_FF=y` o root**: permetterebbe ad Android di vedere i motori dei Joy-Con e a Kuro di funzionare senza modifiche. Resta fuori dal requisito "senza root".
4. **Aspettare Android 17 QPR1/QPR2 con `HidManager`**: se il dispositivo finale ha l'API completa, si potrebbe aggiungere a Kuro un percorso opzionale con `ACCESS_HID` e `HidDevice.sendOutputReport()`. Prima conviene validarlo con una prova minima su un dispositivo compatibile.

## 8. Come verificarlo di nuovo

Su qualunque telefono con Joy-Con collegati:

```bash
# 1. Supporto rumble nel kernel
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Vibratori che Android vede (deve mostrare vibratorIds non vuoto per il Joy-Con)
#    Usare un'app/sonda che chiami:
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. Nuova API HID e servizio del sistema
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

Sul telefono attuale il passaggio 1 dà `# CONFIG_NINTENDO_FF is not set`, il passaggio 2 dà `vibratorIds=[]` e il passaggio 3 non mostra alcun servizio HID.

## Riferimenti

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- Haptics sui controller: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp` (vibratori di dispositivi di input): <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `CONFIG_NINTENDO_FF=y` in `gki_defconfig`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- Permesso `ACCESS_HID`: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice` (`createL2capChannel`): <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID (esempio di rumble Joy-Con): <https://developer.chrome.com/docs/capabilities/hid>
- WebHID su Chrome Android: <https://chromestatus.com/feature/5172464636133376>
- Restrizione di WebHID in base alla disponibilità di `HidManager`: <https://issues.chromium.org/issues/40628009>
- Guida ai permessi HID di Chrome su Android: <https://support.google.com/chrome/answer/12576972>
- Report HID del Joy-Con: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android` (uinput via Shizuku): <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
