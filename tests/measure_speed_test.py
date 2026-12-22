#!/usr/bin/env python3
"""4.4 speed: measure.sh also gives our home's start time, return time and frames (docs/PERF.md B, C, D), so every TV has a before and an after. The full
measure and --speed open, close and move the focus; every other reading only reads. It never fails a reading, and presses keys only on our own home.
A stand-in tv.py; no TV needed.   python3 tests/measure_speed_test.py"""
import os, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok

STUB = r"""#!/usr/bin/env bash
shift 2
echo "$1 $2" >> "$T/calls"
case "$1" in
  --transport) echo "${TRANSPORT:-adb}" ;;
  --batch) cat > /dev/null; printf '== memory\nMemTotal: 3000000 kB\nMemAvailable: 1500000 kB\n' ;;
  "settings get system screen_off_timeout") echo 60000 ;;
  "pm path"*) [ "${HOME_ON:-yes}" = yes ] && echo "package:/data/app/base.apk" ;;
  *"am force-stop"*) n=$(cat "$T/n" 2> /dev/null || echo 0); echo $((n + 1)) > "$T/n"; [ "${MUTE:-}" = yes ] || printf 'Status: ok\r\nTotalTime: %s\r\nWaitTime: 9999\r\n' $((900 - n * 100)) ;;
  *android.settings.SETTINGS*) [ "${MUTE:-}" = yes ] || printf 'TotalTime: 240\r\n' ;;
  *mResumedActivity*) echo "topResumedActivity=ActivityRecord{1 u0 ${FRONT:-sa.urtv.home/.MainActivity} t1}" ;;
  *"grep -E '^(Total"*) [ "${MUTE:-}" = yes ] && exit 1; printf 'Total frames rendered: 480\r\nJanky frames: 60 (12.50%%)\r\n50th percentile: 8ms\r\n90th percentile: 18ms\r\n95th percentile: 25ms\r\n99th percentile: 40ms\r\n' ;;
  logcat*) echo "I UrTVHome: resume to first photo frame: 31 ms (1), ram tier 2" ;;
esac
exit 0
"""
class Tv:
    def __init__(self, **env):
        self.d = d = Path(tempfile.mkdtemp()); self.tr = tr = d / "tree"; (tr / "optimize/run").mkdir(parents=True)
        for f in ("measure.sh", "settle.sh"): shutil.copy(ROOT / "optimize" / f, tr / "optimize")
        for f in ("power.sh", "start-saver.sh"): (tr / "optimize" / f).write_text("#!/usr/bin/env bash\nexit 0\n"); (tr / "optimize" / f).chmod(0o755)
        (d / "py").write_text(STUB); (d / "py").chmod(0o755)
        (d / "bin").mkdir(); (d / "bin/sleep").write_text("#!/bin/sh\n"); (d / "bin/sleep").chmod(0o755)
        self.env = dict(os.environ, T=str(d), PY=str(d / "py"), PATH=f"{d / 'bin'}:{os.environ['PATH']}", URTV_RUN_DIR=str(tr / "optimize/run"), PACKAGE_SETTLE_S="0", **env)
    def run(self, *args):
        (self.d / "calls").write_text("")
        r = subprocess.run(["bash", str(self.tr / "optimize/measure.sh"), *args], env=self.env, capture_output=True, text=True, cwd=self.tr)
        return r.returncode, r.stdout + r.stderr, (self.d / "calls").read_text()
    def file(self, n):
        p = self.tr / "optimize/run" / n
        return p.read_text() if p.exists() else None

FRAMES = "480 frames, janky 12.50%, 50/90/95/99th: 8/18/25/40 ms"
t = Tv()
rc, out, calls = t.run("before")
check("the full measure: the median of three starts and of three returns, and the tray's frames", rc == 0 and f"speed (before): start 800 ms, return 240 ms, the tray: {FRAMES}\n" in out, (rc, out))
check("…after the memory was read (its reading is what it was)", calls.index("--batch") < calls.index("am force-stop"))
check("…three of each, 32 moves in the tray, the frames counted from zero", calls.count("am force-stop sa.urtv.home") == 3 and calls.count("android.settings.SETTINGS") == 3
      and calls.count("gfxinfo sa.urtv.home reset") == 1 and "for r in 1 2; do for k in RIGHT LEFT; do for i in 1 2 3 4 5 6 7 8" in calls and "echo .; sleep 0.4" in calls)
check("kept in its own file, with the home's own log lines; the summary table is as it was", (t.file("speed-before.txt") or "").startswith("speed (before): ") and "resume to first photo frame: 31 ms" in t.file("speed-before.txt")
      and "speed" not in t.file("summary.md") and "speed" not in t.file("ram-before.txt"), t.file("speed-before.txt"))
rc, out, calls = t.run("after", "--quick")
acts = ("force-stop", "am start", "KEYCODE_DPAD", "gfxinfo sa.urtv.home reset")
check("a quick reading only reads: nothing closed, opened, pressed or reset", rc == 0 and not any(a in calls for a in acts) and f"speed (after): since it started: {FRAMES}" in out, (out, calls))
check("«after» says what it was before beside it", out.index("speed (after)") < out.index("speed (before): start 800 ms"), out)
for args in (("after", "--quick", "--speed"), ("after", "--speed")):
    rc, out, calls = Tv().run(*args)
    check(f"{' '.join(args)}: the whole of it", rc == 0 and "start 800 ms, return 240 ms" in out and ("--reboot" in calls) == ("--quick" not in args), (out, calls))
rc, out, calls = Tv(TRANSPORT="wireless").run("before")
check("Wireless debugging (read now, not restarted): only read", rc == 0 and not any(a in calls for a in acts) and "since it started" in out, out)
rc, out, calls = Tv().run("before-screensaver", "--screensaver", "--speed")
check("the screensaver's reading never moves the home", rc == 0 and not any(a in calls for a in acts), (rc, out))
rc, out, calls = Tv(FRONT="com.other/.Main").run("before")
check("another app is in front: no key is pressed", rc == 0 and "KEYCODE_DPAD" not in calls and "no keys pressed" in out, out)
rc, out, calls = Tv(HOME_ON="no").run("before")
check("our home is not on the TV yet: said, nothing done, the reading is whole", rc == 0 and "our home is not on this TV" in out and not any(a in calls for a in acts) and "| before | 1464 |" in out, (rc, out))
rc, out, calls = Tv(MUTE="yes").run("before")
check("a TV that says none of it: the reading still ends well", rc == 0 and "no frames said" in out and "start" not in out.split("speed (before)")[1].split("\n")[0].replace("started", "") and "| before | 1464 |" in out, (rc, out))
check("docs/PERF.md says how", "optimize/measure.sh before --speed" in (ROOT / "docs/PERF.md").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
