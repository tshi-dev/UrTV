"""38 the adhan's level and mute through the real service and the real AudioManager (R-1776, R-1782, R-1783, R-1785), with the door of sound_door.py: what a person does with the remote while a dua or a preview of ours
plays, then the adhan. The TV's own level is a third of its loudest, the dua's 60 percent. About five minutes, no network."""
import time
from tvlib import *

RECV = ".tilawah.MusicReceiver"


def door(what, n=0):
    d = broadcast(HOME, RECV, "ADHAN", f"--es door {what} --ei n {n}")
    s = dict(x.split("=", 1) for x in d.split("|") if "=" in x)
    return {k: int(v) for k, v in s.items() if v.lstrip("-").isdigit()} or {"error": d}


def wait(want, secs=20):
    """the first look at which everything in want is so and still is a second later, else the last look"""
    end = time.monotonic() + secs
    s = {}
    while time.monotonic() < end:
        s = door("look")
        if all(s.get(k) == v for k, v in want.items()):
            time.sleep(1)
            s = door("look")
            if all(s.get(k) == v for k, v in want.items()):
                return True, s
        time.sleep(0.7)
    return False, s


def music(action):
    out(f"am broadcast -n {HOME}/{RECV} -a {HOME}.{action}")


def volume(extras):
    return broadcast(HOME, RECV, "ADHAN_VOLUME", extras)


def run():
    make_default()
    open_home(15)
    t = door("tone")
    most = t.get("max", 0)
    own, dua, prayer, hand = max(1, most // 3), int(most * 0.6 + 0.5), int(most * 0.8 + 0.5), max(1, most // 5)
    door("mute", 0)
    door("level", own)
    a = door("mute", 1)
    b = door("mute", 0)
    movable = t.get("tone", 0) > 0 and not t.get("fixed") and a.get("muted") == 1 and b.get("muted") == 0 and b.get("level") == own
    result("38 the TV's volume can be moved here", "PASS" if movable else "BROKEN", f"{t}; muted {a}; unmuted {b}; the levels: TV {own}, dua {dua}, adhan {prayer}, by hand {hand}")
    if not movable:
        return

    def fresh(muted=0, level="--ez tv true"):
        music("STOP")
        wait({"source": 0}, 8)
        door("mute", 0)
        door("level", own)
        if muted:
            door("mute", 1)
        return volume(level)

    def dua_on():
        door("dua", 60)
        return wait({"playing": 1, "dua": 1, "level": dua, "muted": 0})

    def adhan():
        out(f"am broadcast -n {HOME}/{RECV} -a {HOME}.ADHAN --ei voice 0")
        return {"playing": 1, "dua": 0, "live": 1}

    def case(name, before, want, after):
        """before: what must have been so already; want: while the adhan plays; after: when it is over"""
        good, s = wait(want)
        music("STOP")
        over, e = wait({"source": 0, **after})
        result("38 " + name, "PASS" if before[0] and good and over else "FAIL", f"before {before}; the adhan: {s}; asked {want}; after it: {e}; asked {after}")

    said = fresh()
    was = dua_on()
    door("mute", 1)
    want = adhan()
    case("the dua muted, the adhan as the TV", was, {**want, "level": own, "muted": 0}, {"muted": 1})
    back = door("mute", 0)
    result("38 the TV's own level under that mute", "PASS" if back.get("level") == own else "FAIL", f"{back}; the setting said {said}")

    fresh()
    was = dua_on()
    want = adhan()
    case("the dua not touched, the adhan as the TV", was, {**want, "level": own, "muted": 0}, {"muted": 0, "level": own})

    fresh()
    door("preview")
    was = wait({"playing": 1, "live": 0, "level": own, "muted": 0})
    door("mute", 1)
    want = adhan()
    case("a preview muted, the adhan as the TV", was, {**want, "level": own, "muted": 0}, {"muted": 1})

    fresh(1)
    was = (True, door("look"))
    want = adhan()
    case("a TV muted before, nothing of ours", was, {**want, "level": own, "muted": 0}, {"muted": 1})

    fresh(0, "--ei percent 80")
    was = dua_on()
    door("mute", 1)
    want = adhan()
    case("the dua muted, an adhan with a level of its own", was, {**want, "level": prayer, "muted": 0}, {"muted": 1})

    fresh(0, "--ei percent 80")   # R-1776
    want = adhan()
    was = wait({**want, "level": prayer})
    door("level", hand)
    music("PAUSE")
    held = wait({"playing": 0})
    music("RESUME")
    case("the adhan turned down, paused, going on", (was[0] and held[0], was[1], held[1]), {**want, "level": hand, "muted": 0}, {"muted": 0, "level": hand})

    fresh(0, "--ei percent 80")   # the adhan muted by hand, over; then its dua (a sound of its own, by the way the iqama has too)
    want = adhan()
    was = wait({**want, "level": prayer})
    door("mute", 1)
    music("STOP")
    over = wait({"source": 0, "muted": 1})
    door("dua", 60)
    case("the adhan muted and over, then its dua", (was[0] and over[0], was[1], over[1]), {"playing": 1, "dua": 1, "level": dua, "muted": 0}, {"muted": 1})

    fresh(0, "--ei percent 80")   # R-1783: muted by hand, cut for a moment, and unmuted only while it goes on
    want = adhan()
    was = wait({**want, "level": prayer})
    door("mute", 1)
    music("PAUSE")
    held = wait({"playing": 0, "muted": 1})
    music("RESUME")
    still = wait({**want, "muted": 1})
    door("mute", 0)
    case("the adhan muted, cut, then unmuted as it goes on", (was[0] and held[0] and still[0], was[1], held[1], still[1]), {**want, "level": prayer, "muted": 0}, {"muted": 0, "level": own})

    for name, start in (("an adhan", adhan), ("a preview", lambda: door("preview") and {"playing": 1, "dua": 0, "live": 0})):   # R-1785: Android mutes a stream that is set to 0: that mute is not the person's
        fresh(0, "--ei percent 0")
        was = (True, door("look"))
        case(name + " at 0%, a TV with sound", was, {**start(), "level": 0}, {"muted": 0, "level": own})
    fresh(0, "--ei percent 80")   # R-1736: turned to 0 by the remote's own key; Android 8 lets no app end that silence, the newer ones do: heard or as quiet as the TV, and the home lives
    for _ in range(most + 2):
        out("input keyevent 25")
    low = door("look")
    want = adhan()
    good, s = wait(want)
    music("STOP")
    over, e = wait({"source": 0, "level": 0})
    result("38 a TV turned to 0 by its remote, an adhan with a level of its own", "PASS" if low.get("level") == 0 and good and s.get("level") in (0, prayer) and over else "FAIL", f"before {low}; the adhan: {s}; after it: {e}")
    for _ in range(2):
        out("input keyevent 24")
    door("mute", 0)
    door("level", own)
    volume("--ei percent 30")
