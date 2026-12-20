# SwitchOS Android (Kotlin + Jetpack Compose + C++17 NDK)

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | **Português (Brasil)** | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

Projeto nativo do Android Studio gerado junto ao protótipo web.

## Eden

- `switchui/`: nossas telas Switch em Compose (Home Menu e Configurações).
- `switchui-demo/`: app mínimo para ver essas telas com dados de exemplo.
- As mudanças que antes eram aplicadas como patches já estão aplicadas na árvore (ficaram em `main` até a tag `v1.1.2`).
- `scripts/`: `build-kuro-apk.sh` monta o APK completo do Kuro a partir da raiz do repositório (Eden e Kuro), `build-kuro-apk-fast.sh` reutiliza as bibliotecas nativas já compiladas e `release-kuro.sh` prepara versão, APK e `SHA256SUMS` (com `--upload` publica no GitHub).
- `BUILD_KURO_APK.md`: passos completos para compilar o APK do Kuro do zero (em espanhol).

## Compilar o demo da UI (`switchui-demo`)

O `settings.gradle.kts` desta pasta só inclui `:app`. O demo tem seu próprio build em `demo-build/`,
que inclui `switchui` e `switchui-demo` sem o Eden.

Comando, a partir da raiz do repositório:

```bash
GRADLE_USER_HOME=G:/gradle-home android/scripts/build-switchui-demo.sh
```

Sem `GRADLE_USER_HOME` também funciona; só aponte para um disco com espaço.

O script usa o wrapper de `android/` e estes dados fixos:

- Kotlin 1.9.24 e Compose 1.5.14, em `demo-build/build.gradle.kts`. São as versões que combinam
  com o `kotlinCompilerExtensionVersion = "1.5.14"` dos módulos.
- Android Gradle Plugin 8.7.2 e Gradle 8.9.
- JDK: `JAVA_HOME`, se não `vendor/jdk21/jdk-*`, se não o `java` do PATH.
- SDK: `ANDROID_HOME`, se não o caminho normal de cada sistema.

Saída: `android/demo-build/build/outputs/apk/Kuro-debug.apk`
(pacote `com.switchos.switchui.demo`, rótulo "Kuro UI demo").

O Gradle nomeia o APK pelo módulo (`switchui-demo`). Uma tarefa `kuroApk` o copia como
`Kuro-debug.apk`; está em `demo-build/build.gradle.kts`.

O mesmo à mão, sem o script:

```bash
cd android
./gradlew -p demo-build kuroApk
```

Se algum dia o demo for compilado pelo Eden (o settings do Eden já inclui os dois módulos), o Eden
passa o Kotlin 1.9.20 dele. Não mude a versão dos módulos para 2.0: quebra o build do Eden.

## Estrutura
- `app/src/main/cpp/`: Núcleo C++17 (`chip8_core.cpp`, `rom_parser.cpp`, `native_bridge.cpp`, `CMakeLists.txt`).
- `app/src/main/cpp/emulator_core.hpp`: interface `IEmulatorCore`. Todo núcleo a implementa e a UI só fala com ela.
- `app/src/main/cpp/core_registry.cpp`: tabela de núcleos. É o ponto de entrada do futuro núcleo de Switch.
- `app/src/main/java/com/switchos/emulator/EmulatorCore.kt`: a mesma interface em Kotlin, a ponte de `Chip8Core` e o registro `EmulatorCores`. A lista de núcleos já não está escrita em Kotlin: sai de `availableCores()` por JNI.
- `app/src/main/java/com/switchos/emulator/`: Interface Switch em Jetpack Compose (`MainActivity.kt`, `SwitchScreens.kt`, `SwitchTheme.kt`), ponte JNI (`NativeBridge.kt`), áudio PCM (`SwitchAudio.kt`) e leitura real de controles/giroscópio/bateria (`ControllerSensorManager.kt`).

## Como compilar no Android Studio
1. Baixe ou copie a pasta `android/` completa.
2. Abra a pasta `android/` no **Android Studio** (Ladybug / Meerkat ou superior).
3. Em **SDK Manager -> SDK Tools**, verifique se estão instalados **NDK (Side by side)** e **CMake 3.22.1**.
4. Espere o Gradle sincronizar e clique em **Run** ou **Build > Build APK(s)**.
