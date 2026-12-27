"""10 every game of the list opened by itself and used with the remote, then «الوضع البسيط» on and off.
open_games.py lets them be opened in this build; run-as and root are for a build without it."""
import os
import re
import time
from tvlib import *

REG = "android/app/src/main/java/sa/urtv/screensaver/GameRegistry.java"
KEYS = ("DOWN", "DOWN", "LEFT", "UP", "RIGHT", "DOWN")


def games():
    return re.findall(r'new Game\("([\w-]+)", "[^"]*", "[^"]*", "(\w+)"', open(REG, encoding="utf-8").read())


def start(act):
    """opens one of our own screens; says which way worked, or ''"""
    for how in (f"am start --activity-clear-task -n {SAVER}/.{act}", f"run-as {SAVER} am start --user 0 --activity-clear-task -n {SAVER}/.{act}", f"su 0 am start --activity-clear-task -n {SAVER}/.{act}"):
        said = out(how, 60)
        if any(w in said for w in ("Denial", "SecurityException", "not debuggable", "inaccessible", "not found", "does not belong")):
            continue   # this image does not let us in this way: the next one
        STATE["door"] = True
        for _ in range(12):
            if front().startswith(f"{SAVER}/") and front().endswith("." + act):
                return how.split()[0]
            time.sleep(1)
    return ""


def one(name, act):
    STATE["door"] = False
    how = start(act)
    if not how and not STATE["door"]:
        result(f"10 {name}", "SKIP", "this image lets nobody open a private screen by command: not checked here")
        return
    if not how:
        result(f"10 {name}", "FAIL", f"{act} did not come to the front ({front()} is there)")
        return
    time.sleep(4)
    p = pid(SAVER)
    look = shot(f"10-{name}")
    slow = 0.0
    # «من القارئ؟» asks to download its clips first. On the small 1 GB TVs only (19 MB from mp3quran.net): OK on «نزّل», and the game after it; elsewhere «لا، شكرًا»
    fetch = name == "reciter" and "-1024-tv_720p" in os.environ.get("CELL", "")
    if fetch:
        key("DPAD_CENTER", 8)
        time.sleep(100)
        shot("10-reciter-downloaded")
    for k in KEYS:
        slow = max(slow, key("DPAD_" + k, 8))
    for _ in range(3):   # R-1204: OK picks what the focus is on, OK on what is picked goes on to «ابدأ», OK there starts
        key("DPAD_CENTER", 8)
        time.sleep(1)
    time.sleep(4)
    then = shot(f"10-{name}-ok")
    limit = max(2.0, STATE["baseline_max"] * 1.5)
    bad = []
    if blank(look) or blank(then):
        bad.append(f"an empty screen ({look[0]:.0%} then {then[0]:.0%} black)")
    if slow > limit:
        bad.append(f"a key over {limit:.1f} s")
    if pid(SAVER) != p:
        bad.append("the app's process went away")
    if not front().startswith("sa.urtv."):
        bad.append(f"{front()} is in front, not ours")
    result(f"10 {name}", "FAIL" if bad else "PASS", ("; ".join(bad) + ". " if bad else "") + f"opened by {how}, slowest key {slow:.1f} s, {then[1]} colours")


def run():
    one("the games list", "QuizGamesActivity")
    for name, act in games():
        one(name, act)
        out(f"am force-stop {SAVER}")   # each game starts by itself, and none leaves its server on
    go_home()
    a = dock("SIMPLE", "--es mode on --es prayer line --es extras weather --es apps 5")
    open_home(20)
    v = shot("10-simple")
    result("10 simple mode: on", "FAIL" if a.startswith("error") or blank(v) else "PASS", f"{a[:120]}; {v[0]:.0%} black, {v[1]} colours")
    judge("10 simple mode: remote, 24 keys", walk(24, order=("RIGHT", "LEFT", "LEFT", "RIGHT")), need=0.2)
    a = dock("SIMPLE", "--es mode off")
    open_home(12)
    v = shot("10-simple-off")
    result("10 simple mode: off again", "FAIL" if a.startswith("error") or blank(v) else "PASS", f"{a[:120]}; {v[0]:.0%} black")
    judge("10 the home after it: remote, 24 keys", walk(24))
