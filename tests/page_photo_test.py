#!/usr/bin/env python3
"""4.5: a photo behind every new page (the owner, 24 Dec 2026), clearly there, and every word on it easy to read. The veil is worked out from the photo itself (PageVeil): it runs here over photos we
ship, a white one, a black one and a grey one, in every look, light and dark, and the lowest contrast of any word over any pixel is measured (PageVeilRun). The photo is the one the home shows,
read off the UI thread, and never the family's own while guests are in the house (PageGround, GlassSource). Run: python3 tests/page_photo_test.py"""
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
    p = H / n
    return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", p.read_text(encoding="utf-8"), flags=re.S)) if p.is_file() else ""


ground, veil, mini, glass = code("PageGround.java"), code("PageVeil.java"), code("MiniPage.java"), code("GlassSource.java")
pages = {n: code(n + ".java") for n in ("KhatmaActivity", "KidsTimeActivity", "EidActivity", "RamadanActivity", "GuestsActivity", "TurnActivity")}

# ---- which pages, and what stands on them
for n, s in pages.items():
    check(f"{n}: the home's photo stands behind it (R-828)", "boolean onPhoto() { return true; }" in s and "GlassSource.page(" not in s)
    check(f"{n}: its boxes have the fill that hides four fifths of the photo, none the thin one of a page with no photo", "look.panel" not in s and "0x16FFFFFF" not in s and "0x1414161A" not in s,
          re.findall(r".*look\.panel.*", s)[:3])
check("the pages of 4.4 are as they were", "boolean onPhoto() { return false; }" in mini and "} else look = GlassSource.page(this, root);" in mini and "ground != null ? PageVeil.box(look) : look.light ? 0x1414161A : 0x16FFFFFF" in mini)
for n, words in {"EidActivity": "شوفها من الحين", "GuestsActivity": "واي فاي الضيوف"}.items():
    check(f"{n}: a few words between its boxes have a ground of their own", re.search(r'plate\(text\(S\.t\("' + words, pages[n]))
check("Ramadan's faint picture (it is off) stands on a ground, not on the photo", "back.addView(shot.view" in pages["RamadanActivity"] and "root.addView(shot.view" not in pages["RamadanActivity"])

# ---- where the photo comes from
check("the photo is read on a thread of its own, never by the page", 'new Thread(() -> {' in ground and '"page-ground").start();' in ground and ground.count("decodeFile(") == 1 and ground.count("read(app, had)") == 1
      and "a.isDestroyed()" in ground)
check("a family's own photo is not shown while guests are in the house, in the first picture or after it", "own && Guests.on(c) ? 0 :" in ground and "!(s.own && Guests.known())" in ground
      and 'startsWith("own:")' in glass)
check("with no photo of the home yet there is one of ours, and it is in the app", "scenes/saudi/riyadh.jpg" in ground and (ROOT / "android/launcher/src/main/assets/scenes/saudi/riyadh.jpg").is_file())
check("the home's photo is kept beside its backdrop, once for each photo, off the UI thread as that one", glass.count("keep(c, photo);") == 1 and glass.index("keep(c, photo);") > glass.index("static void update(")
      and "f.isFile() && photo(c).isFile()) return;" in glass and 'photo(c).getPath() + ".tmp"' in glass)
check("it is small: 960 x 540, two bytes a pixel, and let go with the page", "PHOTO_W = 960, PHOTO_H = 540" in glass and "RGB_565" in ground and "WeakReference<Shot> last" in ground)

# ---- the khatma's page: wide and calm (R-829)
k = pages["KhatmaActivity"]
more = k[k.index("private void more()"):k.index("private void askGoal()")] if "private void more()" in k else ""
grid = k[k.index("private void grid()"):k.index("private void whole()")] if "private void grid()" in k else ""
check("the khatma: three rows of ten over the whole width, and one box under them as wide", "COLS = 10" in k and "WIDE = 1920 - 2 * EDGE" in k and "at(WIDE, FOOT_H" in grid and "ScrollView" not in grid.replace("HorizontalScrollView", ""))
check("the khatma: two buttons there, a third only while a press can be taken back", grid.count("= side(") == 3 and 'undo.setVisibility(back == null ? View.GONE : View.VISIBLE);' in k, grid.count("= side("))
check("the khatma: what is rare is behind one of them, and what takes away asks once more", all(w in more for w in ('S.t("إلى متى")', "وزّعوا الباقي على الأسماء", 'S.t("من جوالكم")', 'S.t("إنهاء الختمة")', "askStop()")) and ".warn()" in more, more)
check("the khatma: ▲ from the box goes back to the part it came from, and ◀ ▶ stay in the box", "r.setNextFocusUpId(tiles[at].getId());" in k and "end.setNextFocusLeftId(end.getId());" in k)

# ---- the sheet of the watching time (R-830)
manifest = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
sheet = manifest[manifest.index('android:name=".WatchTimeActivity"'):]
styles = (ROOT / "android/launcher/src/main/res/values/styles.xml").read_text(encoding="utf-8")
own = re.search(r'<style name="Sheet\.Translucent" parent="@android:style/Theme\.Translucent\.NoTitleBar\.Fullscreen">(.*?)</style>', styles, re.S)
check("the watching time's sheet: its white box is the focus, with no green line of the system's around it (R-830)",
      'android:theme="@style/Sheet.Translucent"' in sheet[:sheet.index("/>")] and own and '<item name="android:defaultFocusHighlightEnabled">false</item>' in own[1])
check("the guests' page: in the large font too its last row stands whole on the screen", "rowH = big > 1.05f ? 64 : ROW_H;" in pages["GuestsActivity"] and "row(ROW_H" not in pages["GuestsActivity"])

moon = code("WatchOver.java")
check("the moon's page: its words end before the arc and the moon at its foot, in English and the large font too", "UNDER = 890" in moon and "if (over && wide > ui.px(UNDER)) {" in moon and "ui.fit(line, ui.px(over ? 1120 : 1500));" in moon)

# ---- the words read
d = tempfile.mkdtemp()
try:
    run = [str(ROOT / "tests/PageVeilRun.java"), str(H / "PageVeil.java"), str(H / "GlassStyle.java")]
    c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", d, *run], capture_output=True, text=True)
    photos = sorted((ROOT / "assets/backgrounds").glob("*.jpg")) + sorted((ROOT / "photos").glob("*.jpg"))[::9]
    out = subprocess.run(["java", "-cp", d, "sa.urtv.home.PageVeilRun", *map(str, photos)], capture_output=True, text=True) if c.returncode == 0 else c
    rows = [(m[0], *map(float, m[1:])) for m in re.findall(r"^(\S+ \S+) bare=(\S+) boxed=(\S+) words=(\S+) boxes=(\S+)$", out.stdout, re.M)]
    check(f"the veil is worked out for each photo and look ({len(rows)} of them)", len(rows) == 18 * (len(photos) + 3), out.stderr or len(rows))
    check("every word on the photo itself reads at 4.5 to 1 over its worst pixel", rows and min(r[3] for r in rows) >= 4.5, min(rows, key=lambda r: r[3], default=""))
    check("every word in a box too, also on the part that is done", rows and min(r[4] for r in rows) >= 4.5, min(rows, key=lambda r: r[4], default=""))
    check("and the photo is clearly there: under the boxes more than half of it, in every look", rows and max(r[2] for r in rows) <= 0.5, max(rows, key=lambda r: r[2], default=""))
finally:
    shutil.rmtree(d, ignore_errors=True)

print("page photo:", "all good" if not failed else f"{failed} FAILED")
sys.exit(1 if failed else 0)
