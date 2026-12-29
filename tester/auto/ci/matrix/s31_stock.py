"""31 the TV's own home comes back and does not work (R-1461, R-1470, R-1477): the rescue app's fallback home is turned on by the setup's own command, stays, does not loop, and hands over to a home that works.
Its own cell only (UrTV is not installed there): a made-up maker's home (factory-0) that crashes when the setting ci_factory says «crash», or a second and a half after it opened («late»).
Android 8 and 9 have no Home role: with two homes on they ask which one. That window is answered here as a person would, and said in the line."""
from factory import GOOGLE, HOMES
from tvlib import *

RESCUE = "sa.urtv.rescue"
ALIAS = RESCUE + "/sa.urtv.home.setup.RescueHome"
TELL = f"am broadcast --user 0 --include-stopped-packages -n {RESCUE}/sa.urtv.home.setup.RescueHomeReceiver -a {RESCUE}."   # RescueHome.ARM and DISARM to the letter
MAKER = HOMES[0]
HOMES_NOW = "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"


def armed():
    return RESCUE + "/" in out(HOMES_NOW)


def off():
    return f"package:{MAKER}" in out("pm list packages -d").split()


def crashes():
    return sum("am_crash" in l and MAKER in l for l in out("logcat -d -b events").split("\n"))


def home(pick):
    """the Home key; where Android asks which home (its own window), the answer is this one. True: it asked"""
    go_home()
    time.sleep(3)
    if not front().startswith("android/"):
        return False
    out(f"am start -a android.intent.action.MAIN -c android.intent.category.HOME -n {pick}")
    return True


def begin(habit):
    """the maker's home off and the rescue in front, then the maker's home on with this habit, as a person turns it on in the settings. What was seen is read before the maker's home is on again"""
    out(f"pm disable-user --user 0 {MAKER}; settings put global ci_factory {habit}")
    go_home()
    seen = wait_front(RESCUE, 30)
    why = f"in front: {front()}, the rescue is on: {armed()}, the maker's home is off: {off()}"
    if seen is None:
        shot(f"31-{habit}-not-seen")
    out("logcat -c -b events")
    out(f"pm enable {MAKER}")
    asked = home(ALIAS)
    return seen, why, asked


def run():
    ok1, o1 = install("rescue-debug.apk")
    ok2, o2 = install("factory-0.apk", "-g")
    if not (ok1 and ok2):
        result("31 a stock home that crashes", "BROKEN", o1 + " / " + o2)
        return
    api = int(out("getprop ro.build.version.sdk").strip() or 0)
    out(f"pm uninstall {HOME}")
    for g in GOOGLE + ["com.google.android.tungsten.setupwraith"]:
        out(f"pm disable-user --user 0 {g}")
    refused = out(f"pm enable {ALIAS}")
    result("31 what Android says to «pm enable» of one part of an app", "INFO", f"the rescue is on: {armed()}; {refused[:300]}")
    said = out(TELL + "HOME_ON")
    on = armed()
    result("31 the setup's own command turns the rescue's home on", "PASS" if on else "FAIL", f"{said[-200:]}; homes: {out(HOMES_NOW)}")
    if not on:
        return
    for habit in ("crash", "late"):
        seen, why, asked = begin(habit)
        result(f"31 {habit}: the rescue is the home while the TV's own is off", "FAIL" if seen is None else "PASS", why)
        if seen is None:
            continue
        time.sleep(45)   # both tries are over long before
        a, first, top = armed(), crashes(), front()
        shot(f"31-{habit}")
        time.sleep(30)   # nobody presses anything: nothing may open it again and again
        more, last = crashes() - first, front()
        result(f"31 {habit}: the TV's own home crashes: the rescue stays, and nothing loops", "PASS" if a and armed() and first and more <= 1 and last.startswith(RESCUE + "/") else "FAIL",
               f"the rescue is on: {a}/{armed()}; crashes {first}, then {more} more in 30 s; in front {top}, then {last}; Android asked which home: {asked}")
    seen, why, asked = begin("none")
    stood = wait_front(MAKER, 30)
    time.sleep(22)
    a, top = armed(), front()
    again = home(MAKER + "/ci.factory.home.Desk")
    time.sleep(4)
    shot("31-works")
    result("31 the TV's own home works: it stays in front and Home ends on it, the rescue stays on behind it",
           "PASS" if seen is not None and stood is not None and a and top.startswith(MAKER) and front().startswith(MAKER) and (api < 29 or not (asked or again)) else "FAIL",
           f"{why}; in front after {stood} s, then {top}, after Home {front()}; the rescue is on: {a}; Android asked which home: {asked}/{again}")
    out(TELL + "HOME_OFF")
    a = armed()
    go_home()
    time.sleep(4)
    result("31 the look over adb turns the rescue's home off: Home opens the TV's own one and nobody is asked", "PASS" if not a and front().startswith(MAKER) else "FAIL", f"the rescue is on: {a}; after Home {front()}")
