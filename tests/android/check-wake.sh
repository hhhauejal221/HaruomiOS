#!/usr/bin/env bash
# Run after HomeCheck on a disposable, unlocked emulator with the default screen lock.
set -euo pipefail
case "$(adb get-serialno)" in
    emulator-*) ;;
    *) echo "Select a test emulator with ANDROID_SERIAL." >&2; exit 2;;
esac
test "$(adb shell -n getprop ro.kernel.qemu | tr -d '\r')" = 1
adb shell -n '
set -e
component=jp.haruomi.space/.MainActivity
top_activity() {
    dumpsys activity activities | grep topResumedActivity | head -n 1
}
wait_home() {
    n=0
    while [ "$n" -lt 20 ]; do
        top=$(top_activity)
        case "$top" in
            *"$component"*) echo "$top"; return 0 ;;
            *jp.haruomi.space/.LockActivity*) echo "Unexpected clock after wake"; return 1 ;;
        esac
        n=$((n+1))
        sleep 1
    done
    echo "Expected home, got $top"
    return 1
}
wake_display() {
    input keyevent KEYCODE_WAKEUP
    wm dismiss-keyguard
}
wake_display
am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -n "$component"
wait_home
sleep 5
trap wake_display EXIT
input keyevent KEYCODE_SLEEP
sleep 3
dumpsys power | grep -E "mWakefulness=(Asleep|Dozing)"
wake_display
trap - EXIT
wait_home
sleep 5
wait_home
if dumpsys activity activities | grep -F "jp.haruomi.space/.LockActivity"; then
    echo "A clock activity remained on the stack"
    exit 1
fi
echo "PASS: wake returned to the launcher without a second lock screen"
'
