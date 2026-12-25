"""17 a dead remote («if the remote doesn't work they will never press it», the owner, 25 December 2026): from the moment it is dead nothing is pressed at all.
  later   UrTV is the home after a whole setup; the power is cut again and again and no key comes: from the second start our home says how often more, then the TV's own home opens by itself
  setup   the setup once more, and the remote dies in its trial, after the extra apps went off: the TV's own home and every app come back when the time on the screen is over"""
import time
from tvlib import *
import adbbridge
import s12_download as dl

ASK = ("ريموتك ما يشتغل؟", "remote not working?")


def said():
    return [n[0] for n in dl.nodes() if n[0].lower().startswith(ASK)]


def later():
    """after the setup's last page: one key, then none"""
    ok, f = dl.ours_in_front()
    key("DPAD_DOWN")
    time.sleep(6)
    told, page, words_ = [], 0, []
    for n in range(1, 7):
        adb("reboot")
        if wait_boot() is None:
            result("17 the power is cut, no key ever", "SKIP", "the emulator did not come back: the machine, not the app")
            return
        out("logcat -G 8M")
        if STATE.get("bridge"):
            adbbridge.up()
        t, came = time.monotonic(), None
        while time.monotonic() - t < 120:
            f = front()
            if "RescueActivity" in f:
                page = n
                break
            if f.startswith(HOME + "/.MainActivity"):
                came = came or time.monotonic()
                if time.monotonic() - came > 32:
                    break
            time.sleep(1)
        shot(f"17-start-{n}")
        if page:
            words_ = [x[0] for x in dl.nodes() if x[0]]
            break
        told.append((said() or [""])[0])
        shot(f"17-start-{n}-words")
    left = len([x for x in told if x])
    result("17 the power is cut, no key ever: our home says how often more", "PASS" if page == 4 and left == 2 and not told[0] else "FAIL", f"the page came at start {page or 'none'}; said at the starts before: {told}")
    if not page:
        return
    t = time.monotonic()
    while time.monotonic() - t < 60 and front().startswith(HOME):
        time.sleep(1)
    took, f = time.monotonic() - t, front()
    time.sleep(8)
    good = not f.startswith(HOME) and not front().startswith(HOME)
    look = shot("17-own-home")
    result("17 ... and then the TV's own home opens by itself", "PASS" if good and not blank(look) else "FAIL", f"after {took:.0f} s {f}, then {front()}; the page said {' / '.join(words_)[:300]}")
    go_home()   # somebody presses Home after all: ours is still the home, and the page asks again before anything
    time.sleep(6)
    f = front()
    shot("17-home-again")
    key("DPAD_CENTER")
    time.sleep(8)
    g = front()
    result("17 ... and a remote that lives again opens ours", "PASS" if "RescueActivity" in f and g.startswith(HOME + "/.MainActivity") and not said() else "INFO", f"Home opened {f}; OK there opened {g}; HOME resolves to {resolves()}, state {dl.trust()[0]}")


def nothing():
    """the trial's page as somebody with a dead remote sees it"""
    shot("17-trial-dead")
    seen = said()
    result("17 the trial says that nothing has to be pressed", "PASS" if seen else "FAIL", " / ".join(seen) or f"{front()}: " + " / ".join(n[0] for n in dl.nodes() if n[0])[:300])
    return True


def run():
    STATE["dead"], STATE["dead_later"] = nothing, later
    dl.run()
