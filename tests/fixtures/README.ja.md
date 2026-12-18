# F0 fixtures

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | **日本語** | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

ローカルフォルダです。テスト用の `.nro` はここに置き、**コミットしません**。

- ルートの `.gitignore` が `*.nro`、`*.elf`、`*.nacp`、`build/`、`manifest.txt` を無視します。
- フォルダは `android/` の外にあるため、Gradle が APK に入れることはありません。

## ランブック実行後に期待される内容

| ファイル | 出典 |
| --- | --- |
| `Cpp-Snake-NX.nro` | `CompSciOrBust/Cpp-Snake-NX` のビルド |
| `hello-world.nro` | `switchbrew/switch-examples/graphics/printing/hello-world` のビルド |
| `EXPECTED.txt` | 計測したハッシュとツールチェーンのバージョン。これはコミットします |

完全な手順: `android/docs/F0_BANCO_DE_PRUEBAS.ja.md`。
