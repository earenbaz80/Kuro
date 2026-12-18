# F0: test bench with devkitPro and Eden

[Español](F0_BANCO_DE_PRUEBAS.md) | **English** | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

Runbook for phase F0 of the plan (`PLAN_NUCLEO_SWITCH.md`). Everything is done on this PC, with
Windows.

Expected result at the end:

- `tests/fixtures/Cpp-Snake-NX.nro` and `tests/fixtures/hello-world.nro` compiled.
- `tests/fixtures/EXPECTED.txt` with hashes, versions and date.
- Three screenshots in `android/docs/capturas-f0/`.
- The `.nro` files outside the APK and outside the commit.

## 1. Install devkitPro

The build commands run in the devkitPro shell, not in Git Bash. Git Bash does not have `DEVKITPRO`
or the ARM64 compiler.

1. Download the graphical installer from <https://github.com/devkitPro/installer/releases/latest>.
   The file is called `devkitProInstaller-x64.exe` (or similar).
2. Run it with administrator permissions. Default path: `C:\devkitPro`. Accept everything.
3. Open **devkitPro MSYS2** from the Start menu. That shell already defines
   `DEVKITPRO=/opt/devkitpro`.
4. Update pacman. If it asks to close the window, close it, open another one and repeat:

   ```
   pacman -Syu --needed
   ```

5. Install the Switch group. It includes `devkitA64`, `libnx`, `switch-tools` and
   `switch-examples`:

   ```
   pacman -S --needed switch-dev
   ```

6. Verify. All four commands must respond:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   Expected: `/opt/devkitpro`, a GCC 14 or newer version, the three lines from `pacman -Q`, and the
   `switch_rules` file.

## 2. Build Cpp-Snake-NX

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

`Cpp-Snake-NX.nro` appears in that same folder. It takes its name from the folder name
(`TARGET := $(notdir $(CURDIR))` in its Makefile). If you clone into another folder, the `.nro`
changes name.

## 3. Build hello-world

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

`hello-world.nro` appears. It is the official example: text console and exit with Plus.

## 4. Copy to fixtures and measure hashes

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

Write `tests/fixtures/EXPECTED.txt` with this format and commit it:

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

The hashes are from this toolchain. If the devkitA64 or libnx version changes, the `.nro` can
change: rebuild it and update `EXPECTED.txt` with the new version.

## 5. Reference screenshots in Eden

Eden is already installed: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, version v0.2.1,
firmware 22.1.0.

1. Open Eden.
2. `File` → `Add New Game Directory...` and choose
   `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures`.
3. Run `hello-world.nro`. It must show the text in the console and exit with Plus.
4. Run `Cpp-Snake-NX.nro`. It must show the board with `#`, the snake `O` and the fruit `F`. Move
   with the D-pad. Lose on purpose to see `Game over!`.
5. Save the screenshots with `Win+Shift+S` in `android/docs/capturas-f0/`, as PNG:

   | File | What must be visible |
   | --- | --- |
   | `hello-world.png` | the console text, without garbage or inverted colors |
   | `snake-01-tablero.png` | 80x45 board with a `#` frame, green snake and fruit |
   | `snake-02-game-over.png` | `Game over!`, the score and the Plus/Minus line |

The three screenshots are committed: they are the reference against which we compare the core.

## 6. Keep the .nro files out of the APK and the commit

It is already configured in the root `.gitignore`:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

Verification, with the files already copied:

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # must not list any .nro
```

`git check-ignore` must print the rule that ignores it. If it prints nothing, the rule is not active.

For the APK: the fixtures are in `tests/fixtures`, outside `android/`. Gradle only packages
`android/app/src/main/{res,assets}`, so it does not see them. Two rules so it does not break:

- Do not copy `.nro` into `android/app/src/main/assets`.
- After building the APK, confirm: `unzip -l app-debug.apk | grep -i "\.nro"` returns nothing.

## 7. Done when

- [ ] `pacman -Q libnx` returns a version.
- [ ] Both `.nro` files exist in `tests/fixtures/`.
- [ ] `EXPECTED.txt` has both hashes and the versions.
- [ ] The three screenshots are in `android/docs/capturas-f0/`.
- [ ] `git status` does not show `.nro`.
- [ ] `unzip -l` of the APK does not show `.nro`.

Commit: `EXPECTED.txt`, the three screenshots and this document. The `.nro` files stay on the PC.

## 8. If something fails

| Symptom | Cause | Fix |
| --- | --- | --- |
| `DEVKITPRO is not set` | the commands ran in Git Bash | use the devkitPro MSYS2 shell |
| `pacman: command not found` | the devkitPro installer was not installed | repeat step 1 |
| `switch_rules: No such file` | the `switch-dev` group is missing | `pacman -S --needed switch-dev` |
| The `.nro` does not appear with the expected name | `TARGET` takes the folder name | clone with the exact name or rename the `.nro` |
| Eden does not list the game | the directory points somewhere else | `Add New Game Directory` to `tests/fixtures` |
| The hash does not match `EXPECTED.txt` | another devkitA64 or libnx version | note the new version and update `EXPECTED.txt` |
