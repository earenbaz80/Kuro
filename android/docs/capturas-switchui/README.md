# Capturas de `:switchui`

Las pantallas del módulo `:switchui` se muestran con un módulo de demo, no con Eden:

`android/switchui-demo` es una app mínima que monta las pantallas reales con datos de ejemplo.
Tiene una sola activity y no toca el núcleo ni el gameplay. Se compila desde el proyecto de Eden
con `:switchui-demo`, porque `vendor/eden/src/android/settings.gradle.kts` apunta a esta carpeta.

## Archivos

- `home-light.png`: Home Menu, tema blanco.
- `home-dark.png`: Home Menu, tema negro.
- `settings-light.png`: Ajustes, tema blanco.
- `settings-dark.png`: Ajustes, tema negro.

Las dos de Home son de 2400 x 1080 y las dos de Ajustes de 2600 x 1400, en apaisado, densidad 320.
La Home muestra la barra de búsqueda y el botón de orden (A-Z / Z-A) al lado.
Ajustes entra completo en esa altura: se ven las cuatro secciones, el botón de ajustes gráficos y el
pie. Para lograrlo, antes de capturar Ajustes se agranda la pantalla del emulador con
`adb shell wm size 1400x2600` (en vertical; en apaisado da 2600 x 1400) y se vuelve con
`adb shell wm size reset`.

## Cómo se generan

La activity acepta tres extras: `theme` (`light`, `dark`), `screen` (`home`, `settings`) y `lang`
(`es`, `en`). Con `save=true` y `name=archivo.png` la app dibuja su ventana a un PNG en su carpeta
interna. Es necesario porque `screencap` del emulador falla en esta máquina.

```bash
cd vendor/eden/src/android
export JAVA_HOME="$PWD/../../jdk21/jdk-21.0.13.1+2"
export ANDROID_HOME="$(cygpath -m "$LOCALAPPDATA")/Android/Sdk"
./gradlew :switchui-demo:assembleDebug

ADB=/g/sdk/platform-tools/adb.exe    # ver "Emulador" abajo
$ADB install -r ../../android/switchui-demo/build/outputs/apk/debug/switchui-demo-debug.apk
$ADB shell wm density 320
$ADB shell settings put system user_rotation 1
$ADB shell am start -S -n com.switchos.switchui.demo/.DemoActivity \
    --es theme light --es screen home --ez save true --es name home-light.png
$ADB exec-out run-as com.switchos.switchui.demo cat files/home-light.png \
    > android/docs/capturas-switchui/home-light.png
```

## Emulador

El AVD que funciona está fuera del proyecto, porque el disco `C:` está lleno:

| Qué | Dónde |
| --- | --- |
| SDK con la imagen AOSP de android-36 | `G:/sdk` (`system-images;android-36;default;x86_64`) |
| AVD `switchui_aosp` | `G:/avd` |
| platform-tools y emulador | `G:/sdk/platform-tools`, `G:/sdk/emulator` |

```bash
export ANDROID_SDK_ROOT="G:/sdk" ANDROID_AVD_HOME="G:/avd" TMP="G:/tmp" TEMP="G:/tmp"
G:/sdk/emulator/emulator.exe -avd switchui_aosp -no-window -no-audio -no-boot-anim \
    -no-snapshot -gpu swiftshader_indirect
```

Notas de esta máquina:

- La imagen `android-37.0` de Play Store se cuelga: los servicios del sistema se reinician y
  `/sdcard` deja de responder. La imagen AOSP arranca estable.
- `screencap` aborta con `Assertion failed: !rcEnc->featureInfo()->hasReadColorBufferDma`. Por eso
  la captura la hace la propia app con `view.draw`.
- El PNG se saca con `run-as`, no de `/sdcard`, para no depender del montaje externo.
