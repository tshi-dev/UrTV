"""36 the home stands still after the TV slept with an app in front (R-1725; the owner's TV, 30 Dec 2026): the home's process is frozen by hand while the screen goes off and on, as Android does by
itself after some minutes, then Home. Does the picture follow the remote, and what does Android say of the last draw it refused. The clock line of the TV's log tells whether the cure was needed"""
import re
import subprocess
import time
from tvlib import *

LOG = f"{OUT}/logcat.txt"


def cured():
    try:
        with open(LOG, encoding="utf-8", errors="replace") as f:
            return sum("held this window's screen for off" in x for x in f)
    except OSError:
        return 0


def facts():
    d = out(f"dumpsys activity {HOME_ACT}")
    why = re.search(r"mLastPerformDrawFailedReason=(\S+)", d)
    return why.group(1) if why else "none"


def picture():
    return subprocess.run(["adb", "exec-out", "screencap"], capture_output=True, timeout=60).stdout


def follows():
    """does an arrow change the picture"""
    a = picture()
    for k in ("DPAD_DOWN", "DPAD_UP", "DPAD_LEFT", "DPAD_RIGHT", "DPAD_RIGHT", "DPAD_UP"):
        key(k)
        time.sleep(1.2)
        b = picture()
        if len(a) > 20 and len(b) > 20 and a != b:
            return True
    return False


def one(name, front_first, hold, between, thaw_first):
    before = cured()
    go_home()
    time.sleep(4)
    out(front_first)
    time.sleep(6)
    froze = out(f"am freeze --sticky {HOME}") if hold else ""
    out("input keyevent KEYCODE_SLEEP")
    time.sleep(between)
    if hold and thaw_first:
        froze += out(f"am unfreeze --sticky {HOME}")
        time.sleep(1)
    out("input keyevent KEYCODE_WAKEUP")
    time.sleep(3)
    if hold and not thaw_first:
        froze += out(f"am unfreeze --sticky {HOME}")
    go_home()
    time.sleep(1)
    early = facts()
    time.sleep(6)
    late, n = facts(), cured() - before
    shot(f"36-{name}")
    ok = follows()
    result(f"36 {name}", "PASS" if ok else "FAIL", f"the picture follows the remote: {ok}; refused draws: {early} then {late}; made new {n} times; {front()}; {froze[-120:]}")


def run():
    make_default()
    out("input keyevent KEYCODE_WAKEUP; settings put global cached_apps_freezer enabled")
    s = "am start -W -a android.settings.SETTINGS"
    for i in range(3):
        one(f"frozen, thawed after the wake, {i + 1}", s, True, 8, False)
    for i in range(2):
        one(f"frozen, thawed before the wake, {i + 1}", s, True, 8, True)
    one("not frozen", s, False, 8, False)
    one("a long sleep, Android freezes by itself", s, False, 200, False)
    go_home()
    out("input keyevent KEYCODE_SLEEP")
    time.sleep(6)
    out("input keyevent KEYCODE_WAKEUP")
    time.sleep(6)
    result("36 asleep with the home itself in front", "PASS" if follows() else "FAIL", f"{facts()}; made new {cured()} times in all")
