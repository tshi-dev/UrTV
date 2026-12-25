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


def later(off=False):
    """after the setup's last page: one key, then none"""
    saver("--es start same")   # the welcome after a setup was gone through
    open_home(10)
    key("DPAD_DOWN")
    time.sleep(6)
    told, page, words_, straight, lost = [], 0, [], "", []
    for n in range(1, 7):
        adb("reboot")
        if wait_boot() is None:
            result("17 the power is cut, no key ever", "SKIP", "the emulator did not come back: the machine, not the app")
            return
        out("logcat -G 8M")
        if STATE.get("each_start"):
            lost.append(STATE["each_start"]())
        if STATE.get("bridge"):
            adbbridge.up()
        t, came = time.monotonic(), None
        while time.monotonic() - t < 120:
            f = front()
            if "RescueActivity" in f:
                page = n
                break
            if n > 1 and time.monotonic() - t > 30 and not f.startswith("sa.urtv.") and f != "none" and dl.trust()[0] == "PASSED" and "Setup" not in f:   # the TV starts its own home and nothing of ours comes over it
                time.sleep(20)
                f = front()
                if not f.startswith("sa.urtv."):
                    page, straight = n, f
                    break
            if f.startswith(dl.OURS[:2]):
                came = came or time.monotonic()
                if time.monotonic() - came > 32:
                    break
            time.sleep(1)
        shot(f"17-start-{n}")
        if page:
            words_ = [] if straight else [x[0] for x in dl.nodes() if x[0]]
            break
        told.append((said() or [""])[0])
        shot(f"17-start-{n}-words")
    left = len([x for x in told if x])
    result("17 the power is cut, no key ever: our home says how often more", "PASS" if page == 4 and left == (0 if off else 2) and not told[0] else "FAIL", f"at start {page or 'none'} {straight or 'our page'} came; said at the starts before: {told}{f'; the key we wrote was lost at the starts: {lost}' if lost else ''}")
    if not page:
        return
    t = time.monotonic()
    while time.monotonic() - t < (150 if off else 60) and front().startswith(HOME):
        time.sleep(1)
    took, f = time.monotonic() - t, front()
    time.sleep(8)
    good = not f.startswith(HOME) and not front().startswith(HOME)
    look = shot("17-own-home")
    result("17 ... and then the TV's own home opens by itself", "PASS" if good and not blank(look) else "FAIL", f"after {took:.0f} s {f}, then {front()}; the page said {' / '.join(words_)[:300]}")
    go_home()   # somebody presses Home after all
    time.sleep(6)
    f = front()
    shot("17-home-again")
    out(HOME_ICON, 60)   # the remote lives again: UrTV opened from its tile, one key, and the next start is ours again
    time.sleep(8)
    key("DPAD_DOWN")
    time.sleep(5)
    adb("reboot")
    if wait_boot() is None:
        return
    if STATE.get("bridge"):
        adbbridge.up()
    ok, g = dl.ours_in_front(90)
    time.sleep(28)
    shot("17-lives-again")
    words2 = said()
    result("17 ... and with a remote that lives again the next start is ours, with no such words", "PASS" if ok and not words2 or off and not g.startswith("sa.urtv.") and g != "none" else "FAIL", f"Home opened {f} before; after one key on UrTV and a restart {g}, said {words2}, state {dl.trust()[0]}")


def nothing():
    """the trial's page as somebody with a dead remote sees it"""
    shot("17-trial-dead")
    seen = said()
    result("17 the trial says that nothing has to be pressed", "PASS" if seen else "FAIL", " / ".join(seen) or f"{front()}: " + " / ".join(n[0] for n in dl.nodes() if n[0])[:300])
    return True


def run():
    STATE["dead"], STATE["dead_later"] = nothing, later
    dl.run()
