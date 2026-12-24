#!/usr/bin/env python3
"""A weak TV (a user report on 4.1: heavy lag after the update): Ram.low (Android's low-RAM flag, or under 2.5 GB) and what the home does less there:
the key filter off, the clock's settings read off the UI thread with a minute guard for Wi-Fi broadcasts, the pictures and the card page let go
while another app is in front, the markets' live mode off at first and at most every 60 s, and the page's #lowram=1 (slower timers, no seconds,
no transitions). The screensaver's city lookup is a map now (3,679 cities, asked at every minute). The rules on a JVM (tests/LowRamRun.java, small
Android stubs for Ram's Context reading), then the wiring in the sources.

    python3 tests/lowram_test.py
"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
from tight import tight   # the built page has no spaces beside signs
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SAVER = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return Path(p).read_text(encoding="utf-8")


STUBS = {
    "android/content/Context.java": "package android.content;\npublic abstract class Context { public static final String ACTIVITY_SERVICE = \"activity\";"
                                    " public static final int MODE_PRIVATE = 0; public abstract Context getApplicationContext(); public abstract Object getSystemService(String n);"
                                    " public abstract android.content.SharedPreferences getSharedPreferences(String n, int m); public abstract android.content.pm.PackageManager getPackageManager(); public abstract String getPackageName(); }\n",
    "android/content/SharedPreferences.java": "package android.content;\npublic interface SharedPreferences { String getString(String k, String d); boolean getBoolean(String k, boolean d); boolean contains(String k); Editor edit();"
                                              " interface Editor { Editor putString(String k, String v); Editor putBoolean(String k, boolean v); boolean commit(); void apply(); } }\n",
    "android/content/pm/PackageInfo.java": "package android.content.pm;\npublic class PackageInfo { public long firstInstallTime, lastUpdateTime; }\n",
    "android/content/pm/PackageManager.java": "package android.content.pm;\npublic abstract class PackageManager { public static class NameNotFoundException extends Exception { } public abstract PackageInfo getPackageInfo(String p, int f) throws NameNotFoundException; }\n",
    "android/app/ActivityManager.java": "package android.app;\npublic class ActivityManager { public boolean isLowRamDevice() { return false; }"
                                        " public void getMemoryInfo(MemoryInfo m) { } public static class MemoryInfo { public long totalMem; } }\n",
}

if shutil.which("javac") and shutil.which("java"):
    tmp = Path(tempfile.mkdtemp())
    for rel, body in STUBS.items():
        (tmp / "src" / rel).parent.mkdir(parents=True, exist_ok=True)
        (tmp / "src" / rel).write_text(body)
    srcs = [str(tmp / "src" / r) for r in STUBS] + [str(HOME / f) for f in ("Ram.java", "LiteAuto.java", "CpuClass.java", "ClockTick.java", "SettingsKey.java", "MarketData.java", "MarketNames.java", "DigitsText.java")] + [str(ROOT / "tests/LowRamRun.java")]
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(tmp / "out"), *srcs], capture_output=True, text=True)
    check("the rules compile", r.returncode == 0, r.stderr[-800:])
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", str(tmp / "out"), "sa.urtv.home.LowRamRun"], capture_output=True, text=True, timeout=60).stdout
        for line in out.splitlines():
            if line.startswith(("PASS ", "FAIL ")):
                print(line); failed += line.startswith("FAIL ")
        check("every rule ran", "ALL PASS" in out, out[-300:])
    # the screensaver's city map against the old scan, on every built-in city
    cj = tmp / "cities"; (cj / "src/sa/urtv/screensaver").mkdir(parents=True)
    (cj / "src/sa/urtv/screensaver/CitiesRun.java").write_text('''package sa.urtv.screensaver;
public class CitiesRun { public static void main(String[] a) {
  int n = 0, bad = 0;
  for (Cities.Region r : Cities.REGIONS) for (String[] c : r.cities) {
    String[] scan = null;
    outer: for (Cities.Region r2 : Cities.REGIONS) for (String[] x : r2.cities) if (x[0].equals(c[0]) && x[1].equals(c[1]) && x[2].equals(c[2])) { scan = x; break outer; }
    if (Cities.find(c[0], c[1], c[2]) != scan) bad++;
    n++;
  }
  boolean none = Cities.find("لا مدينة", "1", "2") == null && Cities.find(null, "1", "2") == null;
  System.out.println("cities=" + n + " bad=" + bad + " none=" + none);
} }
''')
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(cj / "out"), str(SAVER / "Cities.java"), str(cj / "src/sa/urtv/screensaver/CitiesRun.java")], capture_output=True, text=True)
    if r.returncode == 0:
        out = subprocess.run(["java", "-cp", str(cj / "out"), "sa.urtv.screensaver.CitiesRun"], capture_output=True, text=True, timeout=120).stdout.strip()
        m = re.match(r"cities=(\d+) bad=(\d+) none=(\w+)", out)
        check("Cities.find (the map) gives exactly what the old scan gave for every built-in city, and null for none", m and int(m.group(1)) > 3000 and m.group(2) == "0" and m.group(3) == "true", out)
    else:
        check("Cities.java compiles alone", False, r.stderr[-500:])
else:
    print("SKIP the JVM cases: no javac")

ts = text(ROOT / "android/extras/src/main/java/sa/urtv/home/ExtrasA11yService.java")   # 4.3.3: the service is the add-on's
check("TypeService asks the rule with Ram.low, and skips its package query on a weak TV", "SettingsKey.filterWanted(front, stockHome, lowRam, homeKeyLost, Build.VERSION.SDK_INT)" in ts and "if (!front && !lowRam) stockHome = stockHomeOn(this);" in ts)
ma = text(HOME / "MainActivity.java")
tick = ma[ma.index("private final BroadcastReceiver tick"):ma.index("private long clockDrawnAt;")]
check("the clock's tick: the minute guard for Wi-Fi broadcasts, the settings read on clockReads, then the redraw on the UI thread only while in front",
      "ClockTick.redraw(WifiManager.NETWORK_STATE_CHANGED_ACTION.equals(i.getAction()), clockDrawnAt, System.currentTimeMillis())" in tick
      and tick.index("clockReads.execute") < tick.index("ConfigSnapshot.read(app)") < tick.index("runOnUiThread") < tick.index("updateClock();")
      and "if (isDestroyed() || !resumed) return;" in tick and "clockDrawnAt = ms;" in ma and "clockReads.shutdownNow();" in ma)
# R-771: the read above has no end when the other app hangs, and one reader waits behind the other (LastGood's lock)
late = ma[ma.find("private final Runnable clockLate = () -> {"):]
late = late[:late.index("\n    };\n")] if late.startswith("private final Runnable") else ""
ask = ma[ma.index("    private void updateClock() {"):]
ask = ask[:ask.index("\n    }\n")]
check("R-771: the minute that waits for the screensaver's answer is drawn after a moment from the last one known, never by asking: only in front, and only when the minute moved and nothing drew it",
      "ClockTick.redraw(true, clockDrawnAt, System.currentTimeMillis())) return;" in late and "!this.resumed" in late and "ConfigSnapshot known = ConfigSnapshot.known();" in late
      and "updateClock(known != null ? known : ConfigSnapshot.ui(this));" in late and "ConfigSnapshot.read(" not in late)
check("R-771: …at every tick, before the question is asked", 0 <= tick.find("handler.postDelayed(clockLate, CLOCK_LATE_MS);") < tick.index("clockReads.execute"))
check("R-771: …and on a return to the home while a question still waits", 0 <= ask.find("if (clockReading) clockLate.run();") < ask.index("if (clockReading) return;"))
trim = ma[ma.index("public void onTrimMemory(int level)"):ma.index("private boolean wallTrimmed;")]
check("onTrimMemory (hotfix 4.3): only when the system really asks, with another app in front (Ram.trimNow: LOW from UI_HIDDEN, MID from MODERATE, NORMAL never): the card page and both photos let go, a stand-in always kept; onResume shows a photo at once",
      "if (resumed || !Ram.trimNow(Ram.memory(this), level)) return;" in trim and "homeCard.destroy();" in trim and "thinWallpaper();" in trim and "wallFront.setImageBitmap(thumb)" in ma and "v.setImageDrawable(null);   // both photos" in ma
      and "if (wallTrimmed || wallIndex < 0" in ma)
mk = text(HOME / "MarketsActivity.java")
check("markets: «عادي» at first on a LOW TV, and the live pace from liveDelay(…, Ram.tier(this))", "if (Ram.low(this)) liveOn = false;" in mk
      and mk.count("MarketData.liveDelay(") == mk.count(", Ram.tier(this)))") == 2)
pf = text(SAVER / "Prefs.java")
check("the screensaver sends #lowram=1 on a LOW TV and #midram=1 on a MID one (the same rule: the flag, or under 2000 MB is LOW; under 2600 MB MID)",
      '(lowRam(ctx) ? "&lowram=1" : midRam(ctx) ? "&midram=1" : "")' in pf and "mb > 0 && mb < LOW_MB" in pf and "mb > 0 && mb < MID_MB" in pf
      and "isLowRamDevice()" in pf and "LOW_MB = 2000, MID_MB = 2600" in pf and "LOW_MB = 2000, MID_MB = 2600" in text(HOME / "Ram.java"))
check("a city saved before 4.1 gets its country found once and kept; cityTz uses the map, not a scan", 'sp.edit().putString("cityCountry", code).apply();' in pf
      and "for (Cities.Region r : Cities.REGIONS)" not in pf[pf.index("String cityTz()"):pf.index("String cityTz()") + 600])
for name in ("src/template.html", "dist/tv.html", "dist/tv-en.html"):
    t = tight(text(ROOT / name))
    check(f"{name}: #lowram=1: no seconds, the markets every 15 min, the adhan check every 15 s, reminders every 5 s, no transitions; else as before",
          tight("lowram: _Q.get('lowram') === '1',") in t and tight("seconds: _Q.get('seconds') === '1' && _Q.get('lowram') !== '1',") in t
          and t.count(tight("(CONFIG.lowram ? 15 : CONFIG.midram ? 10 : 5)*60*1000")) == 2 and tight("setInterval(adhanLiveTick, CONFIG.lowram ? 15000 : 3000);") in t
          and tight("setInterval(remDraw, CONFIG.lowram ? 5000 : 1000)") in t and tight("html.lowram *, html.lowram *::before, html.lowram *::after { transition: none !important; }") in t
          and t.count(tight("if(CONFIG.lowram) document.documentElement.classList.add('lowram');")) == 2)
check("the photo's minute-long settle is drawn in 60 steps (one frame a second), not 60 frames a second: the page's idle cost on a TV that is not weak",
      ".photo.settle{animation:settle 60s steps(60,end) both}" in open(ROOT / "src/template.html", encoding="utf-8").read())
check("a weak TV's screensaver page: no animation at all (the photo's minute-long settle, the cards' fade-ins), kept photos 1280 on the long side (C05: CPU idle 16 %, two 1.5 GB sets)",
      tight("html.lowram .photo.settle, html.lowram .week ul.flip li, html.lowram .mrow.flip .mblock, html.lowram .week li.yr.fill .r { animation: none !important; }") in t
      and "LOW_PX = 1280" in (ROOT / "android/app/src/main/java/sa/urtv/screensaver/PhotoCache.java").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
