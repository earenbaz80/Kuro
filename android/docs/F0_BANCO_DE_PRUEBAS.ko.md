# F0: devkitPro와 Eden 테스트 벤치

[Español](F0_BANCO_DE_PRUEBAS.md) | [English](F0_BANCO_DE_PRUEBAS.en.md) | [Deutsch](F0_BANCO_DE_PRUEBAS.de.md) | [Français](F0_BANCO_DE_PRUEBAS.fr.md) | [Italiano](F0_BANCO_DE_PRUEBAS.it.md) | [Português (Brasil)](F0_BANCO_DE_PRUEBAS.pt-BR.md) | [Русский](F0_BANCO_DE_PRUEBAS.ru.md) | [日本語](F0_BANCO_DE_PRUEBAS.ja.md) | **한국어** | [简体中文](F0_BANCO_DE_PRUEBAS.zh-CN.md)

계획(`PLAN_NUCLEO_SWITCH.md`)의 F0 단계 런북. 모든 작업은 이 PC에서 Windows로 수행합니다.

마지막에 기대하는 결과:

- `tests/fixtures/Cpp-Snake-NX.nro`와 `tests/fixtures/hello-world.nro` 컴파일 완료.
- 해시, 버전, 날짜가 있는 `tests/fixtures/EXPECTED.txt`.
- `android/docs/capturas-f0/`에 스크린샷 세 개.
- `.nro`는 APK 밖, 커밋 밖에 있음.

## 1. devkitPro 설치

빌드 명령은 Git Bash가 아니라 devkitPro 셸에서 실행합니다. Git Bash에는 `DEVKITPRO`와 ARM64
컴파일러가 없습니다.

1. <https://github.com/devkitPro/installer/releases/latest>에서 그래픽 설치 프로그램을
   내려받습니다. 파일 이름은 `devkitProInstaller-x64.exe`(또는 비슷한 이름)입니다.
2. 관리자 권한으로 실행합니다. 기본 경로: `C:\devkitPro`. 모두 수락합니다.
3. 시작 메뉴에서 **devkitPro MSYS2**를 엽니다. 이 셸은 이미 `DEVKITPRO=/opt/devkitpro`를
   정의합니다.
4. pacman을 업데이트합니다. 창을 닫으라고 하면 닫고 다시 열어 반복합니다:

   ```
   pacman -Syu --needed
   ```

5. Switch 그룹을 설치합니다. `devkitA64`, `libnx`, `switch-tools`, `switch-examples`가 포함됩니다:

   ```
   pacman -S --needed switch-dev
   ```

6. 확인합니다. 네 명령 모두 응답해야 합니다:

   ```
   echo $DEVKITPRO
   aarch64-none-elf-gcc --version
   pacman -Q libnx devkitA64 switch-tools
   ls $DEVKITPRO/libnx/switch_rules
   ```

   예상: `/opt/devkitpro`, GCC 14 이상 버전, `pacman -Q`의 세 줄, `switch_rules` 파일.

## 2. Cpp-Snake-NX 컴파일

```
mkdir -p /c/dev/switchhomebrew
cd /c/dev/switchhomebrew
git clone https://github.com/CompSciOrBust/Cpp-Snake-NX.git
cd Cpp-Snake-NX
make -j$(nproc)
```

같은 폴더에 `Cpp-Snake-NX.nro`가 생성됩니다. 이름은 폴더 이름에서 가져옵니다(Makefile의
`TARGET := $(notdir $(CURDIR))`). 다른 폴더에 클론하면 `.nro` 이름이 바뀝니다.

## 3. hello-world 컴파일

```
cd /c/dev/switchhomebrew
git clone --depth 1 https://github.com/switchbrew/switch-examples.git
cd switch-examples/graphics/printing/hello-world
make -j$(nproc)
```

`hello-world.nro`가 생성됩니다. 공식 예제이며 텍스트 콘솔과 Plus로 종료합니다.

## 4. fixtures에 복사하고 해시 측정

```
cd "/g/Proyectos AI/switchjs-emulator-&-os/tests/fixtures"
cp /c/dev/switchhomebrew/Cpp-Snake-NX/Cpp-Snake-NX.nro .
cp /c/dev/switchhomebrew/switch-examples/graphics/printing/hello-world/hello-world.nro .
sha256sum Cpp-Snake-NX.nro hello-world.nro
```

다음 형식으로 `tests/fixtures/EXPECTED.txt`를 작성하고 커밋합니다:

```
# F0 fixtures. 한 줄에 .nro 하나: sha256, 바이트 크기, 이름.
fecha=2026-12-14
eden=v0.2.1
firmware=22.1.0
toolchain=devkitA64 <aarch64-none-elf-gcc 버전>
libnx=<pacman -Q libnx 출력>

<sha256>  <bytes>  Cpp-Snake-NX.nro
<sha256>  <bytes>  hello-world.nro
```

해시는 이 toolchain 기준입니다. devkitA64 또는 libnx 버전이 바뀌면 `.nro`가 달라질 수 있습니다.
다시 컴파일하고 새 버전으로 `EXPECTED.txt`를 갱신합니다.

## 5. Eden의 참고용 스크린샷

Eden은 이미 설치되어 있습니다: `E:\NS\Eden-Windows-v0.2.1-amd64-gcc-standard\eden.exe`, 버전
v0.2.1, 펌웨어 22.1.0.

1. Eden을 엽니다.
2. `File` → `Add New Game Directory...`를 선택하고
   `G:\Proyectos AI\switchjs-emulator-&-os\tests\fixtures`를 고릅니다.
3. `hello-world.nro`를 실행합니다. 콘솔에 텍스트가 보이고 Plus로 종료되어야 합니다.
4. `Cpp-Snake-NX.nro`를 실행합니다. `#` 보드, 뱀 `O`, 과일 `F`가 보여야 합니다.
   D-pad로 이동합니다. 일부러 져서 `Game over!`를 확인합니다.
5. `Win+Shift+S`로 스크린샷을 찍어 `android/docs/capturas-f0/`에 PNG로 저장합니다:

   | 파일 | 보여야 할 내용 |
   | --- | --- |
   | `hello-world.png` | 콘솔 텍스트, 깨진 문자나 반전 색상 없음 |
   | `snake-01-tablero.png` | `#` 테두리, 초록 뱀, 과일이 있는 80x45 보드 |
   | `snake-02-game-over.png` | `Game over!`, 점수, Plus/Minus 줄 |

세 스크린샷은 커밋합니다. 코어를 비교할 기준입니다.

## 6. .nro를 APK와 커밋 밖에 유지하기

루트 `.gitignore`에 이미 설정되어 있습니다:

```
tests/fixtures/*.nro
tests/fixtures/*.elf
tests/fixtures/*.nacp
tests/fixtures/build/
tests/fixtures/manifest.txt
```

이미 파일을 복사한 뒤 확인합니다:

```
cd "/g/Proyectos AI/switchjs-emulator-&-os"
git check-ignore -v tests/fixtures/Cpp-Snake-NX.nro
git status --short          # ningún .nro debe aparecer
```

`git check-ignore`는 무시 규칙을 출력해야 합니다. 아무것도 출력하지 않으면 규칙이 활성화되지
않은 것입니다.

APK에 관해서는 fixtures가 `android/` 밖의 `tests/fixtures`에 있습니다. Gradle은
`android/app/src/main/{res,assets}`만 패키징하므로 fixtures를 보지 않습니다. 빌드를 깨지 않기
위한 두 규칙:

- `.nro`를 `android/app/src/main/assets`에 복사하지 않습니다.
- APK를 빌드한 뒤 `unzip -l app-debug.apk | grep -i "\.nro"`가 아무것도 반환하지 않는지
  확인합니다.

## 7. 완료 조건

- [ ] `pacman -Q libnx`가 버전을 반환합니다.
- [ ] 두 `.nro`가 `tests/fixtures/`에 있습니다.
- [ ] `EXPECTED.txt`에 두 해시와 버전이 있습니다.
- [ ] 세 스크린샷이 `android/docs/capturas-f0/`에 있습니다.
- [ ] `git status`에 `.nro`가 없습니다.
- [ ] APK의 `unzip -l`에 `.nro`가 없습니다.

커밋 대상: `EXPECTED.txt`, 세 스크린샷, 이 문서. `.nro`는 PC에 남습니다.

## 8. 문제가 생기면

| 증상 | 원인 | 해결 |
| --- | --- | --- |
| `DEVKITPRO is not set` | 명령을 Git Bash에서 실행함 | devkitPro MSYS2 셸 사용 |
| `pacman: command not found` | devkitPro 설치 프로그램이 설치되지 않음 | 1단계 반복 |
| `switch_rules: No such file` | `switch-dev` 그룹 누락 | `pacman -S --needed switch-dev` |
| `.nro`가 기대한 이름으로 나오지 않음 | `TARGET`이 폴더 이름을 사용함 | 정확한 이름으로 클론하거나 `.nro` 이름 변경 |
| Eden이 게임을 목록에 표시하지 않음 | 디렉터리가 다른 곳을 가리킴 | `Add New Game Directory`로 `tests/fixtures` 지정 |
| 해시가 `EXPECTED.txt`와 다름 | devkitA64 또는 libnx 버전이 다름 | 새 버전을 기록하고 `EXPECTED.txt` 갱신 |
