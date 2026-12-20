# root なしで Android から Kuro の Joy-Con を実際に振動させる

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | **日本語** | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

対象: Kuro。日付: 2026 年 12 月 16 日。状態: **現在の端末では調査完了**。

## 1. 結論

現在の端末（Samsung SM-F971B、Android 17、SDK 37、ビルド `CP2A.260605.016`）では、**Kuro からも通常のアプリからも root なしで純正 Joy-Con を振動させることはできません**。原因は Kuro ではなく Samsung のカーネルにあります。カーネルは `hid-nintendo` を force feedback のサポートなし（`# CONFIG_NINTENDO_FF is not set`）でコンパイルしています。Android はこれらの Joy-Con にバイブレーターを認識しないため、コントローラーの公開振動 API には使えるものがありません。

Android の公開 Bluetooth API も、Joy-Con の HID チャネルを開いて振動レポートを送ることはできません。メーカー API にも代替はありません。Samsung は外部コントローラーの振動 API を文書化していません。

root なしで可能にする新しい公式の道があります: **`android.hardware.hid`**（`HidManager` / `HidDevice`、API level 37.1、Android 17 QPR1）と権限 `ACCESS_HID` です。Bluetooth HID を開いて出力レポートを送れます。これはまさに Joy-Con の振動に必要な機能です。ただしこの API は Android 17 QPR1 のもので、リリース時は Pixel だけが持ち、他のメーカーは QPR2（2026 年 12 月以降）で受け取ります。この Samsung のビルドにはまだ含まれておらず、対応端末でテストできていません。

## 2. Kuro が今行っていること

現在の流れ:

1. `YuzuInputDevice.kt` が `InputDevice.getVibratorManager()`（API 31 以上）から `YuzuVibrator.getControllerVibrator(device)` を作ります。
2. `YuzuVibratorManager.supportsVibration()` が `vibratorManager.vibratorIds.isNotEmpty()` を返します。
3. `YuzuPhysicalDevice` は `!useSystemVibrator && controllerVibrator.supportsVibration()` のときだけコントローラーのバイブレーターを選びます。コントローラーがバイブレーターを公開しなければ、常にスマートフォンのバイブレーターにフォールバックします。

この端末では 2 つの Joy-Con が `vibratorIds=[]` と `hasVibrator=false` を返します（`InputDevice.getVibratorManager()` に対する `app_process` プローブで確認）:

| デバイス | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

結果: **Kuro はスマートフォンを振動させ、Joy-Con は振動させません**。「システムの振動を使う」（`"Usar vibración del sistema"`）をオフにしていても同じです。

## 3. Android API がバイブレーターを認識しない理由

Android はコントローラーのバイブレーターを入力デバイスの evdev 機能（`FF_RUMBLE` / クラス `VIBRATOR`）から取得します。`EventHub.cpp` の `getVibratorIds()` はデバイスがクラス `VIBRATOR` を持つ場合だけ ID を返し、`vibrate()` は evdev 経由で `FF_RUMBLE` を送ります。

Linux では、`drivers/hid/hid-nintendo.c` は `CONFIG_NINTENDO_FF` をコンパイルしたときだけ `EV_FF` / `FF_RUMBLE` を登録します:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

この端末の実際のカーネル設定（`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`）:

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

ドライバーは読み込まれ、Joy-Con は入力（ボタン、スティック、センサー）として動作します。しかし `NINTENDO_FF` がなければ、Android が列挙できる force feedback モーターはありません。

参考: Android 共通カーネル（GKI）は 2026 年 6 月に `gki_defconfig` へ `CONFIG_NINTENDO_FF=y` を追加しました（コミット `d7374923010474091e1c41c1f7b910f97ca0e4c9`）。同じ月のこの Samsung のビルドでは有効になっていません。カーネルはメーカーのもので、root や独自カーネルなしでは変更できません。

設定 `Settings.System.VIBRATE_INPUT_DEVICES`（`vibrate_input_devices`、既定値 0）は、一般的な振動を入力デバイスのバイブレーターに委ねるかどうかだけを決めます。バイブレーターがないところに作ることはできず、通常のアプリは `WRITE_SECURE_SETTINGS` なしでは書き込めません。

## 4. Bluetooth HID と raw アクセス: できることとできないこと

純正 Joy-Con は Bluetooth Classic HID を使います。制御チャネルは L2CAP PSM `0x11`、割り込みチャネルは PSM `0x13` です。振動は出力レポート `0x01`（振動 + サブコマンド。例えばサブコマンド `0x48 0x01` は振動を有効にします）と `0x10`（振動のみ、左右用の 8 バイト）で送ります。

root のない通常の Android アプリから:

- **`BluetoothHidDevice`** は HID *Device* プロファイルです（スマートフォンがキーボードやコントローラーになります）。HID *Host* として Joy-Con にレポートを送る用途には使えません。
- **`BluetoothDevice.createL2capChannel(int)`** は Bluetooth LE（LE CoC チャネル）専用です。純正 Joy-Con は BR/EDR クラシックを使い、ホストとして PSM `0x11`/`0x13` を開く公開 API はありません。
- **WebHID** はブラウザーで使うもので、ネイティブアプリの中では使えません。Android ではシステムの HID サポートに依存します（セクション 5 を参照）。
- **`/dev/hidraw0` と `/dev/hidraw1`** は存在しますが、`system:system 0600` です。ユーザー `shell`（uid 2000）はグループ `system` に属さず、SELinux は enforcing です。
- Joy-Con は `/sys/devices/virtual/misc/uhid/0005:057E:...` の下に現れます。システムの Bluetooth HID スタックが UHID 経由で登録し、`hid-nintendo` が消費します。`/dev/uhid` を開いても新しい仮想デバイスを作れるだけで、既存のデバイスは開けません。

### Shizuku / shell / ADB（root なし）

ユーザー `shell` はグループ `uhid`（3011）に属するため、`/dev/uinput` と `/dev/uhid` を開けます。これにより `FF_RUMBLE` を持つ仮想ゲームパッドを作り、アプリが独自に直接通信できるコントローラー（例えば `joycon2android` が使う BLE GATT の Joy-Con 2）へ振動を転送できます。

しかしシステム HID として接続された純正 Joy-Con には不十分です。`hidraw` は `system` のもので開けず、既存の HID を `/dev/uhid` で開けず、ホストの L2CAP HID への公開アクセスもありません。Shizuku は動作に ADB またはワイヤレスデバッグが必要で、通常のアプリではありません。

## 5. 新しい道: `android.hardware.hid`（API 37.1）

Android 17 QPR1（API level 37.1）はパッケージ `android.hardware.hid` を追加しました:

- `HidManager`: 接続された HID を列挙します（`getDevices()`、`canEnumerateDevices()`）。
- `HidDevice`: `open()`、`sendOutputReport()`、`sendFeatureReport()`、`getReportDescriptor()`。`TRANSPORT_BLUETOOTH` と `TRANSPORT_USB` を含みます。
- 権限 `android.permission.ACCESS_HID` は保護 `internal|appop` を持ちます。通常のインストール権限ではなく、システムの選択画面/ダイアログでデバイスごとに許可されます。バックグラウンドでのアクセスは制限されます。

`sendOutputReport()` を使えば、root なしで Joy-Con に振動有効化のレポート `0x01` と振動の `0x10` を送れます。見つかった唯一の公式で妥当な方法です。

この文書の日付時点の制限:

- API は **API 37.1（Android 17 QPR1）** で、リリース時は Pixel だけでした。コードは QPR2 で AOSP に公開され、他のメーカーは 2026 年 12 月以降に、ビルドに含まれていれば受け取ります。
- この Samsung SM-F971B は SDK 37 / 2026 年 6 月のビルドです。部分的な `HidManager` クラス（`canEnumerateDevices()` のみ）はありますが、`HidDevice`、`Report`、`Context.HID_SERVICE`、システム HID サービスがありません。使えません。
- Chrome 159 はインストール済みで `ACCESS_HID` を宣言していますが、Android の Chrome の WebHID サポートはシステムの `HidManager` に依存します。HID サービスがなければ選択画面は空です。WebHID は Web ページ専用で、Android WebView はサポートしません。
- API 37.1 の端末が手元になかったため、実際の Joy-Con で `HidManager` をテストできていません。Kuro に統合する前に、Android 17 QPR1 の Pixel（または QPR2 の OEM）で検証する必要があります。

## 6. メーカー API

外部 Bluetooth コントローラーを振動させる Samsung の公開 API は見つかりませんでした。Game Booster / Game Launcher はその機能を文書化していません。Android Game Controller Library（Paddleboat）と他の Android ハプティクス API は同じ `InputDevice.getVibratorManager()` を使うため、同じカーネルの制限を引き継ぎます。検索に現れる Samsung のゲームパッド SDK は Galaxy スマートフォン用ではなく TV（Tizen）用です。

## 7. 実用的な代替案

1. **スマートフォンのバイブレーターを使う**（Kuro がシステムバイブレーターへの自動フォールバックで既に行っていること）。
2. **Android ドライバーが `FF_RUMBLE` を公開するコントローラーを使う**（多くの USB または Bluetooth の DualSense/Xbox 系コントローラー。モデルとドライバーによる）。そのコントローラーなら `InputDevice.getVibratorManager()` が ID を返し、Kuro はコントローラーを振動させます。Joy-Con の振動ではありません。
3. **`CONFIG_NINTENDO_FF=y` のカーネルまたは root**: Android が Joy-Con のモーターを認識し、Kuro が変更なしで動作します。「root なし」の要件から外れます。
4. **`HidManager` を持つ Android 17 QPR1/QPR2 を待つ**: 最終的な端末に完全な API があれば、Kuro に `ACCESS_HID` と `HidDevice.sendOutputReport()` を使う任意の経路を追加できます。その前に、対応端末で最小のテストで検証してください。

## 8. もう一度確認する方法

Joy-Con を接続した任意のスマートフォンで:

```bash
# 1. カーネルの振動サポート
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Android が見るバイブレーター（Joy-Con で vibratorIds が空でないこと）
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()
#    を呼ぶアプリ/プローブを使う

# 3. 新しい HID API とシステムサービス
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

現在の端末では手順 1 が `# CONFIG_NINTENDO_FF is not set`、手順 2 が `vibratorIds=[]`、手順 3 が HID サービスなしを返します。

## 参考資料

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- コントローラーのハプティクス: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp`（入力デバイスのバイブレーター）: <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `CONFIG_NINTENDO_FF=y` in `gki_defconfig`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- 権限 `ACCESS_HID`: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice`（`createL2capChannel`）: <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID（Joy-Con 振動の例）: <https://developer.chrome.com/docs/capabilities/hid>
- Chrome Android の WebHID: <https://chromestatus.com/feature/5172464636133376>
- `HidManager` の有無による WebHID の制限: <https://issues.chromium.org/issues/40628009>
- Chrome Android の HID 権限ガイド: <https://support.google.com/chrome/answer/12576972>
- Joy-Con の HID レポート: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android`（Shizuku 経由の uinput）: <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
