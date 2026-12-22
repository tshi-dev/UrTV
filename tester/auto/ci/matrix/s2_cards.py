"""2 the same 40 keys with the stocks card, with three cards, and with no card (reports 765 and 846: a real Android 8 TV froze)"""
from tvlib import *


def run():
    result("2 city", "INFO", saver(f"--es city '{RIYADH}'")[:80])
    for name, cards in (("stocks", "stocks"), ("three cards", "stocks,hourly,verse"), ("no card", "none")):
        a = saver(f"--es stocks 2222,1120 --es home_panel {cards}")
        if a.startswith("error"):
            result(f"2 {name}", "FAIL", a[:160])
            continue
        open_home(12)
        look = shot(f"2-{name.replace(' ', '-')}")
        if blank(look):
            result(f"2 {name} on the screen", "FAIL", f"{look[0]:.0%} black, {look[1]} colours")
        judge(f"2 remote, 40 keys, {name}", walk(40))
    saver("--es home_panel stocks,hourly,verse")
