tap() { python3 out/tap.py "$1"; }
shot() { adb exec-out screencap -p > out/$1.png; }
adb shell settings put global hide_error_dialogs 1
adb install out/app.apk; adb logcat -c
adb shell am start -W -n be.industriaapp/.MainActivity; sleep 8; sleep 15; tap Wait; shot home
tap Wait; sleep 2
for i in 1 2 3 4 5; do adb shell input swipe 540 1700 540 700 300; sleep 1; done
sleep 8; shot cards
tap "International Halloweenfak"; sleep 10; shot album
adb shell input tap 540 900; sleep 6; shot photo
adb shell input swipe 900 1200 150 1200 200; sleep 5; shot photo2
adb shell input keyevent BACK; sleep 2; shot grid
adb shell input swipe 540 1700 540 500 200; adb shell input swipe 540 1700 540 500 200; sleep 6; shot grid2
adb shell input keyevent BACK; sleep 3; shot home2
adb logcat -d | grep -E 'FATAL|AndroidRuntime' | sed 's/^/new /' | head -30
adb shell pidof be.industriaapp | sed 's/^/new pid /'
