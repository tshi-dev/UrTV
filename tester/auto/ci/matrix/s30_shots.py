"""30 the website's pictures: the home in three looks with a match card or the stocks where the verse stands, and the league table page.
No city, no prayer times, no verse on any of them: the TV's clock is Riyadh's (no «Time in …» line), the weather part is off where its line names the city, the light mode is answered."""
import re
import time
from tvlib import *
import s23_evening as e

TEAMS = "136013:Al-Hilal,136022:Al-Nassr"


def set_(extras):
    a = saver(extras)
    result("30 " + extras[:60], "FAIL" if a.startswith("error") else "INFO", a[:140])


def quiet_home():
    out("cmd alarm set-timezone Asia/Riyadh; su 0 setprop persist.sys.timezone Asia/Riyadh; service call alarm 3 s16 Asia/Riyadh")
    result("30 the clock", "INFO", out("getprop persist.sys.timezone; date"))
    set_(f"--es lang {LANG} --es lite off --es adhanbar off --es prayerbar off --es ayah off --es sunrise off --es kickoff off")
    set_(f"--es teams '{TEAMS}' --es leagues 'Saudi-Arabian Pro League' --es stocks 2222,1120,7010,2010")
    set_("--es part duas:off")


def settle(secs):
    out(f"am force-stop {HOME}")
    open_home(secs)
    for _ in range(3):   # a note that asks something: answered «not now», wherever the look puts it
        try:
            n = next((n for n in e.nodes() if n["text"] in ("Not now", "مو الحين", "Later", "لاحقاً", "No", "لا")), None)
        except e.Blind:
            return
        if not n:
            return
        result("30 a note was answered", "INFO", n["text"])
        x0, y0, x1, y1 = n["box"]
        out(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")
        time.sleep(5)


def home(look, cards, tag, more="", n=3, wait=45):
    set_(f"--es home_panel {cards} {more}")
    settle(wait)
    for i in range(n):
        shot(f"30-{look}-{tag}-{i}")
        time.sleep(7)
    dump(f"30-{look}-{tag}")


def table():
    out(f"am force-stop {HOME}")
    r = out(f"am start -W -n {HOME}/.MatchesActivity --es view league:4668", 90)
    result("30 the league's page", "INFO", f"{front()} {r[-120:]}")
    time.sleep(25)
    shot("30-league")
    fwd = "DPAD_RIGHT" if LANG == "en" else "DPAD_LEFT"

    def press(*keys):
        for k in keys:
            key(k, 8)
            time.sleep(1.5)
    press("DPAD_UP", "DPAD_UP", "DPAD_UP", fwd, "DPAD_CENTER")
    time.sleep(6)
    shot("30-league-round")
    press("DPAD_UP", "DPAD_UP", "DPAD_UP", fwd, "DPAD_CENTER")
    time.sleep(8)
    shot("30-table-0")
    press("DPAD_UP", "DPAD_UP", "DPAD_UP", fwd, "DPAD_CENTER")   # the clubs' page brings every crest (a table without crests was seen once), then back to the table
    time.sleep(30)
    shot("30-clubs")
    press("DPAD_UP", "DPAD_UP", "DPAD_UP", "DPAD_LEFT" if LANG == "en" else "DPAD_RIGHT", "DPAD_CENTER")
    time.sleep(15)
    shot("30-table-1")


def step(f, *a, **k):
    try:
        f(*a, **k)
    except Exception as x:
        result(f"30 {f.__name__} {a[:2]}", "BROKEN", repr(x))


def run():
    quiet_home()
    step(table)
    set_("--es preset tv --es part weather:off")
    step(home, "urtv", "stocks,nextmatch", "a")
    step(home, "urtv", "stocks,matches", "b", n=2)
    step(home, "urtv", "nextmatches,stocks", "c", n=2)
    set_("--es preset couch")
    step(home, "couch", "stocks,nextmatch", "a")
    step(home, "couch", "stocks,matches", "b", n=2)
    step(home, "couch", "nextmatch,stocks", "c", n=2)
    set_("--es preset tvos --es part weather:on")
    step(home, "tvos", "nextmatch", "a", n=2)
    step(home, "tvos", "stocks", "b", n=2)
    step(home, "tvos", "matches", "c", n=2)
