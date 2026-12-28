"""25 pictures of the home for the website: the looks one by one, and the small icon bar («شكل التطبيقات» = tvOS) in the usual look"""
import time
from tvlib import *
import s23_evening as e


def no_note():
    """the offer for a slow TV («Not now»): pressed with the pointer wherever the look puts it, so it is on no picture"""
    for _ in range(3):
        n = next((n for n in e.nodes() if n["text"] in ("Not now", "مو الحين")), None)
        if not n:
            return
        x0, y0, x1, y1 = n["box"]
        out(f"input tap {(x0 + x1) // 2} {(y0 + y1) // 2}")
        time.sleep(6)


def run():
    saver(f"--es city 'الرياض' --es home_panel stocks,verse --es lang {LANG}")   # no «Pick your city» bar on the pictures
    out(f"am force-stop {HOME}")
    if LANG == "en":
        for i, k in enumerate(("couch", "tvos", "sport", "tv")):
            try:
                e.one_look(9, k)
            except Exception as x:
                result(f"25 {k}", "BROKEN", repr(x))
            open_home(25)
            no_note()
            shot(f"25-{k}")
    a = saver("--es appsstyle glass")
    out(f"am force-stop {HOME}")
    open_home(30)
    no_note()
    shot("25-small-bar")
    result("25 the small icon bar", "INFO", a[:160])
    key("DPAD_RIGHT", 8)
    time.sleep(2)
    shot("25-small-bar-moved")
