# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

**Español** | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Proyecto nativo de Android Studio generado junto al prototipo web.

## Kuro

- `switchui/`: nuestras pantallas Switch en Compose (Home Menu y Ajustes).
- `switchui-demo/`: app mínima para ver esas pantallas con datos de ejemplo.
- `patches/kuro/`: parches de build que necesita el emulador (Boost y `CPMUtil.cmake`).
- `scripts/`: `patch-kuro.sh` aplica los parches, `update-kuro-patch.sh` regenera `0009-kuro-app.patch`, `build-kuro-apk.sh` arma el APK de Kuro completo, `build-kuro-apk-fast.sh` reutiliza las librerías nativas ya compiladas y `release-kuro.sh` prepara versión, parche, APK y `SHA256SUMS` (con `--upload` publica en GitHub).
- `.github/workflows/android-ci.yml`: instala los paquetes con `sdkmanager`, ejecuta los tests de `switchui` y de la app (con las fuentes Java de SDL), y arma el APK solo en tags `v*` o a mano. Verificado en el run manual `50479634072` de `main` (`d5f035e`): pasaron los tres jobs, incluido `build-apk`, que subió el artefacto `kuro-apk`; en el run de push `50479626561`, los tests pasan y `build-apk` se omite. Ver también `BUILD_KURO_APK.md` para los arreglos de `glslang` y de `patch-kuro.sh` con `bash`.
- `BUILD_KURO_APK.md`: pasos completos para compilar el APK de Kuro desde cero.

## Compilar el demo de la UI (`switchui-demo`)

`settings.gradle.kts` de esta carpeta solo incluye `:app`. El demo tiene su propio
build en `demo-build/`, que incluye `switchui` y `switchui-demo` sin la app principal.

Comando, desde la raíz del repositorio:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

Sin `GRADLE_USER_HOME` también anda; solo apuntalo a un disco con espacio.

El script usa el wrapper de `android/` y estos datos fijos:

- Kotlin 1.9.24 y Compose 1.5.14, en `demo-build/build.gradle.kts`. Son las versiones
  que combinan con el `kotlinCompilerExtensionVersion = "1.5.14"` de los módulos.
- Android Gradle Plugin 8.7.2 y Gradle 8.9.
- JDK: `JAVA_HOME`, si no `vendor/jdk21/jdk-*`, si no el `java` del PATH.
- SDK: `ANDROID_HOME`, si no la ruta normal de cada sistema.

Salida: `android/demo-build/build/outputs/apk/Kuro-debug.apk`
(paquete `com.switchos.switchui.demo`, etiqueta "Kuro UI demo").

Gradle nombra el APK como el módulo (`switchui-demo`). Una tarea `kuroApk` lo
copia como `Kuro-debug.apk`; está en `demo-build/build.gradle.kts`.

Lo mismo a mano, sin el script:

```bash
cd android
./gradlew -p demo-build kuroApk
```

Si algún día el demo se compila desde Eden (settings de Eden ya incluye los dos
módulos), Eden le pasa su Kotlin 1.9.20. No cambies la versión de los módulos a 2.0:
rompe el build de Eden.

## Estructura
- `app/src/main/cpp/`: Núcleo C++17 (`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp`: interfaz `IEmulatorCore`. Todo núcleo la implementa y la UI solo habla con ella.
- `app/src/main/cpp/core_registry.cpp`: tabla de núcleos. Es el punto de entrada del futuro núcleo de Switch.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: la misma interfaz en Kotlin, el puente de `Chip8Core` y el registro `EmulatorCores`. La lista de núcleos ya no está escrita en Kotlin: sale de `availableCores()` por JNI.
- `app/src/main/java/com/switchos/emulator/`: Interfaz Switch en Jetpack Compose (`MainActivity.kt`, `SwitchScreens.kt`, `SwitchTheme.kt`), puente JNI (`NativeBridge.kt`), audio PCM (`SwitchAudio.kt`) y lectura real de mandos/giroscopio/batería (`ControllerSensorManager.kt`).

## Cómo compilar en Android Studio
1. Descarga o copia la carpeta `android/` completa.
2. Abre la carpeta `android/` con **Android Studio** (Ladybug / Meerkat o superior).
3. En **SDK Manager -> SDK Tools**, asegúrate de tener instalados **NDK (Side by side)** y **CMake 3.22.1**.
4. Espera a que Gradle sincronice y pulsa **Run** o **Build > Build APK(s)**.
