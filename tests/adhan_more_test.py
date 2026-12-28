#!/usr/bin/env python3
"""The adhan is never lost to a bad file: a recording of the person's own that cannot play gives way to the chosen muezzin, a damaged kept copy is asked for
again or gives way to another saved voice; a muezzin chosen for one prayer alone is kept on the TV as the general one is; a file of «صوتياتي» for one prayer.
The rules run on a plain JVM (tests/AdhanMoreRun.java); the wiring is read from the sources.   python3 tests/adhan_more_test.py"""
import shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
T = ROOT / "android/launcher/src/main/java/sa/urtv/home/tilawah"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(n): return (T / n).read_text(encoding="utf-8")
def body(src, head): return src.split(head)[1].split("\n    }\n")[0] if head in src else ""

ms, ad, prefs, own, store = (read(n) for n in ("MusicService.java", "Adhan.java", "Prefs.java", "OwnAdhan.java", "AudioStore.java"))
err = body(ms, "private void onPlaybackError(int what, int extra) {")
check("a failed adhan asks the rule before anything is said as missed", "AdhanKeep.afterFail(" in body(ms, "private boolean adhanAgain() {") and "adhanAgain()" in err and err.index("adhanAgain()") < err.index("setAdhanMissed"))
check("R-1318: a file that opens well and fails at its first sound is counted to the end: no silence that begins again and again", "if (source != Prefs.SOURCE_ADHAN) retries = 0;" in ms and ms.split("setOnPreparedListener")[1].split("setOnInfoListener")[0].count("retries = 0") == 1)
check("a dua is never given a muezzin's voice", "duaNow == null && adhanAgain()" in err)
check("the voices kept are the general, the Fajr one and each prayer's own", "AdhanKeep.withEach(" in body(prefs, "int[] keptVoices(int count) {"))
check("keeping, tidying and the row's words read the same list", "int[] wanted = prefs.keptVoices(VOICES);" in ad and "AdhanKeep.allSaved(prefs.keptVoices(VOICES)" in ad)
check("a prayer's choice changed: its muezzin is fetched now, not at the prayer", "Adhan.prefetchChosen(" in read("PrayerSoundActivity.java"))
check("a file of «صوتياتي» is an own voice, looked at by its number", "voice >= Prefs.FILE" in own and "static final int FILE = 1000;" in read("PrayerSound.java"))
check("a deleted file leaves no prayer pointing at it", "prefs.fileGone(id);" in body(store, "static synchronized void remove(Context c, int id) {"))

if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        stub = Path(tmp, "Prefs.java")
        stub.write_text("package sa.urtv.home.tilawah;\nfinal class Prefs { static final int OWN = 0; static final int OWN_FAJR = 100; static final int FILE = 1000; }\n")
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(T / "PrayerSound.java"), str(T / "AdhanVoices.java"), str(T / "AdhanKeep.java"), str(stub), str(ROOT / "tests/AdhanMoreRun.java")], capture_output=True, text=True)
        check("the rules compile on a plain JVM", r.returncode == 0, r.stderr[-600:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.tilawah.AdhanMoreRun"], capture_output=True, text=True, timeout=60).stdout
            for line in out.splitlines():
                name, res = line.rsplit("\t", 1)
                check(name, res == "ok")
            check("every case ran", len(out.splitlines()) == 14, len(out.splitlines()))
else:
    print("SKIP the run: no javac")
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
