"""26 the last things of 4.4 on a real screen: the five screensavers, and the support page (this test build alone has a site and a key; nothing answers there)"""
import time
from tvlib import *
import s23_evening as e

PAGE = f"{SAVER}/.SupportActivity"


def own(cmd):
    """as the app itself: its closed pages and its own drawer"""
    for how in (cmd, f"run-as {SAVER} {cmd}", f"su 0 {cmd}"):
        o = out(how, 60)
        if not any(x in o for x in ("Error", "not found", "Permission", "not debuggable", "Exception", "invalid")):
            return o
    return o


def keep(xml):
    out(f"am force-stop {SAVER}")
    out(f"""run-as {SAVER} sh -c 'mkdir -p shared_prefs; echo "<map>{xml}</map>" > shared_prefs/support.xml'""")


def page(name, extra="", secs=9):
    o = own(f"am start -W -n {PAGE} {extra}")
    time.sleep(secs)
    s, f = shot(f"26-{name}"), front()
    ns = e.nodes()
    at = e.lit(ns)
    off = e.outside(ns)
    bad = ["" if "SupportActivity" in f else f"{f} is in front ({o[-120:]})", f"{s[0]:.0%} black" if blank(s) else "", "" if at else "nothing has the focus", "outside: " + " / ".join(off) if off else ""]
    bad = [b for b in bad if b]
    result(f"26 {name}", "FAIL" if bad else "PASS", "; ".join(bad) or f"the focus on «{e.says(at)}»")


def run():
    saver(f"--es city 'الرياض' --es home_panel stocks,verse --es lang {LANG}")
    for d in ("info", "big", "clean", "dayline", "frame"):
        a = saver(f"--es design {d}")
        out(f"am force-stop {SAVER}")
        out(f"am start -W -n {SAVER}/.MainActivity")
        time.sleep(35)
        s = shot(f"26-saver-{d}")
        result(f"26 screensaver {d}", "FAIL" if blank(s) else "PASS", f"{s[0]:.0%} black, {pss(SAVER)} MB, {a[:60]}")
        go_home()
        time.sleep(4)
    keep("")
    page("support")
    key("DPAD_CENTER", 5)
    time.sleep(4)   # the second number of key() is its time limit, not a rest
    shot("26-support-typing")
    key("BACK", 3)
    keep("")
    page("support-after-a-game", "--ez game true")
    key("DPAD_CENTER", 5)
    result("26 on with the game: the page closes", "FAIL" if "SupportActivity" in front() else "PASS", front())
    keep('<string name=\\"code\\">K7PM-3RTX</string>')
    page("support-thanks")
    key("DPAD_CENTER", 5)
    result("26 thanks: the page closes", "FAIL" if "SupportActivity" in front() else "PASS", front())
    keep('<int name=\\"games\\" value=\\"5\\" />')
    own(f"am start -W -n {SAVER}/.QuizGamesActivity")
    time.sleep(12)
    shot("26-games")
    result("26 the games' page opens", "FAIL" if "SupportActivity" in front() else "PASS", front())   # the question comes on the way back from a game, never before one
