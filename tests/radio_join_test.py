#!/usr/bin/env python3
"""R-1651: a station's connection that breaks is made again under the player while it still has sound, and the sound goes on from the very place.
RadioJoin (the app's own class) reads tests/tools/slow_server.py on this computer: cuts, a stop, a while without a network, a redirect. The frames of
that sound carry numbers, so a missing or a doubled one is seen. «plain» is how it was: the reading ends at the first cut.
    python3 tests/radio_join_test.py"""
import json
import os
import re
import shutil
import struct
import subprocess
import sys
import tempfile
import time
import urllib.request
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
T = ROOT / "android/launcher/src/main/java/sa/urtv/home/tilawah"
X = ROOT / "android/launcher/src/exo/java/sa/urtv/home/tilawah"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return p.read_text(encoding="utf-8") if p.exists() else ""


http, exo, svc = text(X / "SteadyHttp.java"), text(X / "ExoPlayback.java"), text(T / "MusicService.java")
check("a station that is not HLS goes through RadioJoin, with its own address asked again for each new connection (its redirect carries a token)",
      "new RadioJoin(" in http and "StreamUrl.resolve(station, 10_000)" in http and "live && station != null && !StallWatch.isHls(url) ? station : null" in exo
      and "player.setStation(radioAddress)" in svc)
check("the names between the sound's bytes are not asked for, and a station that sends them anyway is not joined", "h.remove(ICY)" in http and 'equalsIgnoreCase("icy-metaint")) return false' in http)
check("R-1652: a surah's answer that ends before its length is a break, not its end (the next surah began)", "k == C.RESULT_END_OF_INPUT && left > 0) throw new EOFException(" in http)

if not (shutil.which("javac") and shutil.which("java")):
    print("SKIP the real reading: no Java here")
    sys.exit(1 if failed else 0)
if not (T / "RadioJoin.java").exists():
    check("RadioJoin is there", False, "no RadioJoin.java")
    sys.exit(1)


def frames(data):
    return [struct.unpack(">I", m[1])[0] for m in re.finditer(rb"URTV(.{4})", data, re.S)]


def one(tmp, name, how, ms, path, *when):
    """its own server; `when`: (second, /set query)"""
    p = subprocess.Popen([sys.executable, str(ROOT / "tests/tools/slow_server.py"), "0"], stdout=subprocess.PIPE, text=True, env={**os.environ, "SOUND": ""})
    try:
        base = "http://127.0.0.1:" + p.stdout.readline().split()[1]
        r = subprocess.Popen(["java", "-cp", str(tmp), "sa.urtv.home.tilawah.RadioJoinRun", base + path, str(ms), str(tmp / name), how], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True)
        began = time.monotonic()
        while time.monotonic() - began < 20 and b"radio" not in urllib.request.urlopen(base + "/state").read():
            time.sleep(0.05)
        began = time.monotonic()
        for at, what in when:
            time.sleep(max(0, began + at - time.monotonic()))
            urllib.request.urlopen(base + "/set?" + what).read()
        out = r.communicate(timeout=60)[0].strip()
        asked = json.loads(urllib.request.urlopen(base + "/state").read())
    finally:
        p.kill()
        p.wait()
    data = (tmp / name).read_bytes()
    return out, frames(data), data, asked


with tempfile.TemporaryDirectory() as d:
    tmp = Path(d)
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", d, str(T / "RadioJoin.java"), str(T / "StreamUrl.java"), str(ROOT / "tests/RadioJoinRun.java")], capture_output=True, text=True)
    check("RadioJoin compiles on a plain JVM", c.returncode == 0, c.stderr[-500:])
    if c.returncode:
        sys.exit(1)
    jobs = dict(
        plain=("plain", 9000, "/radio-128", (2, "cut=1")),
        cuts=("join", 14000, "/radio-128", (2, "cut=1"), (5, "cut=1"), (8, "cut=1")),
        redirect=("join", 9000, "/go/radio-64", (3, "cut=1")),
        stop=("join", 14000, "/radio-128", (2, "stop=6")),
        down=("join", 14000, "/radio-128", (2, "down=4")),
        long=("join", 26000, "/radio-128", (2, "down=14")),
        slow=("join", 14000, "/radio-128", (0, "kbps=160"), (4, "cut=1")),
        left=("left", 14000, "/radio-128", (1, "down=30")),
    )
    with ThreadPoolExecutor(8) as pool:
        got = {k: pool.submit(one, tmp, k, *v) for k, v in jobs.items()}
        got = {k: v.result() for k, v in got.items()}
    whole = lambda f: all(b - a == 1 for a, b in zip(f, f[1:]))
    out, f, _, _ = got["plain"]
    check("as it was: the reading ends at the first cut", not out.startswith("time"), out)
    for k, joins, what in (("cuts", 3, "three cuts"), ("redirect", 1, "a cut behind an http redirect"), ("stop", 1, "a line that stands still for 6 s (longer than the wait for an answer)"), ("down", 1, "4 s without a network"), ("slow", 1, "a cut on a line only just fast enough")):
        out, f, data, asked = got[k]
        check(f"{what}: joined again by itself, every frame once and in order", out.startswith("time") and whole(f) and len(f) > 300 and f"joins={joins}" in out, (out, len(f), [(a, b) for a, b in zip(f, f[1:]) if b - a != 1][:5]))
    out, f, _, asked = got["long"]
    jumps = [(a, b) for a, b in zip(f, f[1:]) if b - a != 1]
    check("14 s without a network (more than the server sends again): on from what it has, one step ahead, never back", out.startswith("time") and len(jumps) == 1 and jumps[0][1] > jumps[0][0], (out, jumps))
    check("and it did not hammer the server meanwhile", len(asked) < 24, len(asked))
    out, *_ = got["left"]
    check("the player left while it waited: the reading ends", out.startswith("InterruptedIOException"), out)
    if shutil.which("ffmpeg"):
        r = subprocess.run(["ffmpeg", "-v", "error", "-f", "mp3", "-i", str(tmp / "cuts"), "-f", "null", "-"], capture_output=True, text=True)
        bad = [x for x in r.stderr.splitlines() if "Header missing" in x or "Invalid data" in x]
        check("the joined sound decodes without a broken frame (ffmpeg); its cut last frame aside", len(bad) <= 1, r.stderr[-300:])
join = (ROOT / "android/launcher/src/main/java/sa/urtv/home/tilawah/RadioJoin.java").read_text(encoding="utf-8")
again = join[join.index("private void again() throws IOException {"):]
check("R-1676: a station that opens and closes at once ends after the same number of tries", again.index("if (tries >= TRIES) throw new IOException(") < again.index("tries++;"))
sys.exit(1 if failed else 0)
