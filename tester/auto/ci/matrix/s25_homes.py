"""25 pictures of the home for the website: the looks one by one, and the small icon bar («شكل التطبيقات» = tvOS) in the usual look"""
import time
from tvlib import *
import s23_evening as e


def run():
    saver(f"--es city 'الرياض' --es home_panel stocks,verse --es lang {LANG}")   # no «Pick your city» bar on the pictures
    out(f"am force-stop {HOME}")
    if LANG == "en":
        for i, k in enumerate(("couch", "tvos", "sport", "tv")):
            try:
                if i == 0:   # the note about a slow TV: «Not now»
                    open_home(15)
                    if any("Not now" == n["text"] for n in e.nodes()):
                        at = e.lit(e.nodes())
                        key("DPAD_CENTER" if at and "Not now" in e.says(at) else "BACK", 8)
                e.one_look(9, k)
            except Exception as x:
                result(f"25 {k}", "BROKEN", repr(x))
            open_home(25)
            shot(f"25-{k}")
    a = saver("--es appsstyle glass")
    out(f"am force-stop {HOME}")
    open_home(30)
    shot("25-small-bar")
    result("25 the small icon bar", "INFO", a[:160])
    key("DPAD_RIGHT", 8)
    time.sleep(2)
    shot("25-small-bar-moved")
