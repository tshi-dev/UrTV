#!/usr/bin/env python3
"""R-1782: an adhan set to «مثل صوت التلفزيون» that began over a dua or a preview the person had muted stayed muted, and over one not muted it was as loud as that dua. The mute belonged to that
sound. The service's own methods run over a pretend TV, the events in their order (tests/AdhanOverRun.txt): the adhan, the iqama, the adhan's dua.   python3 tests/adhan_over_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
T = ROOT / "android/launcher/src/main/java/sa/urtv/home/tilawah"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


src = (T / "MusicService.java").read_text(encoding="utf-8")


def method(name):
    m = re.search(r"\n    private void " + name + r"\([^)]*\) \{", src)
    end = src.index("\n", m.start() + 1)
    return src[m.start():end] if src[m.end():end].rstrip().endswith("}") else src[m.start():src.index("\n    }\n", m.start()) + 6]


play = src.split("    private void playAdhan(int wanted")[1].split("\n    }\n")[0]
over = "if (wasAdhan) overOurs();"
check("a new sound of ours closes the one it takes the place of first, after the mute was read for the log and before its own level",
      play.count(over) == 1 and play.index("mutedBefore = tvMuted();") < play.index('" tv_muted_before="') < play.index(over) < play.rindex("forgetHand();") < play.rindex("adhanVolumeUp();"))
ends = [src.split(a)[1].split("\n    }\n")[0] for a in ("private void leaveAdhan() {", "private void finishAdhan() {", "void stopPlayback() {", "public void onDestroy() {")]
check("R-1737: at every end the sound of ours is silent before the TV's own level comes back", all(0 <= e.find("hushOurs();") < e.find("adhanVolumeBack();") for e in ends) and src.count("hushOurs();") == 4)
check("the iqama and a dua come by the same way", "playAdhan(prefs.voice(), name, 0, -1);" in method("playDua") and "MusicService.dua(app, path, S.n(" in (T / "IqamaReceiver.java").read_text(encoding="utf-8"))
if not shutil.which("javac"):
    print("SKIP the run: no javac")
    sys.exit(1 if failed else 0)
fields = "\n".join(re.findall(r"\n(    private (?:int handLevel|boolean handMuted|static volatile boolean ourZero)[^\n]*)", src))
cut = fields + "".join(method(n) for n in ("levelFirst", "forgetHand", "tvLevel", "tvMute", "tvUnmute", "overOurs", "adhanVolumeUp", "adhanVolumeBack") if "void " + n + "(" in src)
with tempfile.TemporaryDirectory() as tmp:
    run = Path(tmp, "AdhanOverRun.java")
    run.write_text((ROOT / "tests/AdhanOverRun.txt").read_text(encoding="utf-8").replace("    // CUT\n", cut + "\n").replace("OVER;", over if over in src else ""), encoding="utf-8")
    keep, asleep = Path(tmp, "MuteKeep.java"), Path(tmp, "AsleepNow.java")
    keep.write_text("package sa.urtv.home;\npublic final class MuteKeep { public static void ours(Object c, String why) { } public static void ourMute() { } public static long mutedSince() { return 1; } public static void muteStays(long since) { } public static void levelBack(int to) { } }\n")
    asleep.write_text("package sa.urtv.home;\npublic final class AsleepNow { public static int softStep(int want, int saved, int max) { return want; } }\n")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(run), str(keep), str(asleep), str(T / "AdhanVolume.java"), str(T / "AdhanLevel.java")], capture_output=True, text=True)
    check("the service's methods compile on their own", r.returncode == 0, r.stderr[-1500:])
    if r.returncode == 0:
        p = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.tilawah.AdhanOverRun"], capture_output=True, encoding="utf-8", timeout=60)
        rows = [x.split("\t") for x in p.stdout.splitlines()]
        for name, res, seen in rows:
            check(name, res == "ok", seen)
        check("every case ran", len(rows) == 70, (len(rows), p.stderr[-800:]))
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
