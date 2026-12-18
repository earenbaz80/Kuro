# Fixtures de F0

Carpeta local. Los `.nro` de prueba viven acá y **no se commitean**.

- `.gitignore` de la raíz ignora `*.nro`, `*.elf`, `*.nacp`, `build/` y `manifest.txt`.
- La carpeta está fuera de `android/`, así que Gradle nunca la mete en el APK.

## Contenido esperado después de correr el runbook

| Archivo | Origen |
| --- | --- |
| `Cpp-Snake-NX.nro` | build de `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | build de `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | hashes medidos y versión del toolchain. Este SÍ se commitea |

Pasos completos: `android/docs/F0_BANCO_DE_PRUEBAS.md`.
