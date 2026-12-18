# Rumble réel sur les Joy-Con depuis Android sans root dans Kuro

[Español](RUMBLE_JOYCON_ANDROID.md) | [English](RUMBLE_JOYCON_ANDROID.en.md) | [Deutsch](RUMBLE_JOYCON_ANDROID.de.md) | **Français** | [Italiano](RUMBLE_JOYCON_ANDROID.it.md) | [Português (Brasil)](RUMBLE_JOYCON_ANDROID.pt-BR.md) | [Русский](RUMBLE_JOYCON_ANDROID.ru.md) | [日本語](RUMBLE_JOYCON_ANDROID.ja.md) | [한국어](RUMBLE_JOYCON_ANDROID.ko.md) | [简体中文](RUMBLE_JOYCON_ANDROID.zh-CN.md)

Application : Kuro. Date : 16 décembre 2026. État : **recherche terminée pour l'appareil actuel**.

## 1. Conclusion

Sur le téléphone actuel (Samsung SM-F971B, Android 17, SDK 37, build
`CP2A.260605.016`), **il n'est pas possible de faire vibrer les Joy-Con d'origine depuis Kuro ni
depuis une application normale sans root**. La raison ne vient pas de Kuro : elle vient du noyau de
Samsung, qui compile `hid-nintendo` sans prise en charge du force feedback
(`# CONFIG_NINTENDO_FF is not set`). Android ne voit aucun vibreur sur ces Joy-Con,
l'API publique de vibration des manettes n'a donc rien à utiliser.

Les API Bluetooth publiques d'Android ne permettent pas non plus d'ouvrir le canal HID du
Joy-Con pour lui envoyer des rapports de rumble. Les API des fabricants n'offrent pas d'alternative :
Samsung ne documente aucune API de rumble pour les manettes externes.

Une nouvelle voie officielle pourrait le permettre sans root : **`android.hardware.hid`**
(`HidManager` / `HidDevice`, API level 37.1, Android 17 QPR1) avec la permission `ACCESS_HID`.
Elle permet d'ouvrir un HID Bluetooth et d'envoyer des rapports de sortie, exactement ce dont le rumble
des Joy-Con a besoin. Mais cette API appartient à Android 17 QPR1 : à son lancement, elle n'était que sur
Pixel et les autres fabricants la reçoivent avec QPR2 (à partir de décembre 2026). Cette build Samsung ne
l'a pas encore, et on n'a pas pu la tester sur un appareil compatible.

## 2. Ce que fait Kuro aujourd'hui

Flux actuel :

1. `YuzuInputDevice.kt` crée `YuzuVibrator.getControllerVibrator(device)` à partir de
   `InputDevice.getVibratorManager()` (API 31+).
2. `YuzuVibratorManager.supportsVibration()` renvoie
   `vibratorManager.vibratorIds.isNotEmpty()`.
3. `YuzuPhysicalDevice` choisit le vibreur de la manette seulement si
   `!useSystemVibrator && controllerVibrator.supportsVibration()`. Si la manette n'expose pas de vibreur,
   on retombe toujours sur le vibreur du téléphone.

Sur ce téléphone, les deux Joy-Con renvoient `vibratorIds=[]` et
`hasVibrator=false` (vérifié avec une sonde `app_process` sur
`InputDevice.getVibratorManager()`) :

| Appareil | id | Vendor | Product | `vibratorIds` |
| --- | --- | --- | --- | --- |
| Nintendo Switch Left Joy-Con | 187 | `0x057E` | `0x2006` | `[]` |
| Nintendo Switch Right Joy-Con | 188 | `0x057E` | `0x2007` | `[]` |

Résultat : **Kuro fait vibrer le téléphone, pas les Joy-Con**, même avec l'option « Utiliser les vibrations du système »
désactivée.

## 3. Pourquoi l'API Android ne voit pas le vibreur

Android obtient les vibreurs d'une manette à partir des capacités evdev du périphérique
d'entrée (`FF_RUMBLE` / classe `VIBRATOR`). Dans `EventHub.cpp`,
`getVibratorIds()` ne renvoie des IDs que si l'appareil a la classe `VIBRATOR`, et
`vibrate()` envoie un `FF_RUMBLE` par evdev.

Sous Linux, `drivers/hid/hid-nintendo.c` ne déclare `EV_FF` / `FF_RUMBLE` que lorsqu'on
compile `CONFIG_NINTENDO_FF` :

```c
#if IS_ENABLED(CONFIG_NINTENDO_FF)
    input_set_capability(ctlr->input, EV_FF, FF_RUMBLE);
    input_ff_create_memless(ctlr->input, NULL, joycon_play_effect);
    /* ... */
#endif
```

Configuration réelle du noyau de ce téléphone (`zcat /proc/config.gz | grep -E 'HID_NINTENDO|NINTENDO_FF|FF_MEMLESS'`) :

```
CONFIG_HID_NINTENDO=y
# CONFIG_NINTENDO_FF is not set
CONFIG_INPUT_FF_MEMLESS=y
```

Le pilote se charge et les Joy-Con fonctionnent comme entrée (boutons, sticks, capteurs), mais
sans `NINTENDO_FF`, il n'y a pas de moteur de force feedback qu'Android puisse énumérer.

À noter : le noyau commun Android (GKI) a ajouté `CONFIG_NINTENDO_FF=y` à `gki_defconfig`
en juin 2026 (commit `d7374923010474091e1c41c1f7b910f97ca0e4c9`). Cette build Samsung, du même mois, ne
l'active pas ; le noyau est celui du fabricant et on ne peut pas le changer sans root ou un noyau propre.

Le réglage `Settings.System.VIBRATE_INPUT_DEVICES` (`vibrate_input_devices`, 0 par
défaut) décide seulement si le système délègue les vibrations générales aux vibreurs des
périphériques d'entrée. Il ne crée pas un vibreur là où il n'y en a pas, et une application normale ne peut pas
l'écrire sans `WRITE_SECURE_SETTINGS`.

## 4. Bluetooth HID et accès raw : ce qui est possible et ce qui ne l'est pas

Les Joy-Con d'origine utilisent Bluetooth Classic HID : canal de contrôle L2CAP PSM `0x11`,
canal d'interruption PSM `0x13`. Le rumble s'envoie avec les rapports de sortie `0x01`
(rumble + sous-commande ; par exemple la sous-commande `0x48 0x01` active les vibrations) et
`0x10` (rumble seul, 8 octets pour gauche/droit).

Depuis une application Android normale, sans root :

- **`BluetoothHidDevice`** est le profil HID *Device* (le téléphone agit comme clavier ou
  manette). Il ne sert pas à agir comme HID *Host* et à envoyer des rapports à un Joy-Con.
- **`BluetoothDevice.createL2capChannel(int)`** ne concerne que Bluetooth LE (canaux CoC
  LE). Le Joy-Con d'origine utilise BR/EDR classique ; il n'y a pas d'API publique pour ouvrir les PSM
  `0x11`/`0x13` comme hôte.
- **WebHID** fonctionne dans un navigateur, pas dans une application native. De plus, sous Android,
  cela dépend du support HID du système (voir section 5).
- **`/dev/hidraw0` et `/dev/hidraw1`** existent, mais sont `system:system 0600` ; l'utilisateur
  `shell` (uid 2000) n'appartient pas au groupe `system` et SELinux est en enforcing.
- Les Joy-Con apparaissent sous `/sys/devices/virtual/misc/uhid/0005:057E:...` : la pile Bluetooth HID
  du système les enregistre via UHID et `hid-nintendo` les consomme. Ouvrir
  `/dev/uhid` permet seulement de créer de nouveaux appareils virtuels, pas d'en ouvrir un existant.

### Shizuku / shell / ADB (sans root)

L'utilisateur `shell` est bien dans le groupe `uhid` (3011), il peut donc ouvrir
`/dev/uinput` et `/dev/uhid`. Cela permet de créer une manette virtuelle avec `FF_RUMBLE` et
de renvoyer le rumble vers une manette avec laquelle l'application communique directement (par
exemple un Joy-Con 2 en BLE GATT, comme le fait `joycon2android`).

Mais pour les Joy-Con d'origine connectés comme HID du système, cela ne suffit pas : on ne peut
pas ouvrir `hidraw` (il appartient à `system`), on ne peut pas ouvrir le HID existant par
`/dev/uhid`, et il n'y a pas non plus d'accès public au L2CAP HID de l'hôte. Shizuku exige en plus
ADB ou le débogage sans fil pour démarrer, ce n'est pas une application normale.

## 5. La nouvelle voie : `android.hardware.hid` (API 37.1)

Android 17 QPR1 (API level 37.1) a ajouté le paquet `android.hardware.hid` :

- `HidManager` : énumère les HID connectés (`getDevices()`, `canEnumerateDevices()`).
- `HidDevice` : `open()`, `sendOutputReport()`, `sendFeatureReport()`,
  `getReportDescriptor()` ; inclut `TRANSPORT_BLUETOOTH` et `TRANSPORT_USB`.
- Permission `android.permission.ACCESS_HID`, avec protection `internal|appop` : elle s'accorde
  par appareil via un sélecteur/dialogue du système, pas comme une permission normale d'installation.
  L'accès en arrière-plan est restreint.

Avec `sendOutputReport()`, une application pourrait envoyer au Joy-Con le rapport `0x01`
d'activation des vibrations et le `0x10` de rumble, sans root. C'est la seule voie officielle et
raisonnable trouvée.

Limites à la date de ce document :

- L'API appartient à **API 37.1 (Android 17 QPR1)** et à sa sortie n'était que sur Pixel ; le
  code est publié dans AOSP avec QPR2 et les autres fabricants la reçoivent depuis
  décembre 2026, si leur build l'inclut.
- Ce Samsung SM-F971B est en SDK 37 / build de juin 2026. Il a une classe
  `HidManager` partielle (seulement `canEnumerateDevices()`), mais il lui manque `HidDevice`,
  `Report`, `Context.HID_SERVICE` et le service HID du système. Elle n'est pas utilisable.
- Chrome 159 est installé et déclare `ACCESS_HID`, mais le support WebHID de Chrome sous
  Android s'appuie sur le `HidManager` du système ; sans service HID, le sélecteur reste
  vide. WebHID ne s'applique en plus qu'aux pages web (Android WebView ne le prend pas en charge).
- On n'a pas pu tester `HidManager` avec de vrais Joy-Con faute d'appareil en API
  37.1 sous la main. Cela reste une voie à valider sur Pixel avec Android 17 QPR1 (ou un OEM en
  QPR2) avant de l'intégrer dans Kuro.

## 6. API des fabricants

Aucune API publique de Samsung n'a été trouvée pour faire vibrer des manettes Bluetooth externes.
Game Booster / Game Launcher ne documentent pas cette fonction. L'Android Game Controller
Library (Paddleboat) et le reste des API haptics d'Android utilisent le même
`InputDevice.getVibratorManager()`, elles héritent donc de la même limitation du noyau. Le
SDK de manettes Samsung qui apparaît dans les recherches est pour TV (Tizen), pas pour les
téléphones Galaxy.

## 7. Alternatives pratiques

1. **Utiliser le vibreur du téléphone** (ce que fait déjà Kuro par la retombée automatique sur
   le vibreur du système).
2. **Utiliser une manette dont le pilote Android expose `FF_RUMBLE`** (beaucoup de manettes USB ou
   Bluetooth type DualSense/Xbox, selon le modèle et le pilote). Avec cette manette,
   `InputDevice.getVibratorManager()` renvoie bien des IDs et Kuro fait vibrer la manette ; ce n'est pas
   du rumble de Joy-Con.
3. **Noyau avec `CONFIG_NINTENDO_FF=y` ou root** : cela permettrait à Android de voir les moteurs
   des Joy-Con et à Kuro de fonctionner sans changement. Cela sort de l'exigence « sans root ».
4. **Attendre Android 17 QPR1/QPR2 avec `HidManager`** : si l'appareil final a l'API
   complète, on pourrait ajouter à Kuro un chemin optionnel avec `ACCESS_HID` et
   `HidDevice.sendOutputReport()`. Il vaut mieux d'abord le valider avec un test minimal sur un
   appareil compatible.

## 8. Comment le revérifier

Sur n'importe quel téléphone avec des Joy-Con connectés :

```bash
# 1. Support du rumble dans le noyau
adb shell 'zcat /proc/config.gz | grep -E "HID_NINTENDO|NINTENDO_FF|FF_MEMLESS"'

# 2. Vibreurs vus par Android (doit afficher des vibratorIds non vides pour le Joy-Con)
#    Utiliser une application/sonde qui appelle :
#    InputDevice.getDevice(id).getVibratorManager().getVibratorIds()

# 3. Nouvelle API HID et service du système
adb shell 'getprop ro.build.version.sdk; service list | grep -i hid'
```

Sur le téléphone actuel, l'étape 1 donne `# CONFIG_NINTENDO_FF is not set`, l'étape 2 donne
`vibratorIds=[]` et l'étape 3 n'affiche aucun service HID.

## Références

- Android `InputDevice` : <https://developer.android.com/reference/android/view/InputDevice>
- Haptics sur manettes : <https://developer.android.com/develop/ui/views/touch-and-input/game-controllers/controller-features>
- `EventHub.cpp` (vibreurs des périphériques d'entrée) : <https://android.googlesource.com/platform/frameworks/native/+/refs/heads/main/services/inputflinger/reader/EventHub.cpp>
- Linux `hid-nintendo.c` : <https://github.com/torvalds/linux/blob/master/drivers/hid/hid-nintendo.c>
- GKI : `CONFIG_NINTENDO_FF=y` dans `gki_defconfig` : <https://android.googlesource.com/kernel/common/+/d7374923010474091e1c41c1f7b910f97ca0e4c9>
- Android `HidManager` : <https://developer.android.com/reference/android/hardware/hid/HidManager>
- Android `HidDevice` : <https://developer.android.com/reference/android/hardware/hid/HidDevice>
- Permission `ACCESS_HID` : <https://developer.android.com/reference/android/Manifest.permission#ACCESS_HID>
- `BluetoothHidDevice` : <https://developer.android.com/reference/android/bluetooth/BluetoothHidDevice>
- `BluetoothDevice` (`createL2capChannel`) : <https://developer.android.com/reference/android/bluetooth/BluetoothDevice>
- WebHID (exemple de rumble Joy-Con) : <https://developer.chrome.com/docs/capabilities/hid>
- WebHID dans Chrome Android : <https://chromestatus.com/feature/5172464636133376>
- Restriction de WebHID selon la disponibilité de `HidManager` : <https://issues.chromium.org/issues/40628009>
- Guide des permissions HID de Chrome sous Android : <https://support.google.com/chrome/answer/12576972>
- Rapports HID du Joy-Con : <https://github.com/dekuNukem/Nintendo_Switch_Reverse_Engineering/blob/master/bluetooth_hid_notes.md>
- `joycon2android` (uinput via Shizuku) : <https://github.com/JoeGeC/joycon2android/blob/main/docs/virtual-gamepad.md>
