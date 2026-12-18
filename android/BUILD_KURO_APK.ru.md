# Сборка APK Kuro с нуля

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | **Русский** | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

Полные шаги для сборки APK Kuro с нашим Home Menu на другой машине. Подходит для Windows,
Linux и macOS. Команды выполняются в bash.

## 1. Требования

| Что | Версия | Примечание |
| --- | --- | --- |
| JDK | 21 | Gradle в Eden отклоняет Java 25 и 26. Завершается, выводя версию в сообщении. |
| Android SDK | `platforms;android-36` | Это `compileSdk` проекта. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | Именно его требует `app/build.gradle.kts`. |
| CMake | `3.31.6` | Его требует `app/build.gradle.kts`. |
| glslangValidator | любая свежая версия | См. шаг 4. |
| Диск | около 20 ГБ | Клон, зависимости и нативная сборка занимают много места. |

Установка пакетов SDK. `sdkmanager` находится в `cmdline-tools/latest/bin` SDK:

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # однажды; примите все
```

JDK 21 с Temurin. Скачайте zip для вашей системы с Adoptium и распакуйте в `vendor/jdk21`:

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

Получится в `vendor/jdk21/jdk-21.../`. `.gitignore` уже исключает её.

## 2. Клонирование Eden на закреплённом коммите

Патчи сделаны для коммита `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` Eden. Клонируйте
так:

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

Папка `vendor/` находится в `.gitignore` проекта: это другой репозиторий, и он не смешивается с
нашим.

## 3. Применение патчей

```bash
android/scripts/patch-kuro.sh
```

Скрипт применяет все патчи из `android/patches/kuro/` по порядку и пропускает уже применённые:

- `0001`–`0002`: исправления сборки (Boost и `CPMUtil.cmake`) и обработчик диагностики.
- `0003`–`0008`: быстрая загрузка, профиль по умолчанию, нативный слой, производительность
  мультимедиа и оптимизация Debug-сборки.
- `0009-kuro-app.patch`: все изменения приложения Kuro поверх Eden (`Home Menu`, настройки
  Compose, профили устройства, галерея, onboarding, контроллеры, оверлеи, переводы и
  производительность).

Если патч не применяется, скрипт останавливается, не оставляя checkout наполовину изменённым.
Это происходит, когда Eden не на закреплённом коммите: нужно обновить патчи под новый Eden.

## 4. Установка glslang

CMake компилирует шейдеры Vulkan с помощью `glslangValidator` и ищет его в `PATH`. Есть два пути:

**A. Vulkan SDK.** Установите его с LunarG. Он содержит `glslangValidator` и добавляет его в
`PATH`.

**B. Только бинарники.** Скачайте релиз 16.7.0 от Khronos и распакуйте в `tools/glslang` от
корня проекта. Скрипт сборки ищет там, если его нет в `PATH`.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

В релизе программа называется `glslang` (или `glslang.exe`). Eden вызывает её `glslangValidator`,
поэтому нужна копия. В Linux или macOS скачайте `...-linux-x86_64-release.zip` или
`...-macos-universal-release.zip` и сделайте ту же копию без `.exe`.

## 5. Обязательная опция CMake

Пакет слоёв валидации Vulkan скачивается неправильно, и CMake падает при копировании. Это
обходится опцией, которая передаётся аргументом Gradle:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

Передаётся так: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

Слои — только помощь при отладке. Их отключение не меняет эмулятор.

## 6. Сборка

Всё вместе:

```bash
android/scripts/build-kuro-apk.sh
```

Скрипт скачивает закреплённый коммит Eden, если его нет, применяет патчи, записывает
`local.properties` с путём к SDK, находит glslang, JDK 21 и SDK и собирает. Принимает `EDEN_DIR`,
`GLSLANG_DIR`, `JAVA_HOME` и `ANDROID_HOME`, если пути нестандартные.

Вручную это выглядит так:

```bash
cd vendor/eden/src/android          # четыре уровня ниже корня
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

В Windows, если `ANDROID_HOME` указан как путь Git Bash (`/c/...`), передайте его через
`cygpath -m` при записи `local.properties`. Gradle не понимает такую форму.

Используйте `assembleMainlineRelease`, а не `assembleRelease`. `assembleRelease` собирает четыре
варианта Eden, и один из них — `chromeOS`, который для x86_64. Этот вариант падает при линковке
библиотеки `core` и обрывает всю сборку.

Патч `0008-debug-native-optimization.patch` заставляет Debug-сборку компилировать C++ с `-O2`;
Release-сборка уже использует оптимизации. Публикуемый APK — Release, и первая сборка занимает
около 20 минут.

Компилируется около 3000 файлов C++. В первый раз это занимает от 40 до 90 минут в зависимости
от машины.

APK находится в:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Быстрая сборка с повторным использованием нативных библиотек

Если вы уже собирали C++ хотя бы раз и изменили только Kotlin, Compose или ресурсы, можно
использовать:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Этот скрипт не перекомпилирует C++. Он копирует библиотеки из
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` в APK и
проверяет, что `libyuzu-android.so` включена, прежде чем завершить. Если этой папки нет, он
останавливается и просит запустить `build-kuro-apk.sh`.

Не используйте `-x buildCMakeRelease` вручную с `assembleMainlineRelease`: Gradle оставляет APK без
`libyuzu-android.so`, который падает при запуске. Если вы это сделали, потом нужно скопировать
библиотеки, запустить `stripMainlineReleaseDebugSymbols` и `packageMainlineRelease`; быстрый скрипт
уже делает всё это и проверяет результат.

Рядом остаётся копия с именем приложения, `Kuro.apk`. Это тот же файл: Gradle называет его по
модулю, а скрипт копирует в конце. При ручной сборке копия не появляется; сделайте её сами
командой `cp app-mainline-release.apk Kuro.apk`.

Пути двух файлов от корня проекта:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. Установка

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` берётся из `platform-tools` SDK. Если его нет в `PATH`, используйте полный путь.

APK только для `arm64-v8a` и требует Android 13 или новее (`minSdk 33` у варианта `mainline`). Он
не содержит прошивку или ключи. Release-APK использует `versionName` `1.0.0`, не отладочный
(не debuggable) и подписывается `debug.keystore`, если не задан `ANDROID_KEYSTORE_FILE`.

**Время загрузки Police Stories.** С исправлением загрузки из патча `0003-upload-subblock.patch`
при открытии игры появляются логотипы и меню заголовка примерно за 20 секунд после нажатия Start
при ~60 FPS (измерено на телефоне с Adreno 840). Раньше это занимало от 1,5 до 2 минут. Во время
загрузки экран может несколько секунд быть чёрным: подождите, не закрывая приложение и не трогая
экран.

**Периодический сбой звука (0x1a80a).** Иногда игра сама аварийно завершается примерно через
~95 с, до появления заголовка, с ошибкой `0x1a80a` (`InvalidCmifOutHeader`: модуль 10, описание
212). Возвращается на главный экран Eden. Чтобы снять трассу, когда это происходит, установите
диагностический APK и прочитайте два файла:

```bash
adb logcat -c
# открыть игру и дождаться сбоя
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

Трасса аварии (`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!` и адреса
`nnSdk`) также остаётся в `files/log/eden_log.txt` внутри
`/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/`.

## 8. Если что-то не работает

- **Ошибка компилятора Compose в `:switchui`**: `app/build.gradle.kts` фиксирует
  `kotlinCompilerExtensionVersion = "1.5.14"`. Не меняйте только его: версия компилятора Compose
  должна совпадать с версией Kotlin.
- **`Cannot specify compile options for target "boost_..."`**: патч шага 3 не применён.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: не хватает
  опции шага 5.
- **`Required program glslangValidator not found`**: его нет в `PATH` или `tools/glslang/bin`,
  либо файл не так называется.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: измените `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`**: вы собираете вариант `chromeOS`.
  Используйте `assembleMainlineRelease`.
- **Пакет остаётся пустым в `vendor/eden/.cache/cpm/`**: удалите эту папку пакета и соберите
  снова, чтобы он скачался заново.

## 9. Диагностический APK (трасса нативных сбоев без root)

Нужен, чтобы увидеть, где Eden завершается при нативном сбое (например, при выходе из игры), на
телефоне без root. Это тот же APK с дополнительным обработчиком сигналов, отключённым в обычной
сборке.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

Обработчик устанавливается при загрузке `libyuzu-android.so` и записывает каждый сбой в logcat с
тегом `KuroCrash` и в `kuro_crash.log` в папке данных приложения:

```bash
adb logcat -c
# открыть игру, выйти и т. д.
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

Чтобы перевести адреса (`libyuzu-android.so+0x...`) в имена функций:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

Патч применяется только с `android/scripts/patch-kuro.sh` (он находится в
`android/patches/kuro/0002-crash-handler.patch`). Кроме обработчика, патч исправляет одну строку в
`arm_nce.cpp`: обработчик ошибок выравнивания Eden теперь сохраняет предыдущее действие `SIGBUS`
(раньше он вызывался с нулевым указателем, и процесс умирал). Это исправление также компилируется
в обычном APK.
