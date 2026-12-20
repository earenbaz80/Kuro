# Kuro

Kuro é um emulador de Nintendo Switch para Android baseado no Eden/yuzu, com uma interface própria inspirada no Nintendo Switch.

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | **Português (Brasil)** | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | [简体中文](README.zh-CN.md)

## Recursos

- Menu inicial próprio com carrossel de jogos, indicadores de controles e atalhos rápidos.
- Ícones e identidade visual próprios no menu inicial e nas configurações, no lugar dos ícones do Material.
- Configurações e telas de controles dos jogadores migradas para Jetpack Compose.
- Configurações no estilo Nintendo Switch: aparência, idioma, controles, emulação, gráficos, áudio e dados.
- Perfis de dispositivo para otimizar automaticamente o desempenho conforme o celular.
- Gerenciamento de drivers de GPU, incluindo suporte ao Turnip em GPUs Adreno.
- Configurações de gráficos: precisão da GPU, resolução, filtros de escala, FSR/SGSR, antisserrilhado e cache de shaders.
- Suporte a controles e Joy-Con, vibração, giroscópio e sobreposição de entrada.
- Sobreposição de desempenho, efeitos de pós-processamento, geração de quadros e upscaling.
- Galeria integrada para as capturas salvas pelo Kuro.
- Exportação de diagnóstico (versão, dispositivo, GPU, configuração e registros, incluindo o log principal `kuro_log.txt`) para reportar falhas.
- Traduções em espanhol, alemão, inglês e outros idiomas.

## Requisitos

- Android 13 ou superior.
- Dispositivo `arm64-v8a`.
- Seus próprios arquivos `prod.keys` e firmware do Nintendo Switch. O Kuro não inclui chaves, firmware ou jogos.

## Instalação

Baixe o APK mais recente na seção [Releases](https://github.com/earenbaz80/Kuro/releases/latest) e instale no seu celular.

## Compilação

As instruções completas para compilar o APK do Kuro estão em [`android/BUILD_KURO_APK.pt-BR.md`](android/BUILD_KURO_APK.pt-BR.md).

Início rápido:

```bash
android/scripts/build-kuro-apk.sh
```

Se as bibliotecas nativas já foram compiladas e você alterou apenas Kotlin, recursos ou a interface:

```bash
android/scripts/build-kuro-apk-fast.sh
```

Este repo é um fork do Eden: o código do Eden e o app já estão incluídos, então não é preciso clonar o Eden nem aplicar patches. O APK fica em `src/android/app/build/outputs/apk/mainline/release/Kuro.apk`. A release v1.1.2 usa a versão `1.1.2`.

## Estrutura

- `android/BUILD_KURO_APK.pt-BR.md`: guia completo de compilação do APK.
- `android/scripts/`: scripts para compilar o APK, preparar uma release e as ferramentas de diagnóstico.
- `android/switchui/`: biblioteca Compose com as telas do Kuro.
- `android/switchui-demo/`: demonstração da interface com dados de exemplo.
- `android/hid-probe/`: ferramenta de diagnóstico para controles HID.
- `src/`: código do Eden; `src/android/app` é o app Kuro.
- `README.eden.md`: README original do Eden.
- `web/`: protótipo web anterior da interface.

## Documentação

- [Documentação Android](android/README.pt-BR.md)
- [Guia de compilação do APK](android/BUILD_KURO_APK.pt-BR.md)
- [Sonda HID do Kuro](android/hid-probe/README.pt-BR.md)
- [Rumble real no Joy-Con a partir do Android](android/docs/RUMBLE_JOYCON_ANDROID.pt-BR.md)
- [Banco de testes F0](android/docs/F0_BANCO_DE_PRUEBAS.pt-BR.md)
- [Fixtures de F0](tests/fixtures/README.pt-BR.md)

## Créditos e licença

O Kuro é distribuído sob a licença **GPL-3.0**. Mantém as licenças e créditos do Eden/yuzu e dos projetos de código aberto que tornam o emulador possível. O código do Eden está incluído como fork; sua licença e créditos estão em `LICENSE.txt`, `LICENSES/` e `README.eden.md`.

Consulte [`LICENSE`](LICENSE) para o texto completo da licença.
