"""31 the TV's own home comes back and does not work (R-1461, R-1470, R-1477, R-1489, R-1495): the rescue app's fallback home is turned on by the setup's own command, stays, does not loop,
and hands over to a home that works. Its own cell only (UrTV is not installed there): a made-up maker's home (factory-0) that crashes when the setting ci_factory says «crash», or a second
and a half after it opened («late»).

What changed after the TVs of one-61, and why:
- Android 8: its image does not answer the Home key (s1_fresh knows that), so nothing happened there after the first screen. The key is tried first now, and the Home intent is sent where it is dead.
- Android 9: after a crash Android itself asks which home, and a person's «Just once» lasts one time. The step answers every time it is asked, as a person does; more than four times is a loop.
- Android 11, 14: the maker's home was started again without end. Who starts it is read from the TV's log now (START lines with the asking app's number). The rescue may open it twice, no more.
  If Android itself still starts it without end, no app without adb can end that: said as INFO, and the way UrTV ends it over adb (HomeSwitch.loops) has to work: PASS or FAIL.
- «Nobody is asked on Android 10 and later» is demanded with a home that never crashed (the first case). After a crash Android forgets the person's home (AppErrors, «clear the package preferred
  activities»), so it may ask once: only said there."""
import os
from factory import GOOGLE, HOMES
from tvlib import *

RESCUE = "sa.urtv.rescue"
ALIAS = RESCUE + "/sa.urtv.home.setup.RescueHome"
TELL = f"am broadcast -n {RESCUE}/sa.urtv.home.setup.RescueHomeReceiver --user 0 --include-stopped-packages -a {RESCUE}."   # RescueHome.ARM and DISARM to the letter
MAKER = HOMES[0]
DESK = MAKER + "/ci.factory.home.Desk"
HOMES_NOW = "cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.HOME"
LOG = f"{OUT}/logcat.txt"   # run.py keeps the whole log there


def armed():
    return RESCUE + "/" in out(HOMES_NOW)


def off():
    return f"package:{MAKER}" in out("pm list packages -d").split()


def holder():
    """who holds the Home role (Android 10 and later); what Home opens"""
    m = re.search(r"holders=([\w.]+)", out("dumpsys role | grep -A 4 'name=android.app.role.HOME'").split("}")[0])
    return f"role {m.group(1) if m else 'nobody'}, Home opens {resolves()}"


def here():
    try:
        return os.path.getsize(LOG)
    except OSError:
        return 0


def since(at):
    """the TV's log from there on"""
    time.sleep(2)   # it is written by another process
    try:
        with open(LOG, "rb") as f:
            f.seek(at)
            return f.read().decode("utf-8", "replace").split("\n")
    except OSError:
        return []


def crashes(lines):
    return sum("am_crash" in l and MAKER in l for l in lines)


def starts(lines):
    """who asked Android to start the maker's home: {the app's number: how often}"""
    n = {}
    for l in lines:
        if "START u0" in l and DESK in l:
            m = re.search(r"from uid (\d+)", l)
            n[m.group(1) if m else "?"] = n.get(m.group(1) if m else "?", 0) + 1
    return n


def number():
    m = re.search(r"userId=(\d+)", out(f"dumpsys package {RESCUE}"))
    return m.group(1) if m else "?"


def answer(pick, secs):
    """a person in front of the TV for so long: each time Android asks which home, the answer is this one. How often it asked"""
    asked, end = 0, time.monotonic() + secs
    while time.monotonic() < end:
        time.sleep(3)
        if front().startswith("android/"):
            asked += 1
            out(f"am start -a android.intent.action.MAIN -c android.intent.category.HOME -n {pick}")
    return asked


def begin(habit):
    """the maker's home off and the rescue in front, then the maker's home on with this habit, as a person turns it on in the settings. What was seen is read before the maker's home is on again"""
    out(f"pm disable-user --user 0 {MAKER}; settings put global ci_factory {habit}")
    go_home()
    seen = wait_front(RESCUE, 30)
    why = f"before the maker's home is on again: in front {front()}, the rescue is on: {armed()}, the maker's home is off: {off()}, {holder()}"
    if seen is None:
        shot(f"31-{habit}-not-seen")
    at = here()
    said = out(f"pm enable {MAKER}")
    why += f"; then turned on: {not off()} ({said.strip()[:80]}), {holder()}"
    go_home()
    return seen, why, at


def works(name, strict):
    """a home that works: it stays in front, Home ends on it, the rescue stays on behind it"""
    seen, why, at = begin("none")
    asked = answer(ALIAS, 9)
    stood = wait_front(MAKER, 30)
    time.sleep(22)
    a, top = armed(), front()
    go_home()
    again = answer(DESK, 7)
    shot("31-" + name.split()[0])
    result(f"31 {name}: it stays in front and Home ends on it, the rescue stays on behind it",
           "PASS" if seen is not None and stood is not None and a and top.startswith(MAKER) and front().startswith(MAKER) and not (strict and (asked or again)) else "FAIL",
           f"{why}; in front after {stood} s, then {top}, after Home {front()}; the rescue is on: {a}; Android asked which home: {asked}/{again}; started by {starts(since(at))}, the rescue is {number()}")


def run():
    ok1, o1 = install("rescue-debug.apk")
    ok2, o2 = install("factory-0.apk", "-g")
    if not (ok1 and ok2):
        result("31 a stock home that crashes", "BROKEN", o1 + " / " + o2)
        return
    api = int(out("getprop ro.build.version.sdk").strip() or 0)
    out(f"pm uninstall {HOME}; settings put global ci_factory none")
    for g in GOOGLE + ["com.google.android.tungsten.setupwraith"]:
        out(f"pm disable-user --user 0 {g}")
    out("am start -a android.settings.SETTINGS")
    time.sleep(4)
    key("HOME")
    time.sleep(5)
    STATE["home_key"] = front().startswith(MAKER + "/")
    result("31 the Home key with the maker's home alone", "INFO", f"{'works' if STATE['home_key'] else 'not answered by this image: the Home intent is sent too'}; in front {front()}, {holder()}")
    refused = out(f"pm enable {ALIAS}")
    result("31 what Android says to «pm enable» of one part of an app", "INFO", f"the rescue is on: {armed()}; {refused[:300]}")
    said = out(TELL + "HOME_ON")
    on = armed()
    result("31 the setup's own command turns the rescue's home on", "PASS" if on else "FAIL", f"{said[-200:]}; homes: {out(HOMES_NOW)}")
    if not on:
        return
    works("works, a home that never crashed", api >= 29)
    for habit in ("crash", "late"):
        seen, why, at = begin(habit)
        result(f"31 {habit}: the rescue is the home while the TV's own is off", "FAIL" if seen is None else "PASS", why)
        if seen is None:
            continue
        asked = answer(ALIAS, 45)   # both tries are over long before
        lines, a, top = since(at), armed(), front()
        first, who, me = crashes(lines), starts(lines), number()
        shot(f"31-{habit}")
        at = here()
        time.sleep(30)   # nobody presses anything: nothing may open it again and again
        lines, last = since(at), front()
        more, later = crashes(lines), starts(lines)
        ours, ours_later = who.get(me, 0), later.get(me, 0)
        why = f"crashes {first}, then {more} in 30 s; started by {who}, then {later}, the rescue is {me}; in front {top}, then {last}; Android asked which home {asked} times; {holder()}"
        result(f"31 {habit}: the rescue stays on and opens the crashing home twice at most", "PASS" if a and armed() and first and me != "?" and ours <= 2 and ours_later == 0 else "FAIL", why)
        if more <= 1:
            result(f"31 {habit}: nothing loops, and the rescue is what the person sees", "PASS" if last.startswith(RESCUE + "/") and asked <= 4 else "FAIL", why)
            continue
        # Android's own loop: the rescue (no adb) cannot come in front of it. Over adb it has to end
        result(f"31 {habit}: Android itself starts the crashing home without end", "INFO" if ours <= 2 and ours_later == 0 else "FAIL", why)
        p1 = out(f"pidof {MAKER}").strip()
        time.sleep(4)
        p2 = out(f"pidof {MAKER}").strip()
        for c in (f"cmd role add-role-holder --user 0 android.app.role.HOME {RESCUE}", f"cmd package set-home-activity --user 0 '{ALIAS}'"):   # HomeSwitch.loops to the letter
            out(c)
        go_home()
        time.sleep(15)
        at = here()
        time.sleep(15)
        still = crashes(since(at))
        shot(f"31-{habit}-ended")
        result(f"31 {habit}: over adb Home goes to the rescue, and the loop ends", "PASS" if p1 != p2 and still == 0 and front().startswith(RESCUE + "/") else "FAIL",
               f"the look that finds it (the process): {p1!r} then {p2!r}; crashes in 15 s afterwards: {still}; in front {front()}; {holder()}")
    works("after-crashes, the TV's own home works again", False)
    out(TELL + "HOME_OFF")
    a = armed()
    go_home()
    time.sleep(4)
    result("31 the look over adb turns the rescue's home off: Home opens the TV's own one and nobody is asked", "PASS" if not a and front().startswith(MAKER) else "FAIL", f"the rescue is on: {a}; after Home {front()}, {holder()}")
