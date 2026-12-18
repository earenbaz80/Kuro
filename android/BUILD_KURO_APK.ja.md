# Kuro APK をゼロからビルドする

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | [Português (Brasil)](BUILD_KURO_APK.pt-BR.md) | [Русский](BUILD_KURO_APK.ru.md) | **日本語** | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

別のマシンで、当プロジェクトの Home Menu を組み込んだ Kuro APK を作るための完全な手順です。Windows、Linux、macOS で使えます。コマンドは bash で実行します。

## 1. 必要条件

| 項目 | バージョン | 注意 |
| --- | --- | --- |
| JDK | 21 | Eden の Gradle は Java 25 と 26 を拒否します。バージョンを表示して中断します。 |
| Android SDK | `platforms;android-36` | プロジェクトの `compileSdk` です。 |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | `app/build.gradle.kts` が要求するバージョンです。 |
| CMake | `3.31.6` | `app/build.gradle.kts` が要求するバージョンです。 |
| glslangValidator | 最近の任意のバージョン | 手順 4 を参照してください。 |
| ディスク | 約 20 GB | クローン、依存関係、ネイティブビルドで容量を使います。 |

SDK パッケージのインストールです。`sdkmanager` は SDK の `cmdline-tools/latest/bin` にあります。

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # 初回のみ。すべて承認する
```

Temurin の JDK 21 を使います。Adoptium からお使いの OS 用の zip をダウンロードし、`vendor/jdk21` に展開してください。

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

`vendor/jdk21/jdk-21.../` に配置されます。`.gitignore` はすでにこのフォルダを除外しています。

## 2. 固定したコミットで Eden をクローンする

パッチは Eden のコミット `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` 向けに作られています。次のようにクローンしてください。

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

`vendor/` フォルダはプロジェクトの `.gitignore` に含まれています。別のリポジトリであり、当プロジェクトのリポジトリには混ぜません。

## 3. パッチを適用する

```bash
android/scripts/patch-kuro.sh
```

このスクリプトは `android/patches/kuro/` のすべてのパッチを順番に適用し、すでに適用済みのものはスキップします。

- `0001`–`0002`: ビルド修正（Boost と `CPMUtil.cmake`）および診断ハンドラー。
- `0003`–`0008`: 高速ロード、デフォルトプロファイル、ネイティブ層、メディア性能、Debug ビルドの最適化。
- `0009-kuro-app.patch`: Eden 上の Kuro アプリ全体の変更（`Home Menu`、Compose の設定、デバイスプロファイル、ギャラリー、オンボーディング、コントローラー、オーバーレイ、翻訳、性能）。

パッチが適用できない場合、スクリプトはチェックアウトを中途半端な状態にせず中断します。これは Eden が固定コミットと異なるときに起こります。その場合は新しい Eden 向けにパッチを作り直す必要があります。

## 4. glslang をインストールする

CMake は Vulkan シェーダーを `glslangValidator` でコンパイルし、`PATH` から探します。方法は 2 つあります。

**A. Vulkan SDK。** LunarG からインストールしてください。`glslangValidator` が含まれ、`PATH` に登録されます。

**B. バイナリだけを使う。** Khronos の release 16.7.0 をダウンロードし、プロジェクトのルートから `tools/glslang` に展開してください。ビルドスクリプトは `PATH` にない場合、ここを探します。

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

release にはプログラムが `glslang`（または `glslang.exe`）という名前で入っています。Eden は `glslangValidator` という名前で探すため、コピーします。Linux や macOS では `...-linux-x86_64-release.zip` または `...-macos-universal-release.zip` をダウンロードし、`.exe` を付けずに同じようにコピーしてください。

## 5. 必須の CMake オプション

Vulkan 検証レイヤーのパッケージはうまくダウンロードできず、CMake はコピー時に中断します。次のオプションを Gradle の引数として渡してスキップします。

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

渡し方は `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF` です。

レイヤーはデバッグ用の補助にすぎません。オフにしてもエミュレーターの動作は変わりません。

## 6. ビルドする

まとめて実行する場合:

```bash
android/scripts/build-kuro-apk.sh
```

スクリプトは固定した Eden のコミットがなければダウンロードし、パッチを適用し、SDK のパスを `local.properties` に書き込み、glslang、JDK 21、SDK を探してビルドします。標準以外のパスを使う場合は `EDEN_DIR`、`GLSLANG_DIR`、`JAVA_HOME`、`ANDROID_HOME` を指定できます。

手動で行う場合:

```bash
cd vendor/eden/src/android          # ルートから 4 階層下
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

Windows で `ANDROID_HOME` が Git Bash のパス（`/c/...`）になっている場合は、`local.properties` に書き込むときに `cygpath -m` で変換してください。Gradle はその形式を理解しません。

`assembleMainlineRelease` を使い、`assembleRelease` は使わないでください。`assembleRelease` は Eden の 4 つのフレーバーをすべてビルドし、そのうちの 1 つ `chromeOS` は x86_64 です。このフレーバーは `core` ライブラリのリンクに失敗し、ビルド全体を止めます。

パッチ `0008-debug-native-optimization.patch` は Debug ビルドの C++ を `-O2` でコンパイルするようにします。Release ビルドはもともと最適化されます。公開する APK は Release で、初回ビルドには約 20 分かかります。

約 3000 個の C++ ファイルをコンパイルします。初回はマシンによって 40～90 分かかります。

APK は次の場所に出力されます:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### ネイティブライブラリを再利用する高速ビルド

C++ を一度以上ビルド済みで、Kotlin、Compose、リソースだけを変更した場合は次を使えます。

```bash
android/scripts/build-kuro-apk-fast.sh
```

このスクリプトは C++ を再コンパイルしません。`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` からライブラリを APK にコピーし、完了前に `libyuzu-android.so` が含まれていることを確認します。そのフォルダが存在しない場合は中断し、`build-kuro-apk.sh` を実行するように表示します。

`assembleMainlineRelease` と一緒に `-x buildCMakeRelease` を手動で使わないでください。Gradle は `libyuzu-android.so` のない APK を作り、起動時にクラッシュします。使う場合は後でライブラリをコピーし、`stripMainlineReleaseDebugSymbols` と `packageMainlineRelease` を実行する必要があります。高速スクリプトはこの処理をすべて行い、結果を検証します。

アプリ名の付いたコピーが隣に作られます: `Kuro.apk`。同じファイルです。Gradle はモジュール名でファイルを作り、スクリプトが最後にコピーします。手動でビルドする場合はコピーされないので、`cp app-mainline-release.apk Kuro.apk` を実行してください。

プロジェクトのルートからの両方のパス:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. インストールする

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

`adb` は SDK の `platform-tools` に含まれています。`PATH` にない場合はフルパスを使ってください。

APK は `arm64-v8a` 専用で、Android 13 以上が必要です（`mainline` フレーバーの `minSdk 33`）。ファームウェアやキーは含みません。Release APK は `versionName` `1.0.0` を使い、デバッグ不可で、`ANDROID_KEYSTORE_FILE` を定義しない場合は `debug.keystore` で署名されます。

**Police Stories のロード時間。** パッチ `0003-upload-subblock.patch` のアップロード修正により、ゲームを開くとロゴとタイトルメニューが Start を押してから約 20 秒で約 60 FPS で表示されます（Adreno 840 を搭載した端末で計測）。以前は 1.5～2 分かかっていました。ロード中、画面が数秒黒くなることがあります。アプリを閉じたり画面を触ったりせず待ってください。

**断続的なオーディオ障害（0x1a80a）。** タイトルが表示される前の約 95 秒でゲームが単独で中止し、エラー `0x1a80a`（`InvalidCmifOutHeader`: モジュール 10、説明 212）が出ることがあります。Eden のホーム画面に戻ります。発生時のトレースを取得するには、診断 APK をインストールして次の 2 つのファイルを読んでください。

```bash
adb logcat -c
# ゲームを開き、障害を待つ
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

中止のトレース（`SetTerminateResult: result=0x1a80a`、`Break: Userspace PANIC!`、`nnSdk` のアドレス）は `files/log/eden_log.txt` にも残ります。場所は `/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/` です。

## 8. 問題が起きた場合

- **`:switchui` の Compose コンパイラーエラー**: `app/build.gradle.kts` は `kotlinCompilerExtensionVersion = "1.5.14"` を固定しています。勝手に変更しないでください。Compose コンパイラーのバージョンは Kotlin のバージョンと一致する必要があります。
- **`Cannot specify compile options for target "boost_..."`**: 手順 3 のパッチが適用されていません。
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: 手順 5 のオプションが不足しています。
- **`Required program glslangValidator not found`**: `PATH` にも `tools/glslang/bin` にもないか、ファイル名が異なります。
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: `JAVA_HOME` を変更してください。
- **`llvm-ar.exe: error: ... No such file or directory`**: `chromeOS` フレーバーをビルドしています。`assembleMainlineRelease` を使ってください。
- **`vendor/eden/.cache/cpm/` のパッケージが空になる**: そのパッケージのフォルダを削除して再ビルドし、再ダウンロードさせてください。

## 9. 診断 APK（root なしでネイティブ障害のトレースを取得）

root のない端末で、ネイティブ障害（ゲーム終了時など）の発生場所を確認するための APK です。通常のビルドでは無効な追加シグナルハンドラーを含む同じ APK です。

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

ハンドラーは `libyuzu-android.so` の読み込み時にインストールされ、各障害を `KuroCrash` タグで logcat に、アプリのデータフォルダ内の `kuro_crash.log` に書き込みます。

```bash
adb logcat -c
# ゲームを開いて終了する、など
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

アドレス（`libyuzu-android.so+0x...`）を関数名に変換するには:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

パッチは `android/scripts/patch-kuro.sh` だけで適用されます（`android/patches/kuro/0002-crash-handler.patch` にあります）。ハンドラーのほかに、パッチは `arm_nce.cpp` の 1 行も修正します。Eden のアラインメント障害ハンドラーが `SIGBUS` の以前のアクションを保存するようになり、以前はヌルポインターで呼び出してプロセスが死んでいました。この修正も通常の APK にコンパイルされます。
