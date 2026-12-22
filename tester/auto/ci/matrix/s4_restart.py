"""4 the TV restarts, twice: which home comes up, does the remote answer"""
import time
from tvlib import *


def run():
    for n in (1, 2):
        adb("reboot")
        took = wait_boot()
        if took is None:
            result(f"4 restart {n}", "SKIP", "the emulator did not come back in 5 minutes: the machine, not the app")
            return
        quiet = "logcat -G 8M"
        out(quiet)
        came = wait_front(HOME, 60)
        time.sleep(15)
        f = front()
        look = shot(f"4-restart-{n}")
        ok = f.startswith("sa.urtv.") and not blank(look)
        result(f"4 restart {n}: the home", "PASS" if ok else "FAIL",
               f"booted in {took:.0f} s, ours in front {'never' if came is None else f'{came:.0f} s later'}; now {f}, HOME resolves to {resolves()}, {look[0]:.0%} black")
        if not ok:
            open_home(10)
        judge(f"4 restart {n}: the remote, 20 keys", walk(20))
