# Kuro

Kuro es un emulador de Nintendo Switch para Android basado en Eden/yuzu, con una interfaz propia inspirada en Nintendo Switch.

![Inicio de Kuro](android/docs/capturas-kuro/inicio.png)

## Capturas

| Ajustes | Gráficos |
| --- | --- |
| ![Ajustes de Kuro](android/docs/capturas-kuro/ajustes.png) | ![Ajustes de gráficos de Kuro](android/docs/capturas-kuro/graficos.png) |

| Perfil del dispositivo | Gestor de controladores de la GPU |
| --- | --- |
| ![Perfil del dispositivo de Kuro](android/docs/capturas-kuro/perfil-dispositivo.png) | ![Gestor de controladores de la GPU de Kuro](android/docs/capturas-kuro/controladores-gpu.png) |

## Características

- Home Menu propio con carrusel de juegos, controles de mando y accesos rápidos.
- Ajustes en estilo Nintendo Switch: apariencia, idioma, controles, emulación, gráficos, audio y datos.
- Perfiles de dispositivo para optimizar automáticamente el rendimiento según el teléfono.
- Gestión de controladores de la GPU, incluido soporte para Turnip en GPU Adreno.
- Ajustes de gráficos: precisión de la GPU, resolución, filtros de escalado, FSR/SGSR, antialiasing y caché de shaders.
- Soporte para mandos y Joy-Con, vibración, giroscopio y superposición de entrada.
- Superposición de rendimiento, efectos de posprocesado, generación de frames y escalado.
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

El APK queda en `vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro.apk`.

## Estructura

- `android/BUILD_KURO_APK.md`: guía de compilación del APK completo.
- `android/patches/kuro/`: parches de build y rendimiento para Eden.
- `android/scripts/`: scripts para aplicar los parches y compilar el APK.
- `android/switchui/`: biblioteca Compose con las pantallas de la interfaz de Kuro.
- `android/switchui-demo/`: demo de la interfaz con datos de ejemplo.
- `android/hid-probe/`: herramienta de diagnóstico para mandos HID.
- `android/docs/capturas-kuro/`: capturas de pantalla de la app.
- `android/docs/capturas-switchui/`: capturas de la biblioteca `switchui`.
- `vendor/eden/`: checkout local de Eden, repositorio separado no versionado en este repo.

## Créditos y licencia

Kuro se distribuye bajo la licencia **GPL-3.0**. Conserva las licencias y créditos de Eden/yuzu y de los proyectos de código abierto que hacen posible el emulador.

Consulta [`LICENSE`](LICENSE) para el texto completo de la licencia.
