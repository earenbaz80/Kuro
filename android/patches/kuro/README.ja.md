# Kuro 用ビルドパッチ

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | **日本語** | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Eden は、このマシンの Android で正しくビルドと動作をするためにいくつかの修正が必要です。パッチ 0001 と 0002 はビルドと診断用です。0003、0004、0005、0007、0008 は性能、プロファイル名、ネイティブ層、最適化を扱います。`0009-kuro-app.patch` は Eden 上に Kuro アプリ全体を追加します。

すべてのパッチは Eden のコミット `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` 向けに作られています。

## `0001-build-fixes.patch`

1. `CMakeLists.txt`: ターゲット `boost_heap`、`boost_icl`、`boost_asio`、`boost_process` にコンパイルオプションを設定する 4 行が、`if (TARGET ...)` の中に入ります。これがないと、Boost パッケージがこれらのターゲットを作らないときに CMake が中断します。
2. `CMakeModules/CPMUtil.cmake`: パッケージの展開が終わると、Eden は展開したフォルダをリネームします。Windows ではこのリネームが `Access is denied` で失敗し、パッケージが空になります。コピーに置き換えました。

## `0002-crash-handler.patch` — 診断 APK

通常の APK には必要ありません。`-DKURO_CRASH_HANDLER=ON` でビルドしない限り、ハンドラーは無効です（`android/scripts/build-kuro-diagnostic.sh` が有効にします）。例外は `arm_nce.cpp` の修正で、こちらは常にコンパイルされます。

1. `src/android/app/src/main/jni/crash_handler.cpp`（新規ファイル）: シグナルハンドラーで、トレースを `KuroCrash` タグで logcat に、アプリフォルダの `kuro_crash.log` に書き込みます。ライブラリのコンストラクターからインストールされ、libc の `sigaction` を直接呼びます。ART が `sigaction` を置き換え、Eden はその置き換えを避けるためです。自分のものでない障害は以前のハンドラー（ART または debuggerd）に転送します。
2. `src/android/app/src/main/jni/CMakeLists.txt`: そのファイルを追加し、オプションが有効なとき `yuzu-android` と `core` に `KURO_CRASH_HANDLER` を定義します。
3. `src/core/arm/nce/arm_nce.cpp`: Eden がアラインメント障害ハンドラーをインストールするとき、`SIGBUS` の以前のアクション（`&g_orig_bus_action`）を保存するようになりました。以前は `nullptr` を渡していたため、アラインメントハンドラーがヌルポインターを呼び出し、プロセスが `SIGSEGV` で死んでいました。実際の修正で、通常の APK にもコンパイルされます。

## `0003-upload-subblock.patch` — 高速ロード

`src/video_core/engines/engine_upload.cpp` の性能修正です。「block linear」（非線形）テクスチャのアップロードで、Eden はアップロードが 1 行だけでもサーフェス全体を読み書きしていました。Police Stories は 64 MB のテクスチャを 1 行ずつアップロードするため、以前のコードでは各行が 64 MB を往復コピーしていました（合計 500 GB 以上）。今はアップロードが触れるブロックだけを読み書きします（1 行あたり 2 MB）。端末でのロードが約 100 秒から約 20 秒に短くなります。描画結果は変わりません。常にコンパイルされます。

## `0004-kuro-profile-name.patch` — デフォルトプロファイル

新規インストールでは、プロファイル管理を開くまでネイティブコードがプロファイルを `Eden` という名前で作っていました。今はデフォルトプロファイルを作る 4 箇所の呼び出し（`native.cpp`、`acc/profile_manager.cpp`、`acc/acc.cpp`）が `Kuro` を使います。常にコンパイルされます。

## `0005-kuro-native-fixes.patch` — Android 層の堅牢化

1. `native.cpp`: プロファイルのリネーム時に `profile.username` へ最大 32 バイトの UTF-8 をコピーし、配列をオーバーフローしません。
2. `native.cpp`: `EmulationSession` はサーフェスを変える前に以前のネイティブウィンドウを解放し、ドライバー/モデルの問い合わせは失敗しても一時的な `ANativeWindow` を解放します。
3. `native.cpp`: Vulkan のプロパティと frame generation の対応は一度だけ問い合わせて共有し、ドライバー情報と GPU モデルもドライバーパスごとにキャッシュします。
4. `native_input.cpp`: `onReadNfcTag` と `connectControllersImpl` の JNI 配列、および `getInputDevices` と `getInputProfileNames` のローカル参照を解放します。
5. `AndroidManifest.xml` とバックアップ規則: バックアップを無効にし、すべてのコピー/転送領域を除外します。キー、プロファイル、セーブデータ、設定が含まれるためです。

## `0007-kuro-media-android-perf.patch` — Android でのシェーダー、テクスチャ、オーディオ

1. `audio_core/sink/sdl3_sink.cpp`: Android では SDL3 の AAudio ドライバー（ゲームロール）を使い、OpenSL ES とデフォルトドライバーをフォールバックとして残します。
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` と `vulkan_device.cpp`: パイプラインキャッシュのバッファーは初期化せずに確保し、閉じる前に保留中のシリアライズを待ち、ロード進捗の通知を約 100 回に制限します。また Vulkan パイプラインキャッシュのロードメッセージを修正します。
3. `android/app/src/main/jni/android_settings.h`: パイプラインワーカーのデフォルト値を 2 から 4 に増やします。
4. `texture_cache/texture_cache.h` と `vk_texture_cache.{h,cpp}`: Android ではテクスチャメモリの上限を下げ、一時 MSAA 画像の保持時間を短くし、画像破棄時に混合サンプルの一時カラービューを解放し、ストレージビューを使用時にだけ作ります。

## `0008-debug-native-optimization.patch` — Debug APK の性能

`src/android/app/build.gradle.kts`: `debug` ビルドタイプは C++ を最適化なし（`-O0`）でコンパイルしていました。今は CMake に `-DCMAKE_CXX_FLAGS_DEBUG=-O2` と `-DCMAKE_C_FLAGS_DEBUG=-O2` を渡します。`release` ビルドはもともと最適化を使います。`-O0` では Rabbids が 5 FPS で動き、Zelda は約 60 秒で SIGSEGV で閉じていました。`-O2` では Rabbids が 30 FPS に達し、Zelda はロゴを越えて閉じません。

コアの性能変更（ファイバースタック、`CoreTiming`、Dynarmic の待機）と Joy-Con 対応はすでに `vendor/eden` に統合されているため、別のパッチはありません。

## `0009-kuro-app.patch` — Kuro アプリ全体

公開 APK が使う Eden 上の Kuro のすべての変更を適用します。`Home Menu`、Compose の設定、デバイスプロファイル、スクリーンショットギャラリー、オンボーディング、コントローラーテスト、コントローラーと Joy-Con、オーバーレイ、翻訳、オーディオ/テクスチャ/性能の改善、インターフェース設定が含まれます。

パッチは Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` にパッチ `0001`–`0008` を適用した状態への増分です。バイナリファイル（アイコンとアニメーション背景）を含むため、`patch` ではなく `git apply` で適用してください。

## 適用方法

```bash
android/scripts/patch-kuro.sh              # vendor/eden を使う
android/scripts/patch-kuro.sh /otra/ruta   # 別フォルダのチェックアウトを使う
```

スクリプトは適用済みのパッチをスキップするので、何度でも実行できます。

`android/scripts/build-kuro-apk.sh` は必要なら Eden をクローンし、これらのパッチを適用し、このマシンで必要な他の 2 つ（`PATH` の `glslangValidator` と、ダウンロードされない検証レイヤーを飛ばす `-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`）を指定して APK をコンパイルします。

## Eden が変わった場合

パッチが適用できないと、スクリプトはチェックアウトを中途半端にせずエラーで終了します。その場合は新しい Eden 向けにパッチを作り直す必要があります。
