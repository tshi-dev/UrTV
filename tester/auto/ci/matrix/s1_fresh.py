"""1 a fresh install: the plain system app first (how slow this emulator is), then our first start and 40 D-pad keys"""
import time
from tvlib import *


def run():
    out("am start -W -a android.settings.SETTINGS")
    time.sleep(6)
    comp = front()
    w = walk(20, own=False)
    STATE["baseline_max"], STATE["baseline_med"] = w["max"], w["med"]
    result("1 system app", "INFO", f"{comp}: {w['n']} keys, moved {w['moves']}, slowest {w['max']:.1f} s, middle {w['med']:.1f} s")
    key("HOME")   # before UrTV is there: does this image answer the Home key at all?
    time.sleep(4)
    STATE["home_key"] = not front().startswith("com.android.tv.settings/")
    result("1 the Home key without UrTV", "INFO", "works" if STATE["home_key"] else "this image does not answer it, with its own home: the Home intent is sent instead from here on")
    for apk in ("app-debug.apk", "launcher-debug.apk"):   # no -g: a person's install gives no permission
        ok, o = install(apk)
        if not ok:
            result("1 install", "FAIL", f"{apk}: {o}")
            return
    out(f"am start -W -n {HOME_ACT}", 90)
    time.sleep(15)
    first = front()
    look = shot("1-first-screen")
    dump("1-first-screen")
    result("1 first screen", "FAIL" if blank(look) or not first.startswith("sa.urtv.") else "PASS", f"{first} is in front, {look[0]:.0%} black")
    if not first.startswith(HOME_ACT.split("/")[0] + "/.MainActivity"):
        judge("1 remote on the first screen", walk(12), need=0.25)
    saver("--es start same")
    if LANG == "en":
        saver("--es lang en")
    res, o = make_default()
    result("1 our home is the Home", "PASS" if res.startswith(HOME) else "FAIL", f"HOME resolves to {res} {'' if res.startswith(HOME) else o}")
    out(f"am force-stop {HOME}")
    open_home(12)
    shot("1-home")
    judge("1 remote, 40 keys, fresh home", walk(40))
    shot("1-home-after-40")
