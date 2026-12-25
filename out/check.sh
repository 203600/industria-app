dump() { adb exec-out uiautomator dump /dev/tty 2>/dev/null; }
tap() { for i in 1 2 3 4 5 6; do
  xy=$(dump | python3 -c "
import re,sys
for m in re.finditer(r'<node[^>]*>',sys.stdin.read()):
    n=m[0]
    if re.search(r'(text|content-desc)=\"'+re.escape(sys.argv[1])+'\"',n):
        a,b,c,d=map(int,re.search(r'bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"',n).groups()); print((a+c)//2,(b+d)//2); break" "$1")
  [ -n "$xy" ] && { adb shell input tap $xy; echo "CHECK tapped $1"; return; }; adb shell input swipe 500 1700 500 900; sleep 1; done; echo "CHECK did not find $1"; }
crash() { adb logcat -d -b crash | grep -E 'FATAL|Exception|Error|Caused' | head -8 | sed "s/^/CHECK $1 CRASH /"; echo "CHECK $1 pid=$(adb shell pidof be.industriaapp)"; }
adb shell settings put global hide_error_dialogs 1
for v in old new; do
  adb logcat -b crash -c; adb install -r out/$v.apk; adb shell am start -n be.industriaapp/.MainActivity; sleep 12
  adb exec-out screencap -p > out/$v-home.png; crash $v
done
tap Industria; sleep 2; tap Recup; sleep 9; adb exec-out screencap -p > out/recup.png; crash recup
adb shell input keyevent BACK; sleep 1; tap Toledo; sleep 2; tap Libraries; sleep 8; adb exec-out screencap -p > out/libraries.png; crash libraries
adb shell input keyevent BACK; sleep 1; tap Home; sleep 2; tap Settings; sleep 2; adb exec-out screencap -p > out/settings.png; crash settings
adb shell am force-stop be.industriaapp; adb shell am start -n be.industriaapp/.MainActivity; sleep 5; crash again
adb shell cmd jobscheduler run -f be.industriaapp 1; sleep 6; crash job
