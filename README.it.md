# Kuro

Kuro è un emulatore Nintendo Switch per Android basato su Eden/yuzu, con un'interfaccia propria ispirata a Nintendo Switch.

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | **Italiano** | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## Funzionalità

- Menu iniziale personalizzato con carosello dei giochi, indicatori dei controller e scorciatoie rapide.
- Icone e identità visiva proprie nel menu iniziale e nelle impostazioni, al posto delle icone Material.
- Impostazioni e schermate dei controlli dei giocatori migrate a Jetpack Compose.
- Impostazioni in stile Nintendo Switch: aspetto, lingua, controlli, emulazione, grafica, audio e dati.
- Profili del dispositivo per ottimizzare automaticamente le prestazioni in base al telefono.
- Gestione dei driver GPU, incluso il supporto Turnip sulle GPU Adreno.
- Impostazioni grafiche: precisione GPU, risoluzione, filtri di ridimensionamento, FSR/SGSR, anti-aliasing e cache degli shader.
- Supporto per controller e Joy-Con, vibrazione, giroscopio e overlay di input.
- Overlay delle prestazioni, effetti di post-elaborazione, generazione dei frame e upscaling.
- Galleria integrata per gli screenshot salvati da Kuro.
- Esportazione diagnostica (versione, dispositivo, GPU, configurazione e registri, incluso il registro principale `kuro_log.txt`) per segnalare problemi.
- Traduzioni in spagnolo, tedesco, inglese e altre lingue.

## Requisiti

- Android 13 o versioni successive.
- Dispositivo `arm64-v8a`.
- I tuoi file `prod.keys` e firmware Nintendo Switch. Kuro non include chiavi, firmware o giochi.

## Installazione

Scarica l'APK più recente dalla sezione [Releases](https://github.com/earenbaz80/Kuro/releases/latest) e installalo sul tuo telefono.

## Compilazione

Le istruzioni complete per compilare l'APK di Kuro sono in [`android/BUILD_KURO_APK.it.md`](android/BUILD_KURO_APK.it.md).

Avvio rapido:

```bash
android/scripts/build-kuro-apk.sh
```

Se le librerie native sono già compilate e hai modificato solo Kotlin, risorse o interfaccia:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Questo repo è un fork di Eden: il codice di Eden e l'app sono già inclusi, quindi non serve clonare Eden né applicare patch. L'APK viene salvato in `src/android/app/build/outputs/apk/mainline/release/Kuro.apk`. La release v1.1.2 usa la versione `1.1.2`.

## Struttura

- `android/BUILD_KURO_APK.it.md`: guida completa alla compilazione dell'APK.
- `android/scripts/`: script per compilare l'APK, preparare una release e gli strumenti di diagnostica.
- `android/switchui/`: libreria Compose con le schermate di Kuro.
- `android/switchui-demo/`: demo dell'interfaccia con dati di esempio.
- `android/hid-probe/`: strumento di diagnostica per controller HID.
- `src/`: codice di Eden; `src/android/app` è l'app Kuro.
- `README.eden.md`: README originale di Eden.
- `web/`: precedente prototipo web dell'interfaccia.

## Documentazione

- [Documentazione Android](android/README.it.md)
- [Guida alla compilazione dell'APK](android/BUILD_KURO_APK.it.md)
- [Sonda HID Kuro](android/hid-probe/README.it.md)
- [Rumble reale sui Joy-Con da Android](android/docs/RUMBLE_JOYCON_ANDROID.it.md)
- [Banco di prova F0](android/docs/F0_BANCO_DE_PRUEBAS.it.md)
- [Fixture di F0](tests/fixtures/README.it.md)

## Crediti e licenza

Kuro è distribuito con licenza **GPL-3.0**. Mantiene le licenze e i crediti di Eden/yuzu e dei progetti open source che rendono possibile l'emulatore. Il codice di Eden è incluso come fork; licenza e crediti sono in `LICENSE.txt`, `LICENSES/` e `README.eden.md`.

Consulta [`LICENSE`](LICENSE) per il testo completo della licenza.
