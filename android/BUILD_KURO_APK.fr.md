# Compiler l'APK de Kuro à partir de zéro

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | **Français** | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

Étapes complètes pour créer l'APK de Kuro avec notre Home Menu sur une autre machine. Fonctionne sous Windows,
Linux et macOS. Les commandes s'utilisent dans bash.

## 1. Prérequis

| Élément | Version | Remarque |
| --- | --- | --- |
| JDK | 21 | Le Gradle d'Eden refuse Java 25 et 26. Il s'arrête avec la version comme message. |
| Android SDK | `platforms;android-36` | C'est le `compileSdk` du projet. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | C'est celui que demande `app/build.gradle.kts`. |
| CMake | `3.31.6` | Demandé par `app/build.gradle.kts`. |
| glslangValidator | n'importe quelle version récente | Voir l'étape 4. |
| Disque | environ 20 GB | Le clone, les dépendances et la compilation native pèsent lourd. |

Installation des paquets du SDK. `sdkmanager` se trouve dans `cmdline-tools/latest/bin` du SDK :

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # une seule fois ; acceptez toutes les licences
```

JDK 21 avec Temurin. Téléchargez le zip de votre système depuis Adoptium et décompressez-le dans `vendor/jdk21` :

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

Il se retrouve dans `vendor/jdk21/jdk-21.../`. Le `.gitignore` l'exclut déjà.

## 2. Cloner Eden sur le commit fixé

Les correctifs sont faits pour le commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` d'Eden. Clonez-le
ainsi :

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

Le dossier `vendor/` figure dans le `.gitignore` du projet : c'est un autre dépôt et il n'est pas mélangé au
nôtre.

## 3. Appliquer les correctifs

```bash
android/scripts/patch-kuro.sh
```

Le script applique tous les correctifs de `android/patches/kuro/` dans l'ordre et saute ceux qui sont déjà
appliqués :

- `0001`–`0002` : corrections de compilation (Boost et `CPMUtil.cmake`) et gestionnaire de diagnostic.
- `0003`–`0008` : chargement rapide, profil par défaut, couche native, performances multimédias et optimisation
  de la compilation Debug.
- `0009-kuro-app.patch` : tous les changements de l'application Kuro sur Eden (`Home Menu`, paramètres Compose,
  profils d'appareil, galerie, onboarding, manettes, superpositions, traductions et performances).

Si un correctif ne s'applique pas, le script s'arrête sans laisser la copie de travail à moitié modifiée. Cela
arrive quand Eden n'est pas le commit fixé : il faut refaire les correctifs sur le nouvel Eden.

## 4. Installer glslang

CMake compile les shaders Vulkan avec `glslangValidator`, et le cherche dans le `PATH`. Deux possibilités :

**A. Vulkan SDK.** Installez-le depuis LunarG. Il fournit `glslangValidator` et le place dans le `PATH`.

**B. Uniquement les binaires.** Téléchargez la release 16.7.0 de Khronos et décompressez-la dans `tools/glslang`, depuis la
racine du projet. Le script de compilation le cherche là s'il n'est pas dans le `PATH`.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

La release fournit le programme sous le nom `glslang` (ou `glslang.exe`). Eden l'appelle `glslangValidator`, d'où
la copie. Sous Linux ou macOS, téléchargez `...-linux-x86_64-release.zip` ou `...-macos-universal-release.zip` et
faites la même copie sans le `.exe`.

## 5. Option CMake obligatoire

Le paquet des couches de validation Vulkan ne se télécharge pas correctement et CMake s'arrête en le copiant.
On le contourne avec cette option, passée comme argument à Gradle :

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

Elle se passe ainsi : `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

Les couches ne sont qu'une aide au débogage. Les désactiver ne change rien à l'émulateur.

## 6. Compiler

Tout en une commande :

```bash
android/scripts/build-kuro-apk.sh
```

Le script télécharge le commit fixé d'Eden s'il manque, applique les correctifs, écrit `local.properties` avec le
chemin du SDK, cherche glslang, le JDK 21 et le SDK, puis compile. Il accepte `EDEN_DIR`, `GLSLANG_DIR`,
`JAVA_HOME` et `ANDROID_HOME` si les chemins ne sont pas les habituels.

À la main, c'est ainsi :

```bash
cd vendor/eden/src/android          # quatre niveaux sous la racine
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

Sous Windows, si `ANDROID_HOME` est un chemin Git Bash (`/c/...`), passez-le avec `cygpath -m` lors de
l'écriture de `local.properties`. Gradle ne comprend pas cette forme.

Utilisez `assembleMainlineRelease` et non `assembleRelease`. `assembleRelease` compile les quatre saveurs
d'Eden, dont `chromeOS`, qui est en x86_64. Cette saveur échoue à l'édition de liens de la bibliothèque `core` et
arrête toute la compilation.

Le correctif `0008-debug-native-optimization.patch` fait compiler le C++ avec `-O2` pour la compilation Debug ; la
compilation Release utilise déjà les optimisations. L'APK publié est Release et la première compilation prend environ
20 minutes.

Cela compile environ 3000 fichiers C++. La première fois prend entre 40 et 90 minutes selon la machine.

L'APK se trouve dans :

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Compilation rapide en réutilisant les bibliothèques natives

Si vous avez déjà compilé le C++ au moins une fois et que vous n'avez changé que Kotlin, Compose ou les ressources,
vous pouvez utiliser :

```bash
android/scripts/build-kuro-apk-fast.sh
```

Ce script ne recompile pas le C++. Il copie les bibliothèques de
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` dans l'APK et
vérifie que `libyuzu-android.so` est incluse avant de terminer. Si ce dossier n'existe pas, il s'arrête et
demande d'exécuter `build-kuro-apk.sh`.

N'utilisez pas `-x buildCMakeRelease` à la main avec `assembleMainlineRelease` : Gradle produit un APK sans
`libyuzu-android.so` qui plante à l'ouverture. Si vous le faites, il faut ensuite copier les
bibliothèques, exécuter `stripMainlineReleaseDebugSymbols` et `packageMainlineRelease` ; le script rapide fait déjà
tout cela et valide le résultat.

À côté se trouve une copie nommée comme l'application, `Kuro.apk`. C'est le même fichier : Gradle le
nomme d'après le module et le script le copie à la fin. Si vous compilez à la main, la copie n'est pas créée ;
faites-la vous-même avec `cp app-mainline-release.apk Kuro.apk`.

Chemins des deux fichiers, depuis la racine du projet :

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. Installer

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` est celui de `platform-tools` du SDK. S'il n'est pas dans le `PATH`, utilisez son chemin complet.

L'APK est uniquement `arm64-v8a` et demande Android 13 ou plus (`minSdk 33` de la saveur `mainline`). Il n'inclut ni
microprogramme ni clés. L'APK Release utilise `versionName` `1.0.0`, n'est pas débogable et est signé avec
`debug.keystore` si vous ne définissez pas `ANDROID_KEYSTORE_FILE`.

**Temps de chargement de Police Stories.** Grâce à la correction des envois du correctif
`0003-upload-subblock.patch`, à l'ouverture du jeu les logos et le menu du titre apparaissent à environ 60 FPS
en 20 secondes après avoir appuyé sur Start (mesuré sur un téléphone avec Adreno 840). Avant, cela prenait
entre 1,5 et 2 minutes. Pendant le chargement, l'écran peut rester noir quelques secondes : attendez sans
fermer l'application ni toucher l'écran.

**Panne audio intermittente (0x1a80a).** Parfois le jeu s'arrête seul vers ~95 s, avant que
le titre n'apparaisse, avec l'erreur `0x1a80a` (`InvalidCmifOutHeader` : module 10, description 212). Il revient
à l'écran d'accueil d'Eden. Pour capturer la trace quand cela se produit, installez l'APK de diagnostic et
lisez ces deux fichiers :

```bash
adb logcat -c
# ouvrir le jeu et attendre la panne
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

La trace de l'abandon (`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!` et les adresses
de `nnSdk`) se trouve aussi dans `files/log/eden_log.txt`, dans
`/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/`.

## 8. En cas de problème

- **Erreur du compilateur Compose dans `:switchui`** : `app/build.gradle.kts` fixe
  `kotlinCompilerExtensionVersion = "1.5.14"`. Ne le changez pas seul : le compilateur Compose doit
  correspondre à la version de Kotlin.
- **`Cannot specify compile options for target "boost_..."`** : le correctif de l'étape 3 n'est pas appliqué.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`** : l'option de l'étape 5
  manque.
- **`Required program glslangValidator not found`** : il n'est ni dans le `PATH` ni dans `tools/glslang/bin`,
  ou le fichier ne porte pas ce nom.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`** : changez `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`** : vous compilez la saveur `chromeOS`.
  Utilisez `assembleMainlineRelease`.
- **Un paquet reste vide dans `vendor/eden/.cache/cpm/`** : supprimez ce dossier du paquet et relancez
  la compilation pour qu'il soit téléchargé à nouveau.

## 9. APK de diagnostic (trace des plantages natifs sans root)

Sert à voir où Eden meurt lors d'un plantage natif (par exemple, en sortant d'un jeu) sur un téléphone
sans root. C'est le même APK avec un gestionnaire de signaux supplémentaire, désactivé dans la compilation
normale.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

Le gestionnaire s'installe au chargement de `libyuzu-android.so` et écrit chaque panne dans logcat avec l'étiquette
`KuroCrash` et dans `kuro_crash.log`, dans le dossier de données de l'application :

```bash
adb logcat -c
# ouvrir le jeu, quitter, etc.
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

Pour convertir les adresses (`libyuzu-android.so+0x...`) en noms de fonctions :

```bash
android/scripts/symbolize-crash.sh crash.txt
```

Le correctif s'applique uniquement avec `android/scripts/patch-kuro.sh` (il se trouve dans
`android/patches/kuro/0002-crash-handler.patch`). En plus du gestionnaire, le correctif corrige une ligne de
`arm_nce.cpp` : le gestionnaire de pannes d'alignement d'Eden enregistre maintenant l'action précédente de
`SIGBUS` (avant, il l'appelait avec un pointeur nul et le processus mourait). Cette correction est aussi compilée dans
l'APK normal.
