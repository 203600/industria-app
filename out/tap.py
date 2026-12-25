import subprocess,re,sys,html
subprocess.run("adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull -q /sdcard/u.xml /tmp/u.xml",shell=True)
s=html.unescape(open('/tmp/u.xml').read())
for n in reversed(re.findall(r'<node [^>]*>',s)):
    if re.search(r'(text|content-desc)="%s"'%re.escape(sys.argv[1]),n):
        a,b,c,d=map(int,re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"',n).groups())
        subprocess.run(f"adb shell input tap {(a+c)//2} {(b+d)//2}",shell=True); print("new tapped",sys.argv[1]); sys.exit()
print("new missing",sys.argv[1]); sys.exit(1)
