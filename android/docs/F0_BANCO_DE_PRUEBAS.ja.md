# F0: devkitPro と Eden を使ったテストベンチ

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | **日本語** | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

計画（`PLAN_NUCLEO_SWITCH.md`）のフェーズ F0 のランブックです。すべてこの PC、Windows で行います。

最後に期待される結果:

- `tests/fixtures/Cpp-Snake-NX.nro` と `tests/fixtures/hello-world.nro` がコンパイル済み。
- `tests/fixtures/EXPECTED.txt` にハッシュ、バージョン、日付。
- `android/docs/capturas-f0/` に 3 枚のスクリーンショット。
- `.nro` は APK にもコミットにも含まれない。

## 1. devkitPro をインストールする

コンパイルコマンドは devkitPro のシェルで実行し、Git Bash では実行しません。Git Bash には `DEVKITPRO` も ARM64 コンパイラーもありません。

1. <https://github.com/devkitPro/installer/releases/latest> からグラフィカルインストーラーをダウンロードします。ファイル名は `devkitProInstaller-x64.exe`（または類似）です。
2. 管理者権限で実行します。既定のパスは `C:\devkitPro` です。すべて承認します。
3. スタートメニューから **devkitPro MSYS2** を開きます。このシェルは `DEVKITPRO=/opt/devkitpro` を定義済みです。
4. pacman を更新します。ウィンドウを閉じるよう求められたら閉じ、もう一度開いて繰り返します:

   ```
   pacman -Syu --needed
   ```

5. Switch グループをインストールします。`devkitA64`、`libnx`、`switch-tools`、`switch-examples` が入ります:

   ```
   pacman -S --needed switch-dev
   ```

6. 確認します。4 つのコマンドすべてが応答する必要があります:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   期待値: `/opt/devkitpro`、GCC 14 以上のバージョン、`pacman -Q` の 3 行、ファイル `switch_rules`。

## 2. Cpp-Snake-NX をコンパイルする

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

同じフォルダに `Cpp-Snake-NX.nro` ができます。名前はフォルダ名から取られます（Makefile の `TARGET := $(notdir $(CURDIR))`）。別のフォルダにクローンすると `.nro` の名前が変わります。

## 3. hello-world をコンパイルする

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

`hello-world.nro` ができます。公式のサンプルで、テキストコンソールと Plus での終了を確認できます。

## 4. fixtures にコピーしてハッシュを測る

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

`tests/fixtures/EXPECTED.txt` を次の形式で書き、コミットします:

```
# F0 fixtures. Un .nro por línea: sha256, tamaño en bytes, nombre.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <versión de aarch64-none-elf-gcc>
libnx=<salida de pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

ハッシュはこのツールチェーンでの値です。devkitA64 や libnx のバージョンが変わると `.nro` が変わる場合があります。再コンパイルして新しいバージョンで `EXPECTED.txt` を更新します。

## 5. Eden での参照スクリーンショット

Eden はインストール済みです: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`、バージョン v0.2.1、ファームウェア 22.1.0。

1. Eden を開きます。
2. `File` → `Add New Game Directory...` を選び、`G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures` を選択します。
3. `hello-world.nro` を実行します。コンソールにテキストが表示され、Plus で終了する必要があります。
4. `Cpp-Snake-NX.nro` を実行します。`#` のボード、ヘビの `O`、果物の `F` が表示される必要があります。D-pad で移動します。わざと失敗して `Game over!` を確認します。
5. `Win+Shift+S` でスクリーンショットを PNG として `android/docs/capturas-f0/` に保存します:

   | ファイル | 表示される内容 |
   | --- | --- |
   | `hello-world.png` | コンソールのテキスト。ゴミや反転した色がないこと |
   | `snake-01-tablero.png` | `#` の枠、緑のヘビ、果物がある 80x45 のボード |
   | `snake-02-game-over.png` | `Game over!`、スコア、Plus/Minus の行 |

3 枚のスクリーンショットをコミットします。コアと比較するための参照です。

## 6. .nro を APK とコミットから外しておく

ルートの `.gitignore` に設定済みです:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

ファイルをコピーした後で確認します:

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # ningún .nro debe aparecer
```

`git check-ignore` は無視する規則を出力する必要があります。何も出力しなければ、規則が有効ではありません。

APK について: fixtures は `android/` の外の `tests/fixtures` にあります。Gradle は `android/app/src/main/{res,assets}` だけをパッケージに入れるため、fixtures は見えません。壊さないための 2 つの規則:

- `.nro` を `android/app/src/main/assets` にコピーしない。
- APK を作った後、`unzip -l app-debug.apk | grep -i "\.nro"` が何も返さないことを確認する。

## 7. 完了条件

- [ ] `pacman -Q libnx` がバージョンを返す。
- [ ] 2 つの `.nro` が `tests/fixtures/` にある。
- [ ] `EXPECTED.txt` に 2 つのハッシュとバージョンがある。
- [ ] 3 枚のスクリーンショットが `android/docs/capturas-f0/` にある。
- [ ] `git status` に `.nro` が出ない。
- [ ] APK の `unzip -l` に `.nro` が出ない。

コミットするもの: `EXPECTED.txt`、3 枚のスクリーンショット、この文書。`.nro` は PC に残します。

## 8. 問題が起きた場合

| 症状 | 原因 | 対処 |
| --- | --- | --- |
| `DEVKITPRO is not set` | コマンドを Git Bash で実行した | devkitPro MSYS2 のシェルを使う |
| `pacman: command not found` | devkitPro のインストーラーを入れていない | 手順 1 を繰り返す |
| `switch_rules: No such file` | グループ `switch-dev` がない | `pacman -S --needed switch-dev` |
| `.nro` が期待した名前で出ない | `TARGET` がフォルダ名を使う | 正確な名前でクローンするか `.nro` をリネームする |
| Eden がゲームを一覧に出さない | ディレクトリが別の場所を指している | `Add New Game Directory` を `tests/fixtures` にする |
| ハッシュが `EXPECTED.txt` と一致しない | devkitA64 か libnx の別バージョン | 新しいバージョンを記録し `EXPECTED.txt` を更新する |
