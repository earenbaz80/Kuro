#!/usr/bin/env bash
# Cycles the Home sort button in the demo app and prints the label and the game order.
set -u
export MSYS2_ARG_CONV_EXCL='*'   # keep device paths like /data/local/tmp as they are
ADB=/g/sdk/platform-tools/adb.exe
S=emulator-5554

"$ADB" -s "$S" wait-for-device
until [ "$("$ADB" -s "$S" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do
    sleep 3
done

"$ADB" -s "$S" install -r "G:/Proyectos AI/switchjs-emulator-&-os/android/demo-build/build/outputs/apk/Kuro-debug.apk" | tail -1
"$ADB" -s "$S" shell am start -S -n com.switchos.switchui.demo/.DemoActivity --es theme light --es screen home >/dev/null 2>&1
sleep 6

for step in 1 2 3 4; do
    "$ADB" -s "$S" shell uiautomator dump /data/local/tmp/s.xml >/dev/null 2>&1
    "$ADB" -s "$S" exec-out cat /data/local/tmp/s.xml > "/g/tmp/s$step.xml"
    echo "--- paso $step:"
    tr '<' '\n' < "/g/tmp/s$step.xml" \
        | grep -oE 'text="(A-Z|Z-A|ID|Último|Recent|Aurora Drift|Pixel Raid II|Hollow Peak|Star Forge|Neon Snake)"' \
        | sed 's/text=//' | tr '\n' ' '
    echo

    read -r X Y < <(tr '<' '\n' < "/g/tmp/s$step.xml" \
        | grep -oE 'text="(A-Z|Z-A|ID|Último|Recent)"[^>]*bounds="\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]"' \
        | head -1 \
        | grep -oE '\[[0-9]+,[0-9]+\]\[[0-9]+,[0-9]+\]' \
        | sed 's/\]\[/ /' | tr -d '[]' | tr ',' ' ' \
        | awk '{printf "%d %d\n", ($1+$3)/2, ($2+$4)/2}')

    if [ -n "${X:-}" ]; then
        "$ADB" -s "$S" shell input tap "$X" "$Y"
    else
        echo "no encontré el botón de orden"
    fi
    sleep 2
done
