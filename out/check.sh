tap() { python3 out/tap.py "$1"; }
shot() { adb exec-out screencap -p > out/$1.png; }
adb shell settings put global hide_error_dialogs 1
C='content://com.android.calendar'; S='caller_is_syncadapter=true&account_name=Test&account_type=LOCAL'
adb shell "content insert --uri '$C/calendars?$S' --bind account_name:s:Test --bind account_type:s:LOCAL --bind name:s:Work --bind calendar_displayName:s:Work --bind calendar_color:i:255 --bind calendar_access_level:i:700 --bind ownerAccount:s:Test --bind visible:i:1 --bind sync_events:i:1"
adb shell content query --uri $C/calendars --projection _id:calendar_displayName | sed 's/^/new cal /'
ID=$(adb shell content query --uri $C/calendars --projection _id:calendar_displayName | grep Work | grep -o '_id=[0-9]*' | cut -d= -f2)
NOW=$(date +%s)
adb shell "content insert --uri '$C/events' --bind calendar_id:i:$ID --bind title:s:Dentist --bind dtstart:l:$((NOW+600))000 --bind dtend:l:$((NOW+2400))000 --bind eventTimezone:s:UTC"
adb install out/old.apk; adb shell am start -W -n be.industriaapp/.MainActivity; sleep 8; tap Games; sleep 1; tap "Chinees poepen"; sleep 1; tap Start; sleep 1
adb install -r out/app.apk; adb logcat -c
adb shell am start -W -n be.industriaapp/.MainActivity; sleep 10; shot home
tap Settings; sleep 2; adb shell input swipe 500 1800 500 500 400; sleep 1; adb shell input swipe 500 1800 500 700 400; sleep 1; tap "Choose calendars"; sleep 2; tap "Allow" || tap "While using the app"; sleep 2; tap Work; sleep 1; shot calendars
tap Agenda; sleep 2; shot agenda
tap Toledo; sleep 2; tap Exams; sleep 1; tap "Add an exam"; sleep 2; tap What; adb shell input text Physics; adb shell input keyevent BACK; sleep 1; tap Save; sleep 2; shot exams
tap Home; sleep 2; shot home-exam
tap "Search the app"; sleep 2; adb shell input text gaudeamus; sleep 2; shot search; tap "Gaudeamus igitur"; sleep 2; shot song
tap Home; sleep 1; tap "Search the app"; sleep 2; adb shell input text dentist; sleep 2; tap Dentist; sleep 2; shot found
tap Games; sleep 1; tap "Chinees poepen"; sleep 1; shot kept
adb logcat -d | grep 'FATAL' -A12 | sed 's/^/new /' | head -30
adb shell pidof be.industriaapp | sed 's/^/new pid /'
