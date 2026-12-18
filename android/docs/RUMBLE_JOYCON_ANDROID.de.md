# Echtes Rumble in Joy-Con unter Android ohne Root in Kuro

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | **Deutsch** | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

Anwendung: Kuro. Datum: 16. Dezember 2026. Status: **Untersuchung für das aktuelle Gerät abgeschlossen**.

## 1. Fazit

Auf dem aktuellen Smartphone (Samsung SM-F971B, Android 17, SDK 37, Build `CP2A.260605.016`) **ist es weder
aus Kuro noch aus einer normalen App ohne Root möglich, die originalen Joy-Con zum Vibrieren zu bringen**.
Der Grund liegt nicht in Kuro, sondern im Samsung-Kernel: Er kompiliert `hid-nintendo` ohne Force-Feedback-
Unterstützung (`# CONFIG_NINTENDO_FF is not set`). Android sieht in diesen Joy-Con keinen Vibrator, daher hat
die öffentliche Vibrations-API für Controller nichts, was sie nutzen könnte.

Auch die öffentlichen Bluetooth-APIs von Android erlauben nicht, den HID-Kanal des Joy-Con zu öffnen, um ihm
Rumble-Berichte zu senden. Hersteller-APIs bieten keine Alternative: Samsung dokumentiert keine Rumble-API für
externe Controller.

Es gibt einen neuen offiziellen Weg, der es ohne Root ermöglichen könnte: **`android.hardware.hid`**
(`HidManager` / `HidDevice`, API-Level 37.1, Android 17 QPR1) mit der Berechtigung `ACCESS_HID`. Er erlaubt,
ein Bluetooth-HID zu öffnen und Ausgabeberichte zu senden, genau das braucht das Rumble des Joy-Con. Diese API
gehört aber zu Android 17 QPR1: Beim Start kam sie nur auf Pixel, und die anderen Hersteller erhalten sie mit
QPR2 (ab Dezember 2026). Dieser Samsung-Build hat sie noch nicht, und sie konnte nicht auf einem kompatiblen
Gerät getestet werden.

## 2. Was Kuro heute macht

Aktueller Ablauf:

1. `YuzuInputDevice.kt` erstellt `YuzuVibrator.getControllerVibrator(device)` aus
   `InputDevice.getVibratorManager()` (API 31+).
2. `YuzuVibratorManager.supportsVibration()` gibt `vibratorManager.vibratorIds.isNotEmpty()` zurück.
3. `YuzuPhysicalDevice` wählt den Vibrator des Controllers nur, wenn
   `!useSystemVibrator && controllerVibrator.supportsVibration()`. Wenn der Controller keinen Vibrator anbietet,
   fällt es immer auf den Vibrator des Telefons zurück.

Auf diesem Telefon geben beide Joy-Con `vibratorIds=[]` und `hasVibrator=false` zurück (geprüft mit einer
`app_process`-Sonde über `InputDevice.getVibratorManager()`):

| Gerät | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

Ergebnis: **Kuro vibriert das Telefon, nicht die Joy-Con**, selbst wenn die Option „Systemvibration verwenden“
ausgeschaltet ist.

## 3. Warum die Android-API den Vibrator nicht sieht

Android erhält die Vibratoren eines Controllers aus den evdev-Fähigkeiten des Eingabegeräts (`FF_RUMBLE` /
Klasse `VIBRATOR`). In `EventHub.cpp` gibt `getVibratorIds()` nur IDs zurück, wenn das Gerät die Klasse
`VIBRATOR` hat, und `vibrate()` sendet ein `FF_RUMBLE` per evdev.

Unter Linux registriert `drivers/hid/hid-nintendo.c` nur dann `EV_FF` / `FF_RUMBLE`, wenn `CONFIG_NINTENDO_FF`
kompiliert wird:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

Echte Kernel-Konfiguration dieses Telefons (`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`):

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

Der Treiber lädt und die Joy-Con funktionieren als Eingabe (Tasten, Sticks, Sensoren), aber ohne `NINTENDO_FF`
gibt es keinen Force-Feedback-Motor, den Android aufzählen kann.

Hinweis: Der gemeinsame Android-Kernel (GKI) hat `CONFIG_NINTENDO_FF=y` im Juni 2026 zu `gki_defconfig`
hinzugefügt (Commit `d7374923010474091e1c41c1f7b910f97ca0e4c9`). Dieser Samsung-Build desselben Monats hat es
nicht aktiviert; der Kernel stammt vom Hersteller und lässt sich ohne Root oder eigenen Kernel nicht ändern.

Die Einstellung `Settings.System.VIBRATE_INPUT_DEVICES` (`vibrate_input_devices`, standardmäßig 0) entscheidet
nur, ob das System allgemeine Vibrationen an Vibratoren von Eingabegeräten weiterleitet. Sie erzeugt keinen
Vibrator, wo keiner ist, und eine normale App kann sie ohne `WRITE_SECURE_SETTINGS` nicht schreiben.

## 4. Bluetooth HID und Rohzugriff: Was geht und was nicht

Die originalen Joy-Con nutzen Bluetooth Classic HID: Steuerkanal L2CAP PSM `0x11`, Interrupt-Kanal PSM `0x13`.
Rumble wird mit Ausgabeberichten `0x01` (Rumble + Unterbefehl; zum Beispiel aktiviert der Unterbefehl
`0x48 0x01` die Vibration) und `0x10` (nur Rumble, 8 Bytes für links/rechts) gesendet.

Aus einer normalen Android-App ohne Root:

- **`BluetoothHidDevice`** ist das HID-*Device*-Profil (das Telefon verhält sich wie Tastatur oder Controller).
  Es dient nicht als HID-*Host*, um Berichte an einen Joy-Con zu senden.
- **`BluetoothDevice.createL2capChannel(int)`** ist nur für Bluetooth LE (LE-CoC-Kanäle). Der originale Joy-Con
  nutzt klassisches BR/EDR; es gibt keine öffentliche API, um die PSM `0x11`/`0x13` als Host zu öffnen.
- **WebHID** funktioniert im Browser, nicht in einer nativen App. Außerdem hängt es unter Android von der
  HID-Unterstützung des Systems ab (siehe Abschnitt 5).
- **`/dev/hidraw0` und `/dev/hidraw1`** existieren, sind aber `system:system 0600`; der Benutzer `shell`
  (uid 2000) gehört nicht zur Gruppe `system`, und SELinux ist im Enforcing-Modus.
- Die Joy-Con erscheinen unter `/sys/devices/virtual/misc/uhid/0005:057E:...`: Der Bluetooth-HID-Stack des
  Systems registriert sie über UHID, und `hid-nintendo` nutzt sie. `/dev/uhid` zu öffnen erlaubt nur, neue
  virtuelle Geräte zu erzeugen, nicht ein vorhandenes zu öffnen.

### Shizuku / shell / ADB (ohne Root)

Der Benutzer `shell` ist in der Gruppe `uhid` (3011) und kann daher `/dev/uinput` und `/dev/uhid` öffnen. Das
erlaubt, einen virtuellen Gamepad mit `FF_RUMBLE` zu erzeugen und das Rumble an einen Controller weiterzuleiten,
mit dem die App direkt kommuniziert (zum Beispiel einen Joy-Con 2 per BLE GATT, wie `joycon2android` es tut).

Für die originalen Joy-Con, die als System-HID verbunden sind, reicht das aber nicht: `hidraw` lässt sich nicht
öffnen (gehört `system`), das vorhandene HID lässt sich nicht über `/dev/uhid` öffnen, und es gibt keinen
öffentlichen Zugang zum L2CAP-HID des Hosts. Shizuku benötigt außerdem ADB oder drahtloses Debugging zum
Starten und ist keine normale App.

## 5. Der neue Weg: `android.hardware.hid` (API 37.1)

Android 17 QPR1 (API-Level 37.1) hat das Paket `android.hardware.hid` hinzugefügt:

- `HidManager`: zählt verbundene HID-Geräte auf (`getDevices()`, `canEnumerateDevices()`).
- `HidDevice`: `open()`, `sendOutputReport()`, `sendFeatureReport()`, `getReportDescriptor()`; enthält
  `TRANSPORT_BLUETOOTH` und `TRANSPORT_USB`.
- Berechtigung `android.permission.ACCESS_HID` mit Schutz `internal|appop`: Sie wird pro Gerät über einen
  Systemselektor/-dialog erteilt, nicht als normale Installationsberechtigung. Der Zugriff im Hintergrund ist
  eingeschränkt.

Mit `sendOutputReport()` könnte eine App dem Joy-Con den Bericht `0x01` zum Einschalten der Vibration und den
Bericht `0x10` für Rumble senden, ohne Root. Es ist der einzige offizielle und sinnvolle Weg, der gefunden wurde.

Grenzen zum Datum dieses Dokuments:

- Die API gehört zu **API 37.1 (Android 17 QPR1)** und war beim Start nur auf Pixel; der Code wird in AOSP mit
  QPR2 veröffentlicht, und die anderen Hersteller erhalten sie ab Dezember 2026, sofern ihr Build sie enthält.
- Dieses Samsung SM-F971B ist SDK 37 / Build von Juni 2026. Es hat eine teilweise Klasse `HidManager` (nur
  `canEnumerateDevices()`), aber es fehlen `HidDevice`, `Report`, `Context.HID_SERVICE` und der HID-Dienst des
  Systems. Sie lässt sich nicht nutzen.
- Chrome 159 ist installiert und deklariert `ACCESS_HID`, aber die WebHID-Unterstützung von Chrome unter Android
  stützt sich auf den `HidManager` des Systems; ohne HID-Dienst bleibt der Selektor leer. WebHID gilt außerdem
  nur für Webseiten (Android WebView unterstützt es nicht).
- `HidManager` konnte nicht mit echten Joy-Con getestet werden, weil kein Gerät mit API 37.1 zur Hand war. Es
  bleibt ein zu prüfender Weg auf Pixel mit Android 17 QPR1 (oder einem OEM mit QPR2), bevor es in Kuro
  integriert wird.

## 6. Hersteller-APIs

Es wurde keine öffentliche Samsung-API gefunden, um externe Bluetooth-Controller vibrieren zu lassen. Game
Booster / Game Launcher dokumentieren diese Funktion nicht. Die Android Game Controller Library (Paddleboat)
und die übrigen Haptik-APIs von Android nutzen dasselbe `InputDevice.getVibratorManager()` und erben daher
dieselbe Kernel-Einschränkung. Das Samsung-Gamepad-SDK, das in Suchergebnissen erscheint, ist für TVs (Tizen),
nicht für Galaxy-Telefone.

## 7. Praktische Alternativen

1. **Den Vibrator des Telefons verwenden** (das tut Kuro bereits durch den automatischen Rückfall auf den
   Systemvibrator).
2. **Einen Controller verwenden, dessen Android-Treiber `FF_RUMBLE` anbietet** (viele USB- oder
   Bluetooth-Controller wie DualSense/Xbox, je nach Modell und Treiber). Mit diesem Controller gibt
   `InputDevice.getVibratorManager()` IDs zurück und Kuro lässt den Controller vibrieren; das ist kein
   Joy-Con-Rumble.
3. **Kernel mit `CONFIG_NINTENDO_FF=y` oder Root**: Damit könnte Android die Motoren der Joy-Con sehen und Kuro
   ohne Änderungen funktionieren. Das fällt außerhalb der Anforderung „ohne Root“.
4. **Auf Android 17 QPR1/QPR2 mit `HidManager` warten**: Wenn das endgültige Gerät die vollständige API hat,
   könnte man Kuro einen optionalen Weg mit `ACCESS_HID` und `HidDevice.sendOutputReport()` hinzufügen. Vorher
   sollte man es mit einem minimalen Test auf einem kompatiblen Gerät validieren.

## 8. So lässt es sich erneut prüfen

Auf jedem Telefon mit verbundenen Joy-Con:

```bash
# 1. Rumble-Unterstützung im Kernel
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Vibratoren, die Android sieht (muss für den Joy-Con nicht leere vibratorIds zeigen)
#    Eine App/Sonde verwenden, die Folgendes aufruft:
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. Neue HID-API und Systemdienst
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

Auf dem aktuellen Telefon liefert Schritt 1 `# CONFIG_NINTENDO_FF is not set`, Schritt 2 `vibratorIds=[]` und
Schritt 3 keinen HID-Dienst.

## Referenzen

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- Haptik in Controllern: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp` (Vibratoren von Eingabegeräten): <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `CONFIG_NINTENDO_FF=y` in `gki_defconfig`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- Berechtigung `ACCESS_HID`: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice` (`createL2capChannel`): <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID (Beispiel für Joy-Con-Rumble): <https://developer.chrome.com/docs/capabilities/hid>
- WebHID in Chrome Android: <https://chromestatus.com/feature/5172464636133376>
- WebHID-Einschränkung je nach Verfügbarkeit von `HidManager`: <https://issues.chromium.org/issues/40628009>
- Leitfaden zu HID-Berechtigungen von Chrome unter Android: <https://support.google.com/chrome/answer/12576972>
- HID-Berichte des Joy-Con: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android` (uinput über Shizuku): <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
