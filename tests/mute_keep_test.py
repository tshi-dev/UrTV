#!/usr/bin/env python3
"""«التلفزيون المكتوم يبقى مكتومًا» (step 27): the TV's audio service unmutes at SCREEN_ON; the home remembers the mute at SCREEN_OFF / shutdown and mutes again once
after the wake. The rule on a JVM (tests/MuteKeepRun.java), then the wiring in the source. Run: python3 tests/mute_keep_test.py"""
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
check("a check and a remember never cross (one lock, not the wake's own: the UI thread takes that one)",
      "synchronized (STATE) {" in keep.split("static void remember(")[1].split("\n    }\n")[0]
      and "synchronized (STATE) {" in keep.split("private static void check(")[1].split("\n    }\n")[0] and "volatile int wake" in keep)
check("#79: the level behind the mute is remembered, never the 0 a muted stream reads as (here and across our own update)",
      '.putInt("vol", realLevel(c, mutedNow))' in keep and "MuteKeep.realLevel(c, muted)" in (HOME / "UpdateCarry.java").read_text(encoding="utf-8")
      and "if (muted) return level;" in keep.split("static int realLevel(")[1].split("\n    }\n")[0] and "if (v > 0) level = v;" in keep and "VOLUME_CHANGED_ACTION" in keep)
carry = (HOME / "A11yList.java").read_text(encoding="utf-8")
check("#79: both rules ask «muted now?» before they compare the level", "if (mutedNow) return STILL_MUTED;" in rule.split('return "volume_changed";')[0]
      and 'if (nowMuted) return "already";' in carry.split('return "owner_volume";')[0])
check("started with the process (Application), declared in the manifest", "MuteKeep.start(app);" in app and 'android:name=".HomeApp"' in man)
check("no key is read for this (the accessibility service stays blind to everything but the Settings key)", "onKeyEvent" not in keep and "KeyEvent" not in keep)
check("the boot wake logs its uptime, the window and every check and the system's mute changes with their uptime (step 39: when did the guard start, when did the TV unmute)",
      'stage=wake why=" + why + " uptime_ms="' in keep and '" uptime_ms=" + now' in keep and '"mute changed: muted=" + m + " uptime_ms="' in keep)
check("the boot's window is MuteKeepRule.windowFor (from the boot), with its own checks", "MuteKeepRule.windowFor(boot, at)" in keep and "MuteKeepRule.BOOT_CHECKS_MS" in keep)
check("R-1727: «asleep» is on the disk from the sleep to the wake, and a process that starts after a wake it did not hear checks as after any wake",
      '.putBoolean("asleep", !"first_start".equals(why)).commit();' in keep and '.putBoolean("asleep", false).apply();' in woke and 'MuteKeepRule.missedWake(true, NetGateAndroid.displayOn(app)' in keep and 'woke(app, "missed");' in keep)
rem = keep.split("static void remember(")[1].split("\n    }\n")[0]
check("R-1728: a TV that mutes itself to sleep is remembered with sound, whichever word comes first, and a shutdown after the sleep does not change that",
      "m = mutedNow && !tv;" in rem and "MuteKeepRule.sleepMute(mutedAt, offAt)" in rem and 'if (offAt == 0 && !"first_start".equals(why)) offAt = now;' in rem
      and 'if (m && MuteKeepRule.sleepMute(mutedAt, offAt)) remember(app, "sleep_mute");' in keep and "if (!m) mutedAt = 0; else if (now - oursAt >= 3000) mutedAt = now;" in keep and "offAt = 0;" in woke)
if not shutil.which("javac"):
    print("SKIP mute keep rule: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "MuteKeepRule.java"), str(ROOT / "tests/MuteKeepRun.java")], check=True, capture_output=True)
    out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.MuteKeepRun"], capture_output=True, text=True).stdout
print(out.strip())
check("every MuteKeepRule case ran", "ALL PASS" in out, out[-200:])
sys.exit(1 if failed else 0)
