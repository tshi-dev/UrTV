#!/usr/bin/env python3
"""R-1776: an adhan the person turned down, up or muted, and that was then cut for a moment (a pause, another app's sound, an error), went on at its own level again. The service's own methods run
over a pretend TV (tests/AdhanHandRun.txt). First of all: no adhan is missed for it, the next one is always heard at its level.   python3 tests/adhan_hand_test.py"""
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
    m = re.search(r"\n    private (?:static )?void " + name + r"\([^)]*\) \{", src)
    end = src.index("\n", m.start() + 1)
    return src[m.start():end] if src[m.end():end].rstrip().endswith("}") else src[m.start():src.index("\n    }\n", m.start()) + 6]


play = src.split("    private void playAdhan(int wanted")[1].split("\n    }\n")[0]
check("every new adhan, and a preview at another level, forgets the hand before its volume is set", play.count("forgetHand();") == 2 == play.count("adhanVolumeUp();")
      and all("forgetHand();" in part[-160:] for part in play.split("adhanVolumeUp();")[:2]))
home = (T.parent / "HomeApp.java").read_text(encoding="utf-8")
check("R-1833: an adhan that ended with the process: the home gives the TV its volume back as it starts, before MuteKeep looks at it", 0 < home.find("MusicService.recover(this);") < home.find("if (CrashLoopStore.bare(this))") < home.find("MuteKeep.start(app);") and home.count("MusicService.recover(") == 1
      and "source != Prefs.SOURCE_NONE) return;" in src.split("public static void recover(")[1][:260])
check("R-1833: an update in the middle of an adhan at 0% does not take our mute for theirs", "isStreamMute(AudioManager.STREAM_MUSIC) && !sa.urtv.home.tilawah.MusicService.carryOurZero();" in (T.parent / "UpdateCarry.java").read_text(encoding="utf-8"))
before = src.split("public static boolean carryMutedBefore(")[1].split("\n    }\n")[0]
check("R-1834: the sleep's record asks as the adhan's own end does: a TV they turned up in the adhan is not muted at the next wake", "AdhanVolume.muteAgain(true, AdhanVolume.restore(p.savedTvVolume(), p.adhanLevel()," in before)
page, fajr = (T / "PrayerSoundActivity.java").read_text(encoding="utf-8"), (T / "AdhanActivity.java").read_text(encoding="utf-8")
check("R-1859: a voice tried on a prayer's own page is heard at that prayer's own volume, as its adhan will be", len(re.findall(r"-> hear\(", page)) == 5 == len(re.findall(r"-> hear\([^,()]+, prayer\)", page)) and "Adhan.name(this, voice), 6, prayer);" in page
      and fajr.count("12, fajr ? PrayerTimes.FAJR : -1);") == 2 == fajr.count("MusicService.adhan(this, "))
if not shutil.which("javac"):
    print("SKIP the run: no javac")
    sys.exit(1 if failed else 0)
fields = "\n".join(re.findall(r"\n(    private (?:int handLevel|boolean handMuted|static volatile boolean ourZero)[^\n]*)", src))
cut = fields + "".join(method(n) for n in ("levelFirst", "forgetHand", "tvLevel", "tvMute", "tvUnmute", "adhanVolumeUp", "adhanVolumeBack", "recovered") if "void " + n + "(" in src)
with tempfile.TemporaryDirectory() as tmp:
    run = Path(tmp, "AdhanHandRun.java")
    run.write_text((ROOT / "tests/AdhanHandRun.txt").read_text(encoding="utf-8").replace("    // CUT\n", cut + "\n").replace("NEW;", "forgetHand();" if "void forgetHand(" in src else ""), encoding="utf-8")
    keep, asleep = Path(tmp, "MuteKeep.java"), Path(tmp, "AsleepNow.java")
    keep.write_text("package sa.urtv.home;\npublic final class MuteKeep { public static void ours(Object c, String why) { } public static int said; public static void ourMute() { said++; } public static long mutedSince() { return 1; } public static void muteStays(long since) { } public static void levelBack(int to) { } }\n")
    asleep.write_text("package sa.urtv.home;\npublic final class AsleepNow { public static int softStep(int want, int saved, int max) { return want; } }\n")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(run), str(keep), str(asleep), str(T / "AdhanVolume.java"), str(T / "AdhanLevel.java")], capture_output=True, text=True)
    check("the service's methods compile on their own", r.returncode == 0, r.stderr[-1500:])
    if r.returncode == 0:
        p = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.tilawah.AdhanHandRun"], capture_output=True, encoding="utf-8", timeout=60)
        rows = [x.split("\t") for x in p.stdout.splitlines()]
        for name, res, seen in rows:
            check(name, res == "ok", seen)
        check("every case ran", len(rows) == 53, (len(rows), p.stderr[-800:]))
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
