# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | **Français** | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Projet Android Studio natif généré avec le prototype web.

## Eden

- `switchui/` : nos écrans Switch en Compose (Home Menu et Paramètres).
- `switchui-demo/` : application minimale pour voir ces écrans avec des données d'exemple.
- Les changements qui étaient auparavant appliqués sous forme de correctifs sont déjà appliqués dans l'arbre (ils sont restés dans `main` jusqu'au tag `v1.1.2`).
- `scripts/` : `build-kuro-apk.sh` construit l'APK Kuro complet depuis la racine du dépôt (Eden et Kuro), `build-kuro-apk-fast.sh` réutilise les bibliothèques natives déjà compilées, et `release-kuro.sh` prépare la version, l'APK et `SHA256SUMS` (avec `--upload`, publie sur GitHub).
- `BUILD_KURO_APK.md` : étapes complètes pour compiler l'APK de Kuro à partir de zéro (en espagnol).

## Compiler la démo de l'interface (`switchui-demo`)

Le `settings.gradle.kts` de ce dossier n'inclut que `:app`. La démo a sa propre
compilation dans `demo-build/`, qui inclut `switchui` et `switchui-demo` sans Eden.

Commande, depuis la racine du dépôt :

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

Sans `GRADLE_USER_HOME`, cela fonctionne aussi ; indiquez simplement un disque avec de l'espace.

Le script utilise le wrapper de `android/` et ces données fixes :

- Kotlin 1.9.24 et Compose 1.5.14, dans `demo-build/build.gradle.kts`. Ce sont les versions
  qui correspondent au `kotlinCompilerExtensionVersion = "1.5.14"` des modules.
- Android Gradle Plugin 8.7.2 et Gradle 8.9.
- JDK : `JAVA_HOME`, sinon `vendor/jdk21/jdk-*`, sinon le `java` du PATH.
- SDK : `ANDROID_HOME`, sinon le chemin habituel de chaque système.

Sortie : `android/demo-build/build/outputs/apk/Kuro-debug.apk`
(paquet `com.switchos.switchui.demo`, étiquette « Kuro UI demo »).

Gradle nomme l'APK comme le module (`switchui-demo`). Une tâche `kuroApk` le
copie sous `Kuro-debug.apk` ; elle se trouve dans `demo-build/build.gradle.kts`.

La même chose à la main, sans le script :

```bash
cd android
./gradlew -p demo-build kuroApk
```

Si un jour la démo est compilée depuis Eden (les paramètres d'Eden incluent déjà les deux
modules), Eden lui passe son Kotlin 1.9.20. Ne changez pas la version des modules vers 2.0 :
cela casse la compilation d'Eden.

## Structure
- `app/src/main/cpp/` : cœur C++17 (`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp` : interface `IEmulatorCore`. Tout cœur l'implémente et l'interface utilisateur ne parle qu'avec elle.
- `app/src/main/cpp/core_registry.cpp` : table des cœurs. C'est le point d'entrée du futur cœur Switch.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt` : la même interface en Kotlin, le pont de `Chip8Core` et le registre `EmulatorCores`. La liste des cœurs n'est plus écrite en Kotlin : elle vient de `availableCores()` via JNI.
- `app/src/main/java/com/switchos/emulator/` : interface Switch en Jetpack Compose (`MainActivity.kt`, `SwitchScreens.kt`, `SwitchTheme.kt`), pont JNI (`NativeBridge.kt`), audio PCM (`SwitchAudio.kt`) et lecture réelle des manettes/gyroscope/batterie (`ControllerSensorManager.kt`).

## Comment compiler dans Android Studio
1. Téléchargez ou copiez le dossier `android/` complet.
2. Ouvrez le dossier `android/` avec **Android Studio** (Ladybug / Meerkat ou plus récent).
3. Dans **SDK Manager -> SDK Tools**, vérifiez que **NDK (Side by side)** et **CMake 3.22.1** sont installés.
4. Attendez la synchronisation Gradle et appuyez sur **Run** ou **Build > Build APK(s)**.
