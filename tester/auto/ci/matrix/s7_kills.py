"""7 the stock home off, our app killed and force-stopped, Home ten times fast, an app opened and left 20 times"""
import re
import time
from tvlib import *

def home_ok(name, how=""):
    took = wait_front(HOME, 30)
    time.sleep(6)
    look = shot(name.replace(" ", "-").replace(":", ""))
    bad = took is None or blank(look)
    result(name, "FAIL" if bad else "PASS", f"{how} ours in front {'never: ' + front() if took is None else f'after {took:.1f} s'}, {look[0]:.0%} black")
    return not bad


def run():
    quietly = STATE.get("off", [])
    go_home()
    home_ok("7 stock home off", f"{quietly} disabled;")
    judge("7 stock home off: remote, 12 keys", walk(12))
    # killed as the system does it: the debug build lets the shell act as the app
    how = kill9(HOME)
    time.sleep(3)
    go_home()
    home_ok("7 killed in front", how + ";")
    out("am start -W -a android.settings.SETTINGS")
    time.sleep(3)
    how = kill9(HOME)
    time.sleep(2)
    go_home()
    home_ok("7 killed behind an app", how + ";")
    out(f"am force-stop {HOME}")
    time.sleep(2)
    go_home()
    home_ok("7 force-stopped")
    for gap in ("0", "0.1", "0.2", "0.3", "0.5", "0.8", "1.2", "0.4"):   # Home twice at a cold start: the second press may reach a start that is closing (its crash shows in 9)
        h = f"am start -a android.intent.action.MAIN -c android.intent.category.HOME -n {HOME_ACT}"
        out(f"run-as {HOME} rm -f files/crash-loop.txt; am force-stop {HOME}; {h}; sleep {gap}; {h}", 60)   # eight ends in front within a minute are not what this looks at (14 does): what the home counted is forgotten
        time.sleep(4)
    home_ok("7 Home twice at a cold start")
    out("for i in 1 2 3 4 5 6 7 8 9 10; do input keyevent KEYCODE_HOME; done", 90)
    go_home()
    home_ok("7 Home ten times fast")
    judge("7 after ten Homes: remote, 12 keys", walk(12))
    slow, missed, before = [], 0, pss(HOME)
    for i in range(20):
        out("am start -a android.settings.SETTINGS")
        wait_front("com.android.tv.settings", 12)
        time.sleep(0.7)
        go_home()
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
    go_home()
    time.sleep(6)
    result("7 stock home on again", "INFO", f"the Home key opens {front()} (Android gives a TV's stock home a higher priority, so the setup turns it off)")
    res, o = make_default()
    go_home()
    home_ok("7 ours again", f"HOME resolves to {res};")
