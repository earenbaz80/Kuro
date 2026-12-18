# F0：使用 devkitPro 和 Eden 的测试台

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | **简体中文**

计划中 F0 阶段的操作手册（`PLAN_NUCLEO_SWITCH.md`）。全部在这台 Windows PC 上完成。

最终预期结果：

- 已编译 `tests/fixtures/Cpp-Snake-NX.nro` 和 `tests/fixtures/hello-world.nro`。
- `tests/fixtures/EXPECTED.txt` 包含哈希、版本和日期。
- `android/docs/capturas-f0/` 中有三张截图。
- `.nro` 不放入 APK，也不提交到仓库。

## 1. 安装 devkitPro

编译命令要在 devkitPro shell 中运行，而不是 Git Bash。Git Bash 没有 `DEVKITPRO`，也没有 ARM64 编译器。

1. 从 <https://github.com/devkitPro/installer/releases/latest> 下载图形安装程序。文件名是 `devkitProInstaller-x64.exe`（或类似名称）。
2. 以管理员权限运行。默认路径：`C:\devkitPro`。全部接受。
3. 从开始菜单打开 **devkitPro MSYS2**。该 shell 已定义 `DEVKITPRO=/opt/devkitpro`。
4. 更新 pacman。如果它要求关闭窗口，关闭后重新打开并重复：

   ```
   pacman -Syu --needed
   ```

5. 安装 Switch 套件。它包含 `devkitA64`、`libnx`、`switch-tools` 和 `switch-examples`：

   ```
   pacman -S --needed switch-dev
   ```

6. 验证。四条命令都必须有输出：

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   预期：`/opt/devkitpro`、GCC 14 或更高版本、`pacman -Q` 的三行输出，以及 `switch_rules` 文件。

## 2. 编译 Cpp-Snake-NX

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

会在同一文件夹生成 `Cpp-Snake-NX.nro`。名称取自文件夹名（其 Makefile 中的 `TARGET := $(notdir $(CURDIR))`）。如果克隆到别的文件夹，`.nro` 的名称会改变。

## 3. 编译 hello-world

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

生成 `hello-world.nro`。这是官方示例：文本控制台，用 Plus 键退出。

## 4. 复制到 fixtures 并计算哈希

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

按以下格式编写 `tests/fixtures/EXPECTED.txt` 并提交：

```
# F0 fixtures. Un .nro por línea: sha256, tamaño en bytes, nombre.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <versión de aarch64-none-elf-gcc>
libnx=<salida de pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

哈希来自该工具链。如果 devkitA64 或 libnx 的版本变化，`.nro` 可能改变：重新编译并用新版本更新 `EXPECTED.txt`。

## 5. 在 Eden 中截取参考截图

Eden 已经安装：`E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`，版本 v0.2.1，固件 22.1.0。

1. 打开 Eden。
2. `File` → `Add New Game Directory...`，选择 `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures`。
3. 运行 `hello-world.nro`。应显示控制台文本，并用 Plus 键退出。
4. 运行 `Cpp-Snake-NX.nro`。应显示带 `#` 的棋盘、蛇 `O` 和水果 `F`。用方向键移动。故意失败以查看 `Game over!`。
5. 用 `Win+Shift+S` 将截图保存到 `android/docs/capturas-f0/`，格式为 PNG：

   | 文件 | 应看到的内容 |
   | --- | --- |
   | `hello-world.png` | 控制台文本，没有乱码或反色 |
   | `snake-01-tablero.png` | 80x45 棋盘，带 `#` 边框、绿色蛇和水果 |
   | `snake-02-game-over.png` | `Game over!`、分数以及 Plus/Minus 行 |

这三张截图会被提交：它们是我们比较核心的参考。

## 6. 让 .nro 不进入 APK 和提交

根目录的 `.gitignore` 已配置：

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

复制文件后验证：

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # 不应列出任何 .nro
```

`git check-ignore` 必须打印忽略它的规则。如果没有打印任何内容，说明规则未生效。

对于 APK：fixtures 位于 `tests/fixtures`，在 `android/` 之外。Gradle 只打包 `android/app/src/main/{res,assets}`，所以看不到它们。为避免破坏这一点，遵循两条规则：

- 不要把 `.nro` 复制到 `android/app/src/main/assets`。
- 构建 APK 后确认：`unzip -l app-debug.apk | grep -i "\.nro"` 不返回任何内容。

## 7. 完成条件

- [ ] `pacman -Q libnx` 返回版本号。
- [ ] `tests/fixtures/` 中存在两个 `.nro`。
- [ ] `EXPECTED.txt` 包含两个哈希和版本。
- [ ] `android/docs/capturas-f0/` 中有三张截图。
- [ ] `git status` 不显示 `.nro`。
- [ ] APK 的 `unzip -l` 不显示 `.nro`。

提交：`EXPECTED.txt`、三张截图和本文档。`.nro` 留在 PC 上。

## 8. 如果出错

| 症状 | 原因 | 解决 |
| --- | --- | --- |
| `DEVKITPRO is not set` | 命令在 Git Bash 中运行 | 使用 devkitPro MSYS2 shell |
| `pacman: command not found` | 未安装 devkitPro 安装程序 | 重复第 1 步 |
| `switch_rules: No such file` | 缺少 `switch-dev` 套件 | `pacman -S --needed switch-dev` |
| `.nro` 没有以预期名称出现 | `TARGET` 取文件夹名 | 用准确名称克隆或重命名 `.nro` |
| Eden 没有列出游戏 | 目录指向别处 | `Add New Game Directory` 指向 `tests/fixtures` |
| 哈希与 `EXPECTED.txt` 不一致 | 使用了不同的 devkitA64 或 libnx 版本 | 记录新版本并更新 `EXPECTED.txt` |
