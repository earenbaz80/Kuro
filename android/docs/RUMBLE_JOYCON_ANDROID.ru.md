# Реальный rumble в Joy-Con из Android без root в Kuro

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | **Русский** | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

Приложение: Kuro. Дата: 16 декабря 2026. Статус: **исследование закрыто для текущего устройства**.

## 1. Вывод

На текущем телефоне (Samsung SM-F971B, Android 17, SDK 37, сборка
`CP2A.260605.016`) **невозможно заставить оригинальные Joy-Con вибрировать из Kuro или из
обычного приложения без root**. Причина не в Kuro, а в ядре Samsung, которое собирает
`hid-nintendo` без поддержки force feedback
(`# CONFIG_NINTENDO_FF is not set`). Android не видит никакого вибратора в этих Joy-Con,
поэтому публичному API вибрации контроллеров нечего использовать.

Публичные Bluetooth API Android тоже не позволяют открыть HID-канал Joy-Con, чтобы отправить
ему отчёты rumble. API производителя не предлагают альтернативы: Samsung не документирует
никакого API rumble для внешних контроллеров.

Есть новый официальный путь, который мог бы позволить это без root: **`android.hardware.hid`**
(`HidManager` / `HidDevice`, API level 37.1, Android 17 QPR1) с разрешением `ACCESS_HID`.
Он позволяет открыть Bluetooth HID и отправлять выходные отчёты, а это именно то, что нужно
для rumble Joy-Con. Но этот API из Android 17 QPR1: при выходе он был только в Pixel, а
остальные производители получают его с QPR2 (начиная с декабря 2026). В этой сборке Samsung
его ещё нет, и проверить на совместимом устройстве не удалось.

## 2. Что Kuro делает сейчас

Текущий поток:

1. `YuzuInputDevice.kt` создаёт `YuzuVibrator.getControllerVibrator(device)` из
   `InputDevice.getVibratorManager()` (API 31+).
2. `YuzuVibratorManager.supportsVibration()` возвращает
   `vibratorManager.vibratorIds.isNotEmpty()`.
3. `YuzuPhysicalDevice` выбирает вибратор контроллера только если
   `!useSystemVibrator && controllerVibrator.supportsVibration()`. Если контроллер не
   предоставляет вибратор, всегда используется вибратор телефона.

На этом телефоне оба Joy-Con возвращают `vibratorIds=[]` и
`hasVibrator=false` (проверено зондом `app_process` над
`InputDevice.getVibratorManager()`):

| Устройство | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

Результат: **Kuro вибрирует телефон, а не Joy-Con**, даже если отключена
опция "Usar vibración del sistema".

## 3. Почему API Android не видит вибратор

Android получает вибраторы контроллера из evdev-возможностей устройства ввода
(`FF_RUMBLE` / класс `VIBRATOR`). В `EventHub.cpp`,
`getVibratorIds()` возвращает ID только если у устройства есть класс `VIBRATOR`, а
`vibrate()` отправляет `FF_RUMBLE` через evdev.

В Linux `drivers/hid/hid-nintendo.c` регистрирует `EV_FF` / `FF_RUMBLE` только когда
скомпилирован `CONFIG_NINTENDO_FF`:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

Реальная конфигурация ядра этого телефона (`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`):

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

Драйвер загружается, и Joy-Con работают как устройства ввода (кнопки, стики, сенсоры), но
без `NINTENDO_FF` нет движка force feedback, который Android мог бы перечислить.

Данные: общее ядро Android (GKI) добавило `CONFIG_NINTENDO_FF=y` в `gki_defconfig`
в июне 2026 (коммит `d7374923010474091e1c41c1f7b910f97ca0e4c9`). В этой сборке Samsung,
того же месяца, он не включён; ядро от производителя, и его нельзя изменить без root или
своего ядра.

Настройка `Settings.System.VIBRATE_INPUT_DEVICES` (`vibrate_input_devices`, по умолчанию 0)
только решает, делегирует ли система общие вибрации вибраторам устройств ввода. Она не создаёт
вибратор там, где его нет, и обычное приложение не может записать её без `WRITE_SECURE_SETTINGS`.

## 4. Bluetooth HID и прямой доступ: что можно и что нельзя

Оригинальные Joy-Con используют Bluetooth Classic HID: канал управления L2CAP PSM `0x11`,
канал прерываний PSM `0x13`. Rumble отправляется выходными отчётами `0x01`
(rumble + подкоманда; например, подкоманда `0x48 0x01` включает вибрацию) и
`0x10` (только rumble, 8 байт для левой/правой стороны).

Из обычного Android-приложения без root:

- **`BluetoothHidDevice`** — это профиль HID *Device* (телефон работает как клавиатура или
  контроллер). Он не подходит для роли HID *Host* и отправки отчётов Joy-Con.
- **`BluetoothDevice.createL2capChannel(int)`** только для Bluetooth LE (каналы CoC
  LE). Оригинальный Joy-Con использует классический BR/EDR; публичного API для открытия PSM
  `0x11`/`0x13` как host нет.
- **WebHID** работает в браузере, не внутри нативного приложения. Кроме того, в Android
  он зависит от поддержки HID системой (см. раздел 5).
- **`/dev/hidraw0` и `/dev/hidraw1`** существуют, но имеют права `system:system 0600`;
  пользователь `shell` (uid 2000) не принадлежит группе `system`, а SELinux в режиме enforcing.
- Joy-Con появляются в `/sys/devices/virtual/misc/uhid/0005:057E:...`: стек Bluetooth HID
  системы регистрирует их через UHID, а `hid-nintendo` их потребляет. Открытие
  `/dev/uhid` позволяет только создавать новые виртуальные устройства, а не открывать существующее.

### Shizuku / shell / ADB (без root)

Пользователь `shell` входит в группу `uhid` (3011), поэтому может открывать
`/dev/uinput` и `/dev/uhid`. Это позволяет создать виртуальный геймпад с `FF_RUMBLE` и
пересылать rumble контроллеру, с которым приложение общается напрямую (например, Joy-Con 2
по BLE GATT, как делает `joycon2android`).

Но для оригинальных Joy-Con, подключённых как HID системы, этого недостаточно: нельзя открыть
`hidraw` (он принадлежит `system`), нельзя открыть существующий HID через
`/dev/uhid` и нет публичного доступа к L2CAP HID хоста. Shizuku к тому же требует
ADB или беспроводной отладки для запуска, это не обычное приложение.

## 5. Новый путь: `android.hardware.hid` (API 37.1)

Android 17 QPR1 (API level 37.1) добавил пакет `android.hardware.hid`:

- `HidManager`: перечисляет подключённые HID (`getDevices()`, `canEnumerateDevices()`).
- `HidDevice`: `open()`, `sendOutputReport()`, `sendFeatureReport()`,
  `getReportDescriptor()`; включает `TRANSPORT_BLUETOOTH` и `TRANSPORT_USB`.
- Разрешение `android.permission.ACCESS_HID` с защитой `internal|appop`: выдаётся
  для устройства через системный селектор/диалог, а не как обычное разрешение установки.
  Доступ в фоне ограничен.

С `sendOutputReport()` приложение могло бы отправить Joy-Con отчёт `0x01` для включения
вибрации и `0x10` для rumble без root. Это единственный найденный официальный и разумный путь.

Ограничения на дату этого документа:

- API относится к **API 37.1 (Android 17 QPR1)** и при выходе был только в Pixel; код
  публикуется в AOSP с QPR2, а остальные производители получают его с декабря 2026, если их
  сборка его включает.
- Этот Samsung SM-F971B — SDK 37 / сборка июня 2026. В нём есть частичный класс
  `HidManager` (только `canEnumerateDevices()`), но нет `HidDevice`,
  `Report`, `Context.HID_SERVICE` и системного сервиса HID. Использовать его нельзя.
- Chrome 159 установлен и объявляет `ACCESS_HID`, но поддержка WebHID в Chrome на Android
  опирается на системный `HidManager`; без сервиса HID селектор остаётся пустым. WebHID к
  тому же применяется только к веб-страницам (Android WebView его не поддерживает).
- Не удалось проверить `HidManager` с реальными Joy-Con, потому что не было под рукой
  устройства с API 37.1. Это остаётся путём для проверки на Pixel с Android 17 QPR1 (или
  OEM с QPR2) перед интеграцией в Kuro.

## 6. API производителей

Публичного API Samsung для вибрации внешних Bluetooth-контроллеров не найдено.
Game Booster / Game Launcher не документируют эту функцию. Android Game Controller
Library (Paddleboat) и остальные API haptics Android используют тот же
`InputDevice.getVibratorManager()`, поэтому наследуют то же ограничение ядра. SDK
геймпадов Samsung, который встречается в поиске, для ТВ (Tizen), а не для телефонов Galaxy.

## 7. Практические альтернативы

1. **Использовать вибратор телефона** (это Kuro уже делает через автоматический возврат к
   системному вибратору).
2. **Использовать контроллер, драйвер Android которого предоставляет `FF_RUMBLE`** (многие
   USB или Bluetooth-контроллеры вроде DualSense/Xbox, в зависимости от модели и драйвера). С
   таким контроллером `InputDevice.getVibratorManager()` действительно возвращает ID, и Kuro
   вибрирует контроллер; это не rumble Joy-Con.
3. **Ядро с `CONFIG_NINTENDO_FF=y` или root**: позволило бы Android видеть моторы Joy-Con и
   Kuro работал бы без изменений. Это выходит за требование "без root".
4. **Ждать Android 17 QPR1/QPR2 с `HidManager`**: если на итоговом устройстве есть полный
   API, в Kuro можно было бы добавить необязательный путь с `ACCESS_HID` и
   `HidDevice.sendOutputReport()`. Сначала лучше проверить его минимальным тестом на
   совместимом устройстве.

## 8. Как проверить снова

На любом телефоне с подключёнными Joy-Con:

```bash
# 1. Поддержка rumble в ядре
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Вибраторы, которые видит Android (должен показать непустой vibratorIds для Joy-Con)
#    Использовать приложение/зонд, который вызывает:
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. Новый HID API и системный сервис
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

На текущем телефоне шаг 1 даёт `# CONFIG_NINTENDO_FF is not set`, шаг 2 даёт
`vibratorIds=[]`, а шаг 3 не показывает ни одного сервиса HID.

## Ссылки

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- Haptics в контроллерах: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp` (вибраторы устройств ввода): <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `CONFIG_NINTENDO_FF=y` в `gki_defconfig`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- Разрешение `ACCESS_HID`: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice` (`createL2capChannel`): <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID (пример rumble Joy-Con): <https://developer.chrome.com/docs/capabilities/hid>
- WebHID в Chrome Android: <https://chromestatus.com/feature/5172464636133376>
- Ограничение WebHID по доступности `HidManager`: <https://issues.chromium.org/issues/40628009>
- Гайд по разрешениям HID Chrome на Android: <https://support.google.com/chrome/answer/12576972>
- HID-отчёты Joy-Con: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android` (uinput через Shizuku): <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
