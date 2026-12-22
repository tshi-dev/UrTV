#!/usr/bin/env python3
"""Android 8.0, the remote dead on the home (F1 bug 1): the same keys on one build, many rounds, on the CI emulator (.github/workflows/freeze26.yml).
  OUT=dir APKS=dir EXPECT=hang|none ROUNDS=12 python3 tester/auto/ci/freeze26/run.py
Android 8.0's focus search goes round for ever in a chain of closed views. Two ways into it:
 A) the usual home (one card that is no button): UP from the favourites. 4.3.x pointed it at the first button of the row, which is closed.
 B) the cards change while another screen is in front: the home wires its focus as it comes back, the new cards come a moment later and are not wired. Then
    UP (a card or a button), a step to a button beside «مركز التحكم», DOWN to the card, and UP again once the row has closed: that button is the card's UP.
A key the TV does not finish in 8 s is a freeze; the stack is kept, the home is stopped and the next round starts. Never on a person's TV (it stops
unless ro.kernel.qemu is 1 and the API is 26)."""
import os
import re
import subprocess
import sys
import time

OUT, APKS = os.environ.get("OUT", "freeze-out"), os.environ.get("APKS", "apks")
EXPECT, ROUNDS = os.environ.get("EXPECT", "none"), int(os.environ.get("ROUNDS", "12"))
HOME, SAVER = "sa.urtv.home", "sa.urtv.screensaver"
HELD = 8
WALK = ["UP", "UP", "LEFT", "DOWN", "UP", "RIGHT", "DOWN", "DOWN", "UP", "UP", "RIGHT", "DOWN", "UP", "LEFT", "LEFT", "DOWN", "UP", "DOWN", "DOWN", "UP"] * 2   # 40 keys
LINES = []


def out(cmd, timeout=60):
    try:
        r = subprocess.run(["adb", "shell", cmd], capture_output=True, timeout=timeout)
        return (r.stdout + r.stderr).decode("utf-8", "replace").replace("\r", "")
    except subprocess.TimeoutExpired:
        return "TIMEOUT"


def say(s):
    print(time.strftime("%H:%M:%S ") + s, flush=True)
    LINES.append(s)
    with open(f"{OUT}/result.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(LINES) + "\n")


def saver(extras):
    return out(f"am broadcast -n {SAVER}/.SaverReceiver -a {SAVER}.SET {extras}", 90)


def focus():
    """the view that has the focus: its class and its place"""
    last = "none"
    for line in out(f"dumpsys activity {HOME}/.MainActivity", 20).split("\n"):
        m = re.match(r"^\s*(\S+)\{([0-9a-f]+) (\S{9}) (\S{8}) (\S+)", line)
        if m and m.group(4)[1] == "F":
            last = f"{m.group(1).split('.')[-1]}@{m.group(5)}"
    return last


def key(k):
    """None, or how long the key was held"""
    t = time.monotonic()
    return time.monotonic() - t if out(f"input keyevent KEYCODE_{k}", HELD) == "TIMEOUT" else None


def frozen(tag):
    """the stack while it stands still; True when it stands in the focus search"""
    p = out(f"pidof {HOME}").split()
    out(f"su 0 kill -3 {p[0] if p else ''}")
    time.sleep(3)
    t = out("su 0 sh -c 'cat /data/anr/traces.txt /data/anr/anr_* /data/anr/trace_*' 2> /dev/null | head -c 400000", 60)
    with open(f"{OUT}/stack-{tag}.txt", "w", encoding="utf-8") as f:
        f.write(t)
    out(f"am force-stop {HOME}")
    out("input keyevent KEYCODE_UNKNOWN", 20)
    return "findNextUserSpecifiedFocus" in t


def leave():
    out("am start -W -a android.settings.SETTINGS")
    time.sleep(3)


def home(wait):
    out(f"am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n {HOME}/.MainActivity", 90)
    time.sleep(wait)
    return f"{HOME}/" in out("dumpsys activity activities | grep -E 'mResumedActivity|mFocusedActivity'")


def walk(tag, keys):
    """'' when every key was answered, else the key that froze"""
    way = [focus()]
    for n, k in enumerate(keys, 1):
        if key(k) is not None:
            way.append(f"{n}:{k} HELD")
            say(f"{tag}: FREEZE at key {n} ({k}); in the focus search: {'yes' if frozen(tag) else 'not in the stack kept'}")
            break
        time.sleep(0.6)   # the row closes 160 ms after the focus left it, in 200 ms
        way.append(f"{n}:{k} {focus()}")
    with open(f"{OUT}/way-{tag}.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(way) + "\n")
    return way[-1] if way[-1].endswith("HELD") else ""


def main():
    os.makedirs(OUT, exist_ok=True)
    subprocess.run(["adb", "wait-for-device"])
    if out("getprop ro.kernel.qemu").strip() != "1" or out("getprop ro.build.version.sdk").strip() != "26":
        say("FAIL: not an Android 8.0 emulator, nothing was touched")
        return 1
    out("settings put global device_provisioned 1; settings put secure user_setup_complete 1; settings put system screen_off_timeout 86400000; settings put secure screensaver_enabled 0; svc power stayon true; logcat -G 4M")
    for apk in ("app-debug.apk", "launcher-debug.apk"):
        r = subprocess.run(["adb", "install", "-r", "-g", f"{APKS}/{apk}"], capture_output=True, text=True)
        if "Success" not in r.stdout + r.stderr:
            say(f"FAIL: {apk} did not install: {(r.stdout + r.stderr)[-200:]}")
            return 1
    out(f"cmd package set-home-activity {HOME}/.MainActivity")
    saver("--es city 'الرياض' --es stocks 2222,1120")
    saver("--es start same")   # 4.4 only: past «ابدأ بـ»; 4.3.8 does not know it and changes nothing
    froze, rounds, lost = {"A": 0, "B": 0}, {"A": 0, "B": 0}, 0
    for n in range(1, ROUNDS + 1):
        kind = "A" if n % 4 == 1 else "B"
        if kind == "A":
            leave()
            saver("--es home_panel prayers")
        else:
            saver("--es home_panel stocks")
            home(8)
            leave()
            saver("--es home_panel stocks,hourly,verse")
        if not home(12):
            lost += 1
            say(f"round {n} {kind}: our home did not come to the front, not counted")
            continue
        rounds[kind] += 1
        if walk(f"round-{n}-{kind}", WALK if kind == "B" else ["UP", "DOWN", "RIGHT", "UP", "DOWN", "LEFT", "UP", "UP", "DOWN", "UP"]):
            froze[kind] += 1
        else:
            say(f"round {n} {kind}: every key answered")
    with open(f"{OUT}/end.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    log = out("logcat -d -v brief", 60)
    cut = log.count("a circle was cut")
    crash = len(re.findall(rf"FATAL EXCEPTION|ANR in {HOME}", log))
    with open(f"{OUT}/logcat.txt", "w", encoding="utf-8") as f:
        f.write("\n".join(x for x in log.split("\n") if re.search(r"UrTV|ANR|FATAL|AndroidRuntime", x)))
    total = froze["A"] + froze["B"]
    counted = min(rounds.values()) > 0 and lost <= ROUNDS // 3
    good = counted and (total > 0 if EXPECT == "hang" else total == 0 and crash == 0)
    say(f"{'PASS' if good else 'FAIL'} (expected: {EXPECT}): A froze {froze['A']} of {rounds['A']}, B froze {froze['B']} of {rounds['B']}; circles the guard cut {cut}; crashes and ANRs in the log {crash}; rounds lost {lost}")
    return 0 if good else 1


if __name__ == "__main__":
    sys.exit(main())
