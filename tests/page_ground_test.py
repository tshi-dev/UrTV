#!/usr/bin/env python3
"""R-950: the home's photo is seen behind every page of ours, as in the approved pictures 480 to 485 (the owner, 24 Dec 2026: «they don't have the backgrounds»). A page whose words all stand in the
one box takes a light veil, for the box's own face is solid; a page with words on the photo takes the lightest veil under which each of them reads, measured here over the photos we ship (SeenVeilRun).
Run: python3 tests/page_ground_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:500]))
    failed += not ok


def code(n):
    return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", (H / n).read_text(encoding="utf-8"), flags=re.S))


src = {str(p.relative_to(H)): code(p.relative_to(H)) for p in H.rglob("*.java")}
glass, wide, phone = src["GlassSource.java"], src["Wide.java"], src["PhoneActivity.java"]

# ---- which pages: every one that shows the one box
box = {n for n, s in src.items() if ("Wide.page(" in s or "Wide.box(" in s or "Box.make(" in s) and "extends Activity" in s}
print("     the pages of the one box:", ", ".join(sorted(box)))
check("the pages of the one box are found", len(box) >= 14 and "UpdateActivity.java" in box and "setup/SetupActivity.java" in box, sorted(box))
for n in sorted(box):
    s = src[n]
    check(f"{n}: the whole screen is the page, on the photo (R-1017)", "GlassSource.whole(" in s or "Wide.box(this)" in s, re.findall(r".*GlassSource\.\w+\(.*", s)[:3])
    check(f"{n}: never the strong veil, nor a ground painted on a view nobody sees", "GlassSource.page(" not in s and "getBackground()" not in s)
check("words on the photo itself have the settings pages' veil; a small question keeps its solid face", "GlassSource.whole(a, b.page);" in wide and "paint(a, root, l, pageScrim(a, l), true);" in glass.split("Look whole(Activity a, View root)")[1][:200]
      and "Box.make(a, Wide.face(a, look)" in src["Ask.java"] and "GlassStyle.over(look.dialog, look.base)" in wide)
check("the phone's page: one question in its box, or words on the photo itself, each with its own veil", "if (photo == 1) GlassSource.behindBox(this, ground); else GlassSource.page(this, ground);" in phone)
app = (ROOT / "android/app/src/main/java/sa/urtv/screensaver/SeenVeil.java").read_text(encoding="utf-8")
check("both apps have the same rule", app.replace("package sa.urtv.screensaver;", "package sa.urtv.home;") == (H / "SeenVeil.java").read_text(encoding="utf-8"))
check("a new TV has no photo of the home yet: Riyadh, which comes with the app, read on the same thread and as small as the home's own",
      'open("scenes/saudi/riyadh-glass.jpg")' in glass and (ROOT / "android/launcher/src/main/assets/scenes/saudi/riyadh-glass.jpg").is_file() and "inSampleSize = 4" in glass
      and glass.index("b = riyadh(app)") > glass.index("new Thread(new Runnable() {") and glass.count("riyadh(app)") == 1)

# ---- the words read
d = tempfile.mkdtemp()
try:
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", d, str(ROOT / "tests/SeenVeilRun.java"), str(H / "SeenVeil.java"), str(H / "GlassStyle.java")], capture_output=True, text=True)
    photos = sorted((ROOT / "assets/backgrounds").glob("*.jpg")) + sorted((ROOT / "photos").glob("*.jpg"))[::9]
    out = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", d, "sa.urtv.home.SeenVeilRun", *map(str, photos)], capture_output=True, text=True) if c.returncode == 0 else c
    rows = [(m[0], m[1], float(m[2]), float(m[3])) for m in re.findall(r"^(\S+) (\S+) veil=(\S+) words=(\S+)$", out.stdout, re.M)]
    check(f"the veil is worked out for each photo and look ({len(rows)} of them, {len(photos)} photos)", photos and len(rows) == 18 * (len(photos) + 3), out.stderr or len(rows))
    real = [r for r in rows if not r[0].startswith("plain")]
    low = min(real, key=lambda r: r[3], default=("", "", 0, 0))
    check("every word on the photo itself reads at 4.5 to 1 over its worst pixel", low[3] >= 4.5, low)
    dark = [r for r in rows if r[1] == "glass-dark" and r[0] == "plain-000000"]
    check("over a black photo the soft dark is still slate, not black (R-528: it was 14,17,18)", dark and 0x1E * dark[0][2] >= 22, dark)
    soft = sorted(r[2] for r in real if r[1] == "glass-dark")
    check("and the photo is seen: in the soft dark at least twice as much of it as before (0.92) over the middle photo", soft and soft[len(soft) // 2] <= 0.84, soft)
    print("     the soft dark's veil over our photos: from %.2f to %.2f, the middle one %.2f" % (soft[0], soft[-1], soft[len(soft) // 2]) if soft else "")
finally:
    shutil.rmtree(d, ignore_errors=True)

print("page ground:", "all good" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
