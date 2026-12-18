# F0: banco de testes com devkitPro e Eden

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | **Português (Brasil)** | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

Runbook da fase F0 do plano (`PLAN_NUCLEO_SWITCH.md`). Tudo é feito neste PC, com Windows.

Resultado esperado ao final:

- `tests/fixtures/Cpp-Snake-NX.nro` e `tests/fixtures/hello-world.nro` compilados.
- `tests/fixtures/EXPECTED.txt` com hashes, versões e data.
- Três capturas em `android/docs/capturas-f0/`.
- Os `.nro` fora do APK e fora do commit.

## 1. Instalar o devkitPro

Os comandos de compilação rodam no shell do devkitPro, não no Git Bash. O Git Bash não tem
`DEVKITPRO` nem o compilador de ARM64.

1. Baixar o instalador gráfico em <https://github.com/devkitPro/installer/releases/latest>.
   O arquivo se chama `devkitProInstaller-x64.exe` (ou similar).
2. Executá-lo com permissões de administrador. Caminho padrão: `C:\devkitPro`. Aceitar tudo.
3. Abrir **devkitPro MSYS2** no menu Iniciar. Esse shell já define `DEVKITPRO=/opt/devkitpro`.
4. Atualizar o pacman. Se pedir para fechar a janela, fechá-la, abrir outra e repetir:

   ```
   pacman -Syu --needed
   ```

5. Instalar o grupo de Switch. Traz `devkitA64`, `libnx`, `switch-tools` e `switch-examples`:

   ```
   pacman -S --needed switch-dev
   ```

6. Verificar. Os quatro comandos precisam responder:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   Esperado: `/opt/devkitpro`, uma versão de GCC 14 ou maior, as três linhas de `pacman -Q`, e o
   arquivo `switch_rules`.

## 2. Compilar Cpp-Snake-NX

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

Sai `Cpp-Snake-NX.nro` nessa mesma pasta. O nome vem do nome da pasta
(`TARGET := $(notdir $(CURDIR))` no Makefile dele). Se clonar em outra pasta, o `.nro` muda de
nome.

## 3. Compilar hello-world

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

Sai `hello-world.nro`. É o exemplo oficial: console de texto e saída com Plus.

## 4. Copiar para fixtures e medir hashes

```
cd "/g/Projetos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

Escrever `tests/fixtures/EXPECTED.txt` com este formato e commitar:

```
# F0 fixtures. Um .nro por linha: sha256, tamanho em bytes, nome.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <versão de aarch64-none-elf-gcc>
libnx=<saída de pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

Os hashes são deste toolchain. Se a versão do devkitA64 ou do libnx mudar, o `.nro` pode mudar:
compila-se de novo e atualiza-se `EXPECTED.txt` com a versão nova.

## 5. Capturas de referência no Eden

O Eden já está instalado: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, versão v0.2.1,
firmware 22.1.0.

1. Abrir o Eden.
2. `File` → `Add New Game Directory...` e escolher
   `G:\Projetos AI\switchjs-emulator-&-os\tests\fixtures`.
3. Executar `hello-world.nro`. Deve mostrar o texto no console e sair com Plus.
4. Executar `Cpp-Snake-NX.nro`. Deve mostrar o tabuleiro com `#`, a cobra `O` e a fruta `F`.
   Mover com o D-pad. Perder de propósito para ver `Game over!`.
5. Salvar as capturas com `Win+Shift+S` em `android/docs/capturas-f0/`, como PNG:

   | Arquivo | O que precisa aparecer |
   | --- | --- |
   | `hello-world.png` | o texto do console, sem lixo nem cores invertidas |
   | `snake-01-tablero.png` | tabuleiro 80x45 com moldura de `#`, cobra verde e fruta |
   | `snake-02-game-over.png` | `Game over!`, a pontuação e a linha de Plus/Minus |

As três capturas são commitadas: são a referência contra a qual comparamos o núcleo.

## 6. Manter os .nro fora do APK e do commit

Já está configurado no `.gitignore` da raiz:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

Verificação, com os arquivos já copiados:

```
cd "/g/Projetos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # não deve listar nenhum .nro
```

`git check-ignore` precisa imprimir a regra que o ignora. Se não imprimir nada, a regra não está
ativa.

Para o APK: as fixtures ficam em `tests/fixtures`, fora de `android/`. O Gradle só empacota
`android/app/src/main/{res,assets}`, então não as vê. Duas regras para não quebrar isso:

- Não copiar `.nro` para `android/app/src/main/assets`.
- Depois de montar o APK, confirmar: `unzip -l app-debug.apk | grep -i "\.nro"` não devolve nada.

## 7. Pronto quando

- [ ] `pacman -Q libnx` responde com uma versão.
- [ ] Os dois `.nro` existem em `tests/fixtures/`.
- [ ] `EXPECTED.txt` tem os dois hashes e as versões.
- [ ] As três capturas estão em `android/docs/capturas-f0/`.
- [ ] `git status` não mostra `.nro`.
- [ ] `unzip -l` do APK não mostra `.nro`.

São commitados: `EXPECTED.txt`, as três capturas e este documento. Os `.nro` ficam no PC.

## 8. Se algo falhar

| Sintoma | Causa | Correção |
| --- | --- | --- |
| `DEVKITPRO is not set` | os comandos rodaram no Git Bash | usar o shell devkitPro MSYS2 |
| `pacman: command not found` | o instalador do devkitPro não foi instalado | repetir o passo 1 |
| `switch_rules: No such file` | falta o grupo `switch-dev` | `pacman -S --needed switch-dev` |
| O `.nro` não aparece com o nome esperado | `TARGET` pega o nome da pasta | clonar com o nome exato ou renomear o `.nro` |
| O Eden não lista o jogo | o diretório aponta para outro lugar | `Add New Game Directory` para `tests/fixtures` |
| O hash não coincide com `EXPECTED.txt` | outra versão de devkitA64 ou libnx | anotar a versão nova e atualizar `EXPECTED.txt` |
