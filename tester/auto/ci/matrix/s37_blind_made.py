"""37 the window that believes in a dark screen (R-1725), made by force (blind_door.py, this build alone): 1 control: recreate() alone, as the first cure did, does the picture stay still; 2 the real cure at
a key and at a return, several times, with the picture still following long after; 3 the picture after a pretend cure keeps its focus, and nothing crashed."""
import time
from tvlib import *
from s36_blind import LOG, facts, follows, cured


def lines(word):
    try:
        with open(LOG, encoding="utf-8", errors="replace") as f:
            return sum(word in x for x in f)
    except OSError:
        return 0


def blind(extra=""):
    n = lines("BLINDDOOR blind now")
    out(f"am broadcast -a sa.urtv.test.BLIND {extra}")
    time.sleep(1)
    return lines("BLINDDOOR blind now") > n


def run():
    make_default()
    out("input keyevent KEYCODE_WAKEUP; settings put global hidden_api_policy 1; settings put global hidden_api_policy_p_apps 1; settings put global hidden_api_policy_pre_p_apps 1")
    out(f"am force-stop {HOME}")   # the policy is read when the process starts
    go_home()
    time.sleep(15)
    result("37 before it", "PASS" if follows() else "FAIL", "the picture follows the remote")
    ok = blind("--es plain 1")   # our cure is held back for 25 s
    time.sleep(5)
    result("37 the fault can be made", "PASS" if ok else "FAIL", f"the door answered: {ok}; {lines('BLINDDOOR failed')} failures")
    still = not follows()
    result("37 control: recreate() alone", "INFO", f"the picture stands still: {still}; Android says {facts()}")
    shot("37-control")
    time.sleep(22)
    for i in range(3):
        n = cured()
        if i:   # the first time the fault of the control is still there
            blind()
        if i == 2:
            out("am start -W -a android.settings.SETTINGS")
            time.sleep(4)
            go_home()
        else:
            key("DPAD_DOWN")
        time.sleep(7)
        a = follows()
        time.sleep(12)
        b = follows()
        shot(f"37-cured-{i + 1}")
        result(f"37 cured, {('the control left as it was, a key', 'a key', 'a return')[i]}", "PASS" if a and b and cured() == n + (1 if i or still else 0) else "FAIL",   # Android 9: recreate() alone had already healed the control
               f"follows at once {a}, later {b}; made new {cured() - n}; {facts()}; {front()}")
        time.sleep(62)
    n = cured()
    time.sleep(5)
    for k in ("DPAD_DOWN", "DPAD_UP", "DPAD_LEFT", "DPAD_RIGHT"):
        key(k)
        time.sleep(1)
    result("37 no more of it when nothing is wrong", "PASS" if cured() == n and follows() else "FAIL", f"made new {cured() - n}")
