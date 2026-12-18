# F0: banco di prova con devkitPro ed Eden

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | **Italiano** | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

Runbook della fase F0 del piano (`PLAN_NUCLEO_SWITCH.md`). Tutto si fa su questo PC, con Windows.

Risultato atteso alla fine:

- `tests/fixtures/Cpp-Snake-NX.nro` e `tests/fixtures/hello-world.nro` compilati.
- `tests/fixtures/EXPECTED.txt` con hash, versioni e data.
- Tre screenshot in `android/docs/capturas-f0/`.
- I `.nro` fuori dall'APK e fuori dal commit.

## 1. Installare devkitPro

I comandi di compilazione vanno eseguiti nella shell di devkitPro, non in Git Bash. Git Bash non ha `DEVKITPRO` né il compilatore ARM64.

1. Scaricare l'installer grafico da <https://github.com/devkitPro/installer/releases/latest>. Il file si chiama `devkitProInstaller-x64.exe` (o simile).
2. Eseguirlo con permessi di amministratore. Percorso predefinito: `C:\devkitPro`. Accettare tutto.
3. Aprire **devkitPro MSYS2** dal menu Start. Quella shell definisce già `DEVKITPRO=/opt/devkitpro`.
4. Aggiornare pacman. Se chiede di chiudere la finestra, chiuderla, aprirne un'altra e ripetere:

   ```
   pacman -Syu --needed
   ```

5. Installare il gruppo Switch. Include `devkitA64`, `libnx`, `switch-tools` e `switch-examples`:

   ```
   pacman -S --needed switch-dev
   ```

6. Verificare. I quattro comandi devono rispondere:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   Atteso: `/opt/devkitpro`, una versione di GCC 14 o maggiore, le tre righe di `pacman -Q` e il file `switch_rules`.

## 2. Compilare Cpp-Snake-NX

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

Viene creato `Cpp-Snake-NX.nro` nella stessa cartella. Il nome viene dal nome della cartella (`TARGET := $(notdir $(CURDIR))` nel suo Makefile). Se cloni in un'altra cartella, il `.nro` cambia nome.

## 3. Compilare hello-world

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

Viene creato `hello-world.nro`. È l'esempio ufficiale: console di testo e uscita con Plus.

## 4. Copiare nei fixture e misurare gli hash

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

Scrivere `tests/fixtures/EXPECTED.txt` con questo formato e committarlo:

```
# F0 fixtures. Un .nro per riga: sha256, dimensione in byte, nome.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <versione di aarch64-none-elf-gcc>
libnx=<output di pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

Gli hash sono di questo toolchain. Se cambia la versione di devkitA64 o di libnx, il `.nro` può cambiare: si ricompila e si aggiorna `EXPECTED.txt` con la versione nuova.

## 5. Screenshot di riferimento in Eden

Eden è già installato: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, versione v0.2.1, firmware 22.1.0.

1. Aprire Eden.
2. `File` → `Add New Game Directory...` e scegliere `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures`.
3. Eseguire `hello-world.nro`. Deve mostrare il testo nella console e uscire con Plus.
4. Eseguire `Cpp-Snake-NX.nro`. Deve mostrare il tabellone con `#`, il serpente `O` e la frutta `F`. Muoversi con il D-pad. Perdere apposta per vedere `Game over!`.
5. Salvare gli screenshot con `Win+Shift+S` in `android/docs/capturas-f0/`, come PNG:

   | File | Cosa deve vedersi |
   | --- | --- |
   | `hello-world.png` | il testo della console, senza schifezze né colori invertiti |
   | `snake-01-tablero.png` | tabellone 80x45 con bordo di `#`, serpente verde e frutta |
   | `snake-02-game-over.png` | `Game over!`, il punteggio e la riga Plus/Minus |

I tre screenshot si committano: sono il riferimento con cui confrontiamo il nucleo.

## 6. Tenere i .nro fuori dall'APK e dal commit

È già configurato nel `.gitignore` della radice:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

Verifica, con i file già copiati:

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # non deve elencare nessun .nro
```

`git check-ignore` deve stampare la regola che lo ignora. Se non stampa nulla, la regola non è attiva.

Per l'APK: i fixture sono in `tests/fixtures`, fuori da `android/`. Gradle impacchetta solo `android/app/src/main/{res,assets}`, quindi non li vede. Due regole per non rompere tutto:

- Non copiare `.nro` in `android/app/src/main/assets`.
- Dopo aver creato l'APK, confermare: `unzip -l app-debug.apk | grep -i "\.nro"` non restituisce nulla.

## 7. Pronto quando

- [ ] `pacman -Q libnx` risponde con una versione.
- [ ] I due `.nro` esistono in `tests/fixtures/`.
- [ ] `EXPECTED.txt` ha i due hash e le versioni.
- [ ] I tre screenshot sono in `android/docs/capturas-f0/`.
- [ ] `git status` non mostra `.nro`.
- [ ] `unzip -l` dell'APK non mostra `.nro`.

Si committano: `EXPECTED.txt`, i tre screenshot e questo documento. I `.nro` restano sul PC.

## 8. Se qualcosa non funziona

| Sintomo | Causa | Correzione |
| --- | --- | --- |
| `DEVKITPRO is not set` | i comandi sono stati eseguiti in Git Bash | usare la shell devkitPro MSYS2 |
| `pacman: command not found` | non è stato installato l'installer di devkitPro | ripetere il passaggio 1 |
| `switch_rules: No such file` | manca il gruppo `switch-dev` | `pacman -S --needed switch-dev` |
| Il `.nro` non appare con il nome atteso | `TARGET` prende il nome della cartella | clonare con il nome esatto o rinominare il `.nro` |
| Eden non elenca il gioco | la directory punta altrove | `Add New Game Directory` su `tests/fixtures` |
| L'hash non corrisponde a `EXPECTED.txt` | un'altra versione di devkitA64 o libnx | annotare la versione nuova e aggiornare `EXPECTED.txt` |
