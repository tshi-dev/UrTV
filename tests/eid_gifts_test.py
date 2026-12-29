#!/usr/bin/env python3
"""4.5 «العيدية», the hidden cards of an Eid's day: what the cards do (EidGifts, run as it is by tests/EidGiftsRun.java), and what is promised beside it: no money, no network, no log, in no
backup and no report, that day's only, only from the greeting and from the Eid's page in the settings, never for guests, a child's mode opens cards and writes none, a closed envelope tells
nothing of its card, and nothing on its page runs on (the envelopes: EidEnvelope, the moment one opens: EidOpening).   Run: python3 tests/eid_gifts_test.py"""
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
paper, moment, settings = code(HOME / "EidEnvelope.java"), code(HOME / "EidOpening.java"), code(HOME / "EidActivity.java")
greeting = code(HOME / "EidScreen.java")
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
both = rule + page + paper + moment
out = re.findall(r"HttpURL\w*|new URL\(|https?://|Socket|DownloadManager|WebView|Log\.\w\(|printStackTrace|System\.(?:out|err)|sendBroadcast|\.call\(|ACTION_SEND|billing|BillingClient", both)
check("no network, no log, no payment, nothing told to another app", not out, out)
check("the cards are in a file of their own", 'PREFS = "eid_gifts"' in page and set(re.findall(r"getSharedPreferences\((\w+)", page)) == {"PREFS"})
takers = [p.name for p in list(HOME.rglob("*.java")) + list((ROOT / "android/app/src/main/java").rglob("*.java")) if p.name != "EidGiftsActivity.java" and "eid_gifts" in code(p) or p.name in ("EidEnvelope.java", "EidOpening.java") and "Preferences" in code(p)]
check("no backup, report or other page takes them", not takers, takers)
check("it reads that day's cards only", "EidGifts.read(prefs(this).getString(KEPT, \"\"), day, getIntent().getLongExtra(\"first\", 0))" in page and "today() != day" in body(page, "protected void onResume()"))
forget = body(page, "static void forget(")
check("the home takes the cards of a day gone by away, once a day and off the UI thread", "EidGifts.gone(" in forget and "remove(KEPT)" in forget and re.search(r"day != swept.*swept = day;.*io\(\)\.execute\(\(\) -> EidGiftsActivity\.forget\(a, day\)\)", home) is not None, forget)
check("and does it before it looks whether it is an Eid at all", home.index("EidGiftsActivity.forget") < home.index("if (now.what == EidRule.NONE "))

# ---- who
manifest = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
entry = manifest[manifest.index('android:name=".EidGiftsActivity"'):].split("/>")[0]
check("its page opens from the home only", 'android:exported="false"' in entry and "intent-filter" not in entry, entry)
opened = [p.name for p in HOME.rglob("*.java") if "EidGiftsActivity.open(" in code(p) or "EidGiftsActivity.class" in code(p) and p.name != "EidGiftsActivity.java"]
check("and from the greeting and the Eid's page in the settings only", sorted(opened) == ["EidActivity.java", "EidHome.java"], opened)
check("each by a press, never by itself", home.count("EidGiftsActivity.open(") == 1 and settings.count("EidGiftsActivity.open(") == 1 and len(re.findall(r"(?<!void )gifts\(\)", settings)) == 1 and "r.setOnClickListener(v -> gifts());" in settings
      and "public void gifts() { if (now != null && screen != null) EidGiftsActivity.open(" in home and home.count("gifts()") == 1 and len(re.findall(r"\.gifts\(\)", greeting)) == 1 and re.search(r"-> [^;\n]*\.gifts\(\)", greeting) is not None)
check("the settings ask what the greeting asks: not for guests, and a child's mode only when cards are hidden", "final boolean gifts = !Guests.on(this) && (!Parental.state(this).kids || EidGiftsActivity.hidden(this));" in settings
      and settings.index("if (gifts) {") < settings.index("v -> gifts()") and "Parental.state(this).kids);" in body(settings, "private void gifts()"))
check("the button is there on the days, not for guests, and for a child's mode only when cards are hidden", "w.n > 0 && !Guests.on(a) && (!host.kids() || EidGiftsActivity.hidden(a))" in home)
check("guests do not see the page either", "Guests.on(this)" in body(page, "protected void onResume()"))
create = body(page, "protected void onCreate(")
check("a child's mode opens cards and writes none", "if (kids && !box.hidden) { finish(); return; }" in create and "Go go = kids ? null" in page
      and 'getBooleanExtra("kids", true)' in create and "EidGiftsActivity.open(a, now, screen.dark, host.kids())" in home)
for n in ("GuestsRule.java",):
    a, b = (HOME / n).read_text(encoding="utf-8"), (ROOT / "android/app/src/main/java/sa/urtv/screensaver" / n).read_text(encoding="utf-8")
    check("both guests' rules know the page", all('{"page:EidGiftsActivity", HIDDEN' in x for x in (a, b)))

# ---- hidden is hidden
dress = body(page, "void dress()")
check("a closed envelope is drawn without its card: no words, no other look, and none for a screen reader", "shut() || card.isEmpty() ? null : words(card)" in dress and 'now = shut() ? "shut" : "=" + card' in dress
      and 'shut() ? S.t("افتحه") : card.isEmpty()' in dress and "return box.hidden && !box.open[i];" in body(page, "private boolean shut()"))
says = [m for m in re.findall(r"[^\n]*(?:setContentDescription|setTooltip\w*|setHint|\bsaid\(|\bwords\()[^\n]*", page) if "box.cards" in m or "said(card)" in m]
check("what is on a card is said by an open one and by the moment itself only", len(says) == 2 and "shut() ?" in says[1], says)
press = body(page, "private void press(")
check("kept before it is seen: a power cut in the middle leaves it open, not closed", 0 < press.index("keep(box.open(c.i))") < press.index("show(c,") and "keep(" not in body(page, "private void show("))
check("one press, one envelope: while one is large nothing under it hears a key", press.lstrip().split("\n")[1].strip().startswith("if (opening != null) return;")
      and "opening != null && opening.key(e) || super.dispatchKeyEvent(e)" in body(page, "public boolean dispatchKeyEvent("))
key = body(moment, "boolean key(")
check("the finger still on OK does not close it: a new press does, once the card has been seen; Back at any time", "e.getRepeatCount() == 0) down = leave || ready()" in key and "&& down && !e.isCanceled()" in key
      and "return up &&" in body(moment, "boolean ready()"))

# ---- calm
drawn = page + paper + moment + rule
runs = re.findall(r"INFINITE|setRepeat\w+|ObjectAnimator|ValueAnimator|RenderEffect|BlurMask\w+|setShadowLayer|postDelayed|Timer\b|Choreographer|MediaPlayer|SoundPool|ToneGenerator|playSoundEffect", drawn)
check("nothing on it runs on, blurs or sounds", not runs, runs)
pieces = body(moment, "private static final class Pieces")
check("the gold draws itself again only while it falls", len(re.findall(r"postInvalidate|[^t]invalidate\(", moment)) == 3 and "if (!still) { if (t < EidGifts.FALL_MS) postInvalidateOnAnimation(); else still = true; }" in pieces, pieces[-300:])
check("without movement (animations off, a TV with little memory) it stands as it ends", "moves = AdKit.moves(this) && Ram.memory(this) != Ram.LOW;" in create and "if (moves && !now) { animate()" in page
      and re.search(r"if \(!moves\) \{[^}]*gold\.lie\(\); up\(\); return; \}", body(moment, "void open(")) is not None and "if (move) {" in page and "if (moves) o.animate()" in page)
check("its photo is read off the UI thread", re.search(r"io\.execute\(\(\) -> \{ final Bitmap p = EidPhotos\.ours\(", create) is not None)
outside = re.sub(r"io\.execute\(\(\) -> \{.*?\n( *)\}\);", "", page, flags=re.S)
check("every envelope is drawn once, off the UI thread, and not again at each frame", not re.search(r"EidEnvelope\.(?:draw|empty|back|front|shut|card)\(|new EidOpening\.Parts", outside) and "EidEnvelope.draw(" in dress and "if (now.equals(shown)" in dress
      and not re.search(r"new (?:Paint|Path|Rect|RectF|\w*Gradient)\b|createBitmap", body(page, "protected void onDraw(") + pieces[pieces.index("void onDraw("):]), re.findall(r"EidEnvelope\.\w+\(", outside))
check("no memory for its pictures: a plain envelope, not a crash", page.count("catch (OutOfMemoryError e)") == 2)
check("they are let go with the page", "opening.end()" in body(page, "protected void onDestroy()") and "e.face = null" in body(page, "protected void onDestroy()") and "removeAllViews();" in body(moment, "void end()"))
names = re.findall(r'"([^"]+)"', body(paper, "static String name("))
rows = re.findall(r"(?:peaks|small|large) = \{([^}]*)\}", body(paper, "private void asiri()"))
check("red and green are never beside each other in a pattern (the owner's rule)", len(rows) == 3 and not [r for r in rows for c in [r.split(", ")] for i in range(len(c)) if {c[i], c[i - 1]} == {"red", "green"}], rows)
check("eight patterns, each with its own name", len(names) == len(set(names)) == 8 and len(re.findall(r"0xFF[0-9A-F]{6}", re.search(r"BASE = \{([^}]*)\}", paper)[1])) == 8, names)
check("a long press or Menu writes the grown-up's own words, while they are written", "if (box.hidden) return false; own(this)" in page and "KEYCODE_MENU" in page and "!box.hidden" in body(page, "public boolean onKeyUp("))
check("new cards are asked about first", ".safe().show()" in body(page, "private void again()"))

sys.exit(1 if failed else 0)
