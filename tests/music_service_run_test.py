#!/usr/bin/env python3
"""The recitation service run for real, without Android: its own methods are cut out of MusicService.java as they stand and run over a pretend player and clock (tests/MusicServiceRun.txt).
R-1620 a preview of a muezzin never touches the adhan of a prayer; R-1621 an item leaves «لوقت لاحق» when it is heard; R-1622 the list survives a lost network; R-1623 a recording played on its
own does not start the list; R-1777 a surah picked during an adhan is not ended by a sleep timer that ran out in it.   python3 tests/music_service_run_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
T = H / "tilawah"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


src = (T / "MusicService.java").read_text(encoding="utf-8")


def method(name):
    m = re.search(r"\n    (?:private |final )*(?!static)[\w<>\[\].]+ " + name + r"\([^)]*\) \{", src)
    end = src.index("\n", m.start() + 1)
    return src[m.start():end] if src[m.end():end].rstrip().endswith("}") else src[m.start():src.index("\n    }\n", m.start()) + 6]


check("R-1701: a new player starts with no dry spell of the last one", "rebufferStart = 0;" in src.split("private void startUrl(String url) {")[1].split("wish.newPlayer()")[0])
NAMES = ["playItem", "nextLater", "playOwn", "playSurahById", "playSurah", "playSurahAgain", "playAdhan", "prepareAdhanPause", "leaveAdhan", "finishAdhan", "onNetworkBack", "playbackStarted", "next", "setSleep", "fadeOut", "startAtLevel", "levelFirst", "resume", "hushOurs"]
NAMES += [n for n in ("again", "awake") if re.search(r"\n    private \w+ " + n + r"\(", src)]
check("the person's own press on the list starts with nothing held against an item", re.search(r"case ACTION_PLAY_ITEM: laterTried\.clear\(\); playItem\(", src))
cmd = src.split("@Override public int onStartCommand(")[1].split("\n    }\n")[0]
check("R-1786: every sound the person picks says so before it is played, by a command or by the session's keys; nothing that follows by itself does",
      "case ACTION_PLAY_SURAH: case ACTION_PLAY_ITEM: case ACTION_PLAY_RADIO: case ACTION_NEXT: case ACTION_PREV: awake(); break;" in cmd and cmd.index("awake();") < cmd.index("playSurahById(")
      and "onSkipToNext() { awake(); next(); }" in src and "onSkipToPrevious() { awake(); prev(); }" in src and src.count("awake();") == 3)
check("a stop forgets what was on its way from the list", "laterItem = null;" in src.split("void stopPlayback() {")[1].split("\n    }\n")[0])
if not shutil.which("javac"):
    print("SKIP the run: no javac")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    run, guests = Path(tmp, "MusicServiceRun.java"), Path(tmp, "GuestsNow.java")
    run.write_text((ROOT / "tests/MusicServiceRun.txt").read_text(encoding="utf-8").replace("    // SLEEP\n", src[src.index("    private final Runnable sleepStart ="):src.index("    private void startTick()")]).replace("m.PICK;", "m.awake();" if "void awake()" in src else "").replace("    // CUT\n", "\n".join(method(n) for n in NAMES) + "\n"), encoding="utf-8")
    guests.write_text("package sa.urtv.home;\npublic final class GuestsNow { public static boolean on; public static boolean on(Object c) { return on; } }\n")
    real = [T / (n + ".java") for n in ("LaterList", "PlayIntent", "SurahRecover", "SurahSet", "FocusRule", "AdhanVoices", "IftarCannon")]
    # NetReconnect asks Prefs for its three numbers: the pretend one is inside the run, so it gets a small one of its own
    prefs = Path(tmp, "Prefs.java")
    prefs.write_text("package sa.urtv.home.tilawah;\nfinal class Prefs { static final int SOURCE_NONE = 0, SOURCE_SURAH = 1, SOURCE_RADIO = 2, SOURCE_ADHAN = 3; }\n")
    check("the service's numbers are the run's", all(re.search(r"\b%s = %d\b" % x, (T / "Prefs.java").read_text(encoding="utf-8")) for x in (("SOURCE_NONE", 0), ("SOURCE_SURAH", 1), ("SOURCE_RADIO", 2), ("SOURCE_ADHAN", 3))))
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp] + [str(x) for x in (run, guests, prefs, T / "NetReconnect.java", *real)], capture_output=True, text=True)
    check("the service's methods compile on their own", r.returncode == 0, r.stderr[-1500:])
    if r.returncode == 0:
        p = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.tilawah.MusicServiceRun"], capture_output=True, encoding="utf-8", timeout=60)
        rows = [x.split("\t") for x in p.stdout.splitlines()]
        for name, res, seen in rows:
            check(name, res == "ok", seen)
        check("every case ran", len(rows) == 46, (len(rows), p.stderr[-800:]))
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
