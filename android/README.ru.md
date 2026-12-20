# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | **Русский** | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Нативный проект Android Studio, созданный вместе с веб-прототипом.

## Eden

- `switchui/`: наши экраны Switch на Compose (Home Menu и настройки).
- `switchui-demo/`: минимальное приложение для просмотра этих экранов с примерами данных.
- Изменения, которые раньше применялись как патчи, уже применены в дереве (они остались в `main` до тега `v1.1.2`).
- `scripts/`: `build-kuro-apk.sh` собирает полный APK Kuro из корня репозитория (Eden и Kuro), `build-kuro-apk-fast.sh` повторно использует уже собранные нативные библиотеки, а `release-kuro.sh` готовит версию, APK и `SHA256SUMS` (с `--upload` публикует на GitHub).
- `BUILD_KURO_APK.md`: полные шаги для сборки APK Kuro с нуля (на испанском).

## Сборка демо интерфейса (`switchui-demo`)

`settings.gradle.kts` этой папки включает только `:app`. У демо своя сборка в `demo-build/`, которая
включает `switchui` и `switchui-demo` без Eden.

Команда из корня репозитория:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

Без `GRADLE_USER_HOME` тоже работает; просто укажите диск со свободным местом.

Скрипт использует wrapper из `android/` и эти фиксированные данные:

- Kotlin 1.9.24 и Compose 1.5.14 в `demo-build/build.gradle.kts`. Это версии, которые
  совместимы с `kotlinCompilerExtensionVersion = "1.5.14"` модулей.
- Android Gradle Plugin 8.7.2 и Gradle 8.9.
- JDK: `JAVA_HOME`, иначе `vendor/jdk21/jdk-*`, иначе `java` из PATH.
- SDK: `ANDROID_HOME`, иначе обычный путь для каждой системы.

Результат: `android/demo-build/build/outputs/apk/Kuro-debug.apk`
(пакет `com.switchos.switchui.demo`, метка "Kuro UI demo").

Gradle называет APK по модулю (`switchui-demo`). Задача `kuroApk` копирует его как `Kuro-debug.apk`;
она находится в `demo-build/build.gradle.kts`.

То же вручную, без скрипта:

```bash
cd android
./gradlew -p demo-build kuroApk
```

Если однажды демо будет собираться из Eden (в настройках Eden уже включены оба модуля), Eden
передаст ему свой Kotlin 1.9.20. Не меняйте версию модулей на 2.0: это сломает сборку Eden.

## Структура
- `app/src/main/cpp/`: ядро C++17 (`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp`: интерфейс `IEmulatorCore`. Все ядра его реализуют, а UI общается только с ним.
- `app/src/main/cpp/core_registry.cpp`: таблица ядер. Это точка входа будущего ядра Switch.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: тот же интерфейс в Kotlin, мост `Chip8Core` и реестр `EmulatorCores`. Список ядер больше не написан на Kotlin: он берётся из `availableCores()` через JNI.
- `app/src/main/java/com/switchos/emulator/`: интерфейс Switch на Jetpack Compose (`MainActivity.kt`, `SwitchScreens.kt`, `SwitchTheme.kt`), мост JNI (`NativeBridge.kt`), PCM-звук (`SwitchAudio.kt`) и реальное чтение контроллеров/гироскопа/батареи (`ControllerSensorManager.kt`).

## Как собрать в Android Studio
1. Скачайте или скопируйте папку `android/` целиком.
2. Откройте папку `android/` в **Android Studio** (Ladybug / Meerkat или новее).
3. В **SDK Manager -> SDK Tools** убедитесь, что установлены **NDK (Side by side)** и **CMake 3.22.1**.
4. Дождитесь синхронизации Gradle и нажмите **Run** или **Build > Build APK(s)**.
