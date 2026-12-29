#!/usr/bin/env python3
"""4.5 «رمضان في البيت»: the iftar's screen. IftarPlan.java and template.html's own copy of the rule on the same cases (tests/iftar_cases.tsv: 29 and 30 days, the first and
the last evening, summer and winter, a wrong clock, a TV turned on two minutes after Maghrib), a whole evening second by second, the cannon's rule, and the cannon before
an adhan with players that fail: the adhan always comes, once, on time; the settings (IftarSetting.java) and where they meet the two apps. The Java parts need javac, else SKIP.   Run: python3 tests/iftar_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
S = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
CASES = ROOT / "tests/iftar_cases.tsv"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:900]))
    failed += not ok
def read(p): return Path(p).read_text(encoding="utf-8")
def passed(r):
    global failed
    lines = [l for l in r.stdout.splitlines() if l.startswith(("PASS ", "FAIL "))]
    for l in lines: print(l)
    failed += sum(l.startswith("FAIL ") for l in lines)
    return len(lines)

cases = [l for l in read(CASES).split("\n") if l and not l.startswith("#")]
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(H / "IftarPlan.java"), str(H / "tilawah/IftarCannon.java"), str(ROOT / "tests/IftarPlanRun.java"), str(ROOT / "tests/IftarCannonRun.java")], capture_output=True, text=True)
        check("the rule and the cannon compile without Android", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            for cls, args, least in (("sa.urtv.home.IftarPlanRun", [str(CASES)], len(cases) + 18), ("sa.urtv.home.tilawah.IftarCannonRun", [], 11)):
                o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, cls, *args], capture_output=True, text=True, encoding="utf-8")
                check(f"every case ran ({cls.split('.')[-1]})", passed(o) >= least and o.returncode == 0, o.stderr)
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(S / "IftarSetting.java"), str(ROOT / "tests/IftarSettingRun.java")], capture_output=True, text=True)
        check("the settings compile without Android", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            o = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.screensaver.IftarSettingRun"], capture_output=True, text=True, encoding="utf-8")
            check("every case ran (IftarSettingRun)", passed(o) >= 21 and o.returncode == 0, o.stderr)
else:
    print("SKIP IftarPlan.java, IftarCannon.java and IftarSetting.java: no javac here")

# ---- where they meet: the settings app, the home, the screensaver
main, home, day, prov, closed, bridge, page, part = (read(p) for p in (H / "MainActivity.java", H / "IftarHome.java", H / "tilawah/RamadanDay.java", H / "tilawah/NowPlayingProvider.java",
    H / "IftarClosed.java", S / "NowPlayingBridge.java", H / "RamadanActivity.java", ROOT / "src/iftar.js"))
prefs, receiver, config, plan = read(S / "Prefs.java"), read(S / "SaverReceiver.java"), read(S / "ConfigProvider.java"), read(H / "IftarPlan.java")
def ints(src, name): return re.search(name + r"\s*=\s*\{([\d, ]+)\}", src).group(1).replace(" ", "")
setting = read(S / "IftarSetting.java")
check("the choices are the same in both apps", all(ints(setting, n) == ints(plan, n) for n in ("LEADS", "SUHOORS")), ints(setting, "LEADS") + " " + ints(plan, "LEADS"))
check("the settings are told only with a city the person chose", "IftarSetting.fragment(cityChosen(), iftarLead(), iftarCannon(), suhoorLead(), taraweehAt())" in prefs)
check("all of it is off until the person turns it on (the owner, 28 Dec 2026)", "static final int LEAD = 0;" in read(S / "IftarSetting.java") and 'sp.getBoolean("iftarCannon", false)' in prefs and 'sp.getInt("suhoorLead", 0)' in prefs)
check("the home's page writes them through the settings app's own checks", "for (String k : IftarSetting.KEYS)" in config and "IftarSetting.wrong(iftar, cannon, suhoor, taraweeh)" in receiver and "LayoutsActivity.write(app, e)" in page)
check("a place nobody chose gives no day: no screen, no cannon", "place.bundled ? null" in day)
check("the home: never outside its own screen (a view of it, not a window over the TV)", "WindowManager" not in home and "TYPE_APPLICATION_OVERLAY" not in home and "root.addView(screen.view" in home)
check("the home: the light start, the prayer part and a hidden prayer keep it away", all(w in home for w in ("LightStart.on()", 'cfg.partOff("prayer")', "PrayerScreen.mask(a)")))
check("R-826: the times are read again each minute, so an answer of the source that came late moves the countdown with the adhan", "String of = IftarPlan.kept(ms, tz.getID(), Eid.said(a), cfg.fragment);" in home and "day = RamadanDay.of(a, cfg.fragment, cfg.placeFragment(), cfg.placeTicket())" in home and "86_400_000L" not in home)
check("R-827: a clock far from the network's counts nothing, on the home as on the page: one judge for both (ClockCheck), said in the settings' text only while it is off", "IftarPlan.clockOff(cfg.fragment)" in home[home.index("private int now("):home.index("private void look()")]
      and "|| IftarPlan.clockOff(cfg.fragment)) { down(); return; }" in read(H / "EidHome.java") and "p.fragment() + ClockCheck.fragment(getContext())" in config and 'return state() == 1 ? "&clockoff=1" : "";' in read(S / "ClockCheck.java") and "ClockCheck.state()" in bridge)
check("the home asks nothing of the disk or the other app each second", (lambda sec: "ConfigSnapshot" not in sec and "RamadanDay" not in sec and "IftarClosed" not in sec)(home[home.index("private void second()"):home.index("private void close(")]))
check("the adhan's keys and a task's card come before it, everything else of the home after", main.index("if (adhanTakes(e)) return true;") < main.index("reminder.key(e)) return true;") < main.index("iftar.key(e)) return true;") < main.index("if (cardKey(e)) return true;"))
check("Home closes it; a pause stops its seconds; the picture for the next start is not taken of it",
      "iftar.home();" in main and "iftar.pause();" in main and "iftar.destroy();" in main and "if (iftarUp()) return false;" in main)
check("closed on one screen is closed on both: one word, checked, only between the two apps", '"iftar_off"' in prov and '"iftar_closed".equals(method)' in prov and "IftarPlan.validKey" in closed
      and "READ_NOW_PLAYING" in prov[prov.index('"iftar_closed"'):][:400] and '"iftar_closed"' in bridge and "remNative('iftarClosed', IFT_KEY)" in part)
check("the screensaver tells its page that the key was Back", 'away(e.getKeyCode())' in read(S / "CardKeys.java") and 'return key == KeyEvent.KEYCODE_BACK ? "back" : ' in read(S / "CardKeys.java"))
check("no motion, no shadow and no blur in it, on either side", not re.search(r"text-shadow|box-shadow|filter:|transition|animation", part) and not re.search(r"setShadowLayer|animate\(\)|ValueAnimator|RenderEffect|setElevation", read(H / "IftarScreen.java")))
sys.exit(1 if failed else 0)
