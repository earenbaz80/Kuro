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
| glslangValidator | cualquiera reciente | Ver el paso 4. |
| Disco | unos 20 GB | El clon, las dependencias y el build nativo pesan. |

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

## 2. Clonar Eden en el commit fijado

Los parches están hechos para el commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` de Eden. Clonalo
así:

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

La carpeta `vendor/` está en el `.gitignore` del proyecto: es otro repositorio y no se mezcla con el
nuestro.

## 3. Aplicar los parches

```bash
android/scripts/patch-kuro.sh
```

El script aplica todos los parches de `android/patches/kuro/` en orden y salta los que ya están
aplicados:

- `0001`–`0002`: arreglos de build (Boost y `CPMUtil.cmake`) y el manejador de diagnóstico.
- `0003`–`0008`: carga rápida, perfil por defecto, capa nativa, rendimiento multimedia y optimización
  del build Debug.
- `0009-kuro-app.patch`: todos los cambios de la app Kuro sobre Eden (`Home Menu`, Ajustes Compose,
  perfiles de dispositivo, galería, onboarding, mandos, overlays, traducciones y rendimiento).

Si un parche no entra, el script corta sin dejar el checkout a medias. Eso pasa cuando Eden no es el
commit fijado: hay que actualizar los parches sobre el Eden nuevo.

## 4. Instalar glslang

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

## 5. Opción de CMake obligatoria

El paquete de capas de validación de Vulkan no se descarga bien y CMake corta al copiarlo. Se saltea
con esta opción, que va como argumento de Gradle:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

Se pasa así: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

Las capas son solo una ayuda para depurar. Apagarlas no cambia el emulador.

## 6. Compilar

Todo junto:

```bash
android/scripts/build-kuro-apk.sh
```

El script descarga el commit fijado de Eden si falta, aplica los parches, escribe `local.properties` con la ruta del SDK,
busca glslang, el JDK 21 y el SDK, y compila. Acepta `EDEN_DIR`, `GLSLANG_DIR`, `JAVA_HOME` y
`ANDROID_HOME` si las rutas no son las habituales.

A mano es así:

```bash
cd vendor/eden/src/android          # cuatro niveles debajo de la raíz
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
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

El parche `0008-debug-native-optimization.patch` hace que el build Debug compile C++ con `-O2`; el
build Release ya usa optimizaciones. El APK publicado es Release y la primera compilación tarda unos
20 minutos.

Compila unos 3000 archivos C++. La primera vez tarda entre 40 y 90 minutos según la máquina.

El APK queda en:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Build rápido reutilizando las librerías nativas

Si ya compilaste C++ al menos una vez y solo cambiaste Kotlin, Compose o recursos, podés usar:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Este script no recompila C++. Copia las librerías de
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` al APK y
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
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. Instalar

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` es el de `platform-tools` del SDK. Si no está en el `PATH`, usá su ruta completa.

El APK es solo `arm64-v8a` y pide Android 13 o más (`minSdk 33` del flavor `mainline`). No incluye
firmware ni claves. El APK Release usa `versionName` `1.1.2`, no es depurable y se firma con
`debug.keystore` si no definís `ANDROID_KEYSTORE_FILE`.

**Interfaz.** El Home Menu y los Ajustes usan iconos e identidad visual propios en lugar de los
iconos de Material. Los Ajustes y las pantallas de controles de jugador están migrados a Jetpack
Compose.

**Tiempo de carga de Police Stories.** Con el arreglo de subidas del parche
`0003-upload-subblock.patch`, al abrir el juego aparecen los logos y el menú de título a unos 60 FPS
en unos 20 segundos desde que tocás Start (medido en un teléfono con Adreno 840). Antes tardaba
entre 1,5 y 2 minutos. Durante la carga la pantalla puede quedar negra unos segundos: esperá sin
cerrar la app ni tocar la pantalla.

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

## 8. Si algo falla

- **Error del compilador de Compose en `:switchui`**: `app/build.gradle.kts` fija
  `kotlinCompilerExtensionVersion = "1.5.14"`. No lo cambies solo: el compilador de Compose tiene que
  coincidir con la versión de Kotlin.
- **`Cannot specify compile options for target "boost_..."`**: el parche del paso 3 no está aplicado.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: falta la opción
  del paso 5.
- **`Required program glslangValidator not found`**: no está en el `PATH` ni en `tools/glslang/bin`,
  o el archivo no se llama así.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: cambiá `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`**: estás compilando el sabor `chromeOS`.
  Usá `assembleMainlineRelease`.
- **Un paquete queda vacío en `vendor/eden/.cache/cpm/`**: borrá esa carpeta del paquete y volvé a
  compilar para que se descargue otra vez.

## 9. APK de diagnóstico (traza de fallos nativos sin root)

Sirve para ver dónde muere Eden en un fallo nativo (por ejemplo, al salir de un juego) en un teléfono
sin root. Es el mismo APK con un manejador de señales extra, apagado en el build normal.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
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

El parche se aplica solo con `android/scripts/patch-kuro.sh` (está en
`android/patches/kuro/0002-crash-handler.patch`). Además del manejador, el parche corrige una línea de
`arm_nce.cpp`: el manejador de fallos de alineación de Eden guarda ahora la acción anterior de
`SIGBUS` (antes la llamaba con un puntero nulo y el proceso moría). Ese arreglo también se compila en
el APK normal.

## 10. Publicar una versión

`android/scripts/release-kuro.sh` hace el trabajo de una release:

```bash
android/scripts/release-kuro.sh 1.1.2
```

1. Fija `versionName` en `src/android/app/build.gradle.kts`. El `versionCode` ya sale del reloj
   (`autoVersion`, segundos/10 desde 2016), así que no hay que tocarlo a mano.
2. Regenera `android/patches/kuro/0009-kuro-app.patch` con
   `android/scripts/update-kuro-patch.sh`. Ese script usa un worktree temporal sobre Eden
   `bdfc5a1` con los parches `0001`-`0008` y compara contra `vendor/eden`; no modifica el checkout.
3. Compila el APK desde `vendor/eden` (`EDEN_DIR`). Usa el build rápido si ya existen las
   librerías nativas; con `FULL_BUILD=1` corre el build completo. Con `SKIP_BUILD=1` reutiliza el
   APK que ya está compilado. Si definís `BUILD_EDEN_DIR` con otro árbol (por ejemplo
   `vendor/eden-clean`), el script comprueba antes de compilar que los archivos del parche
   `0009-kuro-app.patch` (contenido y presencia) coincidan con `EDEN_DIR`; si alguno difiere,
   lista los archivos y se detiene sin compilar. En ese caso copiá esos archivos desde
   `vendor/eden` o quitá `BUILD_EDEN_DIR` para compilar desde `vendor/eden`.
4. Copia `Kuro.apk`, `0009-kuro-app.patch` y `SHA256SUMS` a `dist/vX.Y.Z/` (ignorada por Git).

Los dos scripts de build también escriben `SHA256SUMS` al lado del APK.

Para publicar además en GitHub (commit del parche, tag `vX.Y.Z`, push de `main` y el tag, y
creación o actualización de la release con los tres archivos):

```bash
android/scripts/release-kuro.sh 1.1.2 --upload
```

`--upload` necesita `GITHUB_TOKEN` o una credencial guardada de `git credential` para `github.com`.
Sin `--upload` no se sube nada. El cuerpo de la release lista los commits desde el tag anterior;
para usar otro texto, pasá `RELEASE_NOTES=archivo.md`.

### Integración continua

`.github/workflows/android-ci.yml` corre en cada push a `main`, en tags `v*`, en pull requests y
al lanzarlo a mano (`workflow_dispatch`):

- `switchui-tests`: tests unitarios del módulo `switchui` con `demo-build`.
- `kuro-app-tests`: clona Eden en el commit fijado, aplica los parches, copia las fuentes Java de
  SDL3 que necesita la compilación y corre `StorageAutoRulesTest` con
  `:app:testMainlineDebugUnitTest`.
- `build-apk`: solo en tags `v*` o al lanzarlo a mano; arma el APK y lo sube como artefacto.

Los jobs instalan los paquetes del SDK de Android directamente con el `sdkmanager` del SDK
preinstalado en el runner (`platform-tools`, `platforms;android-36`, `build-tools;36.0.0`, y en
los jobs que los usan `ndk;30.0.16248370` y `cmake;3.31.6`). No usan
`android-actions/setup-android@v3` porque esa acción intenta instalar el paquete `tools`, que ya no
existe en el repositorio del SDK. En `kuro-app-tests` las fuentes Java de SDL3 se descargan del
artefacto de `crueter-ci/SDL3` (`3.4.14-1788231389-147a8ee32d`) y se copian a
`externals/generated/sdl/java`, igual que hace CMake en el build nativo.

`build-apk` instala `glslang` 16.7.0 para Linux y usa `bin/glslangValidator`: si el zip ya trae ese
binario ejecutable, no lo copia, porque `bin/glslang` y `bin/glslangValidator` son el mismo archivo
y un `cp` sobre sí mismo falla. Además, `android/scripts/build-kuro-apk.sh` llama a
`patch-kuro.sh` con `bash` (`bash "${ROOT}/android/scripts/patch-kuro.sh" "${EDEN}"`), porque los
scripts figuran sin permiso de ejecución en Git y en Linux un script ejecutado directo falla con
`Permission denied` (en Windows no se nota porque se invoca con `bash`).

Verificado en GitHub el 2026-12-19 con el run manual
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
