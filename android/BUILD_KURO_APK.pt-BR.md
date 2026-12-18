# Compilar o APK do Kuro do zero

[Español](BUILD_KURO_APK.md) | [English](BUILD_KURO_APK.en.md) | [Deutsch](BUILD_KURO_APK.de.md) | [Français](BUILD_KURO_APK.fr.md) | [Italiano](BUILD_KURO_APK.it.md) | **Português (Brasil)** | [Русский](BUILD_KURO_APK.ru.md) | [日本語](BUILD_KURO_APK.ja.md) | [한국어](BUILD_KURO_APK.ko.md) | [简体中文](BUILD_KURO_APK.zh-CN.md)

Passos completos para montar o APK do Kuro com a nossa Home Menu em outra máquina. Serve para Windows,
Linux e macOS. Os comandos vão em bash.

## 1. Requisitos

| Item | Versão | Nota |
| --- | --- | --- |
| JDK | 21 | O Gradle do Eden rejeita Java 25 e 26. Interrompe com a versão como mensagem. |
| Android SDK | `platforms;android-36` | É o `compileSdk` do projeto. |
| Android build-tools | `36.0.0` | |
| NDK | `30.0.16248370` | É o que `app/build.gradle.kts` pede. |
| CMake | `3.31.6` | O `app/build.gradle.kts` pede. |
| glslangValidator | qualquer um recente | Ver o passo 4. |
| Disco | uns 20 GB | O clone, as dependências e o build nativo pesam. |

Instalação dos pacotes do SDK. O `sdkmanager` fica em `cmdline-tools/latest/bin` do SDK:

```bash
sdkmanager "platform-tools" "platforms;android-36" "build-tools;36.0.0" \
    "ndk;30.0.16248370" "cmake;3.31.6"
sdkmanager --licenses    # uma única vez; aceite todas
```

JDK 21 com Temurin. Baixe o zip do seu sistema pelo Adoptium e descompacte em `vendor/jdk21`:

```bash
# Windows
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/windows/x64/jdk/hotspot/normal/eclipse"
# Linux
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/linux/x64/jdk/hotspot/normal/eclipse"
# macOS (Apple Silicon)
curl -sSL -o jdk21.zip "https://api.adoptium.net/v3/binary/latest/21/ga/mac/aarch64/jdk/hotspot/normal/eclipse"

mkdir -p vendor/jdk21 && unzip -q jdk21.zip -d vendor/jdk21
```

Fica em `vendor/jdk21/jdk-21.../`. O `.gitignore` já o exclui.

## 2. Clonar o Eden no commit fixado

Os patches são feitos para o commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` do Eden. Clone
assim:

```bash
git init vendor/eden
git -C vendor/eden remote add origin https://git.eden-emu.dev/eden-emu/eden.git
git -C vendor/eden fetch --depth 1 origin bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6
git -C vendor/eden checkout --detach FETCH_HEAD
```

A pasta `vendor/` está no `.gitignore` do projeto: é outro repositório e não se mistura com o
nosso.

## 3. Aplicar os patches

```bash
android/scripts/patch-kuro.sh
```

O script aplica todos os patches de `android/patches/kuro/` em ordem e pula os que já estão
aplicados:

- `0001`–`0002`: correções de build (Boost e `CPMUtil.cmake`) e o manipulador de diagnóstico.
- `0003`–`0008`: carregamento rápido, perfil padrão, camada nativa, desempenho de mídia e otimização
  do build Debug.
- `0009-kuro-app.patch`: todas as mudanças do app Kuro sobre o Eden (`Home Menu`, Configurações em
  Compose, perfis de dispositivo, galeria, onboarding, controles, overlays, traduções e desempenho).

Se um patch não aplicar, o script para sem deixar o checkout pela metade. Isso acontece quando o
Eden não é o commit fixado: é preciso refazer os patches sobre o Eden novo.

## 4. Instalar o glslang

O CMake compila os shaders de Vulkan com `glslangValidator`, e o procura no `PATH`. Há dois caminhos:

**A. Vulkan SDK.** Instale pelo LunarG. Ele traz o `glslangValidator` e o deixa no `PATH`.

**B. Só os binários.** Baixe a release 16.7.0 da Khronos e descompacte em `tools/glslang`, a partir da
raiz do projeto. O script de build procura ali se não estiver no `PATH`.

```bash
mkdir -p tools/glslang && cd tools/glslang
curl -sSL -o glslang.zip \
  "https://github.com/KhronosGroup/glslang/releases/download/16.7.0/glslang-16.7.0-windows-x86_64-release.zip"
unzip -q glslang.zip
cp bin/glslang.exe bin/glslangValidator.exe
```

A release traz o programa como `glslang` (ou `glslang.exe`). O Eden o chama de `glslangValidator`,
por isso a cópia. No Linux ou macOS baixe `...-linux-x86_64-release.zip` ou
`...-macos-universal-release.zip` e faça a mesma cópia sem o `.exe`.

## 5. Opção obrigatória do CMake

O pacote de camadas de validação do Vulkan não baixa direito e o CMake para ao copiá-lo. Ele é
ignorado com esta opção, que vai como argumento do Gradle:

```
-DYUZU_DOWNLOAD_ANDROID_VVL=OFF
```

Passa-se assim: `-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF`.

As camadas são só uma ajuda para depurar. Desativá-las não muda o emulador.

## 6. Compilar

Tudo junto:

```bash
android/scripts/build-kuro-apk.sh
```

O script baixa o commit fixado do Eden se faltar, aplica os patches, grava `local.properties` com o
caminho do SDK, procura o glslang, o JDK 21 e o SDK, e compila. Aceita `EDEN_DIR`, `GLSLANG_DIR`,
`JAVA_HOME` e `ANDROID_HOME` se os caminhos não forem os habituais.

À mão é assim:

```bash
cd vendor/eden/src/android          # quatro níveis abaixo da raiz
export PATH="$(pwd)/../../../../tools/glslang/bin:$PATH"
export JAVA_HOME=$(echo "$(pwd)/../../../../vendor/jdk21/jdk-"*)
export ANDROID_HOME="$HOME/Android/Sdk"
printf 'sdk.dir=%s\n' "$ANDROID_HOME" > local.properties
./gradlew :app:assembleMainlineRelease --no-daemon \
    "-PYUZU_ANDROID_ARGS=-DYUZU_DOWNLOAD_ANDROID_VVL=OFF"
```

No Windows, se `ANDROID_HOME` estiver como caminho do Git Bash (`/c/...`), passe-o com `cygpath -m`
ao gravar `local.properties`. O Gradle não entende esse formato.

Use `assembleMainlineRelease` e não `assembleRelease`. O `assembleRelease` monta os quatro sabores do
Eden, e um deles é o `chromeOS`, que é x86_64. Esse sabor falha ao ligar a biblioteca `core` e
interrompe todo o build.

O patch `0008-debug-native-optimization.patch` faz o build Debug compilar C++ com `-O2`; o build
Release já usa otimizações. O APK publicado é Release e a primeira compilação leva uns 20 minutos.

Compila uns 3000 arquivos C++. Na primeira vez leva entre 40 e 90 minutos, dependendo da máquina.

O APK fica em:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

### Build rápido reutilizando as bibliotecas nativas

Se você já compilou C++ pelo menos uma vez e só mudou Kotlin, Compose ou recursos, pode usar:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Esse script não recompila C++. Copia as bibliotecas de
`vendor/eden/src/android/app/build/intermediates/cmake/mainlineRelease/obj/arm64-v8a/` para o APK e
verifica se `libyuzu-android.so` está incluída antes de terminar. Se essa pasta não existir, para e
pede para rodar `build-kuro-apk.sh`.

Não use `-x buildCMakeRelease` à mão com `assembleMainlineRelease`: o Gradle deixa um APK sem
`libyuzu-android.so` que trava ao abrir. Se fizer isso, depois é preciso copiar as bibliotecas, rodar
`stripMainlineReleaseDebugSymbols` e `packageMainlineRelease`; o script rápido já faz tudo isso e
valida o resultado.

Ao lado fica uma cópia com o nome do app, `Kuro.apk`. É o mesmo arquivo: o Gradle o nomeia pelo
módulo e o script copia no final. Se compilar à mão, a cópia não sai; faça você com
`cp app-mainline-release.apk Kuro.apk`.

Caminhos dos dois arquivos, a partir da raiz do projeto:

```
vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
vendor/eden/src/android/app/build/outputs/apk/mainline/release/app-mainline-release.apk
```

## 7. Instalar

```bash
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/release/Kuro.apk
```

O `adb` é o do `platform-tools` do SDK. Se não estiver no `PATH`, use o caminho completo.

O APK é só `arm64-v8a` e pede Android 13 ou superior (`minSdk 33` do sabor `mainline`). Não inclui
firmware nem chaves. O APK Release usa `versionName` `1.0.0`, não é depurável e é assinado com
`debug.keystore` se você não definir `ANDROID_KEYSTORE_FILE`.

**Tempo de carregamento de Police Stories.** Com a correção de uploads do patch
`0003-upload-subblock.patch`, ao abrir o jogo aparecem os logos e o menu de título a uns 60 FPS em
uns 20 segundos desde que você toca em Start (medido em um celular com Adreno 840). Antes levava
entre 1,5 e 2 minutos. Durante o carregamento a tela pode ficar preta por alguns segundos: espere sem
fechar o app nem tocar na tela.

**Falha intermitente de áudio (0x1a80a).** Às vezes o jogo aborta sozinho aos ~95 s, antes de
aparecer o título, com o erro `0x1a80a` (`InvalidCmifOutHeader`: módulo 10, descrição 212). Volta
para a tela inicial do Eden. Para capturar o rastreamento quando isso acontece, instale o APK de
diagnóstico e leia estes dois arquivos:

```bash
adb logcat -c
# abrir o jogo e esperar a falha
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log > kuro_crash.txt
```

O rastreamento do abort (`SetTerminateResult: result=0x1a80a`, `Break: Userspace PANIC!` e os
endereços do `nnSdk`) também fica em `files/log/eden_log.txt`, dentro de
`/storage/emulated/0/Android/data/dev.eden.eden_emulator.debug/`.

## 8. Se algo falhar

- **Erro do compilador do Compose em `:switchui`**: `app/build.gradle.kts` fixa
  `kotlinCompilerExtensionVersion = "1.5.14"`. Não mude sozinho: o compilador do Compose precisa
  coincidir com a versão do Kotlin.
- **`Cannot specify compile options for target "boost_..."`**: o patch do passo 3 não está aplicado.
- **`CMake Error ... file COPY cannot find ... libVkLayer_khronos_validation.so`**: falta a opção
  do passo 5.
- **`Required program glslangValidator not found`**: não está no `PATH` nem em `tools/glslang/bin`,
  ou o arquivo não se chama assim.
- **`El JDK de ... es Java 26. Eden necesita Java 21.`**: mude o `JAVA_HOME`.
- **`llvm-ar.exe: error: ... No such file or directory`**: você está compilando o sabor `chromeOS`.
  Use `assembleMainlineRelease`.
- **Um pacote fica vazio em `vendor/eden/.cache/cpm/`**: apague essa pasta do pacote e compile de
  novo para que ele seja baixado outra vez.

## 9. APK de diagnóstico (rastreamento de falhas nativas sem root)

Serve para ver onde o Eden morre em uma falha nativa (por exemplo, ao sair de um jogo) em um celular
sem root. É o mesmo APK com um manipulador de sinais extra, desligado no build normal.

```bash
GLSLANG_DIR=/g/tools/glslang/bin android/scripts/build-kuro-diagnostic.sh
adb install -r vendor/eden/src/android/app/build/outputs/apk/mainline/debug/Kuro-diagnostico.apk
```

O manipulador é instalado ao carregar `libyuzu-android.so` e grava cada falha no logcat com a tag
`KuroCrash` e em `kuro_crash.log`, dentro da pasta de dados do app:

```bash
adb logcat -c
# abrir o jogo, sair, etc.
adb logcat -d -s KuroCrash > crash.txt
adb shell run-as dev.eden.eden_emulator.debug cat kuro_crash.log
```

Para converter os endereços (`libyuzu-android.so+0x...`) em nomes de função:

```bash
android/scripts/symbolize-crash.sh crash.txt
```

O patch é aplicado só com `android/scripts/patch-kuro.sh` (está em
`android/patches/kuro/0002-crash-handler.patch`). Além do manipulador, o patch corrige uma linha de
`arm_nce.cpp`: o manipulador de falhas de alinhamento do Eden agora guarda a ação anterior do
`SIGBUS` (antes a chamava com um ponteiro nulo e o processo morria). Essa correção também é compilada
no APK normal.
