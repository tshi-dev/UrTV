#!/usr/bin/env python3
"""Slow and shaky internet (Abdullah, 30 Dec 2026): the recitation and the stations wait and fill first, then stay steady; never start, stop, start, stop.
SlowNetRun plays ten minutes over each line with the app's own rules (SteadyBuffer, StallWatch, RadioJoin's waits) beside the rule until 4.4.
  R-1650 the start grows after a silence and reaches further on a slow line       R-1653 the watch threw away a filling that was growing
  R-1654 a line that breaks never ends a surah                                    R-1655 filled from the place it goes on from, awake while it fills
  R-1656 the adhan of a prayer does not wait for the network while a voice is saved
    python3 tests/slow_net_test.py          (TABLE=1: the whole table)"""
import os
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
T = H / "tilawah"
X = ROOT / "android/launcher/src/exo/java/sa/urtv/home/tilawah"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return p.read_text(encoding="utf-8") if p.exists() else ""


exo, ctl, svc = text(X / "ExoPlayback.java"), text(X / "SteadyControl.java"), text(T / "MusicService.java")
check("R-1650: SteadyBuffer answers ExoPlayer's two questions, for stations and surahs, and its memory of the line outlives a player",
      "new SteadyControl(live ? new DefaultLoadControl.Builder()" in exo and "static final SteadyBuffer.Line STATIONS" in exo and "live ? STATIONS : SURAHS" in exo
      and "return rule.start(" in ctl and "return rule.read(" in ctl and "p.rebuffering" in ctl)
check("a small TV keeps the old five megabytes (Ram's own word for small)", "SteadyBuffer.bytes(sa.urtv.home.Ram.memory(c) == sa.urtv.home.Ram.LOW" in ctl and "live ? SteadyBuffer.ROOM : SteadyControl.room(c)" in exo)
check("R-1653: the watch gets the time since the filling last grew, and a station that is still filling after 20 s is left to fill",
      "stall.drySince(SystemClock.elapsedRealtime(), rebufferStart, player == null ? -1 : player.bufferedMs())" in svc and "if (in > had) radioWait(gen, url, in, then); else then.run();" in svc)
check("a station with another source tries it once when the line is too slow for this one", "!lighterTried && radioSources.size() > 1 && player != null && player.slowLine()" in svc and "lighterTried = false;" in svc)
check("R-1654: once heard, a surah's connection is asked for without an end, a refusal (404) is not", "!live && heard ? Integer.MAX_VALUE" in exo and "refused(status(i.exception)) ? C.TIME_UNSET : patientMs(" in exo)
check("R-1654: and past SurahRecover's count the line's failures go on quietly, every half minute", "againSurah(failed, 30_000);" in svc
      and svc.index("againSurah(failed, 30_000);") < svc.index("error = PlayerFault.message(false, what, extra);"))
start = svc[svc.index("    private void startUrl(String url)"):svc.index("    private boolean radioDirectTried;")]
check("R-1655: filled from the place it goes on from", "player.startAt(pendingSeek);" in start and "exo.setMediaItem(item.build(), from)" in exo and "if (!there) exo.seekTo(ms);" in exo and "from = ms > 0 ? ms : -1;" in exo)
check("R-1655: the Wi-Fi is awake while it fills", start.index("player.prepareAsync();") < start.find("acquireWifi();") if "acquireWifi();" in start else False)
check("one calm line while a station that played is joined again", "why == RadioFault.Reason.RETRIES ? RECONNECTING" in svc)
adhan = svc[svc.index("    private void startAdhan(final int voice"):svc.index("    // ---- 4.5 «مدفع الإفطار»")]
check("R-1691: a station's position is counted from its beginning, not from a window that walks: what is heard is never «still»",
      "getPositionInWindowMs();" in exo.split("int getCurrentPosition() {")[1].split("\n    }\n")[0] and "if (live) {" in exo.split("int getCurrentPosition() {")[1].split("\n    }\n")[0])
check("R-1656: at a prayer a saved voice comes before the network; only a preview, or a TV with no voice at all, goes to it, for a minute at most",
      0 < adhan.find("else if (previewSeconds == 0 && (stand = standIn(voice)) > 0)") < adhan.index("startUrl(Adhan.url(voice));") and "}, ADHAN_NET_MS);" in adhan)

if not (shutil.which("javac") and shutil.which("java")):
    print("SKIP the ten minutes: no Java here")
    sys.exit(1 if failed else 0)
RULES = r"""package sa.urtv.home.tilawah;
public class SteadyRun { static void out(String n, boolean ok) { System.out.println("RULE\t" + n + "\t" + (ok ? "ok" : "bad")); }
static long begin(boolean live, SteadyBuffer.Line l, double speed, long left, boolean dry, long at) {
  SteadyBuffer b = new SteadyBuffer(live, l, 16 << 20);
  for (long t = 0; t < 3_600_000; t += 100) if (b.start((long) (t * speed), left, 0, dry, at + t)) return t;
  return -1; }
public static void main(String[] a) {
  SteadyBuffer.Line l = new SteadyBuffer.Line();
  long[] w = new long[5];
  for (int i = 0; i < 5; i++) w[i] = begin(true, l, 1.0, -1, i > 0, i * 600_000L);
  out("a station: each silence makes the next start longer, up to a limit " + java.util.Arrays.toString(w), w[0] == 10_000 && w[1] == 20_000 && w[2] == 30_000 && w[3] == 45_000 && w[4] == 45_000);
  long t0 = 10_000_000; SteadyBuffer b = new SteadyBuffer(true, l, 16 << 20);
  b.start(200_000, -1, 0, false, t0);
  for (long t = 0; t <= SteadyBuffer.STEADY_MS + 1000; t += 1000) b.read(30_000, 0, true, t0 + t);
  out("twenty steady minutes give one step back", l.level() == 2);
  l = new SteadyBuffer.Line(); b = new SteadyBuffer(false, l, 16 << 20); b.start(200_000, -1, 0, true, 0);
  for (long t = 0; t <= 4 * SteadyBuffer.STEADY_MS; t += 1000) b.read(30_000, 0, false, t);
  out("a pause is not steady playing", l.level() == 1);
  out("a surah on a good line starts at once", begin(false, new SteadyBuffer.Line(), 8, 3_600_000, false, 0) < 1_000);
  long s = begin(false, new SteadyBuffer.Line(), 0.75, 60_000, false, 0);
  out("a short surah on a slow line waits until the rest comes in time (" + s + ")", s * 0.75 >= 60_000 * 0.25 && s < 45_000);
  out("nobody waits longer than the budget for a slow line", begin(false, new SteadyBuffer.Line(), 0.75, 3_600_000, false, 0) == 45_000);
  b = new SteadyBuffer(false, new SteadyBuffer.Line(), 5 << 20);
  out("no room for more: it begins", b.start(1, 3_600_000, 5 << 20, true, 0));
  out("reads until it is full, then again after a minute of it is used", b.read(1_000, 0, true, 0) && !b.read(1_200_000, 0, true, 1) && !b.read(1_150_000, 0, true, 2) && b.read(1_139_000, 0, true, 3));
  out("never more bytes than the TV may hold", !b.read(200_000, 5 << 20, true, 4));
  out("5 MB on a small TV, 16 MB at most on any", SteadyBuffer.bytes(true, 512L << 20) == 5L << 20 && SteadyBuffer.bytes(false, 96L << 20) == 8L << 20 && SteadyBuffer.bytes(false, 512L << 20) == 16L << 20 && SteadyBuffer.bytes(false, 0) == 5L << 20);
  b = new SteadyBuffer(true, new SteadyBuffer.Line(), 16 << 20); boolean said = false;
  for (long t = 0; t < 40_000; t += 100) { b.start(t / 4_000 * 4_000, -1, 0, true, t); said |= b.slow(); }
  out("pieces of four seconds, each in its time, are not a slow line", !said);
  b = new SteadyBuffer(true, new SteadyBuffer.Line(), 16 << 20);
  for (long t = 0; t < 12_000; t += 100) b.start((long) (t * .7), -1, 0, true, t);
  out("a line at seven tenths is", b.slow());
  StallWatch k = new StallWatch(); boolean stalled = false;
  for (long t = 0; t < 60_000; t += 1000) stalled |= k.check(1000 + t, true, true, true, k.drySince(1000 + t, 1000, t * 3 / 4), 5) != StallWatch.Verdict.OK;
  out("R-1653: a filling that grows is never a stall", !stalled);
  k = new StallWatch(); long at = -1;
  for (long t = 0; t < 60_000 && at < 0; t += 1000) if (k.check(1000 + t, true, true, true, k.drySince(1000 + t, 1000, Math.min(t, 5_000)), 5) == StallWatch.Verdict.RESTART) at = t;
  out("one that stands still for 12 s is (" + at + ")", at == 17_000);
  k = new StallWatch();
  out("a player that does not say what is in: as before", k.check(12_999, true, true, true, k.drySince(12_999, 1000, -1), 5) == StallWatch.Verdict.OK && k.check(13_000, true, true, true, k.drySince(13_000, 1000, -1), 5) == StallWatch.Verdict.RESTART);
} }
"""
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp) / "SteadyRun.java").write_text(RULES, encoding="utf-8")
    src = [ROOT / "tests/i18n_home_stub/S.java", H / "Tr.java"] + [T / f"{n}.java" for n in ("SteadyBuffer", "RadioJoin", "StallWatch", "RadioPolicy", "PlayerFault", "StreamUrl", "SurahRecover")] + [ROOT / "tests/SlowNetRun.java", Path(tmp) / "SteadyRun.java"]
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp] + [str(s) for s in src], capture_output=True, text=True)
    check("the rules compile on a plain JVM", c.returncode == 0, c.stderr[-600:])
    if c.returncode:
        sys.exit(1)
    run = lambda k: subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.tilawah." + k], capture_output=True, text=True, timeout=120).stdout.splitlines()
    rules = [x.split("\t") for x in run("SteadyRun")]
    check("every rule was asked", len(rules) == 15, len(rules))
    for _, n, ok in rules:
        check(n, ok == "ok")
    rows = {}
    for x in run("SlowNetRun"):
        n, *v = x.split("\t")
        rows[n] = [float(i) for i in v]
if os.environ.get("TABLE"):
    print(f"{'':30}{'before: first':>14}{'silences':>9}{'silent':>7}{'longest':>8}   {'after: first':>13}{'silences':>9}{'silent':>7}{'longest':>8}")
    for n, v in rows.items():
        print(f"{n:30}{v[0]:14}{v[1]:9.0f}{v[2]:7.0f}{v[3]:8.0f}   {v[4]:13}{v[5]:9.0f}{v[6]:7.0f}{v[7]:8.0f}")
check("all 52 cases ran", len(rows) == 52, len(rows))
B, A = (lambda n: rows[n][:4]), (lambda n: rows[n][4:])
for n in ("radio128 line 96", "radio128 line 64", "radio128 line 48", "surah128 line 96", "surah128 line 64", "surah128 line 48", "radio64 line 48", "surah64 line 48"):
    check(f"{n}: start-stop before ({B(n)[1]:.0f} silences), at most four long fillings now ({A(n)[1]:.0f})", B(n)[1] >= 9 and A(n)[1] <= 4, rows[n])
check("a station at 128 over a line of 24: never a sound before, sound now", B("radio128 line 24")[0] < 0 < A("radio128 line 24")[0], rows["radio128 line 24"])
for n in rows:
    if re.search(r"line (128|256|1000)$|64 line (64|96)$|stop 5$|cut|first byte|swing|ends early", n):
        check(f"{n}: no silence at all", A(n)[1] == 0 and A(n)[0] > 0, rows[n])
for n in ("surah128 stop 20", "surah128 stop 60", "surah128 no network 45 s", "surah128 stop 15 s each minute", "small TV surah128 stop 60"):
    check(f"{n}: not heard", A(n)[1] == 0, rows[n])
for n in ("radio128 stop 20", "radio128 stop 60", "radio128 no network 45 s", "radio128 no network 3 min", "surah128 no network 3 min"):
    check(f"{n}: one silence, and it comes back by itself", A(n)[1] == 1 and A(n)[3] < 200, rows[n])
check("a good line: a surah begins as fast as before, a station within three seconds", all(A(f"surah128 line {k}")[0] <= B(f"surah128 line {k}")[0] for k in (256, 1000)) and A("radio128 line 1000")[0] <= 3, rows["radio128 line 1000"])
sys.exit(1 if failed else 0)
