tap() { python3 out/tap.py "$1"; }
shot() { adb exec-out screencap -p > out/$1.png; }
adb shell settings put global hide_error_dialogs 1
adb install out/old.apk; adb shell am start -W -n be.industriaapp/.MainActivity; sleep 8; tap Games; sleep 1; tap Wiezen; sleep 1; tap "Add a round"; sleep 1; tap "Player 1"; tap "Player 2"; tap "Save round"; sleep 1; shot before
adb install -r out/app.apk; adb logcat -c
adb shell am start -W -n be.industriaapp/.MainActivity; sleep 12; shot home
tap Games; sleep 2; shot games
tap "Finger picker"; sleep 2; adb shell input swipe 500 1200 501 1200 1500 & sleep 1; shot picker; wait; adb shell input keyevent BACK; sleep 1
tap Wiezen; sleep 2; tap "Add a round"; sleep 2; tap "Player 1"; tap "Player 3"; sleep 1; shot add; tap "Save round"; sleep 2; shot wiezen
adb shell am force-stop be.industriaapp; adb shell am start -W -n be.industriaapp/.MainActivity; sleep 5; tap Games; sleep 1; tap Wiezen; sleep 2; shot kept
tap Toledo; sleep 2; shot toledo; tap Print; sleep 2; shot print
adb logcat -d | grep 'FATAL' -A12 | sed 's/^/new /' | head -30
adb shell pidof be.industriaapp | sed 's/^/new pid /'
