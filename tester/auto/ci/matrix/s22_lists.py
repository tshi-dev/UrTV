"""22 a list of the settings opens on its chosen row, whole, with the end of the row above it, and the first UP goes there (R-1039, the second round on the owner's TV); then the Couch look's
cards: UP from the apps, and the card in focus is another picture than at rest (R-1040, the stocks card had no ring). Only where CELL_ONLY names it."""
import re
import time
import s13_pages
from tvlib import *

ROWS = (("lang", "الدولة"), ("look", "البطاقة الأولى"), ("pray", "طريقة الحساب"))


def lit():
    """the row in focus: its words and its box"""
    x = out("rm -f /sdcard/m.xml; uiautomator dump /sdcard/m.xml > /dev/null; cat /sdcard/m.xml", 60)
    nodes = [(dict(re.findall(r'([\w-]+)="([^"]*)"', n))) for n in re.findall(r"<node [^>]*>", x)]
    box = lambda g: [int(v) for v in re.findall(r"-?\d+", g.get("bounds", ""))]
    at = [g for g in nodes if g.get("selected") == "true" or g.get("focused") == "true"]
    at = [g for g in at if "ListView" not in g.get("class", "") and "ScrollView" not in g.get("class", "")]
    if not at:
        return "", [], []
    b = box(at[-1])
    inside = [g["text"] for g in nodes if g.get("text") and len(box(g)) == 4 and box(g)[0] >= b[0] and box(g)[1] >= b[1] and box(g)[2] <= b[2] and box(g)[3] <= b[3]]
    above = [g["text"] for g in nodes if g.get("text") and len(box(g)) == 4 and box(g)[3] <= b[1] + 4 and box(g)[0] >= b[0] - 4 and box(g)[2] <= b[2] + 4]
    return " / ".join(inside)[:80], b, above


def one(section, row, look):
    """opened as a person does it: the section, down to the row, OK"""
    out(f"am force-stop {SAVER}")
    out(f"am start -W --activity-clear-task -n {SAVER}/.SettingsActivity --es screen {section} --es hubAt {section}", 60)
    time.sleep(4)
    if look == "couch":
        s13_pages.into()
    last, same = "", 0
    for n in range(40):
        now = lit()[0]
        if now.split(" / ")[0] == row:
            break
        same = same + 1 if now == last else 0
        if same == 1:
            key("DPAD_CENTER", 8)   # the side list's item: into its rows
        last = now
        key("DPAD_DOWN", 8)
        time.sleep(.5)
    n = f"22-{look}-{section}-{ROWS.index((section, row))}"
    if lit()[0].split(" / ")[0] != row:
        shot(n + "-row")
        result(f"22 {look}, {row}: the first UP moves", "INFO", f"the row was not found; {lit()[0]}")
        return
    key("DPAD_CENTER", 8)
    time.sleep(4)
    shot(n)
    was, b, above = lit()
    key("DPAD_UP", 8)
    time.sleep(1.2)
    now = lit()[0]
    if was and now == was and not above:
        # the chosen one is the list's first row, nothing is above it: a row further down is chosen, and the list opened again
        for _ in range(9):
            key("DPAD_DOWN", 8)
            time.sleep(.5)
        key("DPAD_CENTER", 8)
        time.sleep(3)
        back = lit()[0]
        if back.split(" / ")[0] != row:
            shot(n + "-chosen")
            result(f"22 {look}, {row}: the first UP moves", "FAIL", f"after a row was chosen the remote stands on «{back}», not on its settings row")
            return
        key("DPAD_CENTER", 8)
        time.sleep(4)
        shot(n)
        was, b, above = lit()
        key("DPAD_UP", 8)
        time.sleep(1.2)
        now = lit()[0]
    shot(n + "-up")
    ok = bool(was) and now != was and bool(now)
    result(f"22 {look}, {row}: the first UP moves", "PASS" if ok else "FAIL", f"opened on «{was}» at {b}, above it on the screen {above[-2:]}; after one UP «{now}»")
    for _ in range(3):
        key("BACK", 8)
        time.sleep(.6)


def cards():
    saver("--es preset couch")
    saver("--es home_panel stocks")
    out(f"am start -W -n {SAVER}/.SettingsActivity --es screen look --es hubAt look --es want 'البطاقة الأولى'", 60)
    time.sleep(3)
    open_home(20)
    shot("22-couch-rest")
    key("DPAD_UP", 8)
    time.sleep(2)
    shot("22-couch-card")
    result("22 the Couch look's first card in focus", "INFO", "22-couch-rest.png and 22-couch-card.png: for the eyes")


def run():
    for apk in ("app-debug.apk", "launcher-debug.apk", "extras-debug.apk"):
        ok, o = install(apk)
        if not ok:
            result("22 install", "FAIL", f"{apk}: {o}")
            return
    out(f"am start -W -n {HOME_ACT}", 90)
    time.sleep(12)
    saver("--es start same")
    make_default()
    open_home(15)
    saver("--es city 'المنامة'")
    saver("--es home_panel stocks")
    for look in ("buttons", "tvos", "couch"):
        said = saver("--es settingsstyle " + look)
        time.sleep(2)
        for section, row in ROWS:
            one(section, row, look)
    cards()
