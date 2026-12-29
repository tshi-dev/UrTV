"""31 the TV's own home comes back and does not work (R-1461, R-1462): the rescue app's fallback home must stay, must not loop, and must go when that home really works.
Its own cell only (UrTV is not installed there): a made-up maker's home (factory-0) that crashes when the setting ci_factory says «crash», or a second and a half after it opened («late»)."""
from factory import GOOGLE, HOMES
from tvlib import *

RESCUE = "sa.urtv.rescue"
ALIAS = RESCUE + "/sa.urtv.home.setup.RescueHome"
MAKER = HOMES[0]
HOMES_NOW = "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"


def armed():
    return RESCUE + "/" in out(HOMES_NOW)


def crashes():
    return out("logcat -d -b events").count(f"{MAKER},")


def begin(habit):
    """the maker's home off and the rescue in front, then the maker's home on with this habit, as a person turns it on in the settings"""
    out(f"pm disable-user --user 0 {MAKER}; settings put global ci_factory {habit}; logcat -c -b events")
    go_home()
    seen = wait_front(RESCUE, 30)
    out(f"pm enable {MAKER}")
    go_home()
    return seen


def run():
    ok1, o1 = install("rescue-debug.apk")
    ok2, o2 = install("factory-0.apk", "-g")
    if not (ok1 and ok2):
        result("31 a stock home that crashes", "BROKEN", o1 + " / " + o2)
        return
    out(f"pm uninstall {HOME}")
    for g in GOOGLE + ["com.google.android.tungsten.setupwraith"]:
        out(f"pm disable-user --user 0 {g}")
    out(f"pm enable {ALIAS}")
    for habit in ("crash", "late"):
        seen = begin(habit)
        if seen is None:
            result(f"31 {habit}: the rescue is the home while the TV's own is off", "FAIL", f"in front: {front()}, armed {armed()}")
            continue
        time.sleep(45)   # three times what the rescue waits for
        a, first, top = armed(), crashes(), front()
        shot(f"31-{habit}")
        time.sleep(30)   # nobody presses anything: nothing may open it again and again
        more = crashes() - first
        result(f"31 {habit}: the TV's own home crashes: the rescue stays, and nothing loops", "PASS" if a and armed() and more <= 1 and first else "FAIL",
               f"the rescue is on: {a}/{armed()}; crashes {first}, then {more} more in 30 s; in front {top}, then {front()}")
    begin("none")
    stood = wait_front(MAKER, 30)
    time.sleep(22)
    a, top = armed(), front()
    go_home()
    time.sleep(4)
    shot("30-works")
    result("31 the TV's own home works: it stays in front, Home opens it, the rescue is off", "PASS" if stood is not None and not a and top.startswith(MAKER) and front().startswith(MAKER) else "FAIL",
           f"in front after {stood} s, then {top}, after Home {front()}; the rescue is on: {a}")
