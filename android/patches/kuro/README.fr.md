# Correctifs de compilation pour Kuro

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | **Français** | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Eden a besoin de plusieurs corrections pour compiler et bien fonctionner sous Android sur cette machine. Les correctifs
0001 et 0002 concernent la compilation et le diagnostic ; 0003, 0004, 0005, 0007 et 0008 touchent les performances, le nom du
profil, la couche native et l'optimisation. `0009-kuro-app.patch` ajoute l'application Kuro complète sur Eden.

Tous les correctifs sont faits pour le commit Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6`.

## `0001-build-fixes.patch`

1. `CMakeLists.txt` : les quatre lignes qui ajoutent des options de compilation aux cibles `boost_heap`,
   `boost_icl`, `boost_asio` et `boost_process` sont maintenant dans `if (TARGET ...)`. Sans cela, CMake
   s'arrête quand le paquet Boost ne crée pas ces cibles.
2. `CMakeModules/CPMUtil.cmake` : après avoir décompressé un paquet, Eden renomme le dossier
   extrait. Sous Windows, ce renommage échoue avec `Access is denied` et le paquet reste vide. Il a été
   remplacé par une copie.

## `0002-crash-handler.patch` — APK de diagnostic

Inutile pour l'APK normal : le gestionnaire reste désactivé si on ne compile pas avec
`-DKURO_CRASH_HANDLER=ON` (il est activé par `android/scripts/build-kuro-diagnostic.sh`). La correction de
`arm_nce.cpp` fait exception : elle est toujours compilée.

1. `src/android/app/src/main/jni/crash_handler.cpp` (nouveau fichier) : gestionnaire de signaux qui écrit
   la trace dans logcat avec l'étiquette `KuroCrash` et dans `kuro_crash.log` dans le dossier de l'application. Il
   s'installe depuis un constructeur de la bibliothèque et appelle directement `sigaction` de libc, car
   ART remplace `sigaction` et Eden contourne ce remplacement. Il transmet aussi les pannes qui ne sont pas les siennes
   au gestionnaire précédent (ART ou debuggerd).
2. `src/android/app/src/main/jni/CMakeLists.txt` : ajoute le fichier et définit `KURO_CRASH_HANDLER`
   pour `yuzu-android` et `core` quand l'option est activée.
3. `src/core/arm/nce/arm_nce.cpp` : quand Eden installe son gestionnaire de pannes d'alignement, il
   enregistre maintenant l'action précédente de `SIGBUS` (`&g_orig_bus_action`). Avant, il passait `nullptr`, donc le
   gestionnaire d'alignement appelait un pointeur nul et le processus mourait avec `SIGSEGV`. C'est une correction
   réelle et elle est aussi compilée dans l'APK normal.

## `0003-upload-subblock.patch` — chargement rapide

Correction de performance dans `src/video_core/engines/engine_upload.cpp`. Lors des envois de texture
« block linear » (non linéaires), Eden lisait et écrivait toute la surface même si l'envoi ne contenait
qu'une seule ligne. Police Stories envoie une texture de 64 MB ligne par ligne : avec le code précédent, chaque
ligne copiait 64 MB dans les deux sens (plus de 500 GB au total). Maintenant, seuls les
blocs touchés par l'envoi sont lus et écrits (2 MB par ligne). Le chargement passe de ~100 s à ~20 s sur le téléphone. Le
résultat dessiné ne change pas. Toujours compilé.

## `0004-kuro-profile-name.patch` — profil par défaut

Dans une installation neuve, le code natif créait le profil avec le nom `Eden` jusqu'à ce que la
gestion des profils soit ouverte. Maintenant, les quatre appels qui créent le profil par défaut
(`native.cpp`, `acc/profile_manager.cpp` et `acc/acc.cpp`) utilisent `Kuro`. Toujours compilé.

## `0005-kuro-native-fixes.patch` — robustesse de la couche Android

1. `native.cpp` : lors du renommage d'un profil, on copie au maximum 32 octets UTF-8 dans
   `profile.username`, sans déborder du tableau.
2. `native.cpp` : `EmulationSession` libère la fenêtre native précédente au changement de surface et
   les requêtes de pilote/modèle libèrent leur `ANativeWindow` temporaire, même en cas d'échec.
3. `native.cpp` : les propriétés Vulkan et la prise en charge de frame generation sont interrogées une seule
   fois et partagées ; les informations du pilote et le modèle de GPU sont aussi mis en cache par chemin de pilote.
4. `native_input.cpp` : les tableaux JNI de `onReadNfcTag` et `connectControllersImpl` sont libérés, ainsi que
   les références locales de `getInputDevices` et `getInputProfileNames`.
5. `AndroidManifest.xml` et règles de sauvegarde : la sauvegarde est désactivée et tous les
   domaines de copie/transfert sont exclus, car ils contiennent clés, profils, parties et configuration.

## `0007-kuro-media-android-perf.patch` — shaders, textures et audio sur Android

1. `audio_core/sink/sdl3_sink.cpp` : sur Android, le pilote AAudio de SDL3 est utilisé (avec rôle de
   jeu) et OpenSL ES ainsi que le pilote par défaut sont conservés comme solutions de secours.
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` et `vulkan_device.cpp` : les tampons du
   cache de pipelines sont réservés sans être initialisés, la sérialisation en attente est attendue avant
   la fermeture et l'avertissement de progression du chargement est limité à environ 100 avertissements ; le
   message de chargement du cache de pipelines Vulkan est aussi corrigé.
3. `android/app/src/main/jni/android_settings.h` : la valeur par défaut des workers de
   pipelines passe de 2 à 4.
4. `texture_cache/texture_cache.h` et `vk_texture_cache.{h,cpp}` : sur Android, les limites
   de mémoire des textures sont abaissées, la rétention des images MSAA temporaires est raccourcie, le
   cache de couleur temporaire des échantillons mixtes est libéré à la destruction de l'image et les vues de
   stockage ne sont créées qu'à l'usage.

## `0008-debug-native-optimization.patch` — performances de l'APK Debug

`src/android/app/build.gradle.kts` : le type de compilation `debug` compilait le code C++ sans optimisation
(`-O0`). Il passe maintenant `-DCMAKE_CXX_FLAGS_DEBUG=-O2` et `-DCMAKE_C_FLAGS_DEBUG=-O2` à CMake ; la compilation
`release` utilise déjà les optimisations. Avec `-O0`, Rabbids tournait à 5 FPS et Zelda se fermait avec SIGSEGV vers
~60 s ; avec `-O2`, Rabbids atteint 30 FPS et Zelda dépasse le logo sans se fermer.

Les changements de performance du cœur (piles de fibres, `CoreTiming` et attente de Dynarmic) et la
prise en charge des Joy-Con sont déjà intégrés dans `vendor/eden`, ils n'ont donc pas de correctif à part.

## `0009-kuro-app.patch` — application Kuro complète

Applique tous les changements de Kuro sur Eden utilisés par l'APK publié : `Home Menu`, paramètres en
Compose, profils d'appareil, galerie de captures, onboarding, tests de manettes, manettes et
Joy-Con, superpositions, traductions, améliorations audio/textures/performances et réglages de l'interface.

Le correctif est incrémental sur Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` avec les correctifs
`0001`–`0008` déjà appliqués. Il contient des fichiers binaires (icônes et fonds animés), il faut donc
l'appliquer avec `git apply`, pas avec `patch`.

## Comment l'appliquer

```bash
android/scripts/patch-kuro.sh              # utilise vendor/eden
android/scripts/patch-kuro.sh /autre/chemin  # ou une copie dans un autre dossier
```

Le script saute le correctif s'il est déjà appliqué, on peut donc l'exécuter autant de fois que nécessaire.

`android/scripts/build-kuro-apk.sh` clone Eden s'il manque, applique ces correctifs et compile l'APK avec les
deux autres choses nécessaires sur cette machine : `glslangValidator` dans le `PATH` et
`-DYUZU_DOWNLOAD_ANDROID_VVL=OFF` pour sauter les couches de validation, qui ne se téléchargent pas.

## Si Eden change

Un correctif qui ne s'applique pas fait terminer le script en erreur, sans modifier la copie de travail à moitié. Dans ce
cas, il faut refaire le correctif sur le nouvel Eden.
