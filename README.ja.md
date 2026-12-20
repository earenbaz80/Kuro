# Kuro

Kuro は Eden/yuzu をベースにした Android 向け Nintendo Switch エミュレーターで、Nintendo Switch 風の独自インターフェースを備えています。

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | **日本語** | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## 機能

- ゲームのカルーセル、コントローラー表示、クイックショートカットを備えた独自ホームメニュー。
- Material アイコンの代わりに、ホームメニューと設定で独自アイコンと独自のビジュアルデザインを使用。
- 設定とプレイヤー操作画面を Jetpack Compose に移行。
- Nintendo Switch 風の設定: 外観、言語、コントローラー、エミュレーション、グラフィック、オーディオ、データ。
- スマートフォンに合わせてパフォーマンスを自動最適化するデバイスプロファイル。
- Adreno GPU の Turnip に対応した GPU ドライバー管理。
- グラフィック設定: GPU 精度、解像度、スケーリングフィルター、FSR/SGSR、アンチエイリアス、シェーダーキャッシュ。
- コントローラーと Joy-Con、振動、ジャイロ、入力オーバーレイに対応。
- パフォーマンスオーバーレイ、ポストプロセス効果、フレーム生成、アップスケーリング。
- Kuro が保存したスクリーンショット用の内蔵ギャラリー。
- 診断エクスポート（バージョン、端末、GPU、設定と、主要ログ `kuro_log.txt` を含むログ）で問題を報告可能。
- スペイン語、ドイツ語、英語などの多言語翻訳。

## 要件

- Android 13 以上。
- `arm64-v8a` 端末。
- ご自身の `prod.keys` と Nintendo Switch ファームウェア。Kuro にキー、ファームウェア、ゲームは含まれません。

## インストール

[Releases](https://github.com/earenbaz80/Kuro/releases/latest) から最新の APK をダウンロードして、スマートフォンにインストールしてください。

## ビルド

Kuro APK の詳しいビルド手順は [`android/BUILD_KURO_APK.ja.md`](android/BUILD_KURO_APK.ja.md) にあります。

クイックスタート:

```bash
android/scripts/build-kuro-apk.sh
```

ネイティブライブラリが既にビルド済みで、Kotlin、リソース、インターフェースだけを変更した場合:

```bash
android/scripts/build-kuro-apk-fast.sh
```

このリポジトリは Eden のフォークで、Eden のコードとアプリはすでに含まれているため、Eden のクローンやパッチの適用は不要です。APK は `src/android/app/build/outputs/apk/mainline/release/Kuro.apk` に出力されます。リリース v1.1.2 はバージョン `1.1.2` を使用します。

## 構成

- `android/BUILD_KURO_APK.ja.md`: APK の完全なビルドガイド。
- `android/scripts/`: APK のビルド、リリース準備、診断ツール用スクリプト。
- `android/switchui/`: Kuro の画面を収めた Compose ライブラリ。
- `android/switchui-demo/`: サンプルデータを使った UI デモ。
- `android/hid-probe/`: HID コントローラー用の診断ツール。
- `src/`: Eden のコード。`src/android/app` が Kuro アプリです。
- `README.eden.md`: Eden の元の README。
- `web/`: 以前の Web プロトタイプ。

## ドキュメント

- [Android ドキュメント](android/README.ja.md)
- [Kuro APK のビルドガイド](android/BUILD_KURO_APK.ja.md)
- [Kuro HID プローブ](android/hid-probe/README.ja.md)
- [Android から Joy-Con を実際に振動させる](android/docs/RUMBLE_JOYCON_ANDROID.ja.md)
- [F0 テストベンチ](android/docs/F0_BANCO_DE_PRUEBAS.ja.md)
- [F0 fixtures](tests/fixtures/README.ja.md)

## クレジットとライセンス

Kuro は **GPL-3.0** ライセンスで配布されています。Eden/yuzu およびエミュレーターを支えるオープンソースプロジェクトのライセンスとクレジットを保持します。Eden のコードはフォークとして含まれており、ライセンスとクレジットは `LICENSE.txt`、`LICENSES/`、`README.eden.md` にあります。

ライセンス全文は [`LICENSE`](LICENSE) を参照してください。
