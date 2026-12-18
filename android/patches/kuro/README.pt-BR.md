# Patches de build para o Kuro

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | **Português (Brasil)** | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

O Eden precisa de várias correções para compilar e funcionar bem no Android nesta máquina. Os patches
0001 e 0002 são de build e diagnóstico; 0003, 0004, 0005, 0007 e 0008 mexem em desempenho, nome de
perfil, camada nativa e otimização. O `0009-kuro-app.patch` adiciona o app Kuro completo sobre o Eden.

Todos os patches são feitos para o commit `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` do Eden.

## `0001-build-fixes.patch`

1. `CMakeLists.txt`: as quatro linhas que põem opções de compilação aos alvos `boost_heap`,
   `boost_icl`, `boost_asio` e `boost_process` agora ficam dentro de `if (TARGET ...)`. Sem isso, o
   CMake para quando o pacote do Boost não cria esses alvos.
2. `CMakeModules/CPMUtil.cmake`: ao terminar de descompactar um pacote, o Eden renomeia a pasta
   extraída. No Windows essa renomeação falha com `Access is denied` e o pacote fica vazio. Foi
   trocada por uma cópia.

## `0002-crash-handler.patch` — APK de diagnóstico

Não é necessário para o APK normal: o manipulador fica desligado se não for compilado com
`-DKURO_CRASH_HANDLER=ON` (ativado por `android/scripts/build-kuro-diagnostic.sh`). A correção de
`arm_nce.cpp` é a exceção: é compilada sempre.

1. `src/android/app/src/main/jni/crash_handler.cpp` (arquivo novo): manipulador de sinais que grava
   o rastreamento no logcat com a tag `KuroCrash` e em `kuro_crash.log` na pasta do app. É instalado
   por um construtor da biblioteca e chama `sigaction` da libc diretamente, porque a ART substitui
   `sigaction` e o Eden desvia desse substituto. Também encaminha as falhas que não são dele ao
   manipulador anterior (ART ou debuggerd).
2. `src/android/app/src/main/jni/CMakeLists.txt`: adiciona o arquivo e define `KURO_CRASH_HANDLER`
   para `yuzu-android` e `core` quando a opção está ligada.
3. `src/core/arm/nce/arm_nce.cpp`: quando o Eden instala seu manipulador de falhas de alinhamento,
   agora guarda a ação anterior do `SIGBUS` (`&g_orig_bus_action`). Antes passava `nullptr`, então o
   manipulador de alinhamento chamava um ponteiro nulo e o processo morria com `SIGSEGV`. É uma
   correção real e também é compilada no APK normal.

## `0003-upload-subblock.patch` — carregamento rápido

Correção de desempenho em `src/video_core/engines/engine_upload.cpp`. Nos uploads de textura
"block linear" (não lineares), o Eden lia e escrevia a superfície inteira mesmo que o upload
trouxesse uma única linha. Police Stories sobe uma textura de 64 MB linha por linha: com o código
anterior cada linha copiava 64 MB de ida e volta (mais de 500 GB no total). Agora só se leem e
escrevem os blocos que o upload toca (2 MB por linha). O carregamento cai de ~100 s para ~20 s no
celular. Não muda o resultado desenhado. É compilado sempre.

## `0004-kuro-profile-name.patch` — perfil padrão

Em uma instalação nova, o código nativo criava o perfil com o nome `Eden` até que a gestão de
perfis fosse aberta. Agora as quatro chamadas que criam o perfil padrão (`native.cpp`,
`acc/profile_manager.cpp` e `acc/acc.cpp`) usam `Kuro`. É compilado sempre.

## `0005-kuro-native-fixes.patch` — robustez da camada Android

1. `native.cpp`: ao renomear um perfil são copiados no máximo 32 bytes UTF-8 em
   `profile.username`, sem estourar o array.
2. `native.cpp`: `EmulationSession` libera a janela nativa anterior ao trocar de superfície, e as
   consultas de driver/modelo liberam sua `ANativeWindow` temporária, mesmo se falharem.
3. `native.cpp`: as propriedades do Vulkan e o suporte de frame generation são consultados uma única
   vez e compartilhados; também são cacheadas as informações do driver e o modelo de GPU por caminho
   do driver.
4. `native_input.cpp`: são liberados os arrays JNI de `onReadNfcTag` e `connectControllersImpl`, e as
   referências locais de `getInputDevices` e `getInputProfileNames`.
5. `AndroidManifest.xml` e regras de backup: o backup é desativado e todos os domínios de
   cópia/transferência são excluídos, porque incluem chaves, perfis, salvamentos e configuração.

## `0007-kuro-media-android-perf.patch` — shaders, texturas e áudio no Android

1. `audio_core/sink/sdl3_sink.cpp`: no Android usa-se o driver AAudio do SDL3 (com papel de jogo) e
   se conservam OpenSL ES e o driver padrão como reservas.
2. `video_core/renderer_vulkan/vk_pipeline_cache.cpp` e `vulkan_device.cpp`: os buffers do cache de
   pipelines são reservados sem inicializar, espera-se a serialização pendente antes de fechar e o
   aviso de progresso de carregamento é limitado a uns 100 avisos; além disso, corrige-se a mensagem
   de carregamento do cache de pipelines Vulkan.
3. `android/app/src/main/jni/android_settings.h`: o valor padrão de workers de pipelines sobe de 2
   para 4.
4. `texture_cache/texture_cache.h` e `vk_texture_cache.{h,cpp}`: no Android abaixam-se os limites de
   memória de texturas, encurta-se a retenção de imagens MSAA temporárias, libera-se o cache de cor
   temporário de amostras mistas ao destruir a imagem e criam-se as vistas de armazenamento só
   quando usadas.

## `0008-debug-native-optimization.patch` — desempenho do APK Debug

`src/android/app/build.gradle.kts`: o tipo de build `debug` compilava o código C++ sem otimizar
(`-O0`). Agora passa `-DCMAKE_CXX_FLAGS_DEBUG=-O2` e `-DCMAKE_C_FLAGS_DEBUG=-O2` ao CMake; o build
`release` já usa otimizações. Com `-O0`, Rabbids rodava a 5 FPS e Zelda fechava com SIGSEGV aos ~60 s;
com `-O2`, Rabbids chega a 30 FPS e Zelda passa do logo sem fechar.

As mudanças de desempenho do núcleo (pilhas de fibras, `CoreTiming` e espera do Dynarmic) e o
suporte de Joy-Con já estão integrados em `vendor/eden`, então não têm patch à parte.

## `0009-kuro-app.patch` — aplicação Kuro completa

Aplica todas as mudanças do Kuro sobre o Eden que o APK publicado usa: `Home Menu`, Configurações em
Compose, perfis de dispositivo, galeria de capturas, onboarding, testes de controle, controles e
Joy-Con, overlays, traduções, melhorias de áudio/texturas/desempenho e ajustes da interface.

O patch é incremental sobre o Eden `bdfc5a1207d8a3e3fcb4eb18c0b79e85a52ea6c6` com os patches
`0001`–`0008` já aplicados. Inclui arquivos binários (ícones e fundos animados), então é preciso
aplicá-lo com `git apply`, não com `patch`.

## Como se aplica

```bash
android/scripts/patch-kuro.sh              # usa vendor/eden
android/scripts/patch-kuro.sh /outra/rota  # ou um checkout em outra pasta
```

O script pula o patch se já estiver aplicado, então pode ser rodado quantas vezes for preciso.

`android/scripts/build-kuro-apk.sh` clona o Eden se faltar, aplica estes patches e compila o APK
com as outras duas coisas necessárias nesta máquina: `glslangValidator` no `PATH` e
`-DYUZU_DOWNLOAD_ANDROID_VVL=OFF` para ignorar as camadas de validação, que não baixam.

## Se o Eden mudar

Um patch que não aplica faz o script terminar com erro, sem tocar o checkout pela metade. Nesse
caso é preciso refazer o patch sobre o Eden novo.
