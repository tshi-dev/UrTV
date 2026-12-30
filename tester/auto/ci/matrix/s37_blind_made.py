"""37 the window that believes in a dark screen (R-1725), made by force (blind_door.py, this build alone): 1 control: recreate() alone, as the first cure did, does the picture stay still; 2 the real cure at
a key and at a return, several times, with the picture still following long after; 3 the picture after a pretend cure keeps its focus, and nothing crashed;
4 (R-1770) each cure is filmed and looked at picture by picture (frames.py): never black, never another photo, and the home not built again."""
import subprocess
import time
import frames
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


FILM_S = 9


def film(i):
    """the recorder, running before the cure starts"""
    out("rm -f /sdcard/cure.mp4")
    p = subprocess.Popen(["adb", "shell", f"screenrecord --size 640x360 --time-limit {FILM_S} /sdcard/cure.mp4"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    time.sleep(1.5)
    return p


def look_film(p, at, near, calm, built, again, rows):
    """every picture of the film; the film stays beside the shots"""
    try:
        p.wait(30)
    except subprocess.TimeoutExpired:
        p.kill()
    f = f"{OUT}/shots/37-cure-{at}.mp4"
    adb("pull", "/sdcard/cure.mp4", f)
    name = f"37 calm, cure {at[0]}{again}"
    if not frames.tool():
        return result(name, "FAIL", "no ffmpeg on this machine: the film was not looked at")
    try:
        seen = frames.read(f)
        good, ms, worst, when = frames.judge(seen, near)
    except (OSError, subprocess.SubprocessError, StopIteration) as e:
        return result(name, "FAIL", f"the film could not be read: {e}")
    calm, built = lines("calm window: live after") - calm, lines("calm window: not proven") - built
    result(name, "PASS" if good and len(seen) > 1 and calm == 1 and not built else "FAIL",
           f"{len(seen)} pictures; something else stood there for {ms} ms, the farthest {worst} of 255 at {when} s (allowed {frames.LIMIT}); calm {calm} times, built again {built} times; no picture to hold {lines('calm window: no picture to hold')} times in all; the apps row was built again {lines('building the row again') - rows} times meanwhile")


def control(again):
    """the fault by force, with the home built again in the same window alone, as the first cure did; our cure is held back for 25 s"""
    ok = blind("--es plain 1")
    time.sleep(5)
    result("37 the fault can be made" + again, "PASS" if ok else "FAIL", f"the door answered: {ok}; {lines('BLINDDOOR failed')} failures")
    still = not follows((1.2,), 2)   # short: the cure comes 25 s after the fault
    result("37 control: recreate() alone" + again, "INFO", f"the picture stands still: {still}; Android says {facts()}")
    shot("37-control" + again.replace(" ", "-").strip("-()"))
    time.sleep(22)
    return still


def cure(i, there, again, at):
    """there: the fault is there (Android 9: the control healed itself, there is nothing to film)"""
    n, calm, built, rows = cured(), lines("calm window: live after"), lines("calm window: not proven"), lines("building the row again")
    if i:   # the first time the fault of the control is still there
        blind()
    if i == 2:
        out("am start -W -a android.settings.SETTINGS")
        time.sleep(4)
    rec = film(i) if there else None
    go_home() if i == 2 else key("DPAD_DOWN")
    time.sleep(FILM_S - 1)
    if rec:
        look_film(rec, at, i == 2, calm, built, again, rows)
    a = follows()
    time.sleep(12)
    b = follows()
    shot(f"37-cured-{at}")
    result(f"37 cured, {('the control left as it was, a key', 'a key', 'a return')[i]}{again}", "PASS" if a and b and cured() == n + (1 if there else 0) else "FAIL",
           f"follows at once {a}, later {b}; made new {cured() - n}; {facts()}; {front()}")
    time.sleep(62)


def run():
    make_default()
    out("input keyevent KEYCODE_WAKEUP; settings put global hidden_api_policy 1; settings put global hidden_api_policy_p_apps 1; settings put global hidden_api_policy_pre_p_apps 1")
    out(f"am force-stop {HOME}")   # the policy is read when the process starts
    go_home()
    time.sleep(15)
    result("37 before it", "PASS" if follows() else "FAIL", "the picture follows the remote")
    repeats = 3 if out("getprop ro.build.version.sdk").strip() == "34" else 1   # Android 14: cure 1 went red once (R-1781, the apps row built again 3 s after the cure): looked at three times
    for r in range(repeats):
        again = f" ({r + 1} of {repeats})" if repeats > 1 else ""
        still = control(again)
        cure(0, still, again, f"1{'abc'[r]}" if repeats > 1 else "1")
    for i in (1, 2):
        cure(i, True, "", str(i + 1))
    n = cured()
    time.sleep(5)
    for k in ("DPAD_DOWN", "DPAD_UP", "DPAD_LEFT", "DPAD_RIGHT"):
        key(k)
        time.sleep(1)
    result("37 no more of it when nothing is wrong", "PASS" if cured() == n and follows() else "FAIL", f"made new {cured() - n}")
