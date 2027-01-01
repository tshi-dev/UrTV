#!/usr/bin/env python3
"""4.5 «قبل المغرب» (CONTRACT-45 B): a line in the last ten minutes and a quiet at the minute. The one thing that may never happen: a TV that stays muted, or an adhan that is not heard because
of us. The rule on a JVM (MaghribRuleRun), the real classes over a pretend TV (MaghribTv.txt), then the wiring in the source. Run: python3 tests/maghrib_test.py"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SAVER = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def src(p):
    return (HOME / p).read_text(encoding="utf-8")


def method(text, head):
    return text.split(head)[1].split("\n    }\n")[0]


quiet, service, keep, adhan = src("tilawah/MaghribQuiet.java"), src("tilawah/MusicService.java"), src("MuteKeep.java"), src("tilawah/AdhanReceiver.java")
settings, receiver, app, linked = src("tilawah/MaghribSettings.java"), src("tilawah/MaghribReceiver.java"), src("HomeApp.java"), src("LinkedPhones.java")
mute = method(quiet, "private static void mute(")
check("the alarm, then the mark on the disk, then the mute", -1 < mute.find("MaghribReceiver.end(") < mute.find(".putBoolean(MINE, true)") < mute.find(".commit()") < mute.find("ADJUST_MUTE"))
check("nothing else in the quiet mutes the TV", quiet.count("ADJUST_MUTE") == 1 and "setStreamMute" not in quiet and quiet.count("setStreamVolume(") == 1)
start = service.split("public int onStartCommand(")[1]
check("an adhan and a dua ask the quiet before anything of them starts", -1 < start.find("MaghribQuiet.adhan(this)") < start.find("switch (action)"))
check("a start of the process takes a left mute away before the adhan's own recovery and before MuteKeep looks, in a bare start too",
      -1 < app.find("MaghribQuiet.start(this)") < app.find("MusicService.recover(this)") < app.find("CrashLoopStore.bare(this)") < app.find("MuteKeep.start(app)"))
check("MuteKeep and the update's carry never keep our mute as the family's", "carryOurZero() || sa.urtv.home.tilawah.MaghribQuiet.ours()" in keep and "!sa.urtv.home.tilawah.MaghribQuiet.ours()" in src("UpdateCarry.java"))
check("the sleep and the wake end it off the main thread, before the sleep is remembered", -1 < keep.find("off(() -> sa.urtv.home.tilawah.MaghribQuiet.screen(app))") < keep.find("PendingResult word = goAsync();"))
check("the film is asked to pause before our adhan takes the sound", -1 < adhan.find("MaghribQuiet.minute(context, due)") < adhan.find("if (play) MusicService.adhan("))
check("its alarm never wakes the TV; only the end of a quiet may", receiver.count("AlarmManager.RTC,") == 3 and "RTC_WAKEUP" not in receiver and receiver.count("ELAPSED_REALTIME_WAKEUP") == 1)
check("off until somebody says yes", 'getBoolean("maghrib_on", false)' in settings)
check("off, the minute and the alarm end at the setting", -1 < method(quiet, "static synchronized boolean minute(").find("if (!MaghribSettings.on(c)") < method(quiet, "static synchronized boolean minute(").find("MaghribRule.due("))
order = linked.index('q.get("maghrib") instanceof Map')
check("the order stands after the grant and before the busy line", linked.rindex('return fail("no")', 0, order) < order < linked.index('if (tv.busy()) return fail("busy");', order))
said = [l for l in (quiet + receiver).splitlines() if "Log." in l]
check("the log names no app, no city and nothing that played", len(said) > 5 and not any(re.search(r"getPackage|city|title|place|Name\(\)(?<!getSimpleName\(\))", l) for l in said), said)
man = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
block = man.split('android:name=".tilawah.MaghribReceiver"')[1].split(">")[0]
check("nobody else can ring it", 'android:exported="false"' in block, block)
backup = src("BackupRule.java")
check("the four switches are in the backup", all(f"maghrib_{w}" in backup for w in ("on", "count", "hush", "back")))
mask = (SAVER / "MaghribMask.java").read_text(encoding="utf-8")
check("off, the screensaver's page is not told a word of it", '== 2 ? "&maghribcount=1" : ""' in mask and "MaghribMask.fragment(ctx)" in (SAVER / "Prefs.java").read_text(encoding="utf-8"))
check("no line over other apps: the phone is told so", 'm.put("over", false)' in settings)
if not shutil.which("javac"):
    print("SKIP maghrib on a JVM: no javac here")
    sys.exit(1 if failed else 0)
REAL = ["tilawah/MaghribQuiet.java", "tilawah/MaghribReceiver.java", "tilawah/MaghribSettings.java", "tilawah/MaghribRule.java", "MuteKeep.java", "MuteKeepRule.java"]
with tempfile.TemporaryDirectory() as tmp:
    t = Path(tmp)
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(t / "rule"), str(HOME / "tilawah/MaghribRule.java"), str(ROOT / "tests/MaghribRuleRun.java")], capture_output=True, text=True)
    check("the rule compiles without Android", r.returncode == 0, r.stderr[-800:])
    rule = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", str(t / "rule"), "sa.urtv.home.tilawah.MaghribRuleRun"], capture_output=True, encoding="utf-8", timeout=60)
    for name, body in re.findall(r"^=== (\S+)\n(.*?)(?=^=== |\Z)", (ROOT / "tests/MaghribTv.txt").read_text(encoding="utf-8"), re.M | re.S):
        p = t / "tv" / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(body, encoding="utf-8")
    for f in REAL:   # the real files; only the wall clock is the pretend TV's
        p = t / "tv/sa/urtv/home" / f
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(src(f).replace("System.currentTimeMillis()", "android.os.SystemClock.wall()"), encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(t / "out")] + [str(x) for x in (t / "tv").rglob("*.java")], capture_output=True, text=True)
    check("the pretend TV compiles", r.returncode == 0, r.stderr[-3000:])
    tv = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Duser.timezone=Asia/Riyadh", "-cp", str(t / "out"), "sa.urtv.home.tilawah.MaghribTv"], capture_output=True, encoding="utf-8", timeout=300)
print(rule.stdout.strip())
check("every case of the rule", rule.stdout.strip().endswith("ALL PASS"), rule.stderr[-500:])
print(tv.stdout.strip())
check("every evening of the pretend TV", tv.stdout.strip().endswith("ALL PASS"), tv.stderr[-1500:])
sys.exit(1 if failed else 0)
