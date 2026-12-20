# Kuro

Kuro es un emulador de Nintendo Switch para Android basado en Eden/yuzu, con una interfaz propia inspirada en Nintendo Switch.

**Español** | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## Características

- Home Menu propio con carrusel de juegos, controles de mando y accesos rápidos.
- Ajustes en estilo Nintendo Switch: apariencia, idioma, controles, emulación, gráficos, audio y datos.
- Iconos e identidad visual propios en el Home Menu y los Ajustes, en lugar de los iconos de Material.
- Ajustes y pantallas de controles de jugador migrados a Jetpack Compose.
- Perfiles de dispositivo para optimizar automáticamente el rendimiento según el teléfono.
- Gestión de controladores de la GPU, incluido soporte para Turnip en GPU Adreno.
- Ajustes de gráficos: precisión de la GPU, resolución, filtros de escalado, FSR/SGSR, antialiasing y caché de shaders.
- Soporte para mandos y Joy-Con, vibración, giroscopio y superposición de entrada.
- Superposición de rendimiento, efectos de posprocesado, generación de frames y escalado.
- Búsqueda automática de `prod.keys`, firmware y carpetas de ROMs.
- Exportación de diagnóstico (versión, dispositivo, GPU, configuración y registros, incluido el log principal `kuro_log.txt`) para reportar fallos.
- Galería integrada para ver las capturas guardadas por Kuro.
- Traducciones en español, alemán, inglés y otros idiomas.

## Requisitos

- Android 13 o superior.
- Dispositivo `arm64-v8a`.
- Tus propios archivos `prod.keys` y firmware de Nintendo Switch. Kuro no incluye claves, firmware ni juegos.

## Instalación

Descarga el APK más reciente desde la sección [Releases](https://github.com/earenbaz80/Kuro/releases/latest) e instálalo en tu teléfono.

## Compilación

Los pasos completos para compilar el APK de Kuro están en [`android/BUILD_KURO_APK.md`](android/BUILD_KURO_APK.md).

Resumen:

```bash
android/scripts/build-kuro-apk.sh
```

Si ya compilaste las librerías nativas y solo cambiaste Kotlin, recursos o la interfaz:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Este repo es un fork de Eden: el código de Eden y la app ya están incluidos, así que no hay que clonar Eden ni aplicar parches. El APK queda en `src/android/app/build/outputs/apk/mainline/release/Kuro.apk`. El APK actual usa la versión `1.1.2`. Para preparar una versión nueva: `android/scripts/release-kuro.sh <versión>`.

## Estructura

- `android/BUILD_KURO_APK.md`: guía de compilación del APK completo.
- `android/scripts/`: scripts para compilar el APK, preparar una release y las herramientas de diagnóstico.
- `android/switchui/`: biblioteca Compose con las pantallas de la interfaz de Kuro.
- `android/switchui-demo/`: demo de la interfaz con datos de ejemplo.
- `android/hid-probe/`: herramienta de diagnóstico para mandos HID.
- `src/`: código de Eden; `src/android/app` es la app Kuro.
- `README.eden.md`: README original de Eden.
- `web/`: prototipo web anterior de la interfaz.

## Documentación

- [Documentación de Android](android/README.md)
- [Guía de compilación del APK](android/BUILD_KURO_APK.md)
- [Sonda HID de Kuro](android/hid-probe/README.md)
- [Rumble real en Joy-Con desde Android](android/docs/RUMBLE_JOYCON_ANDROID.md)
- [Banco de pruebas F0](android/docs/F0_BANCO_DE_PRUEBAS.md)
- [Fixtures de F0](tests/fixtures/README.md)

## Créditos y licencia

Kuro se distribuye bajo la licencia **GPL-3.0**. Conserva las licencias y créditos de Eden/yuzu y de los proyectos de código abierto que hacen posible el emulador. El código de Eden está incluido como fork; su licencia y créditos están en `LICENSE.txt`, `LICENSES/` y `README.eden.md`.

Consulta [`LICENSE`](LICENSE) para el texto completo de la licencia.
