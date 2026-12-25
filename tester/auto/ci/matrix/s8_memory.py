"""8 little memory: the trims Android sends, then a kill; the home has to come back complete"""
import time
from tvlib import *


def back(name, full):
    go_home()
    took = wait_front(HOME, 30)
    time.sleep(10)
    look = shot(name.replace(" ", "-"))
    v = views()
    bad = took is None or blank(look) or v < full * 0.8
    result(name, "FAIL" if bad else "PASS", f"{'never in front' if took is None else f'back in {took:.1f} s'}, {v} of {full} views, {look[0]:.0%} black")


def run():
    out(f"am force-stop {HOME}")   # what a start alone builds: the rows opened with the remote before are made again only when they are asked for
    open_home(20)
    fresh = views()
    open_home(12)
    full = views()
    shot("8-before")
    m = [pss(HOME)]
    for level in ("RUNNING_LOW", "RUNNING_CRITICAL"):
        out(f"am send-trim-memory {HOME} {level}")
        time.sleep(3)
    look = shot("8-trimmed-in-front")
    result("8 trimmed in front", "FAIL" if blank(look) or views() < full * 0.8 else "PASS", f"{views()} of {full} views, {look[0]:.0%} black")
    out("am start -W -a android.settings.SETTINGS")
    time.sleep(3)
    for level in ("HIDDEN", "BACKGROUND", "MODERATE", "COMPLETE"):
        out(f"am send-trim-memory {HOME} {level}")
        time.sleep(1)
    time.sleep(3)
    m.append(pss(HOME))
    back("8 back after the trims", full)
    out("am start -W -a android.settings.SETTINGS")
    time.sleep(3)
    out(f"am send-trim-memory {HOME} COMPLETE")
    out(f"am kill {HOME}")
    time.sleep(2)
    how = "am kill"
    if pid(HOME):
        how = kill9(HOME)
        time.sleep(2)
    back("8 back after the kill", fresh)
    judge(f"8 after the kill ({how}): remote, 12 keys", walk(12))
    result("8 memory", "INFO", f"home {m[0]} MB in front, {m[1]} MB after the trims behind an app, {pss(HOME)} MB after the kill")
