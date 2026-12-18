# F0: Testbank mit devkitPro und Eden

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | **Deutsch** | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

Runbook für die Phase F0 des Plans (`PLAN_NUCLEO_SWITCH.md`). Alles wird auf diesem PC unter Windows
gemacht.

Erwartetes Ergebnis am Ende:

- `tests/fixtures/Cpp-Snake-NX.nro` und `tests/fixtures/hello-world.nro` kompiliert.
- `tests/fixtures/EXPECTED.txt` mit Hashes, Versionen und Datum.
- Drei Aufnahmen in `android/docs/capturas-f0/`.
- Die `.nro` außerhalb der APK und außerhalb des Commits.

## 1. devkitPro installieren

Die Kompilierbefehle laufen in der devkitPro-Shell, nicht in Git Bash. Git Bash hat weder `DEVKITPRO` noch den
ARM64-Compiler.

1. Lade den grafischen Installer von <https://github.com/devkitPro/installer/releases/latest> herunter.
   Die Datei heißt `devkitProInstaller-x64.exe` (oder ähnlich).
2. Führe ihn mit Administratorrechten aus. Standardpfad: `C:\devkitPro`. Alles akzeptieren.
3. Öffne **devkitPro MSYS2** aus dem Startmenü. Diese Shell setzt bereits `DEVKITPRO=/opt/devkitpro`.
4. Aktualisiere pacman. Wenn es verlangt, das Fenster zu schließen, schließe es, öffne ein neues und
   wiederhole den Schritt:

   ```
   pacman -Syu --needed
   ```

5. Installiere die Switch-Gruppe. Sie bringt `devkitA64`, `libnx`, `switch-tools` und `switch-examples` mit:

   ```
   pacman -S --needed switch-dev
   ```

6. Prüfen. Die vier Befehle müssen antworten:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   Erwartet: `/opt/devkitpro`, eine GCC-Version 14 oder neuer, die drei Zeilen von `pacman -Q` und die Datei
   `switch_rules`.

## 2. Cpp-Snake-NX kompilieren

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

`Cpp-Snake-NX.nro` erscheint in demselben Ordner. Den Namen übernimmt es vom Ordnernamen
(`TARGET := $(notdir $(CURDIR))` in seiner Makefile). Wenn du in einen anderen Ordner klonst, ändert sich der
Name der `.nro`.

## 3. hello-world kompilieren

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

`hello-world.nro` erscheint. Es ist das offizielle Beispiel: Textkonsole und Beenden mit Plus.

## 4. In fixtures kopieren und Hashes messen

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

Schreibe `tests/fixtures/EXPECTED.txt` in diesem Format und committe es:

```
# F0 fixtures. Eine .nro pro Zeile: sha256, Größe in Bytes, Name.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <Version von aarch64-none-elf-gcc>
libnx=<Ausgabe von pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

Die Hashes stammen von dieser Toolchain. Wenn sich die Version von devkitA64 oder libnx ändert, kann sich die
`.nro` ändern: Neu kompilieren und `EXPECTED.txt` mit der neuen Version aktualisieren.

## 5. Referenzaufnahmen in Eden

Eden ist bereits installiert: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, Version v0.2.1,
Firmware 22.1.0.

1. Eden öffnen.
2. `File` → `Add New Game Directory...` und
   `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures` wählen.
3. `hello-world.nro` ausführen. Es muss den Text in der Konsole zeigen und mit Plus beendet werden.
4. `Cpp-Snake-NX.nro` ausführen. Es muss das Spielfeld mit `#`, die Schlange `O` und die Frucht `F` zeigen.
   Mit dem D-Pad bewegen. Absichtlich verlieren, um `Game over!` zu sehen.
5. Aufnahmen mit `Win+Shift+S` in `android/docs/capturas-f0/` als PNG speichern:

   | Datei | Was zu sehen sein muss |
   | --- | --- |
   | `hello-world.png` | der Text der Konsole, ohne Müll und ohne invertierte Farben |
   | `snake-01-tablero.png` | Spielfeld 80x45 mit Rahmen aus `#`, grüner Schlange und Frucht |
   | `snake-02-game-over.png` | `Game over!`, die Punktzahl und die Zeile Plus/Minus |

Die drei Aufnahmen werden committet: Sie sind die Referenz, mit der wir den Kern vergleichen.

## 6. Die .nro aus der APK und aus dem Commit heraushalten

Das ist bereits in der `.gitignore` der Wurzel eingerichtet:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

Prüfung mit bereits kopierten Dateien:

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # darf keine .nro auflisten
```

`git check-ignore` muss die Regel ausgeben, die es ignoriert. Wenn es nichts ausgibt, ist die Regel nicht
aktiv.

Für die APK: Die Fixtures liegen in `tests/fixtures`, außerhalb von `android/`. Gradle packt nur
`android/app/src/main/{res,assets}`, daher sieht es sie nicht. Zwei Regeln, um das nicht zu brechen:

- Keine `.nro` nach `android/app/src/main/assets` kopieren.
- Nach dem Bauen der APK bestätigen: `unzip -l app-debug.apk | grep -i "\.nro"` liefert nichts.

## 7. Fertig, wenn

- [ ] `pacman -Q libnx` antwortet mit einer Version.
- [ ] Die beiden `.nro` liegen in `tests/fixtures/`.
- [ ] `EXPECTED.txt` enthält die beiden Hashes und die Versionen.
- [ ] Die drei Aufnahmen liegen in `android/docs/capturas-f0/`.
- [ ] `git status` zeigt keine `.nro`.
- [ ] `unzip -l` der APK zeigt keine `.nro`.

Committet werden: `EXPECTED.txt`, die drei Aufnahmen und dieses Dokument. Die `.nro` bleiben auf dem PC.

## 8. Wenn etwas schiefgeht

| Symptom | Ursache | Lösung |
| --- | --- | --- |
| `DEVKITPRO is not set` | die Befehle liefen in Git Bash | die Shell devkitPro MSYS2 verwenden |
| `pacman: command not found` | der devkitPro-Installer wurde nicht installiert | Schritt 1 wiederholen |
| `switch_rules: No such file` | die Gruppe `switch-dev` fehlt | `pacman -S --needed switch-dev` |
| Die `.nro` erscheint nicht mit dem erwarteten Namen | `TARGET` übernimmt den Ordnernamen | mit dem genauen Namen klonen oder die `.nro` umbenennen |
| Eden listet das Spiel nicht | der Ordner zeigt auf einen anderen Ort | `Add New Game Directory` auf `tests/fixtures` |
| Der Hash stimmt nicht mit `EXPECTED.txt` überein | andere Version von devkitA64 oder libnx | die neue Version eintragen und `EXPECTED.txt` aktualisieren |
