# Kuro

Kuro is a Nintendo Switch emulator for Android based on Eden/yuzu, with its own interface inspired by Nintendo Switch.

[Español](README.md) | **English** | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## Features

- Custom Home Menu with game carousel, controller indicators and quick shortcuts.
- Nintendo Switch-style settings: appearance, language, controls, emulation, graphics, audio and data.
- Own icon set and visual identity in the Home Menu and Settings, instead of Material icons.
- Settings and player controls screens migrated to Jetpack Compose.
- Device profiles to automatically optimize performance for your phone.
- GPU driver management, including Turnip support on Adreno GPUs.
- Graphics settings: GPU accuracy, resolution, scaling filters, FSR/SGSR, anti-aliasing and shader cache.
- Controller and Joy-Con support, rumble, gyroscope and input overlay.
- Performance overlay, post-processing effects, frame generation and upscaling.
- Automatic search for `prod.keys`, firmware and ROM folders.
- Diagnostics export (version, device, GPU, configuration and logs, including the main `kuro_log.txt` log) to report problems.
- Built-in gallery for screenshots saved by Kuro.
- Translations into Spanish, German, English and other languages.

## Requirements

- Android 13 or newer.
- `arm64-v8a` device.
- Your own `prod.keys` and Nintendo Switch firmware files. Kuro does not include keys, firmware or games.

## Installation

Download the latest APK from [Releases](https://github.com/earenbaz80/Kuro/releases/latest) and install it on your phone.

## Build

Full instructions to build the Kuro APK are in [`android/BUILD_KURO_APK.en.md`](android/BUILD_KURO_APK.en.md).

Quick start:

```bash
android/scripts/build-kuro-apk.sh
```

If the native libraries are already built and you only changed Kotlin, resources or the interface:

```bash
android/scripts/build-kuro-apk-fast.sh
```

This repo is a fork of Eden: Eden's code and the app are already included, so there is no need to clone Eden or apply patches. The APK is written to `src/android/app/build/outputs/apk/mainline/release/Kuro.apk`. The current APK uses version `1.1.2`. To prepare a new version: `android/scripts/release-kuro.sh <version>`.

## Structure

- `android/BUILD_KURO_APK.en.md`: complete APK build guide.
- `android/scripts/`: scripts to build the APK, prepare a release and the diagnostic tools.
- `android/switchui/`: Compose library with Kuro's interface screens.
- `android/switchui-demo/`: interface demo with sample data.
- `android/hid-probe/`: diagnostic tool for HID controllers.
- `src/`: Eden's code; `src/android/app` is the Kuro app.
- `README.eden.md`: original Eden README.
- `web/`: previous web prototype of the interface.

## Documentation

- [Android documentation](android/README.en.md)
- [APK build guide](android/BUILD_KURO_APK.en.md)
- [Kuro HID probe](android/hid-probe/README.en.md)
- [Real Joy-Con rumble from Android](android/docs/RUMBLE_JOYCON_ANDROID.en.md)
- [F0 test bench](android/docs/F0_BANCO_DE_PRUEBAS.en.md)
- [F0 fixtures](tests/fixtures/README.en.md)

## Credits and license

Kuro is distributed under the **GPL-3.0** license. It preserves the licenses and credits of Eden/yuzu and the open-source projects that make the emulator possible. Eden's code is included as a fork; its license and credits are in `LICENSE.txt`, `LICENSES/` and `README.eden.md`.

See [`LICENSE`](LICENSE) for the full license text.
