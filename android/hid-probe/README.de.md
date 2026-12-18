# Kuro HID probe

[Español](README.md) | [English](README.en.md) | **Deutsch** | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Minimale, isolierte Android-Sonde zur Validierung auf Android 17 QPR1 (API 37.1):

- `android.hardware.hid.HidManager`, `HidDevice` und `Report`.
- Dienst `getSystemService("hid")`, Berechtigung `android.permission.ACCESS_HID` und `canEnumerateDevices()`.
- Aufzählung von Joy-Con über `getDevices()` in einem Worker-Thread.
- Öffnen mit `open(Executor, OutcomeReceiver)`.
- Senden von Ausgabeberichten `0x01` (Unterbefehl `0x48 0x01` zum Einschalten der Vibration) und `0x10`
  (nur Rumble, mit neutralen Daten und einem Testimpuls von 1 s).

Sie nutzt keinen Kuro-Code und ändert Kuro nicht; das Gradle-Projekt ist unabhängig.

## Warum Reflection verwendet wird

Das lokale SDK (`compileSdk = 36`) enthält `android.hardware.hid.*` noch nicht. Die Sonde kompiliert gegen
SDK 36 und ruft die Klassen der API 37.1 per Reflection auf. Auf dem Gerät muss die echte Implementierung von
Android 17 QPR1 und der HID-Dienst vorhanden sein; ein hoher `SDK_INT` allein reicht nicht.

## Bauen und installieren

Von der Repository-Wurzel aus, mit JDK 17+ und Android SDK:

```bash
export JAVA_HOME="/ruta/al/jdk"
export ANDROID_HOME="/ruta/al/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

Ausgabe-APK: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## Verwendung auf dem Gerät

1. Öffne **Kuro HID probe**.
2. Tippe auf **Validar HidManager + ACCESS_HID + Joy-Con**. Der Test prüft in einem Schritt:
   - Klassen `HidManager`, `HidDevice` und `Report`.
   - Dienst `getSystemService("hid")`.
   - Deklarierte Berechtigung `ACCESS_HID` und ihr Laufzeitstatus.
   - `canEnumerateDevices()==true`.
   - `getDevices()` in einem Worker-Thread.
   - Mindestens einen Joy-Con `0x057E:0x2006` oder `0x057E:0x2007` über Bluetooth.
   Das Endergebnis wird als `RESULTADO VALIDACIÓN: PASS` oder `FAIL` angezeigt.
   Wenn es wegen der Berechtigung scheitert, mache mit Schritt 3 weiter.
3. Tippe auf **2. Pedir permiso ACCESS_HID**. Wenn das System einen Dialog zeigt, akzeptiere ihn. Wenn kein
   Dialog erscheint oder die Berechtigung verweigert bleibt, hat `ACCESS_HID` den Schutz `internal|appop` und
   kann ADB erfordern:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   Tippe erneut auf **Validar HidManager + ACCESS_HID + Joy-Con** und bestätige
   `RESULTADO VALIDACIÓN: PASS`. Wenn du die Details sehen willst, nutze auch **1. Revisar soporte / permiso**.
   Die genauen appop-Namen können je nach Build variieren; wenn `pm grant` scheitert, prüfe die Fehlerausgabe
   in der Konsole.
4. Tippe mit per Bluetooth gekoppeltem Joy-Con auf **3. Enumerar HID**. Alle HID-Geräte werden aufgelistet, und
   für Nintendo-Geräte `vendor 0x057E` erscheinen Schaltflächen zum Öffnen:
   - Linker Joy-Con: `0x057E:0x2006`
   - Rechter Joy-Con: `0x057E:0x2007`
   - Erwarteter Bluetooth-Transport: `5`.
5. Tippe auf die Schaltfläche **Abrir Joy-Con ...**. Das Log zeigt `open() OK` oder den genauen Fehler.
6. Tippe auf **Probar rumble (0x01 + 0x10, 1 s)**. Die Sonde:
   - Sendet `Report(0x01, ...)` mit `counter`, neutralem 8-Byte-Rumble, Unterbefehl `0x48` und Daten `0x01`.
   - Sendet `Report(0x10, ...)` mit `counter` + Test-Rumble alle 50 ms für 1 s.
   - Sendet am Ende ein neutrales Paket `0x10`, um den Motor zu stoppen.
7. Nutze **Enviar neutral (0x10)**, um manuell zu stoppen, und **Cerrar dispositivo** am Ende.

Das vollständige Log erscheint auf dem Bildschirm und in logcat:

```bash
adb logcat -s KuroHidProbe
```

## Validierung der Berichte

Die Bytes werden in Hexadezimal protokolliert. Die Sonde nutzt die dokumentierte Form der API:

- `Report(int reportId, ByteBuffer data)`: Die Report-ID steht getrennt vom Payload.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

Erwartete Payloads (ohne Report-ID, so wie sie dem Konstruktor von `Report` übergeben werden):

- `0x01` Vibration einschalten (`48` Bytes): `[counter] + [8B rumble] + [48 01] + 37 Nullbytes`.
- `0x10` nur Rumble (`9` Bytes): `[counter] + [8B rumble]`.
- Neutraler Rumble: `00 01 40 40 00 01 40 40`.
- Testimpuls: `80 88 20 62 80 88 20 62` (160 Hz + 80 Hz, Amplitude 0,5 pro Band, für beide Seiten
  dupliziert), abgeleitet aus `rumble.cpp` des aktuellen Kerns.

Wenn der Joy-Con nicht vibriert, aber `sendOutputReport` OK zurückgibt, prüfe in dieser Reihenfolge:

1. Dass `Report` in diesem Build die Report-ID nicht innerhalb des `ByteBuffer` erwartet (mit dem Log
   vergleichen).
2. Dass der Joy-Con wirklich gekoppelt ist und `0x2006`/`0x2007` ist.
3. Dass das Gerät nicht von einem anderen Prozess oder vom System belegt ist.
4. Probiere zuerst einen längeren Impuls oder eine andere Frequenz/Amplitude, indem du `RUMBLE_STRONG` in
   `MainActivity.kt` änderst.

## Umfang und Grenzen

- Es wurde in dieser Umgebung nicht auf echter Android-17-QPR1-Hardware getestet; die Kompilierung ist die
  hier verfügbare Prüfung.
- Es implementiert kein Rumble in Kuro und ändert `android/patches/kuro/` nicht.
- Es behandelt weder Wiederverbindung noch Trennungs-Callbacks noch das Lesen von Eingabeberichten; das Ziel
  ist, die HID-API und das Senden von Rumble zu isolieren.
- `ACCESS_HID` ist eine Berechtigung mit internem Schutz/appop: Der Erteilungsablauf kann zwischen Builds von
  Android 17 QPR1 variieren. Die Sonde zeigt immer den echten Zustand von `canEnumerateDevices()` und die
  Fehler von `getDevices()`/`open()`/`sendOutputReport()`.
