#!/usr/bin/env python3
"""Android 8.0, the remote dead on the home (F1 bug 1): the same keys on one build, many rounds, on the CI emulator (.github/workflows/freeze26.yml).
  BUILD=name OUT=dir APKS=dir EXPECT=hang|none ROUNDS=16 python3 tester/auto/ci/freeze26/run.py       one TV
  python3 tester/auto/ci/freeze26/run.py answer dir                                                    the answer over all four
Android 8.0's focus search goes round for ever in a chain of closed views. The rounds:
 A) the usual home (one card that is no button): UP from the favourites. 4.3.x pointed it at the first button of the row, which is closed.
 B) the cards change from 1 to 3 while another screen is in front, then a step aside in the top row, DOWN, and UP once the row has closed.
 C) F1's own way: the cards change while the home is open, the home is opened again, 40 keys in F1's order.
 D) as B or C, and DOWN and UP close together, inside the 160 to 360 ms in which the row closes (FreezeKeys.java).
Two things are never mixed up: a freeze is a key not finished in 8 s AND the home's main thread standing in the focus search (its stack is kept); and a round in which
the focus did not go through the row, the cards and the top buttons is NOT COUNTED, whatever else it showed. Never on a person's TV (it stops unless
ro.kernel.qemu is 1 and the API is 26)."""
import glob
import json
import os
import re
import subprocess
import sys
import time

OUT, APKS, BUILD = os.environ.get("OUT", "freeze-out"), os.environ.get("APKS", "apks"), os.environ.get("BUILD", "?")
EXPECT, ROUNDS = os.environ.get("EXPECT", "none"), int(os.environ.get("ROUNDS", "16"))
MINUTES, WAIT = float(os.environ.get("MINUTES", "60")), float(os.environ.get("WAIT", "1"))   # no new round after so many minutes; WAIT=0 only for the test on a stand-in TV
HOME, SAVER = "sa.urtv.home", "sa.urtv.screensaver"
HELD = 8
ARROWS = {"UP": "DPAD_UP", "DOWN": "DPAD_DOWN", "LEFT": "DPAD_LEFT", "RIGHT": "DPAD_RIGHT"}   # «KEYCODE_UP» is no key: Android sends an empty one for it and says nothing
F1 = ("UP", "UP", "LEFT", "DOWN", "UP", "RIGHT", "DOWN", "DOWN", "UP", "UP", "DOWN", "LEFT")   # wt-matrix, s2_cards.py
GAPS = (180, 220, 260, 300, 340)   # ms from DOWN to UP
VIEW = re.compile(r"^\s*(\S+)\{([0-9a-f]+) (\S{9}) (\S{8}) (\S+)")
LINES = []


class Broken(Exception):
    """the keys do not reach the TV as they should: nothing this run could say would be true"""


class Held(Exception):
    """a key was not finished in time"""


def nap(s):
    time.sleep(s * WAIT)


def out(cmd, timeout=60):
    try:
        r = subprocess.run(["adb", "shell", cmd], capture_output=True, timeout=timeout)
        return (r.stdout + r.stderr).decode("utf-8", "replace").replace("\r", "")
    except subprocess.TimeoutExpired:
        return "TIMEOUT"


def say(s):
    print(time.strftime("%H:%M:%S ") + s, flush=True)
    LINES.append(s)
    write("result.txt", "\n".join(LINES) + "\n")


def write(name, text):
    with open(f"{OUT}/{name}", "w", encoding="utf-8") as f:
        f.write(text)


def saver(extras):
    a = out(f"am broadcast -n {SAVER}/.SaverReceiver -a {SAVER}.SET {extras}", 90)
    if 'data="error' in a or "result=" not in a:
        raise Broken(f"the settings were not taken ({extras}): {a[-160:]}")


class Look:
    """the home's views now: which one has the focus (its own number: every tile has the same place inside its frame), where it is, which buttons are closed"""
    def __init__(self):
        self.text = out(f"dumpsys activity {HOME}/.MainActivity", 20)
        self.id = self.zone = "none"
        self.closed = set()
        for line in self.text.split("\n"):
            m = VIEW.match(line)
            if not m:
                continue
            kind = m.group(1).split(".")[-1].split("$")[-1]
            if kind == "Pill" and m.group(3)[0] == "V" and m.group(3)[1] != "F":
                self.closed.add(m.group(2))
            if m.group(4)[1] == "F":   # the deepest one with the focus
                self.id, self.zone = m.group(2), {"Pill": "top", "NowCard": "top", "View": "card", "AspectFrame": "row"}.get(kind, "other")


class Round:
    """the keys of one round and what they went through"""
    def __init__(self, tag):
        self.tag, self.way, self.zones, self.n = tag, [], set(), 0
        self.tries = self.quick = self.moves = 0   # UP from below while the button last used up there is closed; the same inside the 160-360 ms
        self.last = None   # the button of the top row that had the focus last
        self.see("start")

    def see(self, what):
        now = Look()
        if hasattr(self, "look") and now.id != self.look.id:
            self.moves += 1
        self.look = now
        self.zones.add(now.zone)
        if now.zone == "top":
            self.last = now.id
        self.way.append(f"{what} {now.zone} {now.id}")

    def key(self, k, wait=0.7):
        """one key as F1 sent it. The row closes 160 ms after the focus left it, in 200 ms"""
        self.n += 1
        if k == "UP" and self.look.zone in ("row", "card") and self.look.closed and (self.last is None or self.last in self.look.closed):
            self.tries += 1
        a = out(f"input keyevent KEYCODE_{ARROWS[k]}; echo rc=$?", HELD).strip()
        if a == "TIMEOUT":
            raise Held(k)
        if a != "rc=0":
            raise Broken(f"input said: {a[-200:]}")
        nap(wait)
        self.see(f"{self.n}:{k}")

    def burst(self, steps):
        """[(key, ms until the next one)] at exact moments"""
        self.n += len(steps)
        was = self.look.zone
        a = out(f"CLASSPATH=/data/local/tmp/freezekeys.jar app_process /system/bin FreezeKeys {HELD} " + " ".join(f"{ARROWS[k]}:{ms}" for k, ms in steps), HELD + 25)
        self.way.append(" | ".join(a.strip().split("\n")))
        if a == "TIMEOUT" or "HELD " in a:
            raise Held("burst " + " ".join(f"{k}+{ms}" for k, ms in steps))
        if not a.strip().endswith("done"):
            raise Broken(f"FreezeKeys said: {a.strip()[-200:]}")
        at = [int(x) for x in re.findall(r"^key \S+ at (\d+)", a, re.M)]
        nap(0.7)
        self.see(f"{self.n}:burst")
        if was == "top" and self.look.zone == "top" and 160 <= at[-1] - at[-2] <= 360:
            self.quick += 1

    def to_top(self):
        for _ in range(3):
            if self.look.zone == "top":
                return
            self.key("UP")

    def laps(self, n, quick):
        """up to the buttons, one to three steps aside (to a button that closes), down, and up again once the row has closed"""
        for i in range(n):
            self.to_top()
            side, steps = ("LEFT", "RIGHT")[i % 2], 1 + i // 2 % 3
            if quick:
                self.key(side)   # the row is open by now
                self.burst([(side, 200)] * (steps - 1) + [("DOWN", GAPS[i % len(GAPS)]), ("UP", 0)])
                continue
            for _ in range(steps):
                self.key(side)
            self.key("DOWN")
            if i % 3 == 1 and self.look.zone == "card":
                self.key("LEFT")   # the next card
            if i % 3 == 2:
                self.key("DOWN")   # down to the favourites, up through the cards
        self.to_top()

    def through(self, need):
        return need <= self.zones and self.tries + self.quick > 0


def in_search(text, pid):
    """the home's own main thread stands in the focus search (not another process, not an older one)"""
    for part in re.split(r"(?=^-----\s*pid \d+ at)", text, flags=re.M):
        if re.match(rf"-----\s*pid {pid} at", part):
            m = re.search(r'^"main" .*?(?=^\s*$|\Z)', part, re.M | re.S)
            if m and "findNextUserSpecifiedFocus" in m.group(0):
                return True
    return False


def proven(tag):
    """the stack while the home stands still, then the home is stopped; True when it stands in the focus search"""
    p = (out(f"pidof {HOME}").split() or ["0"])[0]
    out(f"run-as {HOME} kill -3 {p} || su 0 kill -3 {p}")
    end, t, asked = time.monotonic() + 40 * WAIT, "", False
    while True:
        nap(3)
        t = out("su 0 sh -c 'cat /data/anr/traces.txt /data/anr/anr_* /data/anr/trace_*' 2> /dev/null | tail -c 600000") + "\n==== dropbox\n" + out("dumpsys dropbox --print data_app_anr | tail -c 400000")
        if in_search(t, p) or time.monotonic() > end:
            break
        if not asked:   # no stack yet: one more key waits behind the held one, and Android writes the stack itself («not responding»)
            asked = True
            out("input keyevent KEYCODE_DPAD_DOWN > /dev/null 2>&1 &", 5)
    write(f"stack-{tag}.txt", t)
    out(f"am force-stop {HOME}")
    nap(3)
    return in_search(t, p)


def leave():
    out("am start -W -a android.settings.SETTINGS")
    nap(3)


def home(wait):
    out(f"am start -W -a android.intent.action.MAIN -c android.intent.category.HOME -n {HOME}/.MainActivity", 90)
    nap(wait)
    return re.search(rf"(mResumedActivity|mFocusedActivity).*{re.escape(HOME)}/", out("dumpsys activity activities")) is not None


def keys_arrive():
    """before anything is measured: the arrows move the focus on the home"""
    r = Round("first")
    for k in ("DOWN", "RIGHT", "UP", "LEFT") * 3:
        try:
            r.key(k)
        except Held:
            proven("first")   # the old build may freeze here already: the keys arrive
            return home(8)
        if r.moves >= 2:
            return True
    write("way-first.txt", "\n".join(r.way) + "\n")
    write("views-first.txt", r.look.text)
    raise Broken("12 arrow keys did not move the focus on the home")


def one(n, kind, res):
    tag = f"round-{n}-{kind}"
    out("logcat -c")
    if kind == "A":
        leave()
        saver("--es home_panel prayers")
        ready = home((8, 14)[n // 4 % 2])
    else:
        saver("--es home_panel stocks")
        ready = home(10)
        if kind == "B" or kind == "D" and n // 4 % 2:
            leave()
        saver("--es home_panel stocks,hourly,verse")
        ready = ready and home((6, 12, 20)[n // 4 % 3])
    if not ready:
        say(f"round {n} {kind}: NOT COUNTED, our home did not come to the front")
        return
    r, froze = Round(tag), False
    try:
        if kind == "C":
            for i in range(40):
                r.key(F1[i % len(F1)], 0.25)
        else:
            r.laps(9 if kind != "D" else 10, kind == "D")
    except Held as h:
        r.way.append(f"HELD {h}")
        write(f"views-before-{tag}.txt", r.look.text)
        froze = proven(tag)
        res["froze" if froze else "held"][kind] += 1
        say(f"round {n} {kind}: " + (f"FREEZE at key {r.n} ({h}), the home stands in Android's focus search" if froze else f"HELD at key {r.n} ({h}), but no stack of the focus search: not a proven freeze"))
    write(f"way-{tag}.txt", "\n".join(r.way) + "\n")
    log = out("logcat -d -v brief")
    res["cut"] += log.count("a circle was cut")
    res["crashes"] += len(re.findall(r"Process: sa\.urtv\.", log)) + (0 if froze else log.count(f"ANR in {HOME}"))
    write(f"log-{tag}.txt", "\n".join(x for x in log.split("\n") if re.search(r"UrTV|ANR|FATAL|E/AndroidRuntime", x)))
    need = {"row", "top"} if kind == "A" else {"row", "card", "top"}
    if froze or r.through(need):
        res["counted"][kind] += 1
        res["tries"] += r.tries
        res["quick"] += r.quick
        if not froze and r.way[-1][:4] != "HELD":
            say(f"round {n} {kind}: every key answered, the focus moved {r.moves} times; UP towards a closed button {r.tries} times, inside the closing {r.quick}")
    else:
        say(f"round {n} {kind}: NOT COUNTED, the focus was only in {', '.join(sorted(r.zones))} (moved {r.moves} times, UP towards a closed button {r.tries + r.quick} times)")


def cell_word(c):
    """what one TV says by itself; never «pass»"""
    froze, held, counted, ran = (sum(c[k].values()) for k in ("froze", "held", "counted", "ran"))
    if froze:
        return f"FROZE in {froze} of {counted} counted rounds"
    if held or c["crashes"]:
        return f"NO PROVEN FREEZE, but {held} keys held and {c['crashes']} crashes"
    if c["broken"] or min(c["counted"].values()) < 2 or counted * 3 < ran * 2 or not c["quick"]:
        return "NOT COUNTED: " + (c["broken"] or f"only {counted} of {ran} rounds went through everything")
    return f"DID NOT FREEZE in {counted} counted rounds"


def answer(cells):
    """(the word, why). PROVEN only when both old builds froze, the fixed one did not on both TVs, and that is not luck"""
    want = [("released", 1024), ("before", 1024), ("fixed", 1024), ("fixed", 2048)]
    by = {(c["build"], int(c["ram"])): c for c in cells}
    if any(sum(c["froze"].values()) + sum(c["held"].values()) + c["crashes"] for k, c in by.items() if k[0] == "fixed"):
        return "THE FIX FAILS", "the fixed build froze, held a key or crashed"
    gone = [f"{b} {r} MB" for b, r in want if (b, r) not in by]
    if gone:
        return "NOT PROVEN", "no report from " + ", ".join(gone)
    for k in want[:2]:
        if not sum(by[k]["froze"].values()):
            return "NOT PROVEN", f"{k[0]} must freeze and did not, so the fixed build's rounds say nothing"
    for k in want[2:]:
        if not cell_word(by[k]).startswith("DID NOT FREEZE"):
            return "NOT PROVEN", f"fixed, {k[1]} MB: {cell_word(by[k])}"
    luck = 1.0   # had the fix done nothing: the chance that the fixed build got through all its rounds, at the rate of the same round on the build before it
    b = by[want[1]]
    for kind in "ABCD":
        rate = b["froze"][kind] / max(1, b["counted"][kind])
        luck *= (1 - rate) ** sum(by[k]["counted"][kind] for k in want[2:])
    if luck > 0.05:
        return "NOT PROVEN", f"the build before the fix freezes too seldom here: the fixed one could have got through by luck ({luck:.0%})"
    return "PROVEN", f"both old builds froze, the fixed one never; by luck alone: {luck:.1%}"


def main():
    os.makedirs(OUT, exist_ok=True)
    zero = lambda: dict.fromkeys("ABCD", 0)
    res = {"build": BUILD, "ram": os.environ.get("RAM", "0"), "froze": zero(), "held": zero(), "counted": zero(), "ran": zero(), "tries": 0, "quick": 0, "cut": 0, "crashes": 0, "broken": ""}
    subprocess.run(["adb", "wait-for-device"])
    try:
        if out("getprop ro.kernel.qemu").strip() != "1" or out("getprop ro.build.version.sdk").strip() != "26":
            raise Broken("not an Android 8.0 emulator, nothing was touched")
        out("settings put global device_provisioned 1; settings put secure user_setup_complete 1; settings put system screen_off_timeout 86400000; settings put secure screensaver_enabled 0; svc power stayon true; logcat -G 4M")
        out("su 0 sh -c 'mkdir -p /data/anr; touch /data/anr/traces.txt; chmod 666 /data/anr/traces.txt'")
        for args in (["install", "-r", "-g", f"{APKS}/app-debug.apk"], ["install", "-r", "-g", f"{APKS}/launcher-debug.apk"], ["push", f"{APKS}/../freezekeys.jar", "/data/local/tmp/freezekeys.jar"]):
            r = subprocess.run(["adb", *args], capture_output=True, text=True)
            if r.returncode or args[0] == "install" and "Success" not in r.stdout + r.stderr:
                raise Broken(f"{args[0]} {os.path.basename(args[-1])}: {(r.stdout + r.stderr)[-200:]}")
        out(f"cmd package set-home-activity {HOME}/.MainActivity")
        saver("--es city 'الرياض' --es stocks 2222,1120")
        out(f"am broadcast -n {SAVER}/.SaverReceiver -a {SAVER}.SET --es start same", 90)   # 4.4 only: past «ابدأ بـ»; 4.3.8 does not know it
        if not home(15):
            raise Broken("our home does not come to the front")
        keys_arrive()
        end = time.monotonic() + MINUTES * 60
        for n in range(ROUNDS):
            if time.monotonic() > end:
                say(f"the time is up after {n} rounds")
                break
            res["ran"]["ABCD"[n % 4]] += 1
            one(n, "ABCD"[n % 4], res)
    except Broken as e:
        res["broken"] = str(e)
        say(f"THE RUN IS BROKEN: {e}")
    with open(f"{OUT}/end.png", "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    write("cell.json", json.dumps(res))
    word = cell_word(res)
    say(f"{BUILD}: {word} (expected: {'a freeze' if EXPECT == 'hang' else 'none'})")
    say("froze / counted / run: " + ", ".join(f"{k} {res['froze'][k]}/{res['counted'][k]}/{res['ran'][k]}" for k in "ABCD")
        + f"; UP towards a closed button {res['tries']} times, inside the closing {res['quick']}; circles the guard cut {res['cut']}; crashes {res['crashes']}")
    return 0 if word.startswith("FROZE" if EXPECT == "hang" else "DID NOT FREEZE") else 1


if __name__ == "__main__":
    if sys.argv[1:2] == ["answer"]:
        found = [json.load(open(p, encoding="utf-8")) for p in sorted(glob.glob(f"{sys.argv[2]}/*/cell.json"))]
        for c in found:
            print(f"{c['build']}, {c['ram']} MB: {cell_word(c)}")
        word, why = answer(found)
        print(f"ANSWER: {word}. {why}")
        sys.exit(0 if word == "PROVEN" else 1)
    sys.exit(main())
