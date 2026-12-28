#!/usr/bin/env python3
"""4.5 «العيدية», the hidden cards of an Eid's day: what the cards do (EidGifts, run as it is by tests/EidGiftsRun.java), and what is promised beside it: no money, no network, no log, in no
backup and no report, that day's only, only from the greeting, never for guests, a child's mode opens cards and writes none, and nothing on its page runs on.   Run: python3 tests/eid_gifts_test.py"""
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
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


def code(p):
    s = re.sub(r"/\*.*?\*/", "", Path(p).read_text(encoding="utf-8"), flags=re.S)
    return re.sub(r"(?m)(^|[\s;{})])//.*$", r"\1", s)
def body(text, head):
    i = text.index(head)
    j, n = text.index("{", i), 0
    for k in range(j, len(text)):
        n += {"{": 1, "}": -1}.get(text[k], 0)
        if n == 0: return text[i:k + 1]


rule, page, home = code(HOME / "EidGifts.java"), code(HOME / "EidGiftsActivity.java"), code(HOME / "EidHome.java")
check("no Android in the rule", "import android" not in rule)
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "EidGifts.java"), str(ROOT / "tests/EidGiftsRun.java")], check=True)
        r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.EidGiftsRun"], capture_output=True, encoding="utf-8")
        print(r.stdout, end="")
        lines = r.stdout.splitlines()
        failed += sum(l.startswith("FAIL") for l in lines)
        check("every case ran", r.returncode == 0 and len(lines) > 40, (r.returncode, len(lines), r.stderr[-400:]))
else:
    print("SKIP the cards themselves: no javac here")

# ---- just for fun: nothing goes out, nothing stays
both = rule + page
out = re.findall(r"HttpURL\w*|new URL\(|https?://|Socket|DownloadManager|WebView|Log\.\w\(|printStackTrace|System\.(?:out|err)|sendBroadcast|\.call\(|ACTION_SEND|billing|BillingClient", both)
check("no network, no log, no payment, nothing told to another app", not out, out)
check("the cards are in a file of their own", 'PREFS = "eid_gifts"' in page and set(re.findall(r"getSharedPreferences\((\w+)", page)) == {"PREFS"})
takers = [p.name for p in list(HOME.rglob("*.java")) + list((ROOT / "android/app/src/main/java").rglob("*.java")) if p.name != "EidGiftsActivity.java" and "eid_gifts" in code(p)]
check("no backup, report or other page takes them", not takers, takers)
check("it reads that day's cards only", "EidGifts.read(prefs(this).getString(KEPT, \"\"), day)" in page and "today() != day" in body(page, "protected void onResume()"))
forget = body(page, "static void forget(")
check("the home takes the cards of another day away, once a day and off the UI thread", "remove(KEPT)" in forget and re.search(r"day != swept.*swept = day;.*io\(\)\.execute\(\(\) -> EidGiftsActivity\.forget\(a, day\)\)", home) is not None, forget)
check("and does it before it looks whether it is an Eid at all", home.index("EidGiftsActivity.forget") < home.index("if (now.what == EidRule.NONE "))

# ---- who
manifest = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
entry = manifest[manifest.index('android:name=".EidGiftsActivity"'):].split("/>")[0]
check("its page opens from the home only", 'android:exported="false"' in entry and "intent-filter" not in entry, entry)
opened = [p.name for p in HOME.rglob("*.java") if "EidGiftsActivity.open(" in code(p) or "EidGiftsActivity.class" in code(p) and p.name != "EidGiftsActivity.java"]
check("the owner has not said yes to this page: no button, no way in, and off in the manifest (28 Dec 2026)", "static final boolean OFFERED = false;" in rule and 'android:enabled="false"' in entry
      and "EidGifts.OFFERED && w.n > 0" in home and home.count("EidGiftsActivity.open(") == 1 and "if (EidGifts.OFFERED && now != null && screen != null) EidGiftsActivity.open(" in home, entry)
check("and from the greeting only", opened == ["EidHome.java"], opened)
check("the button is there on the days, not for guests, and for a child's mode only when cards are hidden", "w.n > 0 && !Guests.on(a) && (!host.kids() || EidGiftsActivity.hidden(a))" in home)
check("guests do not see the page either", "Guests.on(this)" in body(page, "protected void onResume()"))
create = body(page, "protected void onCreate(")
check("a child's mode opens cards and writes none", "if (kids && !box.hidden) { finish(); return; }" in create and "Go go = kids ? null" in page
      and 'getBooleanExtra("kids", true)' in create and "EidGiftsActivity.open(a, now, screen.dark, host.kids())" in home)
for n in ("GuestsRule.java",):
    a, b = (HOME / n).read_text(encoding="utf-8"), (ROOT / "android/app/src/main/java/sa/urtv/screensaver" / n).read_text(encoding="utf-8")
    check("both guests' rules know the page", all('{"page:EidGiftsActivity", HIDDEN' in x for x in (a, b)))

# ---- calm
runs = re.findall(r"INFINITE|setRepeat\w+|ObjectAnimator|ValueAnimator|RenderEffect|BlurMask\w+|setShadowLayer|postDelayed|Timer\b|MediaPlayer|SoundPool", page)
check("nothing on it runs on, blurs or sounds: a card turns over once", not runs and page.count(".animate()") == 2, runs)
check("its photo is read off the UI thread", "io.execute(() -> { final android.graphics.Bitmap p = EidPhotos.ours(" in create)
check("a long press or Menu writes the grown-up's own words, while they are written", "if (box.hidden) return false; own(this)" in page and "KEYCODE_MENU" in page and "!box.hidden" in body(page, "public boolean onKeyUp("))
check("new cards are asked about first", ".safe().show()" in body(page, "private void again()"))

sys.exit(1 if failed else 0)
