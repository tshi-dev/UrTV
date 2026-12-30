"""33 slow and shaky internet: the recitation and the radio through the real player, from a sound server on this machine that plays the line's troubles.
It measures what a person hears: the time to the first sound, how many silences and how long, and that it comes back by itself. No key is pressed.
Needs, in fake-tvs.yml: `python3 tester/auto/ci/matrix/slow_net.py` before the build, and a cell with only: '31' (about 45 minutes; not in the usual round:
add "31" to run.py's STEPS as ("31", "s31_slownet") and to its list of steps that run only when named)."""
import os
import re
import subprocess
import sys
import time
import urllib.request
from tvlib import *

ROOT = os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "../../../.."))
DOOR = "http://127.0.0.1:8124"
RECV = ".tilawah.MusicReceiver"
RADIO = {"radio128": 13, "radio64": 14, "hls128": 15, "redirect": 16}   # slow_net.py adds them after the app's thirteen (checked below)
# what, source, the line at the press, (second, trouble)…, how long, at most so many silences, none longer than; the numbers are the model's (tests/slow_net_test.py) with room
LOOKS = 5   # 90 s is SteadyBuffer's own longest filling of a station: what the looking itself takes (a broadcast every 0.7 s) comes on top of it
THIN = "kbps=96"   # a line that carries less than its sound can never be without silences: one that has begun when the minutes are over is waited out, up to its limit, and must end in sound
CASES = [
    ("a good line, station", "radio128", "kbps=1000", (), 120, 0, 0, 15),
    ("a good line, surah", "surah", "kbps=1000", (), 120, 0, 0, 12),
    ("line 96, station 128", "radio128", "kbps=96", (), 600, 4, 90 + LOOKS, 60),
    ("line 96, surah 128", "surah", "kbps=96", (), 600, 2, 180 + LOOKS, 70),
    ("cut each minute, station", "radio128", "kbps=256", tuple((60 * i, "cut=1") for i in range(1, 5)), 280, 0, 0, 20),
    ("no network for 45 s, surah", "surah", "kbps=512", ((60, "down=45"),), 200, 0, 0, 15),
    ("stop of 20 s, station", "radio128", "kbps=256", ((60, "stop=20"),), 180, 1, 40, 20),
    ("stop of 20 s, HLS", "hls128", "kbps=1000", ((60, "stop=20"),), 180, 2, 45, 30),
    ("stop of 60 s, station: comes back", "radio128", "kbps=256", ((60, "stop=60"),), 240, 2, 90, 20),
    ("first byte after 8 s", "radio128", "kbps=256&first=8", (), 90, 0, 0, 50),
    ("an http redirect", "redirect", "kbps=256", ((40, "cut=1"),), 90, 0, 0, 20),
    ("an answer that ends early, surah", "surah", "kbps=1000&early=600000", (), 150, 0, 0, 15),
]

ALL = CASES
CASES = [c for c in CASES if "HLS" in c[0]] * 7 + [c for c in CASES if "first byte" in c[0]] * 3   # this run only
if out("getprop ro.build.version.sdk").strip() == "31":
    CASES = ALL
TRAIL = []   # what each look saw: kept beside the player's own lines, so that a red case can be explained


def ask(q):
    return urllib.request.urlopen(DOOR + "/" + q, timeout=10).read()


def status():
    d = broadcast(HOME, RECV, "GET_PLAYER")
    return dict(x.split("=", 1) for x in d.split("|") if "=" in x)


def play(source, n):
    if source == "surah":
        out(f"am broadcast -n {HOME}/{RECV} -a {HOME}.PLAY_SURAH --es reciter slownet --ei surah {n}")   # another surah each time: a remembered place would begin in the middle
    else:
        out(f"am broadcast -n {HOME}/{RECV} -a {HOME}.PLAY_RADIO --ei station {RADIO[source]}")


def heard(source, n, troubles, secs, wait=0):
    """(seconds to the first sound or None, [silences], what the player said last, the surahs seen): the player's own position is what is heard"""
    began = time.monotonic()
    play(source, n)
    first, quiet, silences, last, s, surahs, left = None, None, [], -1, {}, set(), list(troubles)
    while (now := time.monotonic() - began) < secs or quiet is not None and now - quiet <= wait:
        while left and first is not None and now >= first + left[0][0]:
            ask("set?" + left.pop(0)[1])
        s = status() or s
        pos = int(s.get("pos", 0) or 0)
        TRAIL.append(f"{time.strftime('%H:%M:%S')} {now:6.1f} pos {pos} in {s.get('buffered_ms')} buffering {s.get('buffering')} playing {s.get('playing')} restarts {s.get('stall_restarts')} {s.get('error', '')} {s.get('last_error', '')}")
        surahs.add(s.get("surah", ""))
        if pos != last and pos > 0 and s.get("buffering") == "0":
            if first is None:
                first = now
            if quiet is not None:
                silences.append(now - quiet)
            quiet = None
        elif first is not None and quiet is None:
            quiet = now
        last = pos
        time.sleep(0.7)
    if quiet is not None:
        silences.append(time.monotonic() - began - quiet)
    return first, [x for x in silences if x >= 2.5], s, surahs, quiet is None or time.monotonic() - began - quiet < 3   # two looks at the same second are no silence


def run():
    p = subprocess.Popen([sys.executable, os.path.join(ROOT, "tests/tools/slow_server.py"), "8124"], stdout=subprocess.DEVNULL)
    try:
        time.sleep(1.5)
        open_home(20)
        n = len(re.findall(r'"url"', open(os.path.join(ROOT, "android/launcher/src/main/assets/quran/stations.json"), encoding="utf-8").read()))
        if n not in (13, 17):   # 17 where slow_net.py ran in this checkout too
            result("33 the list", "BROKEN", f"{n} stations: RADIO's numbers above no longer fit")
            return
        for i, (what, source, at, troubles, secs, most, longest, begin) in enumerate(CASES):
            out("logcat -c")
            TRAIL.clear()
            out(f"am force-stop {HOME}")   # the app remembers a weak line while it lives: every case starts without that
            open_home(8)
            ask("set?reset=1")
            ask("set?" + at)
            first, silences, s, surahs, back = heard(source, i + 1, troubles, secs, longest if at == THIN else 0)
            text = (f"first sound {'never' if first is None else f'{first:.1f} s'}, {len(silences)} silences {[round(x) for x in silences]}, {'plays' if back else 'silent'} at the end; "
                    f"player {s.get('player')}, in store {s.get('buffered_ms')} ms, restarts {s.get('stall_restarts')}, error «{s.get('error', '')}», last {s.get('last_error', '')}")
            good = first is not None and first <= begin and len(silences) <= most and max(silences, default=0) <= longest and back
            if source == "surah":
                good = good and len(surahs - {""}) == 1   # never the next surah because of the line
            result("33 " + what, "PASS" if good else "FAIL", text)
            log = [l for l in out("logcat -d -v time", 60).splitlines() if re.search(r"Listening|Exo|Hls|Steady|Radio|AudioTrack|AudioFlinger", l)]
            open(os.path.join(os.environ.get("OUT", "matrix-out"), f"sound-{i:02d}-{'ok' if good else 'FAIL'}.txt"), "w", encoding="utf-8").write(what + "\n" + "\n".join(TRAIL) + "\n\n" + "\n".join(log[-600:]))
            out(f"am broadcast -n {HOME}/{RECV} -a {HOME}.STOP")
    finally:
        p.kill()
