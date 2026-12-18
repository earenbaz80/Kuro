# F0: banco de pruebas con devkitPro y Eden

**Español** | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

Runbook de la fase F0 del plan (`PLAN_NUCLEO_SWITCH.md`). Todo se hace en esta PC, con Windows.

Resultado esperado al final:

- `tests/fixtures/Cpp-Snake-NX.nro` y `tests/fixtures/hello-world.nro` compilados.
- `tests/fixtures/EXPECTED.txt` con hashes, versiones y fecha.
- Tres capturas en `android/docs/capturas-f0/`.
- Los `.nro` fuera del APK y fuera del commit.

## 1. Instalar devkitPro

Los comandos de compilación corren en la shell de devkitPro, no en Git Bash. Git Bash no tiene
`DEVKITPRO` ni el compilador de ARM64.

1. Descargar el instalador gráfico desde <https://github.com/devkitPro/installer/releases/latest>.
   El archivo se llama `devkitProInstaller-x64.exe` (o similar).
2. Ejecutarlo con permisos de administrador. Ruta por defecto: `C:\devkitPro`. Aceptar todo.
3. Abrir **devkitPro MSYS2** desde el menú Inicio. Esa shell ya define `DEVKITPRO=/opt/devkitpro`.
4. Actualizar pacman. Si pide cerrar la ventana, cerrarla, abrir otra y repetir:

   ```
   pacman -Syu --needed
   ```

5. Instalar el grupo de Switch. Trae `devkitA64`, `libnx`, `switch-tools` y `switch-examples`:

   ```
   pacman -S --needed switch-dev
   ```

6. Verificar. Los cuatro comandos tienen que responder:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   Esperado: `/opt/devkitpro`, una versión de GCC 14 o mayor, las tres líneas de `pacman -Q`, y el
   archivo `switch_rules`.

## 2. Compilar Cpp-Snake-NX

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

Sale `Cpp-Snake-NX.nro` en esa misma carpeta. El nombre lo toma del nombre de la carpeta
(`TARGET := $(notdir $(CURDIR))` en su Makefile). Si clonás en otra carpeta, el `.nro` cambia de
nombre.

## 3. Compilar hello-world

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

Sale `hello-world.nro`. Es el ejemplo oficial: consola de texto y salida con Plus.

## 4. Copiar a fixtures y medir hashes

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

Escribir `tests/fixtures/EXPECTED.txt` con este formato y commitearlo:

```
# F0 fixtures. Un .nro por línea: sha256, tamaño en bytes, nombre.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <versión de aarch64-none-elf-gcc>
libnx=<salida de pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

Los hashes son de este toolchain. Si cambia la versión de devkitA64 o de libnx, el `.nro` puede
cambiar: se vuelve a compilar y se actualiza `EXPECTED.txt` con la versión nueva.

## 5. Capturas de referencia en Eden

Eden ya está instalado: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, versión v0.2.1,
firmware 22.1.0.

1. Abrir Eden.
2. `File` → `Add New Game Directory...` y elegir
   `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures`.
3. Ejecutar `hello-world.nro`. Debe mostrar el texto en la consola y salir con Plus.
4. Ejecutar `Cpp-Snake-NX.nro`. Debe mostrar el tablero con `#`, la serpiente `O` y la fruta `F`.
   Mover con el D-pad. Perder a propósito para ver `Game over!`.
5. Guardar las capturas con `Win+Shift+S` en `android/docs/capturas-f0/`, como PNG:

   | Archivo | Qué tiene que verse |
   | --- | --- |
   | `hello-world.png` | el texto de la consola, sin basura ni colores invertidos |
   | `snake-01-tablero.png` | tablero 80x45 con marco de `#`, serpiente verde y fruta |
   | `snake-02-game-over.png` | `Game over!`, el puntaje y la línea de Plus/Minus |

Las tres capturas se commitean: son la referencia contra la que comparamos el núcleo.

## 6. Mantener los .nro fuera del APK y del commit

Ya está configurado en el `.gitignore` de la raíz:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

Verificación, con los archivos ya copiados:

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # no debe listar ningún .nro
```

`git check-ignore` tiene que imprimir la regla que lo ignora. Si no imprime nada, la regla no está
activa.

Para el APK: las fixtures están en `tests/fixtures`, fuera de `android/`. Gradle solo empaqueta
`android/app/src/main/{res,assets}`, así que no las ve. Dos reglas para no romperlo:

- No copiar `.nro` a `android/app/src/main/assets`.
- Después de armar el APK, confirmar: `unzip -l app-debug.apk | grep -i "\.nro"` no devuelve nada.

## 7. Listo cuando

- [ ] `pacman -Q libnx` responde con una versión.
- [ ] Los dos `.nro` existen en `tests/fixtures/`.
- [ ] `EXPECTED.txt` tiene los dos hashes y las versiones.
- [ ] Las tres capturas están en `android/docs/capturas-f0/`.
- [ ] `git status` no muestra `.nro`.
- [ ] `unzip -l` del APK no muestra `.nro`.

Se commitean: `EXPECTED.txt`, las tres capturas y este documento. Los `.nro` quedan en la PC.

## 8. Si algo falla

| Síntoma | Causa | Arreglo |
| --- | --- | --- |
| `DEVKITPRO is not set` | los comandos corrieron en Git Bash | usar la shell devkitPro MSYS2 |
| `pacman: command not found` | no se instaló el instalador de devkitPro | repetir el paso 1 |
| `switch_rules: No such file` | falta el grupo `switch-dev` | `pacman -S --needed switch-dev` |
| El `.nro` no aparece con el nombre esperado | `TARGET` toma el nombre de la carpeta | clonar con el nombre exacto o renombrar el `.nro` |
| Eden no lista el juego | el directorio apunta a otro lado | `Add New Game Directory` a `tests/fixtures` |
| El hash no coincide con `EXPECTED.txt` | otra versión de devkitA64 o libnx | anotar la versión nueva y actualizar `EXPECTED.txt` |
