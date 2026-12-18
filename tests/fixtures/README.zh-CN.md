# F0 fixtures

[Español](README.md) | [English](README.en.md) | [Deutsch](README.de.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Русский](README.ru.md) | [日本語](README.ja.md) | [한국어](README.ko.md) | **简体中文**

本地文件夹。测试用 `.nro` 放在这里，**不会提交**。

- 根目录的 `.gitignore` 忽略 `*.nro`、`*.elf`、`*.nacp`、`build/` 和 `manifest.txt`。
- 该文件夹位于 `android/` 之外，因此 Gradle 永远不会把它放进 APK。

## 运行手册后的预期内容

| 文件 | 来源 |
| --- | --- |
| `Cpp-Snake-NX.nro` | 构建自 `CompSciOrBust/Cpp-Snake-NX` |
| `hello-world.nro` | 构建自 `switchbrew/switch-examples/graphics/printing/hello-world` |
| `EXPECTED.txt` | 测得的哈希和工具链版本。这个文件会提交 |

完整步骤见：`android/docs/F0_BANCO_DE_PRUEBAS.zh-CN.md`。
