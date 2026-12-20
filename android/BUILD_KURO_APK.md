# Compilar el APK de Kuro desde cero

**Español** | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

Pasos completos para armar el APK de Kuro con nuestra Home Menu en otra máquina. Sirve para Windows,
Linux y macOS. Los comandos van en bash.

## 1. Requisitos

| Cosa | Versión | Nota |
| --- | --- | --- |
| JDK | 21 | El Gradle de Eden rechaza Java 25 y 26. Corta con la versión como mensaje. |
| Android SDK | `platforms;android-36` | Es el `compileSdk` del proyecto. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | Es el que pide `app/build.gradle.kts`. |
| CMake | `3.31.6` | Lo pide `app/build.gradle.kts`. |
| glslangValidator | cualquiera reciente | Ver el paso 3. |
| Disco | unos 20 GB | El repositorio, las dependencias y el build nativo pesan. |

Instalación de los paquetes del SDK. `sdkmanager` está en `cmdline-tools/latest/bin` del SDK:

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # una sola vez; aceptá todas
```

JDK 21 con Temurin. Bajá el zip de tu sistema desde Adoptium y descomprimilo en `vendor/jdk21`:

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

Queda en `vendor/jdk21/jdk-21.../`. El `.gitignore` ya lo excluye.

## 2. Obtener el código

```bash
git clone https://github.com/earenbaz80/Kuro.git
cd Kuro
```

Kuro es un fork de Eden: este repositorio ya trae el código de Eden (`src/`, `externals/`,
`CMakeLists.txt`) con los cambios de Kuro aplicados en el árbol. La app está en `src/android/app` y
lo propio de Kuro en `android/` (scripts, esta guía, `switchui`, la sonda HID y el prototipo de app)
y `web/` (prototipo web). No hay que clonar Eden aparte ni aplicar parches.

La base de Eden es el commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`. Los cambios que antes
se aplicaban como parches (`0001`–`0009`: arreglos de build, manejador de fallos, carga rápida,
perfil por defecto, capa nativa, rendimiento multimedia, optimización del build Debug y la app Kuro
completa) ya están aplicados en el árbol. La historia de `main` solo tiene commits de Kuro; los
commits de Eden no están en esta rama. El README original de Eden está en `README.eden.md`.

Para ver qué cambió Kuro sobre Eden, traé el commit base de Eden y comparalo:

```bash
git remote add eden https://git.eden-emu.dev/eden-emu/eden.git   # si no existe
git fetch eden bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git diff bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6..HEAD
```

## 3. Instalar glslang

CMake compila los shaders de Vulkan con `glslangValidator`, y lo busca en el `PATH`. Hay dos caminos:

**A. Vulkan SDK.** Instalalo desde LunarG. Trae `glslangValidator` y lo deja en el `PATH`.

**B. Solo los binarios.** Bajá la release 16.7.0 de Khronos y descomprimila en `tools/glslang`, desde la
raíz del proyecto. El script de build busca ahí si no está en el `PATH`.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

La release trae el programa como `glslang` (o `glslang.exe`). Eden lo llama `glslangValidator`, por eso
la copia. En Linux o macOS bajá `...-linux-x86_64-release.zip` o `...-macos-universal-release.zip` y
hacé la misma copia sin el `.exe`.

## 4. Opción de CMake obligatoria

El paquete de capas de validación de Vulkan no se descarga bien y CMake corta al copiarlo. Se saltea
con esta opción, que va como argumento de Gradle:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

Se pasa así: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

Las capas son solo una ayuda para depurar. Apagarlas no cambia el emulador.

## 5. Compilar

Todo junto:

```bash
android/scripts/build-kuro-apk.sh
```

El script escribe `local.properties` con la ruta del SDK, busca glslang, el JDK 21 y el SDK, y
compila desde la raíz del repositorio. Acepta `EDEN_DIR` (otro árbol de Eden con los cambios de Kuro),
`GLSLANG_DIR`, `JAVA_HOME` y `ANDROID_HOME` si las rutas no son las habituales.

A mano es así:

```bash
cd src/android
export PATH="$(pwd)/../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

En Windows, si `ANDROID_HOME` está como ruta de Git Bash (`/c/...`), pasala con `cygpath -m` al
escribir `local.properties`. Gradle no entiende esa forma.

Usá `assembleMainlineRelease` y no `assembleRelease`. `assembleRelease` arma los cuatro sabores de
Eden, y uno es `chromeOS`, que es x86_64. Ese sabor falla al enlazar la librería `core` y corta todo
el build.

El árbol compila el build Debug con `-O2` (está en `src/android/app/build.gradle.kts`); el build
Release ya usa optimizaciones. El APK publicado es Release y la primera compilación tarda unos 20
minutos.

Compila unos 3000 archivos C++. La primera vez tarda entre 40 y 90 minutos según la máquina.

El APK queda en:

```
src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Build rápido reutilizando las librerías nativas

Si ya compilaste C++ al menos una vez y solo cambiaste Kotlin, Compose o recursos, podés usar:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Este script no recompila C++. Copia las librerías de
`src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` al APK y
verifica que `libyuzu-android.so` esté incluida antes de terminar. Si esa carpeta no existe, corta y
pide correr `build-kuro-apk.sh`.

No uses `-x buildCMakeRelease` a mano con `assembleMainlineRelease`: Gradle deja un APK sin
`libyuzu-android.so` que crashea al abrir. Si lo hacés, recién después hay que copiar las
librerías, correr `stripMainlineReleaseDebugSymbols` y `packageMainlineRelease`; el script rápido ya
hace todo eso y valida el resultado.

Al lado queda una copia con el nombre de la app, `Kuro.apk`. Es el mismo archivo: Gradle lo
nombra por el módulo y el script lo copia al final. Si compilás a mano, la copia no sale;
hacela vos con `cp app-mainline-release.apk Kuro.apk`.

Rutas de los dos archivos, desde la raíz del proyecto:

```
src/android/app/build/outputs/apk/mainline/release/Kuro.apk
src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 6. Instalar

```bash
adb install -r src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` es el de `platform-tools` del SDK. Si no está en el `PATH`, usá su ruta completa.

El APK es solo `arm64-v8a` y pide Android 13 o más (`minSdk 33` del flavor `mainline`). No incluye
firmware ni claves. El APK Release usa `versionName` `1.1.2`, no es depurable y se firma con
`debug.keystore` si no definís `ANDROID_KEYSTORE_FILE`.

**Interfaz.** El Home Menu y los Ajustes usan iconos e identidad visual propios en lugar de los
iconos de Material. Los Ajustes y las pantallas de controles de jugador están migrados a Jetpack
Compose.

**Tiempo de carga de Police Stories.** Con el arreglo de subidas de bloques que ya trae el árbol,
al abrir el juego aparecen los logos y el menú de título a unos 60 FPS en unos 20 segundos desde que
tocás Start (medido en un teléfono con Adreno 840). Antes tardaba entre 1,5 y 2 minutos. Durante la
carga la pantalla puede quedar negra unos segundos: esperá sin cerrar la app ni tocar la pantalla.

**Fallo intermitente de audio (0x1a80a).** A veces el juego aborta solo a los ~95 s, antes de que
aparezca el título, con el error `0x1a80a` (`InvalidCmifOutHeader`: módulo 10, descripción 212). Vuelve
a la pantalla de inicio de Eden. Para capturar la traza cuando pasa, instalá el APK de diagnóstico y
leé estos dos archivos:

```bash
adb logcat -c
# abrir el juego y esperar el fallo
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

La traza del abort (`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!` y las direcciones
de `nnSdk`) queda también en `files/log/kuro_log.txt`, dentro de
`/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/`. `kuro_log.txt` es el nombre actual
del log; `eden_log.txt` se sigue leyendo como nombre legado.

**Diagnóstico y log.** El log principal de Kuro es `kuro_log.txt`, en `files/log/` dentro de la
carpeta de datos de la app. La opción de exportar diagnóstico de los Ajustes arma un ZIP con
`info/diagnostics.txt` (versión, dispositivo y GPU), `config/config.ini` y los registros:
`kuro_log.txt` y su versión anterior `kuro_log.txt.old.txt`, el legado `eden_log.txt` (y su
`.old.txt`) y `kuro_crash.log`. No incluye claves, firmware, juegos ni guardados.

## 7. Si algo falla

- **Error del compilador de Compose en `:switchui`**: `app/build.gradle.kts` fija
  `kotlinCompilerExtensionVersion = "1.5.14"`. No lo cambies solo: el compilador de Compose tiene que
  coincidir con la versión de Kotlin.
- **`Cannot specify compile options for target "boost_..."`**: falta el bloqueo `if (TARGET ...)` en
  `CMakeLists.txt`. El árbol del repositorio ya lo trae.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: falta la opción
  del paso 4.
- **`Required program glslangValidator not found`**: no está en el `PATH` ni en `tools/glslang/bin`,
  o el archivo no se llama así.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: cambiá `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`**: estás compilando el sabor `chromeOS`.
  Usá `assembleMainlineRelease`.
- **Un paquete queda vacío en `.cache/cpm/`** (en la raíz del repositorio): borrá esa carpeta del
  paquete y volvé a compilar para que se descargue otra vez.

## 8. APK de diagnóstico (traza de fallos nativos sin root)

Sirve para ver dónde muere Eden en un fallo nativo (por ejemplo, al salir de un juego) en un teléfono
sin root. Es el mismo APK con un manejador de señales extra, apagado en el build normal.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

El manejador se instala al cargar `libyuzu-android.so` y escribe cada fallo en logcat con la etiqueta
`KuroCrash` y en `kuro_crash.log`, dentro de la carpeta de datos de la app:

```bash
adb logcat -c
# abrir el juego, salir, etc.
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

Para pasar las direcciones (`libyuzu-android.so+0x...`) a nombres de función:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

El manejador (`src/android/app/src/main/jni/crash_handler.cpp`) y el arreglo de `arm_nce.cpp` ya
están en el árbol: el manejador de fallos de alineación de Eden guarda ahora la acción anterior de
`SIGBUS` (antes la llamaba con un puntero nulo y el proceso moría). Ese arreglo también se compila en
el APK normal.

## 9. Publicar una versión

`android/scripts/release-kuro.sh` hace el trabajo de una release:

```bash
android/scripts/release-kuro.sh 1.1.2
```

1. Fija `versionName` en `src/android/app/build.gradle.kts`. El `versionCode` ya sale del reloj
   (`autoVersion`, segundos/10 desde 2016), así que no hay que tocarlo a mano.
2. Compila el APK. Usa el build rápido si ya existen las librerías nativas; con `FULL_BUILD=1`
   corre el build completo. Con `SKIP_BUILD=1` reutiliza el APK que ya está compilado. Acepta
   `EDEN_DIR` si el árbol no es la raíz del repositorio.
3. Copia `Kuro.apk` y `SHA256SUMS` a `dist/vX.Y.Z/` (ignorada por Git).

Los dos scripts de build también escriben `SHA256SUMS` al lado del APK.

Para publicar además en GitHub (commit del `versionName` si cambió, tag `vX.Y.Z`, push de la rama
actual y del tag, y creación o actualización de la release con `Kuro.apk` y `SHA256SUMS`):

```bash
android/scripts/release-kuro.sh 1.1.2 --upload
```

`--upload` necesita `GITHUB_TOKEN` o una credencial guardada de `git credential` para `github.com`.
Sin `--upload` no se sube nada. Publicá desde `main` cuando la rama esté lista. El cuerpo de la
release lista los commits desde el tag anterior; para usar otro texto, pasá `RELEASE_NOTES=archivo.md`.

### Integración continua

`.github/workflows/android-ci.yml` corre en cada push a `main`, en tags `v*`, en pull requests y al
lanzarlo a mano (`workflow_dispatch`):

- `switchui-tests`: tests unitarios del módulo `switchui` con `demo-build`.
- `kuro-app-tests`: descarga las fuentes Java de SDL3 que necesita la compilación y corre
  `StorageAutoRulesTest` con `:app:testMainlineDebugUnitTest` en `src/android`. El código ya está en
  el repositorio: no clona Eden ni aplica parches.
- `build-apk`: solo en tags `v*` o al lanzarlo a mano; corre `bash android/scripts/build-kuro-apk.sh`
  y sube `Kuro.apk` y `SHA256SUMS` de `src/android/app/build/outputs/apk/mainline/release/` como
  artefacto.

Los jobs instalan los paquetes del SDK de Android directamente con el `sdkmanager` del SDK
preinstalado en el runner (`platform-tools`, `platforms;android-36`, `build-tools;36.0.0`, y en
los jobs que los usan `ndk;30.0.16248370` y `cmake;3.31.6`). No usan
`android-actions/setup-android@v3` porque esa acción intenta instalar el paquete `tools`, que ya no
existe en el repositorio del SDK. En `kuro-app-tests` las fuentes Java de SDL3 se descargan del
artefacto de `crueter-ci/SDL3` (`3.4.14-1788231389-147a8ee32d`) y se copian a
`externals/generated/sdl/java`, igual que hace CMake en el build nativo.

`build-apk` instala `glslang` 16.7.0 para Linux y usa `bin/glslangValidator`: si el zip ya trae ese
binario ejecutable, no lo copia, porque `bin/glslang` y `bin/glslangValidator` son el mismo archivo
y un `cp` sobre sí mismo falla. Los scripts se invocan con `bash`
(`bash android/scripts/build-kuro-apk.sh`), porque en Git figuran sin permiso de ejecución y en Linux
un script ejecutado directo falla con `Permission denied` (en Windows no se nota porque se invoca con
`bash`).

**Nota histórica (verificación previa a la migración al fork, cuando los cambios de Kuro se aplicaban
como parches).** Verificado en GitHub el 2026-12-19 con el run manual
[50479634072](https://github.com/earenbaz80/Kuro/actions/runs/50479634072) sobre `main` en
`d5f035e` (`workflow_dispatch`): `switchui-tests`, `kuro-app-tests` y `build-apk` pasaron. El job
`build-apk` subió el artefacto `kuro-apk` con `Kuro.apk` (31.711.214 bytes, `dev.eden.eden_emulator`
1.1.0, minSdk 33, `arm64-v8a`) y `SHA256SUMS`; el SHA-256 del APK coincide con el archivo de
sumas. El run de push del mismo commit (`50479626561`) pasó los dos jobs de tests y omitió
`build-apk`, como corresponde en push. En el run manual anterior (`50478844993`, `f875854`) `build-apk`
falló primero al copiar `glslang` y después por `patch-kuro.sh` sin permiso de ejecución; esos dos
arreglos son `b793368` y `d5f035e`. Los runs previos a `f875854` habían fallado por
`setup-android@v3`, por el nombre incorrecto del NDK y por faltar las fuentes Java de SDL.

El push a `main` en `f875854` (run
[50467304018](https://github.com/earenbaz80/Kuro/actions/runs/50467304018)) pasó
`switchui-tests` y `kuro-app-tests` y omitió `build-apk` porque no era un tag ni un lanzamiento
manual.

## 10. Actualizar desde Eden

El remoto `eden` del repositorio apunta a `https://git.eden-emu.dev/eden-emu/eden.git`. La base
actual de Eden es `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`.

`main` no comparte historia con Eden: solo tiene commits de Kuro. Por eso `git merge` no sirve.
Para actualizar, traé Eden y aplicá el diff entre la base y el commit nuevo:

```bash
git fetch eden master
git log --oneline -5 eden/master
git diff bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6..eden/master | git apply -3
```

No uses `FETCH_HEAD` con `git fetch eden` sin rama: el remoto publica muchas ramas y `FETCH_HEAD`
toma la primera (por ejemplo `2ndAdjustmentVulkanV3-…`); el diff sale de otra rama y `git apply -3`
falla con cientos de errores. Usá `eden/master` (o `git fetch eden master`, que deja `FETCH_HEAD`
en master).

Los conflictos aparecerán sobre todo en `src/android/app`, que es donde está la mayor parte de Kuro,
y además en `src/core`, `src/common`, `src/video_core`, `src/input_common`, `src/shader_recompiler`
y `.github/workflows`. `git apply -3` aplica los cambios que no chocan y deja los que chocan en el
árbol y en el índice (`UU` en `git status`), con los marcadores `<<<<<<< ours` (lo que ya está en
`main`, de Kuro) y `>>>>>>> theirs` (lo que viene de Eden). Al terminar, borrá los marcadores, hacé
`git add` de cada archivo resuelto, compilá con `android/scripts/build-kuro-apk.sh` y probá el APK.
`git diff <commit base>..HEAD` muestra todo lo que es de Kuro sobre ese Eden; si Eden avanza, actualizá
el hash de la base en esta guía.

### Conflictos con el diff actual de Eden (`bdfc5a1..dac08f9fc5`)

Con la base `bdfc5a1` y el commit actual de Eden (`dac08f9fc5`, 11 commits nuevos), el diff toca 160
archivos y deja 3 archivos en conflicto (5 hunks). Los tres vienen del mismo cambio de Eden en
Android (`d0429c78eb`: botón START, quick menu y drawer). El resto se aplica limpio.

#### `EmulationActivity.kt` (1 hunk)

Archivo: `src/android/app/src/main/java/org/yuzu/yuzu_emu/activities/EmulationActivity.kt`, en
`dispatchKeyEvent`. Choca el botón `KEYCODE_BUTTON_MODE` de Kuro (saca captura de pantalla) con el
bloque nuevo de `KEYCODE_BUTTON_START` de Eden (`consumedStartDevices`, `onControllerStartPressed()`
y `notifyControllerInput()`). Son dos `if (isControllerInput && ...)` independientes que comparten la
misma llave de cierre. Resolución: dejá los dos bloques, cada uno con su `if` y su `}`:

```kotlin
        if (isControllerInput && event.keyCode == KeyEvent.KEYCODE_BUTTON_START) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                consumedStartDevices.remove(event.deviceId)
            }
            if (consumedStartDevices.contains(event.deviceId)) {
                if (event.action == KeyEvent.ACTION_UP) {
                    consumedStartDevices.remove(event.deviceId)
                }
                return true
            }
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                val navHostFragment =
                    supportFragmentManager.findFragmentById(R.id.fragment_container) as? NavHostFragment
                val emulationFragment =
                    navHostFragment?.childFragmentManager?.primaryNavigationFragment as? EmulationFragment
                if (emulationFragment?.onControllerStartPressed() == true) {
                    consumedStartDevices.add(event.deviceId)
                    notifyControllerInput()
                    return true
                }
            }
        }

        if (isControllerInput && event.keyCode == KeyEvent.KEYCODE_BUTTON_MODE) {
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
                currentEmulationFragment()?.takeScreenshot()
            }
            return true
        }
```

#### `EmulationFragment.kt` (1 hunk)

Archivo: `src/android/app/src/main/java/org/yuzu/yuzu_emu/fragments/EmulationFragment.kt`, en
`onConfigurationChanged`. En `main`, Kuro cerraba el drawer con `isOpen`/`close()`, fijaba
`b.surfaceInputOverlay.layout` y llamaba a `updateInputOverlayVisibility()`. Eden cambia el manejo
del drawer y del overlay en pantalla chica (`closeDrawers()`, `showInputOverlay`, `setVisible()` con
`shouldShowOverlay`) y mueve `layout =` dentro del `if (!isInFoldableLayout)`. El `git apply -3` no
deja aplicada la línea `val showInputOverlay = ...` de Eden: agregala a mano. Resolución: quedate con
la estructura de Eden y conservá la llamada final a `updateInputOverlayVisibility()` de Kuro:

```kotlin
        updateScreenLayout()
        val showInputOverlay = BooleanSetting.SHOW_INPUT_OVERLAY.getBoolean()
        if (emulationActivity?.isInPictureInPictureMode == true) {
            b.drawerLayout.closeDrawers()
            if (showInputOverlay) {
                b.surfaceInputOverlay.setVisible(visible = false, gone = false)
            }
        } else {
            val shouldShowOverlay = if (args.overlayGamelessEditMode) {
                true
            } else {
                showInputOverlay && emulationViewModel.emulationStarted.value &&
                    !hasPhysicalControllerConnected
            }
            b.surfaceInputOverlay.setVisible(shouldShowOverlay)
            if (!isInFoldableLayout) {
                b.surfaceInputOverlay.layout =
                    if (newConfig.orientation == Configuration.ORIENTATION_PORTRAIT) {
                        OverlayLayout.Portrait
                    } else {
                        OverlayLayout.Landscape
                    }
            }
        }
        updateInputOverlayVisibility()
```

`updateInputOverlayVisibility()` es de Kuro: fija `setOverlayControlsEnabled`, `alpha` y
`visibility` del overlay (y el caso PiP). Fijate que `setVisible(shouldShowOverlay)` de Eden y esa
llamada se pisan; si preferís dejar solo la lógica de Eden, quitala.

#### `ControllerNavigationGlobalHook.kt` (3 hunks)

Archivo: `src/android/app/src/main/java/org/yuzu/yuzu_emu/utils/ControllerNavigationGlobalHook.kt`.
Eden agrega `Gravity`, `DrawerLayout` y `gameplayKeyPresses` para su nueva lógica de drawer y botón
START; en `main` están los imports y campos de la repetición de stick/D-pad con `Handler`, `Looper`
y `SystemClock`, más los imports de `switchui`. Los tres conflictos son de imports y campos: se
conservan los dos lados.

- Hunk 1 (imports `android.os`): dejá los tres de Kuro y agregá el de Eden:
  ```kotlin
  import android.os.Handler
  import android.os.Looper
  import android.os.SystemClock
  import android.view.Gravity
  ```
- Hunk 2 (imports `androidx`/`switchui`): dejá los de Kuro y agregá `DrawerLayout`:
  ```kotlin
  import androidx.drawerlayout.widget.DrawerLayout
  import androidx.fragment.app.DialogFragment
  import androidx.fragment.app.Fragment
  import androidx.fragment.app.FragmentActivity
  import androidx.fragment.app.FragmentManager
  import androidx.recyclerview.widget.RecyclerView
  import com.switchos.switchui.SwitchControllerDetection
  import com.switchos.switchui.SwitchControllerKeyAction
  import com.switchos.switchui.SwitchControllerMapping
  import com.switchos.switchui.SwitchStickDirection
  ```
- Hunk 3 (campos de `ControllerNavigationWindowCallback`): dejá los de Kuro y agregá el mapa de
  Eden:
  ```kotlin
        private val handler = Handler(Looper.getMainLooper())
        private var stickDirection: Int? = null
        private var stickRepeat: Runnable? = null
        private var stickRepeatCount = 0
        private var stickDownTime = 0L
        private val gameplayKeyPresses = mutableMapOf<Pair<Int, Int>, Boolean>()
  ```

El resto de `ControllerNavigationGlobalHook.kt` (la lógica nueva de `dispatchKeyEvent`, que usa
`gameplayKeyPresses` y `shouldBypassInGameplay()`) se aplica sin conflicto; `shouldBypassInGameplay()`
es de Kuro y sigue en el archivo.

El hunk de Eden en `dispatchKeyEvent` (ese que se aplica sin conflicto) llama a `isConfirmAction` y
`isBackAction`, pero `git apply -3` no aplica las definiciones que Eden agregó más abajo (Kuro había
reescrito esa zona): sin ellas `:app:compileMainlineReleaseKotlin` falla con `Unresolved reference:
isConfirmAction` e `isBackAction`. Agregá las dos funciones después de `isControllerInput`:

```kotlin
        private fun isConfirmAction(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_BUTTON_A
        }

        private fun isBackAction(keyCode: Int): Boolean {
            return keyCode == KeyEvent.KEYCODE_BUTTON_B
        }
```

Y ampliá el filtro de `dispatchKeyEvent` para que las teclas de foco de Kuro sigan entrando (si no,
el D-pad y el stick dejan de mover el foco en los menús):

```kotlin
            if (!isConfirmAction(event.keyCode) && !isBackAction(event.keyCode) &&
                !SwitchControllerMapping.isFocusNavigationKey(event.keyCode)
            ) {
                return delegate.dispatchKeyEvent(event)
            }
```

El workflow de CI de Eden (`.github/workflows/android-kotlin-ci.yml`) no está en esta rama: usa
`android-actions/setup-android@v3`, que falla, y clona la rama `main` de Kuro en vez de usar
`android/switchui` local. Si el diff lo trae de vuelta, borralo o desactivalo.
