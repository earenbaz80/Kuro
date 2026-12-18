# Sonde HID Kuro

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | **Français** | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Sonde Android minimale et isolée pour valider sur Android 17 QPR1 (API 37.1) :

- `android.hardware.hid.HidManager`, `HidDevice` et `Report`.
- Service `getSystemService("hid")`, permission `android.permission.ACCESS_HID` et `canEnumerateDevices()`.
- Énumération des Joy-Con par `getDevices()` dans un thread de travail.
- Ouverture avec `open(Executor, OutcomeReceiver)`.
- Envoi de rapports de sortie `0x01` (sous-commande `0x48 0x01` pour activer les vibrations) et `0x10`
  (rumble seul, avec données neutres et une impulsion de test de 1 s).

N'utilise pas le code de Kuro et ne modifie pas Kuro ; le projet Gradle est indépendant.

## Pourquoi elle utilise la réflexion

Le SDK local (`compileSdk = 36`) ne contient pas encore `android.hardware.hid.*`. La sonde compile
contre le SDK 36 et invoque les classes de l'API 37.1 par réflexion. Sur l'appareil, l'implémentation réelle
d'Android 17 QPR1 et le service HID doivent exister ; un `SDK_INT` élevé seul ne suffit pas.

## Compiler et installer

Depuis la racine du dépôt, avec JDK 17+ et le SDK Android :

```bash
export JAVA_HOME="/chemin/vers/jdk"
export ANDROID_HOME="/chemin/vers/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

APK de sortie : `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## Utilisation sur l'appareil

1. Ouvrez **Kuro HID probe**.
2. Appuyez sur **Valider HidManager + ACCESS_HID + Joy-Con**. Le test vérifie en une seule étape :
   - Les classes `HidManager`, `HidDevice` et `Report`.
   - Le service `getSystemService("hid")`.
   - La permission `ACCESS_HID` déclarée et son état à l'exécution.
   - `canEnumerateDevices()==true`.
   - `getDevices()` dans un thread de travail.
   - Au moins un Joy-Con `0x057E:0x2006` ou `0x057E:0x2007` en Bluetooth.
   Le résultat final s'affiche comme `RESULTAT VALIDATION: PASS` ou `FAIL`.
   Si cela échoue à cause de la permission, passez à l'étape 3.
3. Appuyez sur **2. Demander la permission ACCESS_HID**. Si le système affiche une boîte de dialogue, acceptez-la. S'il n'y a
   pas de dialogue ou si la permission reste refusée, `ACCESS_HID` a la protection `internal|appop` et peut nécessiter ADB :

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   Appuyez à nouveau sur **Valider HidManager + ACCESS_HID + Joy-Con** et confirmez
   `RESULTAT VALIDATION: PASS`. Pour voir le détail, utilisez aussi
   **1. Vérifier le support / la permission**. Les noms exacts de l'appop peuvent varier selon la build ; si
   `pm grant` échoue, vérifiez la sortie d'erreur dans la console.
4. Avec le Joy-Con appairé en Bluetooth, appuyez sur **3. Énumérer les HID**. Tous les HID sont listés et,
   pour les appareils Nintendo `vendor 0x057E`, des boutons apparaissent pour les ouvrir :
   - Joy-Con gauche : `0x057E:0x2006`
   - Joy-Con droit : `0x057E:0x2007`
   - Transport Bluetooth attendu : `5`.
5. Appuyez sur le bouton **Ouvrir le Joy-Con ...**. Le journal affiche `open() OK` ou l'erreur exacte.
6. Appuyez sur **Tester le rumble (0x01 + 0x10, 1 s)**. La sonde :
   - Envoie `Report(0x01, ...)` avec `counter`, un rumble neutre de 8 octets, la sous-commande `0x48` et la donnée `0x01`.
   - Envoie `Report(0x10, ...)` avec `counter` + un rumble de test toutes les 50 ms pendant 1 s.
   - À la fin, envoie un paquet neutre `0x10` pour arrêter le moteur.
7. Utilisez **Envoyer neutre (0x10)** pour arrêter manuellement et **Fermer l'appareil** à la fin.

Le journal complet s'affiche à l'écran et dans logcat :

```bash
adb logcat -s KuroHidProbe
```

## Validation des rapports

Les octets sont enregistrés en hexadécimal. La sonde utilise la forme documentée de l'API :

- `Report(int reportId, ByteBuffer data)` : l'ID du rapport est séparé de la charge utile.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

Charges utiles attendues (sans l'ID de rapport, telles qu'elles sont passées au constructeur de `Report`) :

- `0x01` activer les vibrations (`48` octets) : `[counter] + [8B rumble] + [48 01] + 37 octets à zéro`.
- `0x10` rumble seul (`9` octets) : `[counter] + [8B rumble]`.
- Rumble neutre : `00 01 40 40 00 01 40 40`.
- Impulsion de test : `80 88 20 62 80 88 20 62` (160 Hz + 80 Hz, amplitude 0,5 par bande,
  dupliquée pour les deux côtés), dérivée de `rumble.cpp` du cœur actuel.

Si le Joy-Con ne vibre pas mais que `sendOutputReport` renvoie OK, vérifiez dans cet ordre :

1. Que `Report` n'attend pas l'ID de rapport dans `ByteBuffer` sur cette build (comparez avec le journal).
2. Que le Joy-Con est réellement appairé et qu'il s'agit bien de `0x2006`/`0x2007`.
3. Que l'appareil n'est pas réservé par un autre processus ou par le système.
4. Essayez d'abord une impulsion plus longue ou une fréquence/amplitude différente en modifiant
   `RUMBLE_STRONG` dans `MainActivity.kt`.

## Portée et limites

- Non testée sur du matériel Android 17 QPR1 réel depuis cet environnement ; la compilation est la vérification
  disponible ici.
- N'implémente pas le rumble dans Kuro et ne modifie pas `android/patches/kuro/`.
- Ne gère pas la reconnexion, les callbacks de déconnexion ni la lecture de rapports d'entrée ; l'objectif est
  d'isoler l'API HID et l'envoi du rumble.
- `ACCESS_HID` est une permission à protection interne/appop : le flux d'octroi peut changer entre
  les builds d'Android 17 QPR1. La sonde affiche toujours l'état réel de `canEnumerateDevices()` et les
  erreurs de `getDevices()`/`open()`/`sendOutputReport()`.
