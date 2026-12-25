#!/usr/bin/env python3
"""4.4 «صور ليلية»: from Isha to Fajr (no city: 20:00 to 05:00) the home and the screensaver show only dark photos, with soft words and the apps at 72 percent; off until
the person turns it on; in place of the night dimming, never both. The rule runs (tests/NightPicsRun.java), the bundled photos are measured, the wiring is read.
The page itself: tests/night_pics_page.test.mjs. Run: python3 tests/night_pics_test.py"""
import json, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def text(p): return Path(p).read_text(encoding="utf-8")
def body(s, head): return s.split(head, 1)[1].split("\n    }\n", 1)[0]

rule, copy = text(HOME / "NightPics.java"), text(APP / "NightPics.java")
check("the two apps carry the same NightPics", rule.replace("package sa.urtv.home;", "") == copy.replace("package sa.urtv.screensaver;", ""))
ma, cs, pf, st = text(HOME / "MainActivity.java"), text(HOME / "ConfigSnapshot.java"), text(APP / "Prefs.java"), text(APP / "SettingsActivity.java")
page = text(ROOT / "src/template.html")
check("off by default, and nothing in the page's address until it is on", re.search(r'getBoolean\((?:NightPics\.KEY|"nightpics"|"nightPics"), false\)', pf) and re.search(r'nightPics\(\) \? "&(?:" \+ NightPics\.KEY \+ "|nightpics)=', pf))
check("a home that never turned it on works nothing out (no prayer times, no overlay, no other photo)", body(ma, "private boolean nightNow(").index("if (said == null) return false;") < body(ma, "private boolean nightNow(").index("DayParts.now(")
      and "if (!nightOn && nightShades.isEmpty()) return;" in ma and "return nightOn ? cfg.atNight() : cfg;" in ma)
check("the home asks at every minute, and before a start or a return draws anything", "cfg = nightTick(simple(cfg));" in body(ma, "private void updateClock(ConfigSnapshot cfg) {") and ma.count("nightPeek();") == 2)
ct = body(ma, "private boolean couchTick(ConfigSnapshot cfg) {")
check("R-638: a look made at night knows it before its first photo", ct.index("stage().night(nightOn);") < ct.index("stage().wall("))
check("the turn keeps the page: no recreate, no page built again", "recreate" not in body(ma, "private void nightSet(boolean on) {") + body(ma, "private ConfigSnapshot nightTick("))
check("a return at night never shows the bright photo first, and the backdrop is never hidden for good (3 s)", "sceneBackdrop.setAlpha(0f);" in ma and "handler.postDelayed(nightShown, 3000);" in ma)
check("the apps' tiles at 72 percent of their light", "TILE = 0x47000000" in rule and abs(1 - 0x47 / 255 - .72) < .005 and "ColorDrawable(NightPics.TILE)" in ma)
check("their own photos are measured off the UI thread, once each, and the answer kept", "new Thread(" in text(APP / "OwnDark.java") or "Executor" in text(APP / "OwnDark.java"))
night = body(page.replace("\n}\n", "\n    }\n"), "function applyNight(){")
check("never both dimmings: with it on the page's dimmer stays clear", "if(!CONFIG.nightDim || CONFIG.nightPics)" in night and night.index("CONFIG.nightPics)") < night.index("riyadhParts()"))
for w in ("row(\"صور ليلية\"",): check("one row in the settings", st.count(w) == 1)
check("the row is found by search, in the settings' tree, in both backups, and an agent can turn it", "صور ليلية" in text(APP / "SettingsHub.java") and "صور ليلية" in text(ROOT / "docs/SETTINGS-TREE.md")
      and text(HOME / "BackupRule.java").lower().count("nightpics") >= 2 and '"nightpics"' in text(APP / "SaverReceiver.java") and "nightpics" in text(ROOT / "optimize/saver.sh"))
label = body(pf, "String nightPicsLabel() {")
en = {l.split("\t")[0] for l in text(ROOT / "i18n/en/saver.tsv").splitlines()}
words = re.findall(r'"([^"]*[\u0600-\u06ff][^"]*)"', label)
check(f"the row's own line says what happens ({len(words)} of them), each with its English", len(words) == 9 and all(w in en for w in words), [w for w in words if w not in en])
for f in ("tilawah/MusicService.java", "tilawah/AdhanActivity.java", "Parental.java", "KickoffOverlay.java"):
    if (HOME / f).exists(): check(f"not touched by it: {f}", "NightPics" not in text(HOME / f))

d = ROOT / "assets/night"
listed, files = [x["file"] for x in json.loads(text(d / "night.json"))], sorted(p.name for p in d.glob("*.jpg"))
check(f"the {len(files)} bundled night photos are the listed ones, each with its credit", sorted(listed) == files and len(files) >= 4 and all(x["credit"] for x in json.loads(text(d / "night.json"))))
if not shutil.which("javac"):
    print("SKIP the rule: no javac"); sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "NightPics.java"), str(ROOT / "tests/NightPicsRun.java")], capture_output=True, text=True)
    check("NightPics compiles with no Android", r.returncode == 0, r.stderr[-800:])
    if r.returncode: sys.exit(1)
    run = lambda *a: subprocess.run(["java", "-Djava.awt.headless=true", "-cp", tmp, "sa.urtv.home.NightPicsRun", *a], capture_output=True, text=True)
    r = run(); print("\n".join(l for l in r.stdout.splitlines() if l[:4] in ("PASS", "FAIL"))); failed += r.returncode != 0
    light = {l.split()[1]: float(l.split()[2]) for l in run(*map(str, d.glob("*.jpg"))).stdout.splitlines() if l.startswith("LIGHT")}
    check("every bundled night photo is dark by the rule (0.07 at most)", len(light) == len(files) and max(light.values()) <= .07, light)
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
