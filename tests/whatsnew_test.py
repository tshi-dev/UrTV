#!/usr/bin/env python3
"""4.4 «الجديد في التحديث» (a user and the owner): a page under «حول والتحديث» with what changed for the person («جديد», «تحسّن», «انصلح»), from a small
file per version in the home's APK, and ONE offer in the home's top bar after an update. WhatsNewRule runs for real here (tests/WhatsNewRun.java) over
the real files; the offer's wiring, the page and the settings row are checked in the source. Needs javac.   python3 tests/whatsnew_test.py"""
import json, re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
ASSETS = ROOT / "android/launcher/src/main/assets/whatsnew"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
main, page, rule = read(HOME / "MainActivity.java"), read(HOME / "WhatsNewActivity.java"), read(HOME / "WhatsNewRule.java")
fn = lambda src, name: src[src.index(name):].split("\n    }\n")[0]

# ---- every version from 4.4 on has its page
def num(v): return tuple(int(x) for x in v.split("."))
versions = [v for v in re.findall(r"^## ([0-9]+(?:\.[0-9]+)+)\s*$", read(ROOT / "CHANGELOG.md"), re.M) if num(v) >= (4, 4)]
missing = [v for v in versions if not (ASSETS / f"{v}.json").is_file() and not (ASSETS / (".".join(v.split(".")[:2]) + ".json")).is_file()]
check("every version in CHANGELOG.md from 4.4 on has its page (assets/whatsnew/<version>.json, or its x.y one)", versions and not missing, (versions, missing))
check("the version the apps are built as (VERSION) has its page", any((ASSETS / f).is_file() for f in (read(ROOT / "VERSION").strip() + ".json", ".".join(read(ROOT / "VERSION").strip().split(".")[:2]) + ".json")))
files = sorted(ASSETS.glob("*.json"))
for f in files:
    d = json.loads(read(f))
    lines = [x for g in d["ar"].values() for x in g]
    words = " ".join(lines)
    check(f"{f.name}: for the person, short Saudi Arabic: no R- or F-numbers, no developer words, no build numbers",
          not re.search(r"\b[RF]-?\d+\b|#\d+|\bbuild\b|\bapk\b|\bcommit\b|\brc\d|adb|logcat|\.java|SDK|API", words, re.I), words[:200])

# ---- the rule for real
if not shutil.which("javac"):
    print("SKIP whatsnew rule: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), str(HOME / "Tr.java"), str(HOME / "DigitsText.java"),
                        str(HOME / "phone/Json.java"), str(HOME / "WhatsNewRule.java"), str(ROOT / "tests/WhatsNewRun.java")], check=True)
        out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.WhatsNewRun"] + [str(f) for f in files],
                             check=True, capture_output=True).stdout.decode("utf-8")
    v = dict(l.split(" = ", 1) for l in out.splitlines() if " = " in l)
    check("a fresh install: no offer (only remembered); an update: one offer; the next start: none; an older build: none",
          (v["fresh_install"], v["first_update_to_this"], v["update"], v["second_start"], v["downgrade"]) == ("2", "1", "1", "0", "0"))
    check("a version with no page offers nothing (only remembered); a tester's «again» offers it once", (v["no_page"], v["again"]) == ("2", "1"))
    check("the file of a version, and a patch version falls back to its x.y; nonsense has none", v["files"] == "[whatsnew/4.4.json] [whatsnew/4.4.1.json, whatsnew/4.4.json] []", v["files"])
    check("the title «الجديد في التحديث ٤.٤», the row's name, in the TV's digits", v["title"] == "الجديد في التحديث ٤.٤ / الجديد في التحديث 4.4", v["title"])
    check("the groups in their order with their titles; English falls back to the Arabic", v["ok"] == "9.9 | جديد: a1 | جديد: a2 | جديد: a3 | تحسّن: b1 | تحسّن: b2 | تحسّن: b3 | انصلح: c1 | انصلح: c2"
          and v["ok_en_falls_back"] == v["ok"], v["ok"])
    check("a file that breaks a rule is not shown at all: fewer than 8 lines, a group with no title, an address, a newer format, not JSON",
          all(v[k] == "null" for k in ("too_few", "unknown_group", "address", "newer_format", "junk")), [v[k] for k in ("too_few", "unknown_group", "address", "newer_format", "junk")])
    for i, f in enumerate(files):
        ar, en = v[f"asset{i}_ar"], v[f"asset{i}_en"]
        n = ar.count(" | ")
        check(f"{f.name}: reads whole in Arabic and English, 8 to 15 lines, all three groups", ar != "null" and en != "null" and 8 <= n <= 15
              and all(g in ar for g in ("جديد:", "تحسّن:", "انصلح:")) and "New" not in ar, (n, ar[:120]))

# ---- the offer on the home
check("the offer is decided once per process on a thread (the APK's file, the package's dates, the prefs), never on the UI thread",
      "checkWhatsNew();" in fn(main, "private boolean whatsNewAsk(") and "whatsNewAsk(show, kids, quiet)" in fn(main, "private void updateHomeNudge(boolean takeFocus)") and 'new Thread(() -> {' in fn(main, "private void checkWhatsNew()")
      and "WhatsNewRule.decide(np.getInt(WhatsNewRule.KEY, 0), BuildConfig.VERSION_CODE, DoctorOfferStore.updated(app), WhatsNewActivity.page(app, false) != null)" in main)
bar = fn(main, "private void updateHomeNudge(boolean takeFocus)")
check("in the top bar (never over the favourites), only when the bar has nothing else to ask (it waits, unseen); never in kids mode, over the adhan or the recitation, or in a setup",
      "boolean ask = whatsNewDue && !barBusy && !kids && !quiet && !sa.urtv.home.setup.SetupHold.on();" in fn(main, "private boolean whatsNewAsk(") and "show |= askWhatsNew;" in bar
      and bar.index("boolean show = askStock") < bar.index("boolean askWhatsNew = whatsNewAsk(show, kids, quiet);") < bar.index("dueNotice()"))
check("its words: «تحدّث تلفزيونك ✨ شوف وش الجديد», «شوف» opens the page, «لاحقاً» lets it go", 'S.t("تحدّث تلفزيونك ✨ شوف وش الجديد")' in bar and 'askWhatsNew ? S.t("شوف")' in bar
      and "if (nudgeIsWhatsNew) { whatsNewAnswered(); guarded(ParentalPolicy.GRID, null, S.t(\"الجديد في التحديث\"), () -> launch(new Intent(this, WhatsNewActivity.class))); return; }" in main
      and "if (nudgeIsWhatsNew) { whatsNewAnswered(); return; }" in fn(main, "private void snoozeNudge()"))
check("decided for this build the first time it shows: never again for that version, whatever the answer; it never takes the focus by itself",
      "if (ask && !whatsNewOnScreen) { whatsNewOnScreen = true; whatsNewShown(); }" in fn(main, "private boolean whatsNewAsk(") and "putInt(WhatsNewRule.KEY, BuildConfig.VERSION_CODE)" in fn(main, "private void whatsNewShown()")
      and "updateHomeNudge(false)" in fn(main, "private void checkWhatsNew()"))
check("a tester's switch: dock.sh whatsnew again|status (DockReceiver, ADB only)", 'case "sa.urtv.home.WHATSNEW":' in read(HOME / "DockReceiver.java")
      and 'whatsnew:2) case "$2" in again|status) send WHATSNEW' in read(ROOT / "optimize/dock.sh")
      and '<action android:name="sa.urtv.home.WHATSNEW" />' in read(ROOT / "android/launcher/src/main/AndroidManifest.xml"))

# ---- the page and the row
check("the page: the home's look (light or dark), the file read on a thread, lines that wrap (never cut or shrunk), ▲ ▼ scroll it; no page: no screen",
      "box = Wide.box(this);" in page and "GlassSource.behindBox(a, b.page);" in read(ROOT / "android/launcher/src/main/java/sa/urtv/home/Wide.java") and '"whatsnew-page"' in page and "setSingleLine" not in page and "setMaxLines" not in page and "setEllipsize" not in page
      and "box.scroll.requestFocus();" in page and "setFocusable(true);" in read(ROOT / "android/launcher/src/main/java/sa/urtv/home/Box.java").split("class ReadScroll")[1] and "if (p == null) { finish(); return; }" in page and "COMPLEX_UNIT_SP" in page)
check("behind OPEN_PHONE (our signature), like the backup", re.search(r'android:name="\.WhatsNewActivity"\s+android:exported="true"\s+android:permission="sa\.urtv\.home\.OPEN_PHONE"',
      read(ROOT / "android/launcher/src/main/AndroidManifest.xml")))
hub = read(APP / "SettingsHub.java")
check("the row «الجديد في التحديث» in «حول والتحديث», found by the search («وش الجديد»), in docs/SETTINGS.md",
      'row("الجديد في التحديث",' in read(APP / "SettingsActivity.java") and '"sa.urtv.home", "sa.urtv.home.WhatsNewActivity"' in read(APP / "SettingsActivity.java")
      and '{"الجديد في التحديث", UPDATE}' in hub and '"تحديث تلفزيوني", "الجديد في التحديث",' in hub and '{"وش الجديد", "الجديد في التحديث"}' in hub
      and "| حول ← الجديد في التحديث |" in read(ROOT / "docs/SETTINGS.md"))

print("FAILED: %d" % failed if failed else "all passed")
check("R-697: the page's title is in the person's language", "WhatsNewRule.title(S.tv(WhatsNewRule.NEW_IN), p.version, Digits.latin())" in (ROOT / "android/launcher/src/main/java/sa/urtv/home/WhatsNewActivity.java").read_text(encoding="utf-8"))
sys.exit(1 if failed else 0)
