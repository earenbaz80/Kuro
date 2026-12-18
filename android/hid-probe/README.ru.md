# Kuro HID probe

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | **Русский** | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Минимальный изолированный Android-зонд для проверки в Android 17 QPR1 (API 37.1):

- `android.hardware.hid.HidManager`, `HidDevice` и `Report`.
- Сервис `getSystemService("hid")`, разрешение `android.permission.ACCESS_HID` и `canEnumerateDevices()`.
- Перечисление Joy-Con через `getDevices()` в рабочем потоке.
- Открытие через `open(Executor, OutcomeReceiver)`.
- Отправка выходных отчётов `0x01` (подкоманда `0x48 0x01` для включения вибрации) и `0x10`
  (только rumble, с нейтральными данными и тестовым импульсом на 1 с).

Не использует код Kuro и не изменяет Kuro; проект Gradle независимый.

## Почему используется рефлексия

Локальный SDK (`compileSdk = 36`) пока не содержит `android.hardware.hid.*`. Зонд компилируется
против SDK 36 и вызывает классы API 37.1 через рефлексию. На устройстве должна быть реальная
реализация Android 17 QPR1 и сервис HID; высокого `SDK_INT` самого по себе недостаточно.

## Сборка и установка

Из корня репозитория с JDK 17+ и Android SDK:

```bash
export JAVA_HOME="/ruta/al/jdk"
export ANDROID_HOME="/ruta/al/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

Выходной APK: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## Использование на устройстве

1. Откройте **Kuro HID probe**.
2. Нажмите **Validar HidManager + ACCESS_HID + Joy-Con**. Проверка за один шаг проверяет:
   - Классы `HidManager`, `HidDevice` и `Report`.
   - Сервис `getSystemService("hid")`.
   - Объявленное разрешение `ACCESS_HID` и его состояние во время выполнения.
   - `canEnumerateDevices()==true`.
   - `getDevices()` в рабочем потоке.
   - Хотя бы один Joy-Con `0x057E:0x2006` или `0x057E:0x2007` по Bluetooth.
   Итоговый результат показывается как `RESULTADO VALIDACIÓN: PASS` или `FAIL`.
   Если проверка не прошла из-за разрешения, перейдите к шагу 3.
3. Нажмите **2. Pedir permiso ACCESS_HID**. Если система показывает диалог, примите его. Если диалога
   нет или разрешение остаётся отклонённым, `ACCESS_HID` имеет защиту `internal|appop` и может
   требовать ADB:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   Снова нажмите **Validar HidManager + ACCESS_HID + Joy-Con** и подтвердите
   `RESULTADO VALIDACIÓN: PASS`. Если нужны детали, используйте также
   **1. Revisar soporte / permiso**. Точные имена appop могут отличаться в зависимости от сборки; если
   `pm grant` падает, проверьте текст ошибки в консоли.
4. С подключённым по Bluetooth Joy-Con нажмите **3. Enumerar HID**. Показываются все HID, а для
   устройств Nintendo `vendor 0x057E` появляются кнопки для их открытия:
   - Левый Joy-Con: `0x057E:0x2006`
   - Правый Joy-Con: `0x057E:0x2007`
   - Ожидаемый транспорт Bluetooth: `5`.
5. Нажмите кнопку **Abrir Joy-Con ...**. В логе будет `open() OK` или точная ошибка.
6. Нажмите **Probar rumble (0x01 + 0x10, 1 s)**. Зонд:
   - Отправляет `Report(0x01, ...)` с `counter`, нейтральным rumble из 8 байт, подкомандой `0x48` и
     данными `0x01`.
   - Отправляет `Report(0x10, ...)` с `counter` + тестовый rumble каждые 50 мс в течение 1 с.
   - В конце отправляет нейтральный пакет `0x10`, чтобы остановить мотор.
7. Используйте **Enviar neutral (0x10)** для ручной остановки и **Cerrar dispositivo** по окончании.

Полный лог появляется на экране и в logcat:

```bash
adb logcat -s KuroHidProbe
```

## Проверка отчётов

Байты записываются в шестнадцатеричном виде. Зонд использует документированную форму API:

- `Report(int reportId, ByteBuffer data)`: report ID передаётся отдельно от payload.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

Ожидаемые payload (без report ID, как они передаются в конструктор `Report`):

- `0x01` включить вибрацию (`48` байт): `[counter] + [8B rumble] + [48 01] + 37 нулевых байт`.
- `0x10` только rumble (`9` байт): `[counter] + [8B rumble]`.
- Нейтральный rumble: `00 01 40 40 00 01 40 40`.
- Тестовый импульс: `80 88 20 62 80 88 20 62` (160 Гц + 80 Гц, амплитуда 0,5 на полосу,
  дублируется для обеих сторон), получен из `rumble.cpp` текущего ядра.

Если Joy-Con не вибрирует, но `sendOutputReport` возвращает OK, проверяйте в этом порядке:

1. Что `Report` в этой сборке не ждёт report ID внутри `ByteBuffer` (сравните с логом).
2. Что Joy-Con действительно сопряжён и это `0x2006`/`0x2007`.
3. Что устройство не занято другим процессом или системой.
4. Сначала попробуйте более длинный импульс или другую частоту/амплитуду, изменив
   `RUMBLE_STRONG` в `MainActivity.kt`.

## Область и ограничения

- Не проверялось на реальном оборудовании Android 17 QPR1 из этого окружения; сборка — это доступная
  здесь проверка.
- Не реализует rumble внутри Kuro и не изменяет `android/patches/kuro/`.
- Не обрабатывает переподключение, callback'и отключения и чтение входных отчётов; цель — изолировать
  API HID и отправку rumble.
- `ACCESS_HID` — разрешение с внутренней защитой/appop: поток выдачи может меняться между сборками
  Android 17 QPR1. Зонд всегда показывает реальное состояние `canEnumerateDevices()` и ошибки
  `getDevices()`/`open()`/`sendOutputReport()`.
