tap() { python3 out/tap.py "$1"; }
shot() { adb exec-out screencap -p > out/$1.png; }
adb install out/app.apk; adb logcat -c
adb shell am start -W -n be.industriaapp/.MainActivity; sleep 8; shot home
tap Industria; sleep 2
for i in 1 2 3 4 5 6 7 8; do tap T-magazine && break; adb shell input swipe 540 1700 540 900 300; sleep 1; done
sleep 8; shot magazine
tap "Week 9 & 10" || adb shell input tap 540 1200
sleep 10; shot reader
adb shell input swipe 900 1200 150 1200 200; sleep 4; shot reader2
adb shell "input tap 540 1200; input tap 540 1200"; sleep 2; shot reader3
adb shell input keyevent BACK; sleep 3; shot back
adb logcat -d | grep -E 'FATAL|AndroidRuntime' | sed 's/^/new /' | head -30
adb shell pidof be.industriaapp | sed 's/^/new pid /'
