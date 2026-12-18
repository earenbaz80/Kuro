# F0 : banc de tests avec devkitPro et Eden

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | **Français** | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

Runbook de la phase F0 du plan (`PLAN_NUCLEO_SWITCH.md`). Tout se fait sur ce PC, sous Windows.

Résultat attendu à la fin :

- `tests/fixtures/Cpp-Snake-NX.nro` et `tests/fixtures/hello-world.nro` compilés.
- `tests/fixtures/EXPECTED.txt` avec les hashes, les versions et la date.
- Trois captures dans `android/docs/capturas-f0/`.
- Les `.nro` hors de l'APK et hors du commit.

## 1. Installer devkitPro

Les commandes de compilation s'exécutent dans le shell de devkitPro, pas dans Git Bash. Git Bash n'a ni
`DEVKITPRO` ni le compilateur ARM64.

1. Télécharger l'installateur graphique depuis <https://github.com/devkitPro/installer/releases/latest>.
   Le fichier s'appelle `devkitProInstaller-x64.exe` (ou similaire).
2. L'exécuter avec les permissions d'administrateur. Chemin par défaut : `C:\devkitPro`. Accepter tout.
3. Ouvrir **devkitPro MSYS2** depuis le menu Démarrer. Ce shell définit déjà `DEVKITPRO=/opt/devkitpro`.
4. Mettre à jour pacman. S'il demande de fermer la fenêtre, la fermer, en ouvrir une autre et répéter :

   ```
   pacman -Syu --needed
   ```

5. Installer le groupe Switch. Il fournit `devkitA64`, `libnx`, `switch-tools` et `switch-examples` :

   ```
   pacman -S --needed switch-dev
   ```

6. Vérifier. Les quatre commandes doivent répondre :

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   Attendu : `/opt/devkitpro`, une version de GCC 14 ou plus, les trois lignes de `pacman -Q`, et le
   fichier `switch_rules`.

## 2. Compiler Cpp-Snake-NX

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

Le fichier `Cpp-Snake-NX.nro` apparaît dans ce même dossier. Son nom vient du nom du dossier
(`TARGET := $(notdir $(CURDIR))` dans son Makefile). Si vous clonez dans un autre dossier, le `.nro` change de
nom.

## 3. Compiler hello-world

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

Le fichier `hello-world.nro` est produit. C'est l'exemple officiel : console de texte et sortie avec Plus.

## 4. Copier dans fixtures et mesurer les hashes

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

Écrire `tests/fixtures/EXPECTED.txt` avec ce format et le committer :

```
# F0 fixtures. Un .nro par ligne : sha256, taille en octets, nom.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <version de aarch64-none-elf-gcc>
libnx=<sortie de pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

Les hashes viennent de cette chaîne d'outils. Si la version de devkitA64 ou de libnx change, le `.nro` peut
changer : on recompile et on met à jour `EXPECTED.txt` avec la nouvelle version.

## 5. Captures de référence dans Eden

Eden est déjà installé : `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, version v0.2.1,
firmware 22.1.0.

1. Ouvrir Eden.
2. `File` → `Add New Game Directory...` et choisir
   `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures`.
3. Lancer `hello-world.nro`. Il doit afficher le texte dans la console et quitter avec Plus.
4. Lancer `Cpp-Snake-NX.nro`. Il doit afficher le plateau avec `#`, le serpent `O` et le fruit `F`.
   Déplacer avec le D-pad. Perdre volontairement pour voir `Game over!`.
5. Enregistrer les captures avec `Win+Shift+S` dans `android/docs/capturas-f0/`, en PNG :

   | Fichier | Ce qui doit être visible |
   | --- | --- |
   | `hello-world.png` | le texte de la console, sans déchets ni couleurs inversées |
   | `snake-01-tablero.png` | plateau 80x45 avec cadre de `#`, serpent vert et fruit |
   | `snake-02-game-over.png` | `Game over!`, le score et la ligne Plus/Minus |

Les trois captures sont commitées : c'est la référence à laquelle on compare le cœur.

## 6. Garder les .nro hors de l'APK et du commit

C'est déjà configuré dans le `.gitignore` de la racine :

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

Vérification, avec les fichiers déjà copiés :

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # ne doit lister aucun .nro
```

`git check-ignore` doit imprimer la règle qui l'ignore. S'il n'imprime rien, la règle n'est pas
active.

Pour l'APK : les fixtures sont dans `tests/fixtures`, hors de `android/`. Gradle n'emballe que
`android/app/src/main/{res,assets}`, il ne les voit donc pas. Deux règles pour ne pas le casser :

- Ne pas copier de `.nro` dans `android/app/src/main/assets`.
- Après avoir construit l'APK, confirmer : `unzip -l app-debug.apk | grep -i "\.nro"` ne renvoie rien.

## 7. Terminé quand

- [ ] `pacman -Q libnx` répond avec une version.
- [ ] Les deux `.nro` existent dans `tests/fixtures/`.
- [ ] `EXPECTED.txt` contient les deux hashes et les versions.
- [ ] Les trois captures sont dans `android/docs/capturas-f0/`.
- [ ] `git status` n'affiche pas de `.nro`.
- [ ] `unzip -l` de l'APK n'affiche pas de `.nro`.

Sont commités : `EXPECTED.txt`, les trois captures et ce document. Les `.nro` restent sur le PC.

## 8. En cas de problème

| Symptôme | Cause | Correction |
| --- | --- | --- |
| `DEVKITPRO is not set` | les commandes ont tourné dans Git Bash | utiliser le shell devkitPro MSYS2 |
| `pacman: command not found` | l'installateur de devkitPro n'a pas été installé | répéter l'étape 1 |
| `switch_rules: No such file` | le groupe `switch-dev` manque | `pacman -S --needed switch-dev` |
| Le `.nro` n'apparaît pas avec le nom attendu | `TARGET` prend le nom du dossier | cloner avec le nom exact ou renommer le `.nro` |
| Eden n'affiche pas le jeu | le dossier pointe ailleurs | `Add New Game Directory` vers `tests/fixtures` |
| Le hash ne correspond pas à `EXPECTED.txt` | autre version de devkitA64 ou libnx | noter la nouvelle version et mettre à jour `EXPECTED.txt` |
