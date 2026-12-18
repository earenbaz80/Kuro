# Kuro HID probe

**Español** | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Sonda Android mínima y aislada para validar en Android 17 QPR1 (API 37.1):

- `android.hardware.hid.HidManager`, `HidDevice` y `Report`.
- Servicio `getSystemService("hid")`, permiso `android.permission.ACCESS_HID` y `canEnumerateDevices()`.
- Enumeración de Joy-Con por `getDevices()` en hilo trabajador.
- Apertura con `open(Executor, OutcomeReceiver)`.
- Envío de reportes de salida `0x01` (subcomando `0x48 0x01` para habilitar vibración) y `0x10`
  (rumble solo, con datos neutrales y un pulso de prueba de 1 s).

No usa código de Kuro ni modifica Kuro; el proyecto Gradle es independiente.

## Por qué usa reflexión

El SDK local (`compileSdk = 36`) todavía no contiene `android.hardware.hid.*`. La sonda compila
contra el SDK 36 e invoca las clases de API 37.1 por reflexión. En el dispositivo debe existir la
implementación real de Android 17 QPR1 y el servicio HID; `SDK_INT` alto por sí solo no alcanza.

## Compilar e instalar

Desde la raíz del repositorio, con JDK 17+ y Android SDK:

```bash
export JAVA_HOME="/ruta/al/jdk"
export ANDROID_HOME="/ruta/al/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

APK de salida: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## Uso en el dispositivo

1. Abrí **Kuro HID probe**.
2. Tocá **Validar HidManager + ACCESS_HID + Joy-Con**. La prueba revisa en un solo paso:
   - Clases `HidManager`, `HidDevice` y `Report`.
   - Servicio `getSystemService("hid")`.
   - Permiso `ACCESS_HID` declarado y su estado en runtime.
   - `canEnumerateDevices()==true`.
   - `getDevices()` en hilo trabajador.
   - Al menos un Joy-Con `0x057E:0x2006` o `0x057E:0x2007` por Bluetooth.
   El resultado final se muestra como `RESULTADO VALIDACIÓN: PASS` o `FAIL`.
   Si falla por permiso, seguí con el paso 3.
3. Tocá **2. Pedir permiso ACCESS_HID**. Si el sistema muestra un diálogo, aceptalo. Si no hay
   diálogo o queda denegado, `ACCESS_HID` tiene protección `internal|appop` y puede requerir ADB:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   Volvé a tocar **Validar HidManager + ACCESS_HID + Joy-Con** y confirmá
   `RESULTADO VALIDACIÓN: PASS`. Si querés ver el detalle, usá también
   **1. Revisar soporte / permiso**. Los nombres exactos de appop pueden variar según el build; si
   `pm grant` falla, revisá la salida de error en la consola.
4. Con el Joy-Con emparejado por Bluetooth, tocá **3. Enumerar HID**. Se listan todos los HID y,
   para dispositivos Nintendo `vendor 0x057E`, aparecen botones para abrirlos:
   - Joy-Con izquierdo: `0x057E:0x2006`
   - Joy-Con derecho: `0x057E:0x2007`
   - Transporte Bluetooth esperado: `5`.
5. Tocá el botón **Abrir Joy-Con ...**. El log muestra `open() OK` o el error exacto.
6. Tocá **Probar rumble (0x01 + 0x10, 1 s)**. La sonda:
   - Envía `Report(0x01, ...)` con `counter`, rumble neutral de 8 bytes, subcomando `0x48` y dato `0x01`.
   - Envía `Report(0x10, ...)` con `counter` + rumble de prueba cada 50 ms durante 1 s.
   - Al terminar envía un paquete neutral `0x10` para detener el motor.
7. Usá **Enviar neutral (0x10)** para detener manualmente y **Cerrar dispositivo** al finalizar.

El log completo aparece en pantalla y en logcat:

```bash
adb logcat -s KuroHidProbe
```

## Validación de reportes

Los bytes se registran en hexadecimal. La sonda usa la forma documentada de la API:

- `Report(int reportId, ByteBuffer data)`: el report ID va separado del payload.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

Payloads esperados (sin el report ID, tal como se pasan al constructor de `Report`):

- `0x01` habilitar vibración (`48` bytes): `[counter] + [8B rumble] + [48 01] + 37 bytes en cero`.
- `0x10` rumble solo (`9` bytes): `[counter] + [8B rumble]`.
- Rumble neutral: `00 01 40 40 00 01 40 40`.
- Pulso de prueba: `80 88 20 62 80 88 20 62` (160 Hz + 80 Hz, amplitud 0,5 por banda,
  duplicado para ambos lados), derivado de `rumble.cpp` del núcleo actual.

Si el Joy-Con no vibra pero `sendOutputReport` devuelve OK, revisar en este orden:

1. Que `Report` no espere el report ID dentro de `ByteBuffer` en esa build (comparar con el log).
2. Que el Joy-Con esté realmente emparejado y sea `0x2006`/`0x2007`.
3. Que el dispositivo no esté reservado por otro proceso o por el sistema.
4. Probar primero un pulso más largo o una frecuencia/amplitud distinta modificando
   `RUMBLE_STRONG` en `MainActivity.kt`.

## Alcance y límites

- No se probó en hardware Android 17 QPR1 real desde este entorno; la compilación es la verificación
  disponible acá.
- No implementa rumble dentro de Kuro ni modifica `android/patches/kuro/`.
- No maneja reconexión, callbacks de desconexión ni lectura de reportes de entrada; el objetivo es
  aislar la API HID y el envío de rumble.
- `ACCESS_HID` es un permiso con protección interna/appop: el flujo de concesión puede cambiar entre
  builds de Android 17 QPR1. La sonda muestra siempre el estado real de `canEnumerateDevices()` y los
  errores de `getDevices()`/`open()`/`sendOutputReport()`.
