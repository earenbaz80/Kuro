# Kuro HID probe

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | **日本語** | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Android 17 QPR1（API 37.1）で検証するための最小で独立した Android プローブです:

- `android.hardware.hid.HidManager`、`HidDevice`、`Report`。
- サービス `getSystemService("hid")`、権限 `android.permission.ACCESS_HID`、`canEnumerateDevices()`。
- ワーカースレッドで `getDevices()` による Joy-Con の列挙。
- `open(Executor, OutcomeReceiver)` によるオープン。
- 出力レポート `0x01`（振動を有効にするサブコマンド `0x48 0x01`）と `0x10`（ニュートラルデータと 1 秒のテストパルスで振動だけ）の送信。

Kuro のコードを使わず、Kuro も変更しません。Gradle プロジェクトは独立しています。

## なぜリフレクションを使うか

ローカルの SDK（`compileSdk = 36`）にはまだ `android.hardware.hid.*` が含まれていません。プローブは SDK 36 に対してコンパイルし、API 37.1 のクラスをリフレクションで呼び出します。端末には Android 17 QPR1 の実際の実装と HID サービスが必要です。`SDK_INT` が高いだけでは不十分です。

## ビルドとインストール

リポジトリのルートから、JDK 17 以上と Android SDK を使って実行します:

```bash
export JAVA_HOME="/ruta/al/jdk"
export ANDROID_HOME="/ruta/al/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

出力 APK: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`。

## 端末での使い方

1. **Kuro HID probe** を開きます。
2. **Validar HidManager + ACCESS_HID + Joy-Con** を押します。テストは 1 回で次を確認します:
   - クラス `HidManager`、`HidDevice`、`Report`。
   - サービス `getSystemService("hid")`。
   - 宣言された権限 `ACCESS_HID` と実行時の状態。
   - `canEnumerateDevices()==true`。
   - ワーカースレッドでの `getDevices()`。
   - Bluetooth 経由の Joy-Con `0x057E:0x2006` または `0x057E:0x2007` が少なくとも 1 台。
   最終結果は `RESULTADO VALIDACIÓN: PASS` または `FAIL` として表示されます。
   権限で失敗した場合は手順 3 に進みます。
3. **2. Pedir permiso ACCESS_HID** を押します。システムがダイアログを出す場合は承認します。ダイアログが出ない、または拒否される場合、`ACCESS_HID` は `internal|appop` の保護を持ち、ADB が必要なことがあります:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   もう一度 **Validar HidManager + ACCESS_HID + Joy-Con** を押し、`RESULTADO VALIDACIÓN: PASS` を確認します。詳細を見るには **1. Revisar soporte / permiso** も使います。appop の正確な名前はビルドによって変わります。`pm grant` が失敗したら、コンソールのエラー出力を確認してください。
4. Joy-Con を Bluetooth でペアリングした状態で、**3. Enumerar HID** を押します。すべての HID が一覧表示され、Nintendo デバイス `vendor 0x057E` には開くためのボタンが表示されます:
   - 左 Joy-Con: `0x057E:0x2006`
   - 右 Joy-Con: `0x057E:0x2007`
   - 想定する Bluetooth トランスポート: `5`。
5. **Abrir Joy-Con ...** ボタンを押します。ログに `open() OK` または正確なエラーが表示されます。
6. **Probar rumble (0x01 + 0x10, 1 s)** を押します。プローブは次を行います:
   - `counter`、8 バイトのニュートラル振動、サブコマンド `0x48`、データ `0x01` を含む `Report(0x01, ...)` を送信します。
   - `counter` とテスト振動を含む `Report(0x10, ...)` を 1 秒間、50 ms ごとに送信します。
   - 終了時にニュートラルな `0x10` パケットを送ってモーターを止めます。
7. 手動で止めるときは **Enviar neutral (0x10)**、終了時は **Cerrar dispositivo** を使います。

完全なログは画面と logcat に表示されます:

```bash
adb logcat -s KuroHidProbe
```

## レポートの検証

バイトは 16 進数で記録されます。プローブは文書化された API の形式を使います:

- `Report(int reportId, ByteBuffer data)`: report ID はペイロードと別です。
- `sendOutputReport(report, executor, OutcomeReceiver)`。

想定ペイロード（report ID は含まず、`Report` コンストラクターに渡す形）:

- `0x01` 振動有効化（`48` バイト）: `[counter] + [8B rumble] + [48 01] + 37 bytes en cero`。
- `0x10` 振動のみ（`9` バイト）: `[counter] + [8B rumble]`。
- ニュートラル振動: `00 01 40 40 00 01 40 40`。
- テストパルス: `80 88 20 62 80 88 20 62`（160 Hz + 80 Hz、各バンドの振幅 0.5、両側に複製）。現在のコアの `rumble.cpp` から導出しています。

`sendOutputReport` が OK を返すのに Joy-Con が振動しない場合、次の順で確認します:

1. そのビルドで `Report` が `ByteBuffer` 内に report ID を期待していないか（ログと比較）。
2. Joy-Con が実際にペアリングされ、`0x2006`/`0x2007` であるか。
3. 端末が別のプロセスやシステムによって予約されていないか。
4. まず `MainActivity.kt` の `RUMBLE_STRONG` を変更して、より長いパルスや別の周波数/振幅を試す。

## 範囲と制限

- この環境では実際の Android 17 QPR1 ハードウェアでテストしていません。ここで可能な検証はコンパイルです。
- Kuro 内に振動を実装せず、`android/patches/kuro/` も変更しません。
- 再接続、切断コールバック、入力レポートの読み取りは扱いません。目的は HID API と振動送信を切り分けることです。
- `ACCESS_HID` は内部/appop 保護の権限です。許可の流れは Android 17 QPR1 のビルドによって変わる可能性があります。プローブは常に `canEnumerateDevices()` の実際の状態と、`getDevices()`/`open()`/`sendOutputReport()` のエラーを表示します。
