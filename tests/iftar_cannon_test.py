#!/usr/bin/env python3
"""4.5 «مدفع الإفطار»: the sound itself (res/raw/iftar_cannon.ogg, made from nothing by .github/tools/make_iftar_cannon.py), measured: short, never loud, no sudden
crack, ends in silence before the adhan; then the service: the adhan is on the clock before the cannon is asked for, and every way the adhan ends takes the cannon with
it; and its own play, pause and toggle, run while the cannon sounds. The parts that measure need ffmpeg, else SKIP.   Run: python3 tests/iftar_cannon_test.py"""
import array, math, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
OGG = ROOT / "android/launcher/src/main/res/raw/iftar_cannon.ogg"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok
def read(p): return p.read_text(encoding="utf-8")

check("the file is there and small (under 40 KB)", OGG.is_file() and OGG.stat().st_size < 40_000)
plan, svc, rec, cannon = read(H / "IftarPlan.java"), read(H / "tilawah/MusicService.java"), read(H / "tilawah/AdhanReceiver.java"), read(H / "tilawah/IftarCannon.java")
ms = int(re.search(r"CANNON_MS = (\d+);", plan).group(1))
if shutil.which("ffmpeg"):
    RATE = 32000
    raw = subprocess.run(["ffmpeg", "-v", "error", "-i", str(OGG), "-f", "s16le", "-ac", "1", "-ar", str(RATE), "-"], capture_output=True, check=True).stdout
    x = array.array("h"); x.frombytes(raw[:len(raw) // 2 * 2])
    if sys.byteorder == "big": x.byteswap()
    db = lambda v: 20 * math.log10(max(v, 1e-9) / 32768)
    rms = lambda a: math.sqrt(sum(v * v for v in a) / max(1, len(a)))
    n = RATE // 10
    win = [db(rms(x[i:i + n])) for i in range(0, len(x) - n + 1, n)]
    peak = db(max(abs(v) for v in x))
    check("two to three seconds", 2.0 <= len(x) / RATE <= 3.0, len(x) / RATE)
    check("its loudest moment is under -9 dBFS, its loudest tenth of a second near -22 (an adhan's recording is louder)", peak <= -9 and -26 <= max(win) <= -20, (peak, max(win)))
    first = db(max(abs(v) for v in x[:RATE // 200]))
    check("no crack at the start: the first 5 ms are at least 6 dB under the peak", first <= peak - 6, (first, peak))
    check("it falls and does not come back: no tenth louder than the loudest, the last half second under -45 dBFS", max(win[-5:]) < -45, win[-6:])
    check("nothing of it is left when the adhan starts", max(win[int(ms / 100):] or [-99]) < -60, win[int(ms / 100):])
else:
    print("SKIP the sound's measurements: no ffmpeg here")

# ---- the service around it
fire = svc[svc.index("private boolean fireCannon("):]; fire = fire[:fire.index("\n    }\n")]
sound = read(H / "tilawah/CannonSound.java")
check("the adhan is put on the clock before the cannon is asked for its sound", 0 < cannon.index("if (!clock.in(next, ms))") < cannon.index("try { s.start(); }"))
check("the player never blocks and is never waited for: its own thread prepares it, no completion listener", "new CannonSound(this)" in fire and "p.prepareAsync();" in sound and "prepare();" not in sound and "OnCompletion" not in sound)
check("volume 0, or somebody else holds the sound: no cannon, the adhan starts at once", "audio.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 || !requestFocus()) return false;" in fire
      and "if (withCannon && fireCannon(() -> startAdhan(voice, previewSeconds))) return;\n        startAdhan(voice, previewSeconds);" in svc)
check("the adhan's own volume is set before it: the cannon is at the adhan's level, never above", 0 < svc.index("        adhanVolumeUp();\n        boolean comeBack") < svc.index("if (withCannon && fireCannon("))
def body(head):
    s = svc[svc.index(head):]
    return s[:s.index("\n    }\n")]
for head in ("private void playAdhan(int wanted", "private void leaveAdhan()", "private void finishAdhan()", "public void onDestroy()"):
    check("the cannon ends with the adhan: " + head.split("(")[0].split()[-1], "cannon.drop();" in body(head))
check("... and with every stop", "cannon.drop();" in svc[svc.index("adhanVolumeBack();\n        resumeAfterAdhan = false;\n        wish.stop();"):][:200])
if shutil.which("javac"):
    parts = [body(h) + "\n    }\n" for h in ("private boolean fireCannon(Runnable adhan)", "    void toggle()", "    void pause()", "    void resume()", "private void resumeLastInternal()", "private void releasePlayer()")]
    with tempfile.TemporaryDirectory() as tmp:
        run = Path(tmp) / "CannonKeysRun.java"
        run.write_text(read(ROOT / "tests/CannonKeysRun.txt").replace("/*SERVICE*/", "\n".join(parts).replace("(RuntimeException ignored)", "(Exception ignored)")).replace("louder.release()", "louder.close()"), encoding="utf-8")
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "IftarPlan.java"), str(H / "tilawah/IftarCannon.java"), str(H / "tilawah/PlayIntent.java"), str(run)], check=True)
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.tilawah.CannonKeysRun"], check=True, capture_output=True, encoding="utf-8").stdout
    print(out, end="")
    failed += out.count("FAIL ") + (out.count("PASS ") + out.count("FAIL ") != 12)
else:
    print("SKIP the keys during the cannon: no javac here")
check("the receiver asks RamadanDay only for an adhan that plays, and the adhan is started whatever it says",
      "boolean cannon = RamadanDay.cannon(context, prefs, play && asleep == sa.urtv.home.AsleepNow.ASIS, prayer, due, now);" in rec and "if (play) MusicService.adhan(context, voice, null, 0, prayer, cannon, asleep == sa.urtv.home.AsleepNow.SOFT);" in rec)
day = read(H / "tilawah/RamadanDay.java")
check("the evening is kept on the disk before it sounds; a disk that refuses is no cannon", "IftarPlan.cannon(true, true, prayer, d.month, due, now, evening, prefs.cannonEvening()) && prefs.setCannonEvening(evening);" in day
      and 'putString("cannon_evening", key).commit()' in read(H / "tilawah/Prefs.java"))
check("anything wrong while it is judged is no cannon, never no adhan", "} catch (RuntimeException | LinkageError e) { return false; }" in day[day.index("static boolean cannon("):])
check("no city known, no cannon", "place.bundled ? null" in day and "if (d == null) return false;" in day)
sys.exit(1 if failed else 0)
