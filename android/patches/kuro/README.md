# Parches de build para Kuro

**Español** | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Eden necesita varios arreglos para compilar y funcionar bien en Android en esta máquina. Los parches
0001 y 0002 son de build y diagnóstico; 0003, 0004, 0005, 0007 y 0008 tocan rendimiento, nombre de
perfil, capa nativa y optimización. `0009-kuro-app.patch` agrega la app Kuro completa sobre Eden.

Todos los parches están hechos para Eden commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`.

## `0001-build-fixes.patch`

1. `CMakeLists.txt`: las cuatro líneas que ponen opciones de compilación a los destinos `boost_heap`,
   `boost_icl`, `boost_asio` y `boost_process` ahora van dentro de `if (TARGET ...)`. Sin eso, CMake
   corta cuando el paquete de Boost no crea esos destinos.
2. `CMakeModules/CPMUtil.cmake`: al terminar de descomprimir un paquete, Eden renombra la carpeta
   extraída. En Windows ese renombrado falla con `Access is denied` y el paquete queda vacío. Se
   reemplazó por una copia.

## `0002-crash-handler.patch` — APK de diagnóstico

No hace falta para el APK normal: el manejador queda apagado si no se compila con
`-DKURO_CRASH_HANDLER=ON` (lo activa `android/scripts/build-kuro-diagnostic.sh`). El arreglo de
`arm_nce.cpp` es la excepción: se compila siempre.

1. `src/android/app/src/main/jni/crash_handler.cpp` (archivo nuevo): manejador de señales que escribe
   la traza a logcat con la etiqueta `KuroCrash` y a `kuro_crash.log` en la carpeta de la app. Se
   instala desde un constructor de la librería y llama a `sigaction` de libc directamente, porque
   ART sustituye `sigaction` y Eden esquiva ese sustituto. También reenvía los fallos que no son suyos
   al manejador anterior (ART o debuggerd).
2. `src/android/app/src/main/jni/CMakeLists.txt`: agrega el archivo y define `KURO_CRASH_HANDLER`
   para `yuzu-android` y `core` cuando la opción está encendida.
3. `src/core/arm/nce/arm_nce.cpp`: cuando Eden instala su manejador de fallos de alineación, ahora
   guarda la acción anterior de `SIGBUS` (`&g_orig_bus_action`). Antes pasaba `nullptr`, así que el
   manejador de alineación llamaba a un puntero nulo y el proceso moría con `SIGSEGV`. Es un arreglo
   real y también se compila en el APK normal.

## `0003-upload-subblock.patch` — carga rápida

Arreglo de rendimiento en `src/video_core/engines/engine_upload.cpp`. En las subidas de textura
"block linear" (no lineales), Eden leía y escribía la superficie entera aunque la subida trajera
una sola fila. Police Stories sube una textura de 64 MB fila por fila: con el código anterior cada
fila copiaba 64 MB de ida y vuelta (más de 500 GB en total). Ahora solo se leen y escriben los
bloques que toca la subida (2 MB por fila). La carga baja de ~100 s a ~20 s en el teléfono. No
cambia el resultado dibujado. Se compila siempre.

## `0004-kuro-profile-name.patch` — perfil por defecto

En una instalación nueva, el código nativo creaba el perfil con el nombre `Eden` hasta que se
abria la gestión de perfiles. Ahora las cuatro llamadas que crean el perfil por defecto
(`native.cpp`, `acc/profile_manager.cpp` y `acc/acc.cpp`) usan `Kuro`. Se compila siempre.

## `0005-kuro-native-fixes.patch` — robustez de la capa Android

1. `native.cpp`: al renombrar un perfil se copian como máximo 32 bytes UTF-8 en
   `profile.username`, sin desbordar el arreglo.
2. `native.cpp`: `EmulationSession` libera la ventana nativa anterior al cambiar de superficie y
   las consultas de driver/modelo liberan su `ANativeWindow` temporal, incluso si fallan.
3. `native.cpp`: las propiedades de Vulkan y el soporte de frame generation se consultan una sola
   vez y se comparten; también se cachean la info del driver y el modelo de GPU por ruta del driver.
4. `native_input.cpp`: se liberan los arreglos JNI de `onReadNfcTag` y `connectControllersImpl`, y
   las referencias locales de `getInputDevices` y `getInputProfileNames`.
5. `AndroidManifest.xml` y reglas de backup: se desactiva el backup y se excluyen todos los
   dominios de copia/transferencia, porque incluyen claves, perfiles, partidas y configuración.

## `0007-kuro-media-android-perf.patch` — shaders, texturas y audio en Android

1. `audio_core/sink/sdl3_sink.cpp`: en Android se usa el conductor AAudio de SDL3 (con rol de
   juego) y se conserva OpenSL ES y el conductor por defecto como respaldos.
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` y `vulkan_device.cpp`: los buffers de la
   caché de pipelines se reservan sin inicializar, se espera la serialización pendiente antes
   de cerrar y se limita el aviso de progreso de carga a unos 100 avisos; además se corrige el
   mensaje de carga de la caché de pipelines Vulkan.
3. `android/app/src/main/jni/android_settings.h`: el valor predeterminado de workers de
   pipelines sube de 2 a 4.
4. `texture_cache/texture_cache.h` y `vk_texture_cache.{h,cpp}`: en Android se bajan los límites
   de memoria de texturas, se acorta la retención de imágenes MSAA temporales, se libera la
   caché de color temporal de muestras mixtas al destruir la imagen y se crean las vistas de
   almacenamiento solo cuando se usan.

## `0008-debug-native-optimization.patch` — rendimiento del APK Debug

`src/android/app/build.gradle.kts`: el tipo de build `debug` compilaba el código C++ sin optimizar
(`-O0`). Ahora pasa `-DCMAKE_CXX_FLAGS_DEBUG=-O2` y `-DCMAKE_C_FLAGS_DEBUG=-O2` a CMake; el build
`release` ya usa optimizaciones. Con `-O0`, Rabbids corría a 5 FPS y Zelda se cerraba con SIGSEGV a
los ~60 s; con `-O2`, Rabbids llega a 30 FPS y Zelda pasa del logo sin cerrarse.

Los cambios de rendimiento del núcleo (pilas de fibras, `CoreTiming` y espera de Dynarmic) y el
soporte de Joy-Con ya están integrados en `vendor/eden`, así que no tienen parche aparte.

## `0009-kuro-app.patch` — aplicación Kuro completa

Aplica todos los cambios de Kuro sobre Eden que usa el APK publicado: `Home Menu`, Ajustes en
Compose, perfiles de dispositivo, galería de capturas, onboarding, pruebas de control, mandos y
Joy-Con, overlays, traducciones, mejoras de audio/texturas/rendimiento y ajustes de la interfaz.

El parche es incremental sobre Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` con los parches
`0001`–`0008` ya aplicados. Incluye archivos binarios (iconos y fondos animados), así que hay que
aplicarlo con `git apply`, no con `patch`.

## Cómo se aplica

```bash
android/scripts/patch-kuro.sh              # usa vendor/eden
android/scripts/patch-kuro.sh /otra/ruta   # o un checkout en otra carpeta
```

El script salta el parche si ya está aplicado, así que se puede correr las veces que haga falta.

`android/scripts/build-kuro-apk.sh` clona Eden si falta, aplica estos parches y compila el APK con las
otras dos cosas que hacen falta en esta máquina: `glslangValidator` en el `PATH` y
`-DYUZU_DOWNLOAD_ANDROID_VVL=OFF` para saltear las capas de validación, que no se descargan.

## Si Eden cambia

Un parche que no aplica hace que el script termine con error, sin tocar el checkout a medias. En ese
caso hay que rehacer el parche sobre el Eden nuevo.

Para regenerar `0009-kuro-app.patch` después de cambiar la app en `vendor/eden`:

```bash
android/scripts/update-kuro-patch.sh
```

El script arma un worktree temporal con Eden `bdfc5a1` más los parches `0001`-`0008`, compara contra
`vendor/eden` y verifica que el parche nuevo aplique sobre la base limpia.
