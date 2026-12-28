"""27 «شاشتك»: the home and the screensaver chosen in one place, seen on a real screen: both doors, every row of both rooms, their pictures, one choice made and put back"""
import time
from tvlib import *
import s23_evening as e
from s26_new import own

TAG = "27"   # scenario 28 looks with these too


def press(k, rest):
    key(k)
    time.sleep(rest)


def look(name, secs=0):
    if secs:
        time.sleep(secs)
    s, f = shot(f"{TAG}-{name}"), front()
    ns = e.nodes()
    at, off = e.lit(ns), e.outside(ns)
    bad = ["" if ".SettingsActivity" in f else f"{f} is in front", f"{s[0]:.0%} black" if blank(s) else "", "" if at else "nothing has the focus", "outside: " + " / ".join(off) if off else ""]
    bad = [b for b in bad if b]
    result(f"{TAG} {name}", "FAIL" if bad else "PASS", "; ".join(bad) or f"the focus on «{e.says(at)}»")
    return at


def run():
    toward = "DPAD_LEFT" if LANG == "ar" else "DPAD_RIGHT"
    away = "DPAD_RIGHT" if LANG == "ar" else "DPAD_LEFT"
    out(f"am force-stop {SAVER}")
    own(f"am start -W -n {SAVER}/.SettingsActivity")
    look("settings", 9)
    out(f"am force-stop {SAVER}")
    own(f"am start -W -n {SAVER}/.SettingsActivity --es screen 'look' --es hubAt 'look'")
    look("doors", 9)
    for room in ("home", "saver"):
        if room == "saver":
            press(toward, 2)
        t = time.time()
        press("DPAD_CENTER", 1)
        look(f"{room}-1")
        result(f"27 {room}: the room opens", "INFO", f"{time.time() - t:.1f} s with the picture")
        for i in range(2, 7):
            press("DPAD_DOWN", 4 if room == "saver" else 2)
            look(f"{room}-{i}")
        for _ in range(5):
            press("DPAD_UP", 1)
        press(toward, 2)
        look(f"{room}-strip")
        press(toward, 8 if room == "saver" else 3)
        look(f"{room}-strip-next")
        for _ in range(12):
            press(toward, 1)
        look(f"{room}-strip-end")
        press("DPAD_CENTER", 3)
        look(f"{room}-more")
        for _ in range(12):
            press("DPAD_DOWN", 0.3)
        look(f"{room}-more-last", 1)
        press("BACK", 2)
        press("BACK", 2)
        press("BACK", 2)
        look(f"{room}-back-at-the-doors")
    press("BACK", 3)
    look("back-in-the-settings")
    result("27 memory", "INFO", f"{pss(SAVER)} MB")
