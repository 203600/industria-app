tap() { python3 out/tap.py "$1"; }
shot() { adb exec-out screencap -p > out/$1.png; }
adb shell settings put global hide_error_dialogs 1
adb install out/old.apk; adb shell am start -W -n be.industriaapp/.MainActivity; sleep 8; tap Games; sleep 1; tap Wiezen; sleep 1; tap "Add a round"; sleep 1; tap "Player 1"; tap "Player 2"; tap "Save round"; sleep 1; shot before
adb install -r out/app.apk; adb logcat -c
adb shell am start -W -n be.industriaapp/.MainActivity; sleep 12; shot home
tap Games; sleep 2; shot games
tap Wiezen; sleep 2; shot kept; tap Back; sleep 1
tap "Chinees poepen"; sleep 2; tap Start; sleep 2; tap "+ Player 2"; tap "+ Player 3"; tap "Play this round"; sleep 1; tap "− Player 3"; tap "Save round"; sleep 2; shot poepen
adb shell am force-stop be.industriaapp; adb shell am start -W -n be.industriaapp/.MainActivity; sleep 5; tap Games; sleep 1; tap "Chinees poepen"; sleep 2; shot poepen-kept; tap Back; sleep 1
tap Mexico; sleep 2
for i in 1 2 3; do adb emu sensor set acceleration 25:5:9; sleep 0.2; adb emu sensor set acceleration 0:9.8:0; sleep 0.1; done; sleep 2; shot shaken
tap Throw; sleep 2; shot thrown; tap Done; sleep 1; tap Back; sleep 1
tap "Ticking bomb"; sleep 1; tap "Light the fuse"; date +"new lit %T"; sleep 6; shot bomb
for i in $(seq 40); do adb logcat -d -t 1 >/dev/null; adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb shell cat /sdcard/u.xml | grep -q BOOM && break; sleep 1; done; date +"new boom %T"; shot boom; tap Back; sleep 1
adb shell input swipe 500 1700 500 700 300; sleep 1; tap Undercover; sleep 1; tap Start; sleep 1; tap "Show my word"; sleep 1; shot undercover
adb logcat -d | grep 'FATAL' -A12 | sed 's/^/new /' | head -30
adb shell pidof be.industriaapp | sed 's/^/new pid /'
