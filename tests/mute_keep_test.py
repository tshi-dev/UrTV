#!/usr/bin/env python3
"""«التلفزيون المكتوم يبقى مكتومًا» (step 27): the TV's audio service unmutes at SCREEN_ON; the home remembers the mute at SCREEN_OFF / shutdown and mutes again once
after the wake. The rule on a JVM (tests/MuteKeepRun.java), then the wiring in the source. Run: python3 tests/mute_keep_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


keep = (HOME / "MuteKeep.java").read_text(encoding="utf-8")
rule = (HOME / "MuteKeepRule.java").read_text(encoding="utf-8")
app = (HOME / "HomeApp.java").read_text(encoding="utf-8")
man = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
check("the rule has no Android in it", "import android" not in rule)
check("the mute is remembered at SCREEN_OFF and at SHUTDOWN (and the 'done' flag reset), and checked after SCREEN_ON and at the boot", "ACTION_SCREEN_OFF" in keep and "ACTION_SHUTDOWN" in keep and "ACTION_SCREEN_ON" in keep
      and 'woke(app, "screen_on")' in keep and 'woke(app, "boot")' in keep and 'putBoolean("done", false)' in keep)
check("a restore mutes with the media stream's mute (ADJUST_MUTE), once (done), and logs under UrTVMute with fixed words", "ADJUST_MUTE" in keep and 'putBoolean("done", true)' in keep and 'TAG = "UrTVMute"' in keep and "muted_again" in keep)
check("the adhan is asked (MusicService.carryAdhanActive) and the volume compared before any mute", "carryAdhanActive()" in keep and "volume(app)" in keep)
check("a newer wake cancels the checks of an older one", "if (mine != wake) return;" in keep)
woke = keep.split("private static void woke(")[1].split("\n    }\n")[0]
check("the audio service is never asked on the UI thread after a wake: it answers late there (a TCL G08: 780 ms, the home and the remote held); the main thread only keeps the time",
      "MAIN.postDelayed(() -> off(() -> check(app, why, mine, at, window)), delay);" in woke and woke.count("check(") == 1
      and woke.count("muted(") == 1 and woke.index("off(() -> {") < woke.index("synchronized (STATE)") < woke.index("muted(app)") < woke.index("});") and "volume(" not in woke
      and "ThreadPoolExecutor(1, 1, " in keep and "if (mine != wake) return;" in woke and 'ONE.execute(() -> {' in keep.split("private static void off(Runnable r) {")[1].split("\n    }\n")[0])
rem = keep.split("static void remember(")[1].split("\n    }\n")[0]
check("R-1780: the main thread takes the word's time and number, and whether an adhan had unmuted the TV; the lock, the TV's audio and the disk are the mute-keep thread's, and the word is let go after them",
      max(rem.index("now = SystemClock"), rem.index("++wake;"), rem.index("carryMutedBefore(c)")) < rem.index("off(() -> {") < rem.index("synchronized (STATE)") < rem.index("muted(c)")
      and keep.index("goAsync();") < keep.index('"shutdown" : "screen_off");') < keep.index("off(word::finish);")
      and "offAt = 0;" not in woke.split("synchronized (STATE)")[0] and "wokeAt = at;" not in woke.split("synchronized (STATE)")[0])
check("a check and a remember never cross (one lock, not the wake's own: the UI thread takes that one)",
      "synchronized (STATE) {" in keep.split("static void remember(")[1].split("\n    }\n")[0]
      and "synchronized (STATE) {" in keep.split("private static void check(")[1].split("\n    }\n")[0] and "volatile int wake" in keep)
check("#79: the level behind the mute is remembered, never the 0 a muted stream reads as (here and across our own update)",
      'realLevel(c, mutedNow))' in keep and "MuteKeep.realLevel(c, muted)" in (HOME / "UpdateCarry.java").read_text(encoding="utf-8")
      and "if (muted) return level;" in keep.split("static int realLevel(")[1].split("\n    }\n")[0] and "if (v > 0) level = v;" in keep and "VOLUME_CHANGED_ACTION" in keep)
carry = (HOME / "A11yList.java").read_text(encoding="utf-8")
check("#79: both rules ask «muted now?» before they compare the level", "if (mutedNow) return STILL_MUTED;" in rule.split('return "volume_changed";')[0]
      and 'if (nowMuted) return "already";' in carry.split('return "owner_volume";')[0])
check("started with the process (Application), declared in the manifest", "MuteKeep.start(app);" in app and 'android:name=".HomeApp"' in man)
check("no key is read for this (the accessibility service stays blind to everything but the Settings key)", "onKeyEvent" not in keep and "KeyEvent" not in keep)
check("the boot wake logs its uptime, the window and every check and the system's mute changes with their uptime (step 39: when did the guard start, when did the TV unmute)",
      'stage=wake why=" + why + " uptime_ms="' in keep and '" uptime_ms=" + now' in keep and '"mute changed: muted=" + m + " uptime_ms="' in keep)
check("the boot's window is MuteKeepRule.windowFor (from the boot), with its own checks", "MuteKeepRule.windowFor(boot, at)" in keep and "MuteKeepRule.BOOT_CHECKS_MS" in keep)
check("R-1727: «asleep» is on the disk from the sleep to the wake",
      '.putBoolean("asleep", !"first_start".equals(why)).commit();' in keep and '.putBoolean("asleep", false).apply();' in woke and 'woke(app, "missed");' in keep)
check("every mute of ours says so before it (its word may come first)", all(re.search(r"ourMute\(\);\s+\w*\.?\w*(?:\(app\))?\.?adjustStreamVolume\(AudioManager\.STREAM_MUSIC, AudioManager\.ADJUST_(?:MUTE|TOGGLE_MUTE)", (HOME / f).read_text(encoding="utf-8"))
      for f in ("MuteKeep.java", "UpdateCarry.java", "phone/PhoneActions.java", "tilawah/MusicService.java", "tilawah/MaghribQuiet.java")))
service = (HOME / "tilawah/MusicService.java").read_text(encoding="utf-8")
check("R-1893: the level under an adhan is our own note: no question to the TV on the main thread as it sleeps or shuts down, and nothing there that can end the home",
      "public static int carryLevelAfter(Context c) { return new Prefs(c).savedTvVolume(); }" in service and "} catch (RuntimeException e) { return true; }" in service.split("public static boolean carryMutedBefore(")[1][:700])
back = service.split("private void adhanVolumeBack()")[1].split("\n    }\n")[0]
check("R-1899: the adhan's end asks since when the TV is muted before it touches the level, and says so right after its own mute",
      -1 < back.find("MuteKeep.mutedSince()") < back.find("tvLevel(to); sa.urtv.home.MuteKeep.levelBack(to);") < back.find("tvMute();") < back.find("MuteKeep.muteStays(since)") < back.find('"adhan_remute"'))
if not shutil.which("javac"):
    print("SKIP mute keep rule: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "MuteKeepRule.java"), str(ROOT / "tests/MuteKeepRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.MuteKeepRun"], capture_output=True, text=True).stdout
    # the real MuteKeep.java over a pretend TV: the words of Android in every order (tests/MuteKeepTv.txt holds one small stand-in class a file)
    for name, body in re.findall(r"^=== (\S+)\n(.*?)(?=^=== |\Z)", (ROOT / "tests/MuteKeepTv.txt").read_text(encoding="utf-8"), re.M | re.S):
        p = Path(tmp, "tv", name)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(body, encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp + "/out", str(HOME / "MuteKeep.java"), str(HOME / "MuteKeepRule.java")] + [str(x) for x in Path(tmp, "tv").rglob("*.java")], capture_output=True, text=True)
    check("the pretend TV compiles", r.returncode == 0, r.stderr[-1500:])
    tv = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp + "/out", "sa.urtv.home.MuteKeepTv"], capture_output=True, encoding="utf-8", timeout=100)
print(tv.stdout.strip())
check("every order of the TV's words", tv.stdout.strip().endswith("ALL PASS"), (tv.stdout[-300:], tv.stderr[-800:]))
print(out.strip())
check("every MuteKeepRule case ran", "ALL PASS" in out, out[-200:])
sys.exit(1 if failed else 0)
