# Rumble real en Joy-Con desde Android sin root en Kuro

**Español** | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

Aplicación: Kuro. Fecha: 16 de diciembre de 2026. Estado: **investigación cerrada para el dispositivo actual**.

## 1. Conclusión

En el teléfono actual (Samsung SM-F971B, Android 17, SDK 37, build
`CP2A.260605.016`) **no es posible hacer vibrar los Joy-Con originales desde Kuro ni
desde una app normal sin root**. El motivo no está en Kuro: está en el kernel de
Samsung, que compila `hid-nintendo` sin soporte de force feedback
(`# CONFIG_NINTENDO_FF is not set`). Android no ve ningún vibrador en esos Joy-Con,
así que la API pública de vibración de mandos no tiene nada que usar.

Las APIs públicas de Bluetooth de Android tampoco permiten abrir el canal HID del
Joy-Con para mandarle los reportes de rumble. Las APIs de fabricante no ofrecen una
alternativa: Samsung no documenta ninguna API de rumble para mandos externos.

Hay una vía oficial nueva que sí podría permitirlo sin root: **`android.hardware.hid`**
(`HidManager` / `HidDevice`, API level 37.1, Android 17 QPR1) con permiso `ACCESS_HID`.
Permite abrir un HID de Bluetooth y enviar reportes de salida, que es justo lo que
necesita el rumble del Joy-Con. Pero esa API es de Android 17 QPR1: al lanzarse quedó
solo en Pixel y los demás fabricantes la reciben con QPR2 (a partir de diciembre de
2026). Esta build de Samsung todavía no la trae, y no se pudo probar en un dispositivo
compatible.

## 2. Qué hace Kuro hoy

Flujo actual:

1. `YuzuInputDevice.kt` crea `YuzuVibrator.getControllerVibrator(device)` a partir de
   `InputDevice.getVibratorManager()` (API 31+).
2. `YuzuVibratorManager.supportsVibration()` devuelve
   `vibratorManager.vibratorIds.isNotEmpty()`.
3. `YuzuPhysicalDevice` elige el vibrador del mando solo si
   `!useSystemVibrator && controllerVibrator.supportsVibration()`. Si el mando no
   expone vibrador, cae siempre al vibrador del teléfono.

En este teléfono los dos Joy-Con devuelven `vibratorIds=[]` y
`hasVibrator=false` (comprobado con una sonda `app_process` sobre
`InputDevice.getVibratorManager()`):

| Dispositivo | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

Resultado: **Kuro vibra el teléfono, no los Joy-Con**, aunque esté desactivada la
opción "Usar vibración del sistema".

## 3. Por qué la API de Android no ve el vibrador

Android obtiene los vibradores de un mando desde las capacidades evdev del dispositivo
de entrada (`FF_RUMBLE` / clase `VIBRATOR`). En `EventHub.cpp`,
`getVibratorIds()` solo devuelve IDs si el dispositivo tiene clase `VIBRATOR`, y
`vibrate()` envía un `FF_RUMBLE` por evdev.

En Linux, `drivers/hid/hid-nintendo.c` solo registra `EV_FF` / `FF_RUMBLE` cuando se
compila `CONFIG_NINTENDO_FF`:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

Config real del kernel de este teléfono (`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`):

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

El driver carga y los Joy-Con funcionan como entrada (botones, sticks, sensores), pero
sin `NINTENDO_FF` no hay motor de force feedback que Android pueda enumerar.

Dato: el kernel común de Android (GKI) agregó `CONFIG_NINTENDO_FF=y` a `gki_defconfig`
en junio de 2026 (commit `d7374923010474091e1c41c1f7b910f97ca0e4c9`). Esta build de
Samsung, de ese mismo mes, no lo tiene habilitado; el kernel es del fabricante y no se
puede cambiar sin root o un kernel propio.

El ajuste `Settings.System.VIBRATE_INPUT_DEVICES` (`vibrate_input_devices`, 0 por
defecto) solo decide si el sistema delega vibraciones generales a vibradores de
dispositivos de entrada. No crea un vibrador donde no lo hay, y una app normal no puede
escribirlo sin `WRITE_SECURE_SETTINGS`.

## 4. Bluetooth HID y acceso raw: qué se puede y qué no

Los Joy-Con originales usan Bluetooth Classic HID: canal de control L2CAP PSM `0x11`,
canal de interrupción PSM `0x13`. El rumble se envía con reportes de salida `0x01`
(rumble + subcomando; por ejemplo el subcomando `0x48 0x01` habilita vibración) y
`0x10` (solo rumble, 8 bytes para izquierdo/derecho).

Desde una app Android normal, sin root:

- **`BluetoothHidDevice`** es el perfil HID *Device* (el teléfono actúa como teclado o
  mando). No sirve para actuar de HID *Host* y mandar reportes a un Joy-Con.
- **`BluetoothDevice.createL2capChannel(int)`** es solo para Bluetooth LE (canales CoC
  LE). El Joy-Con original usa BR/EDR clásico; no hay API pública para abrir los PSM
  `0x11`/`0x13` como host.
- **WebHID** sirve en navegador, no dentro de una app nativa. Además, en Android
  depende del soporte HID del sistema (ver sección 5).
- **`/dev/hidraw0` y `/dev/hidraw1`** existen, pero son `system:system 0600`; el usuario
  `shell` (uid 2000) no pertenece al grupo `system` y SELinux está en enforcing.
- Los Joy-Con aparecen bajo `/sys/devices/virtual/misc/uhid/0005:057E:...`: el stack de
  Bluetooth HID del sistema los registra vía UHID y `hid-nintendo` los consume. Abrir
  `/dev/uhid` solo permite crear dispositivos virtuales nuevos, no abrir uno existente.

### Shizuku / shell / ADB (sin root)

El usuario `shell` sí está en el grupo `uhid` (3011), por lo que puede abrir
`/dev/uinput` y `/dev/uhid`. Eso permite crear un gamepad virtual con `FF_RUMBLE` y
reenviar el rumble a un mando con el que la app hable directamente por su cuenta (por
ejemplo un Joy-Con 2 por BLE GATT, como hace `joycon2android`).

Pero para los Joy-Con originales conectados como HID del sistema no alcanza: no se
puede abrir `hidraw` (es de `system`), no se puede abrir el HID existente por
`/dev/uhid` y tampoco hay acceso público al L2CAP HID del host. Shizuku además requiere
ADB o depuración inalámbrica para arrancar, no es una app normal.

## 5. La vía nueva: `android.hardware.hid` (API 37.1)

Android 17 QPR1 (API level 37.1) agregó el paquete `android.hardware.hid`:

- `HidManager`: enumera HID conectados (`getDevices()`, `canEnumerateDevices()`).
- `HidDevice`: `open()`, `sendOutputReport()`, `sendFeatureReport()`,
  `getReportDescriptor()`; incluye `TRANSPORT_BLUETOOTH` y `TRANSPORT_USB`.
- Permiso `android.permission.ACCESS_HID`, con protección `internal|appop`: se concede
  por dispositivo mediante un selector/diálogo del sistema, no como permiso normal de
  instalación. El acceso en segundo plano está restringido.

Con `sendOutputReport()` una app podría mandar al Joy-Con el reporte `0x01` de
habilitar vibración y el `0x10` de rumble, sin root. Es la única vía oficial y
razonable que se encontró.

Límites a la fecha de este documento:

- La API es de **API 37.1 (Android 17 QPR1)** y al salir estuvo solo en Pixel; el
  código se publica en AOSP con QPR2 y los demás fabricantes la reciben desde
  diciembre de 2026, si su build la incluye.
- Este Samsung SM-F971B es SDK 37 / build de junio de 2026. Tiene una clase
  `HidManager` parcial (solo `canEnumerateDevices()`), pero le faltan `HidDevice`,
  `Report`, `Context.HID_SERVICE` y el servicio HID del sistema. No se puede usar.
- Chrome 159 está instalado y declara `ACCESS_HID`, pero el soporte WebHID de Chrome en
  Android se apoya en el `HidManager` del sistema; sin servicio HID el selector queda
  vacío. WebHID además solo aplica a páginas web (Android WebView no lo soporta).
- No se pudo probar `HidManager` con Joy-Con reales por no haber un dispositivo con API
  37.1 a mano. Queda como vía a validar en Pixel con Android 17 QPR1 (o un OEM con
  QPR2) antes de integrarla en Kuro.

## 6. APIs de fabricante

No se encontró una API pública de Samsung para hacer vibrar mandos Bluetooth externos.
Game Booster / Game Launcher no documentan esa función. La Android Game Controller
Library (Paddleboat) y el resto de las APIs de haptics de Android usan el mismo
`InputDevice.getVibratorManager()`, así que heredan la misma limitación del kernel. El
SDK de gamepads de Samsung que aparece en búsquedas es para TV (Tizen), no para
teléfonos Galaxy.

## 7. Alternativas prácticas

1. **Usar el vibrador del teléfono** (lo que ya hace Kuro por la caída automática a
   vibrador del sistema).
2. **Usar un mando cuyo driver de Android exponga `FF_RUMBLE`** (muchos mandos USB o
   Bluetooth tipo DualSense/Xbox, según modelo y driver). Con ese mando,
   `InputDevice.getVibratorManager()` sí devuelve IDs y Kuro vibra el mando; no es
   rumble de Joy-Con.
3. **Kernel con `CONFIG_NINTENDO_FF=y` o root**: permitiría que Android vea los motores
   de los Joy-Con y que Kuro funcione sin cambios. Queda fuera del requisito "sin root".
4. **Esperar Android 17 QPR1/QPR2 con `HidManager`**: si el dispositivo final tiene la
   API completa, se podría agregar a Kuro un camino opcional con `ACCESS_HID` y
   `HidDevice.sendOutputReport()`. Antes conviene validarlo con una prueba mínima en un
   dispositivo compatible.

## 8. Cómo volver a comprobarlo

En cualquier teléfono con Joy-Con conectados:

```bash
# 1. Soporte de rumble en el kernel
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Vibradores que ve Android (debe mostrar vibratorIds no vacío para el Joy-Con)
#    Usar una app/sonda que llame a:
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. API HID nueva y servicio del sistema
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

En el teléfono actual el paso 1 da `# CONFIG_NINTENDO_FF is not set`, el paso 2 da
`vibratorIds=[]` y el paso 3 no muestra ningún servicio HID.

## Referencias

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- Haptics en mandos: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp` (vibradores de dispositivos de entrada): <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `CONFIG_NINTENDO_FF=y` en `gki_defconfig`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- Permiso `ACCESS_HID`: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice` (`createL2capChannel`): <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID (ejemplo de rumble Joy-Con): <https://developer.chrome.com/docs/capabilities/hid>
- WebHID en Chrome Android: <https://chromestatus.com/feature/5172464636133376>
- Restricción de WebHID según disponibilidad de `HidManager`: <https://issues.chromium.org/issues/40628009>
- Guía de permisos HID de Chrome en Android: <https://support.google.com/chrome/answer/12576972>
- Reportes HID del Joy-Con: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android` (uinput vía Shizuku): <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
