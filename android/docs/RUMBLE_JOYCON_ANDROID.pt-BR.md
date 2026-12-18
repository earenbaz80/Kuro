# Rumble real no Joy-Con a partir do Android sem root no Kuro

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | [Français](RUMBLE_JOYCON_ANDROID.fr.md) | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | **Português (Brasil)** | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

Aplicação: Kuro. Data: 16 de dezembro de 2026. Estado: **pesquisa encerrada para o dispositivo atual**.

## 1. Conclusão

No celular atual (Samsung SM-F971B, Android 17, SDK 37, build
`CP2A.260605.016`) **não é possível fazer vibrar os Joy-Con originais pelo Kuro nem por um app
normal sem root**. O motivo não está no Kuro: está no kernel da Samsung, que compila o `hid-nintendo`
sem suporte de force feedback (`# CONFIG_NINTENDO_FF is not set`). O Android não vê nenhum vibrador
nesses Joy-Con, então a API pública de vibração de controles não tem nada para usar.

As APIs públicas de Bluetooth do Android também não permitem abrir o canal HID do Joy-Con para
enviar os relatórios de rumble. As APIs do fabricante não oferecem alternativa: a Samsung não
documenta nenhuma API de rumble para controles externos.

Há um caminho oficial novo que poderia permitir sem root: **`android.hardware.hid`**
(`HidManager` / `HidDevice`, API level 37.1, Android 17 QPR1) com permissão `ACCESS_HID`. Permite
abrir um HID de Bluetooth e enviar relatórios de saída, que é justamente o que o rumble do Joy-Con
precisa. Mas essa API é do Android 17 QPR1: ao ser lançada ficou só no Pixel e os outros fabricantes
a recebem com o QPR2 (a partir de dezembro de 2026). Este build da Samsung ainda não a traz, e não
se pôde testar em um dispositivo compatível.

## 2. O que o Kuro faz hoje

Fluxo atual:

1. `YuzuInputDevice.kt` cria `YuzuVibrator.getControllerVibrator(device)` a partir de
   `InputDevice.getVibratorManager()` (API 31+).
2. `YuzuVibratorManager.supportsVibration()` devolve
   `vibratorManager.vibratorIds.isNotEmpty()`.
3. `YuzuPhysicalDevice` escolhe o vibrador do controle só se
   `!useSystemVibrator && controllerVibrator.supportsVibration()`. Se o controle não expõe vibrador,
   cai sempre no vibrador do celular.

Neste celular os dois Joy-Con devolvem `vibratorIds=[]` e `hasVibrator=false` (comprovado com uma
sonda `app_process` sobre `InputDevice.getVibratorManager()`):

| Dispositivo | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

Resultado: **o Kuro vibra o celular, não os Joy-Con**, mesmo com a opção "Usar vibração do sistema"
desativada.

## 3. Por que a API do Android não vê o vibrador

O Android obtém os vibradores de um controle pelas capacidades evdev do dispositivo de entrada
(`FF_RUMBLE` / classe `VIBRATOR`). Em `EventHub.cpp`, `getVibratorIds()` só devolve IDs se o
dispositivo tiver classe `VIBRATOR`, e `vibrate()` envia um `FF_RUMBLE` por evdev.

No Linux, `drivers/hid/hid-nintendo.c` só registra `EV_FF` / `FF_RUMBLE` quando `CONFIG_NINTENDO_FF`
é compilado:

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

Config real do kernel deste celular (`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`):

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

O driver carrega e os Joy-Con funcionam como entrada (botões, sticks, sensores), mas sem
`NINTENDO_FF` não há motor de force feedback que o Android possa enumerar.

Dado: o kernel comum do Android (GKI) adicionou `CONFIG_NINTENDO_FF=y` ao `gki_defconfig` em junho de
2026 (commit `d7374923010474091e1c41c1f7b910f97ca0e4c9`). Este build da Samsung, do mesmo mês, não o
tem habilitado; o kernel é do fabricante e não se pode mudar sem root ou um kernel próprio.

O ajuste `Settings.System.VIBRATE_INPUT_DEVICES` (`vibrate_input_devices`, 0 por padrão) só decide se
o sistema delega vibrações gerais a vibradores de dispositivos de entrada. Não cria um vibrador onde
não há, e um app normal não pode escrevê-lo sem `WRITE_SECURE_SETTINGS`.

## 4. Bluetooth HID e acesso raw: o que dá e o que não dá

Os Joy-Con originais usam Bluetooth Classic HID: canal de controle L2CAP PSM `0x11`, canal de
interrupção PSM `0x13`. O rumble é enviado com relatórios de saída `0x01` (rumble + subcomando; por
exemplo o subcomando `0x48 0x01` habilita vibração) e `0x10` (só rumble, 8 bytes para esquerdo/direito).

De um app Android normal, sem root:

- **`BluetoothHidDevice`** é o perfil HID *Device* (o celular atua como teclado ou controle). Não
  serve para atuar como HID *Host* e enviar relatórios a um Joy-Con.
- **`BluetoothDevice.createL2capChannel(int)`** é só para Bluetooth LE (canais CoC LE). O Joy-Con
  original usa BR/EDR clássico; não há API pública para abrir os PSM `0x11`/`0x13` como host.
- **WebHID** serve no navegador, não dentro de um app nativo. Além disso, no Android depende do
  suporte HID do sistema (ver seção 5).
- **`/dev/hidraw0` e `/dev/hidraw1`** existem, mas são `system:system 0600`; o usuário `shell` (uid
  2000) não pertence ao grupo `system` e o SELinux está em enforcing.
- Os Joy-Con aparecem em `/sys/devices/virtual/misc/uhid/0005:057E:...`: a pilha de Bluetooth HID do
  sistema os registra via UHID e o `hid-nintendo` os consome. Abrir `/dev/uhid` só permite criar
  dispositivos virtuais novos, não abrir um existente.

### Shizuku / shell / ADB (sem root)

O usuário `shell` está no grupo `uhid` (3011), então pode abrir `/dev/uinput` e `/dev/uhid`. Isso
permite criar um gamepad virtual com `FF_RUMBLE` e encaminhar o rumble a um controle com o qual o app
fale diretamente por sua conta (por exemplo um Joy-Con 2 por BLE GATT, como faz o `joycon2android`).

Mas para os Joy-Con originais conectados como HID do sistema não basta: não se pode abrir o `hidraw`
(é de `system`), não se pode abrir o HID existente por `/dev/uhid` e também não há acesso público ao
L2CAP HID do host. O Shizuku além disso exige ADB ou depuração sem fio para iniciar, não é um app
normal.

## 5. O caminho novo: `android.hardware.hid` (API 37.1)

O Android 17 QPR1 (API level 37.1) adicionou o pacote `android.hardware.hid`:

- `HidManager`: enumera HID conectados (`getDevices()`, `canEnumerateDevices()`).
- `HidDevice`: `open()`, `sendOutputReport()`, `sendFeatureReport()`, `getReportDescriptor()`;
  inclui `TRANSPORT_BLUETOOTH` e `TRANSPORT_USB`.
- Permissão `android.permission.ACCESS_HID`, com proteção `internal|appop`: é concedida por
  dispositivo mediante um seletor/diálogo do sistema, não como permissão normal de instalação. O
  acesso em segundo plano é restrito.

Com `sendOutputReport()` um app poderia enviar ao Joy-Con o relatório `0x01` de habilitar vibração e
o `0x10` de rumble, sem root. É o único caminho oficial e razoável que se encontrou.

Limites na data deste documento:

- A API é de **API 37.1 (Android 17 QPR1)** e ao sair esteve só no Pixel; o código é publicado no
  AOSP com o QPR2 e os outros fabricantes a recebem desde dezembro de 2026, se o build deles a
  incluir.
- Este Samsung SM-F971B é SDK 37 / build de junho de 2026. Tem uma classe `HidManager` parcial (só
  `canEnumerateDevices()`), mas falta `HidDevice`, `Report`, `Context.HID_SERVICE` e o serviço HID do
  sistema. Não se pode usar.
- O Chrome 159 está instalado e declara `ACCESS_HID`, mas o suporte WebHID do Chrome no Android se
  apoia no `HidManager` do sistema; sem serviço HID o seletor fica vazio. O WebHID além disso só se
  aplica a páginas web (o Android WebView não o suporta).
- Não se pôde testar `HidManager` com Joy-Con reais por não haver um dispositivo com API 37.1 à mão.
  Fica como caminho a validar no Pixel com Android 17 QPR1 (ou um OEM com QPR2) antes de integrá-lo
  ao Kuro.

## 6. APIs do fabricante

Não se encontrou uma API pública da Samsung para fazer vibrar controles Bluetooth externos. Game
Booster / Game Launcher não documentam essa função. A Android Game Controller Library (Paddleboat) e
o resto das APIs de haptics do Android usam o mesmo `InputDevice.getVibratorManager()`, então herdam
a mesma limitação do kernel. O SDK de gamepads da Samsung que aparece nas buscas é para TV (Tizen),
não para celulares Galaxy.

## 7. Alternativas práticas

1. **Usar o vibrador do celular** (o que o Kuro já faz pela queda automática para vibrador do
   sistema).
2. **Usar um controle cujo driver do Android exponha `FF_RUMBLE`** (muitos controles USB ou
   Bluetooth tipo DualSense/Xbox, conforme modelo e driver). Com esse controle,
   `InputDevice.getVibratorManager()` devolve IDs e o Kuro vibra o controle; não é rumble de Joy-Con.
3. **Kernel com `CONFIG_NINTENDO_FF=y` ou root**: permitiria que o Android visse os motores dos
   Joy-Con e que o Kuro funcionasse sem mudanças. Fica fora do requisito "sem root".
4. **Esperar Android 17 QPR1/QPR2 com `HidManager`**: se o dispositivo final tiver a API completa,
   poderia se adicionar ao Kuro um caminho opcional com `ACCESS_HID` e `HidDevice.sendOutputReport()`.
   Antes convém validá-lo com um teste mínimo em um dispositivo compatível.

## 8. Como verificar de novo

Em qualquer celular com Joy-Con conectados:

```bash
# 1. Suporte de rumble no kernel
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Vibradores que o Android vê (deve mostrar vibratorIds não vazio para o Joy-Con)
#    Usar um app/sonda que chame:
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. API HID nova e serviço do sistema
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

No celular atual o passo 1 dá `# CONFIG_NINTENDO_FF is not set`, o passo 2 dá
`vibratorIds=[]` e o passo 3 não mostra nenhum serviço HID.

## Referências

- Android `InputDevice`: <https://developer.android.com/reference/android/view/InputDevice>
- Haptics em controles: <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp` (vibradores de dispositivos de entrada): <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c`: <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI: `CONFIG_NINTENDO_FF=y` em `gki_defconfig`: <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager`: <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice`: <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- Permissão `ACCESS_HID`: <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice`: <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice` (`createL2capChannel`): <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID (exemplo de rumble Joy-Con): <https://developer.chrome.com/docs/capabilities/hid>
- WebHID no Chrome Android: <https://chromestatus.com/feature/5172464636133376>
- Restrição do WebHID conforme disponibilidade de `HidManager`: <https://issues.chromium.org/issues/40628009>
- Guia de permissões HID do Chrome no Android: <https://support.google.com/chrome/answer/12576972>
- Relatórios HID do Joy-Con: <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android` (uinput via Shizuku): <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
