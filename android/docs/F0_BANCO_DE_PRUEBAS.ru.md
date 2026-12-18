# F0: стенд тестирования с devkitPro и Eden

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | **Русский** | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | [한국어](F0_BANCO_DE_PRUEBAS.ko.md) | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

Runbook фазы F0 плана (`PLAN_NUCLEO_SWITCH.md`). Всё делается на этом ПК, в Windows.

Ожидаемый результат в конце:

- `tests/fixtures/Cpp-Snake-NX.nro` и `tests/fixtures/hello-world.nro` скомпилированы.
- `tests/fixtures/EXPECTED.txt` с хэшами, версиями и датой.
- Три скриншота в `android/docs/capturas-f0/`.
- `.nro` вне APK и вне коммита.

## 1. Установка devkitPro

Команды сборки выполняются в оболочке devkitPro, не в Git Bash. В Git Bash нет `DEVKITPRO` и
компилятора ARM64.

1. Скачайте графический установщик с <https://github.com/devkitPro/installer/releases/latest>.
   Файл называется `devkitProInstaller-x64.exe` (или похоже). 
2. Запустите его с правами администратора. Путь по умолчанию: `C:\devkitPro`. Примите всё.
3. Откройте **devkitPro MSYS2** из меню Пуск. В этой оболочке уже задан `DEVKITPRO=/opt/devkitpro`.
4. Обновите pacman. Если он просит закрыть окно, закройте его, откройте снова и повторите:

   ```
   pacman -Syu --needed
   ```

5. Установите группу Switch. Она содержит `devkitA64`, `libnx`, `switch-tools` и `switch-examples`:

   ```
   pacman -S --needed switch-dev
   ```

6. Проверьте. Все четыре команды должны ответить:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   Ожидается: `/opt/devkitpro`, версия GCC 14 или новее, три строки `pacman -Q` и файл
   `switch_rules`.

## 2. Сборка Cpp-Snake-NX

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

В этой же папке появляется `Cpp-Snake-NX.nro`. Имя берётся из имени папки
(`TARGET := $(notdir $(CURDIR))` в его Makefile). Если клонировать в другую папку, `.nro`
переименуется.

## 3. Сборка hello-world

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

Появляется `hello-world.nro`. Это официальный пример: текстовая консоль и выход через Plus.

## 4. Копирование в fixtures и измерение хэшей

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

Запишите `tests/fixtures/EXPECTED.txt` в этом формате и закоммитьте:

```
# F0 fixtures. Один .nro на строку: sha256, размер в байтах, имя.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <версия aarch64-none-elf-gcc>
libnx=<вывод pacman -Q libnx>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

Хэши относятся к этому toolchain. Если версия devkitA64 или libnx изменится, `.nro` может
измениться: пересоберите его и обновите `EXPECTED.txt` новой версией.

## 5. Эталонные скриншоты в Eden

Eden уже установлен: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, версия v0.2.1,
прошивка 22.1.0.

1. Откройте Eden.
2. `File` → `Add New Game Directory...` и выберите
   `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures`.
3. Запустите `hello-world.nro`. Должен появиться текст в консоли, а выход — через Plus.
4. Запустите `Cpp-Snake-NX.nro`. Должно появиться поле с `#`, змейка `O` и фрукт `F`.
   Двигайтесь D-pad. Специально проиграйте, чтобы увидеть `Game over!`.
5. Сохраните скриншоты через `Win+Shift+S` в `android/docs/capturas-f0/` как PNG:

   | Файл | Что должно быть видно |
   | --- | --- |
   | `hello-world.png` | текст консоли, без мусора и инвертированных цветов |
   | `snake-01-tablero.png` | поле 80x45 с рамкой из `#`, зелёная змейка и фрукт |
   | `snake-02-game-over.png` | `Game over!`, счёт и строка Plus/Minus |

Три скриншота коммитятся: это эталон, с которым мы сравниваем ядро.

## 6. Держать .nro вне APK и коммита

Уже настроено в `.gitignore` корня:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

Проверка с уже скопированными файлами:

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # не должно перечислять ни один .nro
```

`git check-ignore` должен вывести правило, которое его игнорирует. Если ничего не выводит, правило не
активно.

Для APK: fixtures находятся в `tests/fixtures`, вне `android/`. Gradle упаковывает только
`android/app/src/main/{res,assets}`, поэтому не видит их. Два правила, чтобы не сломать это:

- Не копировать `.nro` в `android/app/src/main/assets`.
- После сборки APK убедиться: `unzip -l app-debug.apk | grep -i "\.nro"` ничего не возвращает.

## 7. Готово, когда

- [ ] `pacman -Q libnx` отвечает с версией.
- [ ] Оба `.nro` есть в `tests/fixtures/`.
- [ ] В `EXPECTED.txt` есть оба хэша и версии.
- [ ] Три скриншота находятся в `android/docs/capturas-f0/`.
- [ ] `git status` не показывает `.nro`.
- [ ] `unzip -l` от APK не показывает `.nro`.

Коммитятся: `EXPECTED.txt`, три скриншота и этот документ. `.nro` остаются на ПК.

## 8. Если что-то не работает

| Симптом | Причина | Исправление |
| --- | --- | --- |
| `DEVKITPRO is not set` | команды запущены в Git Bash | использовать оболочку devkitPro MSYS2 |
| `pacman: command not found` | установщик devkitPro не установлен | повторить шаг 1 |
| `switch_rules: No such file` | falta группа `switch-dev` | `pacman -S --needed switch-dev` |
| `.nro` не появляется с ожидаемым именем | `TARGET` берёт имя папки | клонировать с точным именем или переименовать `.nro` |
| Eden не показывает игру | каталог указывает не туда | `Add New Game Directory` на `tests/fixtures` |
| Хэш не совпадает с `EXPECTED.txt` | другая версия devkitA64 или libnx | записать новую версию и обновить `EXPECTED.txt` |
