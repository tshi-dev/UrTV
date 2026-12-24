"""14 our home broken on purpose (DebugBreak in the debug build, by files/break.txt), and nobody presses anything: is there a picture, how soon, and what is it?
A person with no computer sits in front of this. Never a black screen for long, never a page that waits for them, and ours comes back by itself."""
import os
import re
import time
from tvlib import *

SAFE = HOME + "/.SafeActivity"
MAIN = HOME_ACT


def broken(line):
    """the home as «what when who» says from its next start; empty: whole again. What earlier cases counted is forgotten"""
    out(f"run-as {HOME} rm -f files/crash-loop.txt files/setup/home-rest.txt files/break.txt")
    if line:
        out(f"run-as {HOME} sh -c 'echo {line} > files/break.txt'")
    got = out(f"run-as {HOME} cat files/break.txt 2> /dev/null").strip()
    return got == line


def watch(name, secs, done):
    """nobody touches the TV for so long, or until done(what is in front) held for 12 s: the story, and the longest time without a picture"""
    t0 = time.monotonic()
    story, dark, longest, since, seen = [], None, 0.0, None, set()
    while time.monotonic() - t0 < secs:
        f, now = front(), look()
        black = blank(now) if now else None
        t = time.monotonic() - t0
        short = f.split("/")[-1].split(".")[-1] if f.startswith(HOME) else f
        if not story or story[-1][1] != short:
            story.append((t, short))
        if black:
            dark = t if dark is None else dark
            longest = max(longest, t - dark)
        elif black is not None:
            dark = None
        if f == SAFE and not black:   # its pages: the repair, the TV's own home, the apps
            n = len([s for s in story if s[1] == "SafeActivity"])
            if n not in seen and t - story[-1][0] > 1.5:
                seen.add(n)
                shot(f"14-{name}-page-{n}")
        if done(f) and not black:
            since = t if since is None else since
            if t - since > 12:
                break
        else:
            since = None
        time.sleep(1)
    shot(f"14-{name}-end")
    return {"front": front(), "dark": longest, "took": since, "story": " > ".join(f"{s} at {t:.0f}" for t, s in story)}


def case(name, line, secs, done, why, dark):
    if not broken(line):
        result(f"14 {name}", "BROKEN", "files/break.txt was not written")
        return None
    out("am start -a android.settings.SETTINGS")
    time.sleep(2)
    out(f"am force-stop {HOME}; logcat -c -b main; am start -a android.intent.action.MAIN -c android.intent.category.HOME -n {HOME_ACT}")
    r = watch(name.replace(" ", "-").replace(",", ""), secs, done)
    broke = len(re.findall(r"UrTVBreak", out("logcat -d -b main -s UrTVBreak:W")))
    said = "; ".join(sorted(set(re.findall(r"UrTVCrash\s*:\s*(.{0,60})", out("logcat -d -b main -s UrTVCrash:*")))))[:300]
    ok = r["took"] is not None and r["dark"] <= dark and broke
    result(f"14 {name}", "PASS" if ok else "FAIL", f"wanted: {why}. " + (f"there after {r['took']:.0f} s" if r["took"] is not None else f"never; {r['front']} at the end")
           + f"; longest without a picture {r['dark']:.0f} s (at most {dark}); broke {broke} times; {r['story']}; log: {said}")
    return ok


def run():
    for apk in ("app-debug.apk", "launcher-debug.apk"):
        ok, o = install(apk)
        if not ok:
            result("14 install", "FAIL", f"{apk}: {o}")
            return
    stock = [p for p in others() if "setupwraith" not in p]
    if os.environ.get("CELL_FACTORY") == "own":   # the TV's own home stays on beside ours, as the setup leaves it on many TVs
        out(f"cmd role add-role-holder --user 0 android.app.role.HOME {HOME}; cmd package set-home-activity --user 0 {HOME_ACT}")
    else:
        make_default()
        stock = []
    first = resolves().startswith(HOME)
    result("14 the TV", "INFO", f"HOME resolves to {resolves()}; its own home {'is on: ' + ', '.join(stock) if stock else 'is off'}")
    open_home(15)
    saver("--es start same")
    own = lambda f: any(f.startswith(p + "/") for p in stock) if stock else f == SAFE
    where = "the TV's own home by itself" if stock else "the page with the person's apps"
    ours = lambda f: f == MAIN
    back = ours if first else lambda f: ours(f) or own(f)   # where Android itself puts the TV's own home first, that one is a good picture too
    case("crash, only the full home", "crash create full", 120, back, "ours again by itself, the light one", 25)
    case("crash at every start", "crash create always", 180, own, where, 25)
    dump("14-crash-at-every-start-end")
    # ours rests now; the fault is gone
    out(f"run-as {HOME} rm -f files/break.txt")
    go_home()
    time.sleep(8)
    f = front()
    result("14 Home while ours rests", "PASS" if own(f) else "FAIL", f"{f} is in front")
    out(f"am start -n {HOME_ACT}")
    r = watch("our-icon-while-it-rests", 60, ours)
    result("14 our own icon opens ours", "PASS" if r["took"] is not None else "FAIL", r["story"])
    time.sleep(70)   # it lives its minute: the rest is over
    out("am start -a android.settings.SETTINGS")
    time.sleep(4)
    go_home()
    r = watch("home-after-it-lived", 40, back)
    result("14 Home is ours again after it lived a minute", "PASS" if r["took"] is not None else "FAIL", r["story"])
    case("ended outside Java, at every start", "native 2000 always", 200, own, where, 25)
    case("frozen before its first picture, at every start", "freeze create always", 330, own, where, 65)
    case("frozen later, once", "freeze 15000 once", 120, lambda f: back(f) and "UrTVBreak" in out("logcat -d -b main -s UrTVBreak:W"), "ours started again by itself", 40)
    case("a part that crashes with the process", "crash process always", 150, back, "ours without its extras", 40)
    broken("")
    out(f"am force-stop {HOME}")
    open_home(12)
    judge("14 whole again: remote, 12 keys", walk(12))
