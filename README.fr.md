# Kuro

Kuro est un émulateur Nintendo Switch pour Android basé sur Eden/yuzu, avec sa propre interface inspirée de la Nintendo Switch.

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | **Français** | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## Fonctionnalités

- Menu d'accueil personnalisé avec carrousel de jeux, indicateurs de manettes et raccourcis rapides.
- Icônes et identité visuelle propres dans le menu d'accueil et les paramètres, à la place des icônes Material.
- Paramètres et écrans de contrôles des joueurs migrés vers Jetpack Compose.
- Paramètres dans le style Nintendo Switch : apparence, langue, contrôles, émulation, graphismes, audio et données.
- Profils d'appareil pour optimiser automatiquement les performances selon votre téléphone.
- Gestion des pilotes GPU, avec prise en charge de Turnip sur les GPU Adreno.
- Paramètres graphiques : précision du GPU, résolution, filtres de mise à l'échelle, FSR/SGSR, anticrénelage et cache de shaders.
- Prise en charge des manettes et Joy-Con, vibrations, gyroscope et superposition des commandes.
- Superposition des performances, effets de post-traitement, génération d'images et mise à l'échelle.
- Galerie intégrée pour les captures enregistrées par Kuro.
- Export du diagnostic (version, appareil, GPU, configuration et journaux, dont le journal principal `kuro_log.txt`) pour signaler les problèmes.
- Traductions en espagnol, allemand, anglais et d'autres langues.

## Prérequis

- Android 13 ou version ultérieure.
- Appareil `arm64-v8a`.
- Vos propres fichiers `prod.keys` et microprogramme Nintendo Switch. Kuro n'inclut ni clés, ni microprogramme, ni jeux.

## Installation

Téléchargez l'APK le plus récent depuis la section [Releases](https://github.com/earenbaz80/Kuro/releases/latest) et installez-le sur votre téléphone.

## Compilation

Les instructions complètes pour compiler l'APK Kuro se trouvent dans [`android/BUILD_KURO_APK.fr.md`](android/BUILD_KURO_APK.fr.md).

Démarrage rapide :

```bash
android/scripts/build-kuro-apk.sh
```

Si les bibliothèques natives sont déjà compilées et que vous n'avez modifié que Kotlin, les ressources ou l'interface :

```bash
android/scripts/build-kuro-apk-fast.sh
```

L'APK est généré dans `vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk`. La release v1.1.2 utilise la version `1.1.2`.

## Structure

- `android/BUILD_KURO_APK.fr.md` : guide complet de compilation de l'APK.
- `android/patches/kuro/` : correctifs de compilation et de performance pour Eden.
- `android/scripts/` : scripts pour appliquer les correctifs et compiler l'APK.
- `android/switchui/` : bibliothèque Compose contenant les écrans de Kuro.
- `android/switchui-demo/` : démo de l'interface avec des données d'exemple.
- `android/hid-probe/` : outil de diagnostic pour les manettes HID.
- `vendor/eden/` : copie locale d'Eden, dépôt séparé non versionné dans ce dépôt.

## Documentation

- [Documentation Android](android/README.fr.md)
- [Guide de compilation de l'APK](android/BUILD_KURO_APK.fr.md)
- [Correctifs de compilation pour Kuro](android/patches/kuro/README.fr.md)
- [Sonde HID Kuro](android/hid-probe/README.fr.md)
- [Rumble réel sur les Joy-Con depuis Android](android/docs/RUMBLE_JOYCON_ANDROID.fr.md)
- [Banc de tests F0](android/docs/F0_BANCO_DE_PRUEBAS.fr.md)
- [Fixtures F0](tests/fixtures/README.fr.md)

## Crédits et licence

Kuro est distribué sous licence **GPL-3.0**. Il conserve les licences et crédits d'Eden/yuzu et des projets open source qui rendent l'émulateur possible.

Consultez [`LICENSE`](LICENSE) pour le texte complet de la licence.
