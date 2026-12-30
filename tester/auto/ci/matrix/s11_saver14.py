"""11 one question: which build, language, font and machine end the emulator when the screensaver opens (Android 14, 1080p)? CELL_BUILD=old: the released 4.3.8"""
import os
import time
from tvlib import *


def run():
    old = os.environ.get("CELL_BUILD", "new") == "old"
    for apk in (("old-app-debug.apk", "old-launcher-debug.apk") if old else ("app-debug.apk", "launcher-debug.apk")):
        ok, o = install(apk, "-g")
        if not ok:
            result("11 install", "FAIL", f"{apk}: {o}")
            return
    make_default()
    open_home(15)
    saver(f"--es city '{RIYADH}' --es lang {LANG} --es homelayout classic --es home_panel stocks,hourly,verse --es stocks 2222,1120")
    for n in range(1, 5):
        out(f"am start -W -n {SAVER}/.MainActivity")
        time.sleep(25)
        alive = adb("get-state", timeout=20)[0] == 0
        v = shot(f"11-saver-{n}") if alive else (1, 0)
        result(f"11 screensaver, time {n}", "PASS" if alive and not blank(v) else "FAIL", f"{'4.3.8' if old else 'the new build'}: {'alive' if alive else 'the emulator is gone'}, {v[0]:.0%} black, {v[1]} colours")
        if not alive:
            return
        go_home()
        time.sleep(4)
