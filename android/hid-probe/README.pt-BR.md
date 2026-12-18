# Sonda HID do Kuro

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | **Português (Brasil)** | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Sonda Android mínima e isolada para validar no Android 17 QPR1 (API 37.1):

- `android.hardware.hid.HidManager`, `HidDevice` e `Report`.
- Serviço `getSystemService("hid")`, permissão `android.permission.ACCESS_HID` e `canEnumerateDevices()`.
- Enumeração de Joy-Con por `getDevices()` em thread de trabalho.
- Abertura com `open(Executor, OutcomeReceiver)`.
- Envio de relatórios de saída `0x01` (subcomando `0x48 0x01` para habilitar vibração) e `0x10`
  (rumble só, com dados neutros e um pulso de teste de 1 s).

Não usa código do Kuro nem modifica o Kuro; o projeto Gradle é independente.

## Por que usa reflexão

O SDK local (`compileSdk = 36`) ainda não contém `android.hardware.hid.*`. A sonda compila contra o
SDK 36 e invoca as classes da API 37.1 por reflexão. No dispositivo deve existir a implementação
real do Android 17 QPR1 e o serviço HID; `SDK_INT` alto sozinho não basta.

## Compilar e instalar

A partir da raiz do repositório, com JDK 17+ e Android SDK:

```bash
export JAVA_HOME="/caminho/para/o/jdk"
export ANDROID_HOME="/caminho/para/Android/Sdk"
android/gradlew -p android/hid-probe assembleDebug --no-daemon
adb install -r android/hid-probe/app/build/outputs/apk/debug/app-debug.apk
```

APK de saída: `android/hid-probe/app/build/outputs/apk/debug/app-debug.apk`.

## Uso no dispositivo

1. Abra **Kuro HID probe**.
2. Toque em **Validar HidManager + ACCESS_HID + Joy-Con**. O teste verifica em um único passo:
   - Classes `HidManager`, `HidDevice` e `Report`.
   - Serviço `getSystemService("hid")`.
   - Permissão `ACCESS_HID` declarada e seu estado em runtime.
   - `canEnumerateDevices()==true`.
   - `getDevices()` em thread de trabalho.
   - Pelo menos um Joy-Con `0x057E:0x2006` ou `0x057E:0x2007` por Bluetooth.
   O resultado final aparece como `RESULTADO VALIDACIÓN: PASS` ou `FAIL`.
   Se falhar por permissão, siga para o passo 3.
3. Toque em **2. Pedir permiso ACCESS_HID**. Se o sistema mostrar um diálogo, aceite. Se não houver
   diálogo ou ficar negado, `ACCESS_HID` tem proteção `internal|appop` e pode exigir ADB:

   ```bash
   adb shell pm grant com.kuro.hidprobe android.permission.ACCESS_HID
   adb shell appops set com.kuro.hidprobe android:access_hid allow
   ```

   Volte a tocar em **Validar HidManager + ACCESS_HID + Joy-Con** e confirme
   `RESULTADO VALIDACIÓN: PASS`. Se quiser ver o detalhe, use também **1. Revisar soporte /
   permiso**. Os nomes exatos do appop podem variar conforme o build; se `pm grant` falhar, verifique
   a saída de erro no console.
4. Com o Joy-Con pareado por Bluetooth, toque em **3. Enumerar HID**. Todos os HID são listados e,
   para dispositivos Nintendo `vendor 0x057E`, aparecem botões para abri-los:
   - Joy-Con esquerdo: `0x057E:0x2006`
   - Joy-Con direito: `0x057E:0x2007`
   - Transporte Bluetooth esperado: `5`.
5. Toque no botão **Abrir Joy-Con ...**. O log mostra `open() OK` ou o erro exato.
6. Toque em **Probar rumble (0x01 + 0x10, 1 s)**. A sonda:
   - Envia `Report(0x01, ...)` com `counter`, rumble neutro de 8 bytes, subcomando `0x48` e dado
     `0x01`.
   - Envia `Report(0x10, ...)` com `counter` + rumble de teste a cada 50 ms durante 1 s.
   - Ao terminar envia um pacote neutro `0x10` para parar o motor.
7. Use **Enviar neutral (0x10)** para parar manualmente e **Cerrar dispositivo** ao finalizar.

O log completo aparece na tela e no logcat:

```bash
adb logcat -s KuroHidProbe
```

## Validação de relatórios

Os bytes são registrados em hexadecimal. A sonda usa a forma documentada da API:

- `Report(int reportId, ByteBuffer data)`: o report ID vai separado do payload.
- `sendOutputReport(report, executor, OutcomeReceiver)`.

Payloads esperados (sem o report ID, como são passados ao construtor de `Report`):

- `0x01` habilitar vibração (`48` bytes): `[counter] + [8B rumble] + [48 01] + 37 bytes em zero`.
- `0x10` rumble só (`9` bytes): `[counter] + [8B rumble]`.
- Rumble neutro: `00 01 40 40 00 01 40 40`.
- Pulso de teste: `80 88 20 62 80 88 20 62` (160 Hz + 80 Hz, amplitude 0,5 por banda, duplicado
  para ambos os lados), derivado de `rumble.cpp` do núcleo atual.

Se o Joy-Con não vibrar mas `sendOutputReport` retornar OK, verificar nesta ordem:

1. Que `Report` não espere o report ID dentro do `ByteBuffer` nesse build (comparar com o log).
2. Que o Joy-Con esteja realmente pareado e seja `0x2006`/`0x2007`.
3. Que o dispositivo não esteja reservado por outro processo ou pelo sistema.
4. Testar primeiro um pulso mais longo ou uma frequência/amplitude diferente modificando
   `RUMBLE_STRONG` em `MainActivity.kt`.

## Escopo e limites

- Não foi testado em hardware Android 17 QPR1 real a partir deste ambiente; a compilação é a
  verificação disponível aqui.
- Não implementa rumble dentro do Kuro nem modifica `android/patches/kuro/`.
- Não trata reconexão, callbacks de desconexão nem leitura de relatórios de entrada; o objetivo é
  isolar a API HID e o envio de rumble.
- `ACCESS_HID` é uma permissão com proteção interna/appop: o fluxo de concessão pode mudar entre
  builds do Android 17 QPR1. A sonda mostra sempre o estado real de `canEnumerateDevices()` e os
  erros de `getDevices()`/`open()`/`sendOutputReport()`.
