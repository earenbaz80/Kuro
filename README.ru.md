# Kuro

Kuro — эмулятор Nintendo Switch для Android на основе Eden/yuzu с собственным интерфейсом, вдохновлённым Nintendo Switch.

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | **Русский** | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## Возможности

- Собственное главное меню с каруселью игр, индикаторами контроллеров и быстрыми командами.
- Собственные значки и собственный визуальный стиль в главном меню и настройках вместо значков Material.
- Настройки и экраны управления игроками переведены на Jetpack Compose.
- Настройки в стиле Nintendo Switch: оформление, язык, управление, эмуляция, графика, звук и данные.
- Профили устройства для автоматической оптимизации производительности под ваш телефон.
- Управление драйверами GPU, включая поддержку Turnip на GPU Adreno.
- Настройки графики: точность GPU, разрешение, фильтры масштабирования, FSR/SGSR, сглаживание и кэш шейдеров.
- Поддержка контроллеров и Joy-Con, вибрация, гироскоп и оверлей ввода.
- Оверлей производительности, эффекты постобработки, генерация кадров и масштабирование.
- Встроенная галерея для скриншотов, сохранённых Kuro.
- Экспорт диагностики (версия, устройство, GPU, конфигурация и журналы, включая основной журнал `kuro_log.txt`) для сообщения о проблемах.
- Переводы на испанский, немецкий, английский и другие языки.

## Требования

- Android 13 или новее.
- Устройство с архитектурой `arm64-v8a`.
- Собственные файлы `prod.keys` и прошивка Nintendo Switch. Kuro не содержит ключей, прошивки или игр.

## Установка

Скачайте последний APK в разделе [Releases](https://github.com/earenbaz80/Kuro/releases/latest) и установите его на телефон.

## Сборка

Полная инструкция по сборке APK Kuro находится в [`android/BUILD_KURO_APK.ru.md`](android/BUILD_KURO_APK.ru.md).

Быстрый старт:

```bash
android/scripts/build-kuro-apk.sh
```

Если нативные библиотеки уже собраны и изменены только Kotlin, ресурсы или интерфейс:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Этот репозиторий — форк Eden: код Eden и приложение уже включены, поэтому не нужно клонировать Eden и применять патчи. APK сохраняется в `src/android/app/build/outputs/apk/mainline/release/Kuro.apk`. Релиз v1.1.2 использует версию `1.1.2`.

## Структура

- `android/BUILD_KURO_APK.ru.md`: полное руководство по сборке APK.
- `android/scripts/`: скрипты сборки APK, подготовки релиза и диагностических инструментов.
- `android/switchui/`: библиотека Compose с интерфейсом Kuro.
- `android/switchui-demo/`: демонстрация интерфейса с примерами данных.
- `android/hid-probe/`: диагностический инструмент для HID-контроллеров.
- `src/`: код Eden; `src/android/app` — приложение Kuro.
- `README.eden.md`: оригинальный README Eden.
- `web/`: прежний веб-прототип интерфейса.

## Документация

- [Документация Android](android/README.ru.md)
- [Руководство по сборке APK](android/BUILD_KURO_APK.ru.md)
- [HID-проба Kuro](android/hid-probe/README.ru.md)
- [Реальный rumble в Joy-Con из Android](android/docs/RUMBLE_JOYCON_ANDROID.ru.md)
- [Стенд тестирования F0](android/docs/F0_BANCO_DE_PRUEBAS.ru.md)
- [Fixtures F0](tests/fixtures/README.ru.md)

## Авторы и лицензия

Kuro распространяется под лицензией **GPL-3.0**. Сохраняются лицензии и указания авторов Eden/yuzu и open-source проектов, благодаря которым работает эмулятор. Код Eden включён как форк; его лицензия и авторы указаны в `LICENSE.txt`, `LICENSES/` и `README.eden.md`.

Полный текст лицензии см. в [`LICENSE`](LICENSE).
