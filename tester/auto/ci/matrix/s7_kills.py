"""7 the stock home off, our app killed and force-stopped, Home ten times fast, an app opened and left 20 times"""
import re
import time
from tvlib import *

STOCK = ("com.google.android.tvlauncher", "com.google.android.apps.tv.launcherx", "com.google.android.leanbacklauncher", "com.android.tv.launcher")


def home_ok(name, how=""):
    took = wait_front(HOME, 30)
    time.sleep(6)
    look = shot(name.replace(" ", "-").replace(":", ""))
    bad = took is None or blank(look)
    result(name, "FAIL" if bad else "PASS", f"{how} ours in front {'never: ' + front() if took is None else f'after {took:.1f} s'}, {look[0]:.0%} black")
    return not bad


def run():
    quietly = [p for p in STOCK if f"package:{p}" in out(f"pm list packages {p}").split("\n")]
    for p in quietly:
        out(f"pm disable-user --user 0 {p}")
    key("HOME")
    home_ok("7 stock home off", f"{quietly or 'no stock home found'} disabled;")
    judge("7 stock home off: remote, 12 keys", walk(12))
    # killed as the system does it: the debug build lets the shell act as the app
    p = pid(HOME)
    out(f"run-as {HOME} kill -9 {p}")
    time.sleep(3)
    q = pid(HOME)
    key("HOME")
    home_ok("7 killed in front", f"pid {p} killed (now {q or 'none'});" if p != q else f"pid {p} could not be killed;")
    out("am start -W -a android.settings.SETTINGS")
    time.sleep(3)
    out(f"run-as {HOME} kill -9 {pid(HOME)}")
    time.sleep(2)
    key("HOME")
    home_ok("7 killed behind an app")
    out(f"am force-stop {HOME}")
    time.sleep(2)
    key("HOME")
    home_ok("7 force-stopped")
    out("for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent KEYCODE_HOME; done", 90)
    home_ok("7 Home ten times fast")
    judge("7 after ten Homes: remote, 12 keys", walk(12))
    slow, missed, before = [], 0, pss(HOME)
    for i in range(20):
        out("am start -a android.settings.SETTINGS")
        wait_front("com.android.tv.settings", 12)
        time.sleep(0.7)
        key("HOME")
        t = wait_front(HOME, 20)
        if t is None:
            missed += 1
        else:
            slow.append(t)
    look = shot("7-after-20-apps")
    result("7 an app opened and left 20 times", "FAIL" if missed or blank(look) else "PASS",
           f"home missed {missed} times, slowest back {max(slow or [0]):.1f} s, memory {before} -> {pss(HOME)} MB")
    judge("7 after 20 apps: remote, 12 keys", walk(12))
    for p in quietly:
        out(f"pm enable {p}")
    time.sleep(3)
    key("HOME")
    home_ok("7 stock home on again", f"HOME resolves to {resolves()};")
