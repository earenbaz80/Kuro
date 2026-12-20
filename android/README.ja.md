# SwitchOS Android（Kotlin + Jetpack Compose + C++17 NDK）

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | **日本語** | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Web プロトタイプと一緒に生成された Android Studio のネイティブプロジェクトです。

## Eden

- `switchui/`: Compose で作った Switch 風画面（Home Menu と設定）。
- `switchui-demo/`: サンプルデータで画面を確認するための最小アプリ。
- 以前パッチとして適用されていた変更はすでにツリーに適用されています（`main` のタグ `v1.1.2` まで残っています）。
- `scripts/`: `build-kuro-apk.sh` はリポジトリのルート（Eden と Kuro）から Kuro APK 全体をビルドし、`build-kuro-apk-fast.sh` はビルド済みのネイティブライブラリを再利用し、`release-kuro.sh` はバージョン、APK、SHA256SUMS を準備します（`--upload` で GitHub に公開）。
- `BUILD_KURO_APK.md`: Kuro APK をゼロからビルドする完全な手順（スペイン語）。

## UI デモをビルドする（`switchui-demo`）

このフォルダの `settings.gradle.kts` には `:app` だけが含まれます。デモには独自のビルドが `demo-build/` にあり、Eden なしで `switchui` と `switchui-demo` を含めます。

リポジトリのルートから実行するコマンド:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

`GRADLE_USER_HOME` がなくても動きます。空き容量のあるディスクを指定してください。

スクリプトは `android/` のラッパーと次の固定条件を使います:

- Kotlin 1.9.24 と Compose 1.5.14（`demo-build/build.gradle.kts`）。モジュールの `kotlinCompilerExtensionVersion = "1.5.14"` と合うバージョンです。
- Android Gradle Plugin 8.7.2 と Gradle 8.9。
- JDK: `JAVA_HOME`、なければ `vendor/jdk21/jdk-*`、それもなければ `PATH` の `java`。
- SDK: `ANDROID_HOME`、なければ各 OS の標準パス。

出力: `android/demo-build/build/outputs/apk/Kuro-debug.apk`（パッケージ `com.switchos.switchui.demo`、ラベル「Kuro UI demo」）。

Gradle はモジュール名（`switchui-demo`）で APK を作ります。タスク `kuroApk` が `Kuro-debug.apk` としてコピーします。これは `demo-build/build.gradle.kts` にあります。

スクリプトを使わずに手動で同じことをする場合:

```bash
cd android
./gradlew -p demo-build kuroApk
```

将来 Eden からデモをビルドする場合（Eden の設定は両モジュールを含みます）、Eden は Kotlin 1.9.20 を渡します。モジュールのバージョンを 2.0 に変えないでください。Eden のビルドが壊れます。

## 構成
- `app/src/main/cpp/`: C++17 コア（`chip8_core.cpp`、`rom_parser.cpp`、`native_bridge.cpp`、`CMakeLists.txt`）。
- `app/src/main/cpp/emulator_core.hpp`: `IEmulatorCore` インターフェース。すべてのコアが実装し、UI はこれだけを通じて話します。
- `app/src/main/cpp/core_registry.cpp`: コアのテーブル。将来の Switch コアの入口です。
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: Kotlin 側の同じインターフェース、`Chip8Core` のブリッジ、`EmulatorCores` レジストリ。コアの一覧は Kotlin に書かれておらず、JNI の `availableCores()` から取得します。
- `app/src/main/java/com/switchos/emulator/`: Jetpack Compose の Switch インターフェース（`MainActivity.kt`、`SwitchScreens.kt`、`SwitchTheme.kt`）、JNI ブリッジ（`NativeBridge.kt`）、PCM オーディオ（`SwitchAudio.kt`）、コントローラー・ジャイロ・バッテリーの実際の読み取り（`ControllerSensorManager.kt`）。

## Android Studio でビルドする方法
1. `android/` フォルダ全体をダウンロードまたはコピーします。
2. **Android Studio**（Ladybug / Meerkat 以上）で `android/` フォルダを開きます。
3. **SDK Manager -> SDK Tools** で **NDK (Side by side)** と **CMake 3.22.1** がインストールされていることを確認します。
4. Gradle の同期を待ち、**Run** または **Build > Build APK(s)** を押します。
