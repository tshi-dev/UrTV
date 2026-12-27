"""3 the released 4.3.8 (built here from its tag with the same debug key), set up as a person would, then the new build over it"""
import os
import re
import time
from tvlib import *

ROWS = ("city", "home_panel", "accent", "teams", "stocks", "clock24", "lang", "digits")


def facts():
    g = saver_get()
    f = {}
    for k in ROWS:
        m = re.search(rf"^{k}\s*[:=]\s*(.*)$", g, re.M)
        f[k] = m.group(1).strip() if m else None
    f["dock"] = dock("GET_DOCK")
    f["pin"] = dock("PIN_STATUS")
    f["photos"] = re.sub(r"\s+", " ", broadcast(SAVER, ".SaverReceiver", "PHOTOS", "--es op list"))
    return f, g


def run():
    if not os.path.exists(f"{APKS}/old-launcher-debug.apk"):
        result("3 update from 4.3.8", "SKIP", "4.3.8 could not be built from its tag in this run")
        return
    out(f"pm uninstall {HOME}")
    out(f"pm uninstall {SAVER}")
    for apk in ("old-app-debug.apk", "old-launcher-debug.apk"):
        ok, o = install(apk, "-g")
        if not ok:
            result("3 install 4.3.8", "FAIL", f"{apk}: {o}")
            return
    make_default()
    open_home(12)
    saver(f"--es city '{RIYADH}' --es home_panel stocks,verse --es accent teal --es stocks 2222,1120 --es clock24 on --es teams 136013:Al-Hilal --es lang {LANG}")
    apps = [a.split("|")[0].strip() for a in dock("LIST_APPS").split("\n") if "." in a.split("|")[0]]
    dock("SET_DOCK", "--es apps " + ",".join(reversed(apps[:3])))
    dock("PIN_SET", "--es pin 4711")
    dock("PIN_LOCK", "--es target com.android.tv.settings")
    out("mkdir -p /data/local/tmp/urtv-own; chmod 755 /data/local/tmp/urtv-own")
    adb("push", "assets/backgrounds/9hWJs7iblh8.jpg", "/data/local/tmp/urtv-own/in.jpg")
    out("chmod 644 /data/local/tmp/urtv-own/in.jpg; content write --uri content://sa.urtv.screensaver.config/own-in < /data/local/tmp/urtv-own/in.jpg")
    size = os.path.getsize("assets/backgrounds/9hWJs7iblh8.jpg")
    p = broadcast(SAVER, ".SaverReceiver", "PHOTOS", f"--es op add --ei size {size}")
    if p.startswith("error"):
        p = broadcast(SAVER, ".SaverReceiver", "PHOTOS", f"--es op add --ei size {size} --es path /data/local/tmp/urtv-own/in.jpg")
    open_home(8)
    shot("3-before-438")
    old, raw = facts()
    with open(f"{OUT}/update-before.txt", "w", encoding="utf-8") as f:
        f.write(raw + "\n" + repr(old))
    set_up = [k for k in ("city", "home_panel", "accent") if not old[k]] + ([] if "1 of" in old["photos"] else ["photo: " + p[:80]])
    result("3 the old TV is set up", "FAIL" if set_up else "PASS", f"missing {set_up}" if set_up else f"4.3.8 with a city, cards, PIN, favourites and a photo; {old['dock']}")
    for apk in ("app-debug.apk", "launcher-debug.apk"):
        ok, o = install(apk)
        if not ok:
            result("3 the update installs", "FAIL", f"{apk}: {o}")
            return
    time.sleep(5)
    go_home()
    took = wait_front("sa.urtv.home", 40)
    time.sleep(15)
    f1 = front()
    look = shot("3-after-update-first")
    dump("3-after-update-first")
    result("3 first screen after the update", "FAIL" if blank(look) or not f1.startswith("sa.urtv.") else "PASS",
           f"{f1} in front, home came after {took if took is None else round(took, 1)} s, {look[0]:.0%} black")
    new, raw = facts()
    with open(f"{OUT}/update-after.txt", "w", encoding="utf-8") as f:
        f.write(raw + "\n" + repr(new))
    for f in (old, new):
        f["dock"] = f["dock"] and ",".join([p for p in f["dock"].split(": ", 1)[-1].split(",") if p != "@games"][:3])   # their three, in their order: «الألعاب» is a new tile of 4.4 (R-1071), and what fills the row after them GET_DOCK lists otherwise in 4.3.8 (R-1125; the screen itself is s23's)
    lost = [f"{k}: «{str(old[k])[:70]}» became «{str(new[k])[:70]}»" for k in old if old[k] is not None and old[k] != new[k]]
    result("3 settings, PIN, favourites, photo kept", "FAIL" if lost else "PASS", "; ".join(lost) or "all as before: " + ", ".join(k for k in old if old[k] is not None))
    saver("--es start same")
    open_home(10)
    shot("3-after-update-home")
    judge("3 remote, 20 keys, after the update", walk(20))


def beside():
    """R-1018: 4.3.8 on a TV that kept its own home (most people only installed it), then the new build: the Home key stays the TV's, and UrTV asks once whether the TV should open on it"""
    for p in STATE.get("off", []):
        out(f"pm enable --user 0 {p}")
    out(f"pm uninstall {HOME}")
    out(f"pm uninstall {SAVER}")
    time.sleep(3)
    for apk in ("old-app-debug.apk", "old-launcher-debug.apk"):
        install(apk, "-g")
    out(HOME_ICON, 90)
    time.sleep(8)
    saver(f"--es city '{RIYADH}' --es lang {LANG}")
    was = resolves()
    if was.startswith(HOME + "/"):
        result("3b an update beside the TV's own home", "SKIP", f"this TV has no home but ours: {was}")
        return
    for apk in ("app-debug.apk", "launcher-debug.apk"):
        ok, o = install(apk)
        if not ok:
            result("3b an update beside the TV's own home", "FAIL", f"{apk}: {o}")
            return
    time.sleep(5)
    go_home()
    time.sleep(6)
    theirs = front()
    saver("--es start same")
    ask, yes, no = (words(w) for w in ("تبي تلفزيونك يفتح على UrTV؟", "إيه، خلّه", "لا"))

    def asked(name):
        out(HOME_ICON, 90)
        time.sleep(12)
        shot(name)
        ns = dump(name)
        return any(ask == n[0] for n in ns), [n for n in ns if n[0] in (yes, no)], ns
    there, buttons, ns = asked("3b-asked")
    held = [n[0] for n in ns if n[4]]
    key("DPAD_CENTER")   # the first answer has the focus: one press opens the setup
    time.sleep(6)
    opened = front()
    shot("3b-yes")
    key("BACK")
    time.sleep(3)
    go_home()
    time.sleep(4)
    again, _, ns = asked("3b-asked-again")
    if again:
        key("BACK")   # on the bar: «لا»
        time.sleep(3)
    go_home()
    time.sleep(4)
    third, _, _ = asked("3b-after-no")
    good = there and len(buttons) == 2 and "Setup" in opened and not third and not theirs.startswith(HOME + "/") and resolves() == was
    result("3b an update beside the TV's own home", "PASS" if good else "FAIL",
           f"Home after the update: {theirs}; asked {there} (focus on {held}), yes opens {opened}, the second visit asks {again}, after no {third}; HOME still {resolves()}")
