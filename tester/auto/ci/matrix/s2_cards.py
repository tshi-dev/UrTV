"""2 the same 40 keys with the stocks card, with three cards, and with no card (reports 765 and 846: a real Android 8 TV froze)"""
import re
import time
from tvlib import *


def run():
    result("2 city", "INFO", saver(f"--es city '{RIYADH}'")[:80])
    for name, cards in (("stocks", "stocks"), ("three cards", "stocks,hourly,verse"), ("no card", "none")):
        a = saver(f"--es stocks 2222,1120 --es home_panel {cards}")
        if a.startswith("error"):
            result(f"2 {name}", "FAIL", a[:160])
            continue
        open_home(20)
        look = shot(f"2-{name.replace(' ', '-')}")
        if blank(look):
            result(f"2 {name} on the screen", "FAIL", f"{look[0]:.0%} black, {look[1]} colours")
        judge(f"2 remote, 40 keys, {name}", walk(40))
        if cards != "none" and wait_online(20):
            seen = dump(f"2-{name.replace(' ', '-')}")
            empty = [w for w in (words("لا تتوفر بيانات الآن"),) if sum(w in t + d for t, d, *_ in seen)]
            if empty:   # the first answer can be late: a minute more before it counts
                time.sleep(60)
                shot(f"2-{name.replace(' ', '-')}-later")
                empty = [w for w in empty if sum(w in t + d for t, d, *_ in dump(f"2-{name.replace(' ', '-')}-later"))]
            result(f"2 {name}: numbers on the card", "FAIL" if empty else "PASS" if len(seen) > 5 else "SKIP", "online, and the card still says it has no data" if empty else "no empty card text on the screen" if len(seen) > 5 else "the screen's text could not be read")
    # Android 8 froze here once (a key held 40 s on the way up to the cards): up and down between the dock and the three cards, four times 40 keys
    saver("--es stocks 2222,1120 --es home_panel stocks,hourly,verse")
    for n in range(1, 5):
        open_home(6)
        judge(f"2 up and down the cards, round {n}", walk(40, order=("UP", "UP", "LEFT", "DOWN", "UP", "RIGHT", "DOWN", "DOWN", "UP", "UP", "DOWN", "LEFT")))
    import os
    v = os.environ["CELL_ONLY"].count(",") - 1
    out(f"setprop debug.urtv.v {v}")
    result("2 trial", "INFO", f"{v} " + out("getprop debug.urtv.v").strip())
    if v == 5:
        saver("--es lite off")
    if v == 6:
        dock("DEBUG", "--es flag nosnapshot --es value on")
    for look in (("football",) if v == 7 else ("couch", "football")):   # the layout alone; the whole tvOS look below
        saver(f"--es homelayout {look} --es home_panel stocks,hourly,verse")
        open_home(30)
        v = shot(f"2-layout-{look}")
        result(f"2 layout {look}", "FAIL" if blank(v) else "PASS", f"{v[0]:.0%} black, {v[1]} colours")
    # the tvOS look: its home with the remote, its cards by themselves for a while, its settings
    style = (re.search(r"settingsstyle: (\w+)", saver_get()) or [0, "couch"])[1]
    a = saver("--es preset tvos")   # the whole look: a tvos layout alone is refused
    on = "homelayout: tvos" in saver_get()
    result("2 tvos: the look is on", "PASS" if on else "FAIL", a[:120])
    open_home(30)
    v = shot("2-layout-tvos")
    result("2 layout tvos", "FAIL" if blank(v) else "PASS", f"{v[0]:.0%} black, {v[1]} colours")
    judge("2 tvos: remote, 40 keys", walk(40))
    judge("2 tvos: up and down, 40 keys", walk(40, order=("UP", "UP", "LEFT", "DOWN", "UP", "RIGHT", "DOWN", "DOWN", "UP", "UP", "DOWN", "LEFT")))
    go_home()
    time.sleep(25)
    v = shot("2-layout-tvos-later")
    result("2 tvos: after a while", "FAIL" if blank(v) or not front().startswith(HOME + "/") else "PASS", f"{front()} in front, {v[0]:.0%} black")
    out(f"am start -W --activity-clear-task -n {SAVER}/.SettingsActivity")
    time.sleep(6)
    v = shot("2-tvos-settings")
    result("2 tvos: the settings", "FAIL" if blank(v) else "PASS", f"{front()} in front, {v[0]:.0%} black, {v[1]} colours")
    judge("2 tvos: the settings, 24 keys", walk(24, order=("DOWN", "DOWN", "UP", "DOWN")))
    go_home()
    saver("--es preset tv")   # «شكلك المعتاد»: back to what was before
    saver(f"--es settingsstyle {style}")
    saver("--es homelayout classic --es home_panel stocks,hourly,verse")
    out(f"am start -W -n {SAVER}/.MainActivity")
    time.sleep(20)
    v = shot("2-screensaver")
    result("2 the screensaver's page", "FAIL" if blank(v) else "PASS", f"{front()} in front, {v[0]:.0%} black, {v[1]} colours")
    go_home()
