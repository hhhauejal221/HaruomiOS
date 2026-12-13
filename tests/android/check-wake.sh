#!/usr/bin/env bash
# Use an unlocked, disposable emulator with swipe-only keyguard and default launcher settings.
set -euo pipefail
case "$(adb get-serialno)" in
    emulator-*) ;;
    *) echo "Select a test emulator with ANDROID_SERIAL." >&2; exit 2;;
esac
test "$(adb shell -n getprop ro.kernel.qemu | tr -d '\r')" = 1
prefix=jp.haruomi.space/.
if [[ ${HARU_GLASS_BUILD:-0} == 1 ]]; then
    prefix=jp.haruomi.space.glass/jp.haruomi.space.
fi
adb shell -n "prefix=$prefix;"'
set -e
home=${prefix}MainActivity
clock=${prefix}LockActivity
wait_top() {
    n=0
    while [ "$n" -lt 35 ]; do
        top=$(dumpsys activity activities | grep topResumedActivity | head -n 1)
        case "$top" in
            *"$1"*) echo "$top"; return 0 ;;
        esac
        n=$((n+1))
        sleep 1
    done
    echo "Expected $1, got $top"
    return 1
}
input keyevent KEYCODE_WAKEUP
wm dismiss-keyguard
am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "$home"
wait_top "$home"
sleep 5
trap "input keyevent KEYCODE_WAKEUP" EXIT
input keyevent KEYCODE_SLEEP
sleep 5
dumpsys power | grep -E "mWakefulness=(Asleep|Dozing)"
input keyevent KEYCODE_WAKEUP
trap - EXIT
wait_top "$clock"
sleep 4
size=$(wm size | tail -n 1 | cut -d" " -f3)
w=${size%x*}
h=${size#*x}
input swipe $((w/2)) $((h*3/4)) $((w/2)) $((h/4)) 350
wait_top "$home"
sleep 5
wait_top "$home"
if dumpsys activity activities | grep "Hist " | grep -F "$clock"; then
    echo "Clock activity remained on the stack"
    exit 1
fi
echo "PASS: one clock, swipe returns home without a second clock"
'
