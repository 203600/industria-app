tap() { python3 out/tap.py "$1"; }
shot() { adb exec-out screencap -p > out/$1.png; }
adb shell settings put global hide_error_dialogs 1
adb install out/app.apk; adb logcat -c
adb shell am start -W -n be.industriaapp/.MainActivity; sleep 15
tap Settings; sleep 2
for i in 1 2 3 4 5 6; do adb shell input swipe 540 1800 540 600 200; done; sleep 2; shot settings
n=0; for w in "Your agenda" "Alma menu" "Next activity" "Recup parties" "T-magazine" "Shortcuts"; do
  tap "Add widget $w"; sleep 4; n=$((n+1)); shot pin$n; tap "Add to home screen" || tap "Add automatically"; sleep 3
done
sleep 25; adb shell input keyevent HOME; sleep 5; shot launcher1; tap Print; sleep 5; shot opened; adb shell input keyevent HOME; sleep 2
adb shell input swipe 900 1200 150 1200 200; sleep 3; shot launcher2
adb shell input swipe 900 1200 150 1200 200; sleep 3; shot launcher3
adb shell input swipe 900 1200 150 1200 200; sleep 3; shot launcher4
tap T-magazine; sleep 8; shot opened2
adb logcat -d | grep -E 'FATAL|AndroidRuntime' | sed 's/^/new /' | head -30
adb shell pidof be.industriaapp | sed 's/^/new pid /'
