#!/usr/bin/env python3
"""docs/design/LAYOUT.md, the launcher's and the settings' side (the page's is tests/frost_layout.test.mjs; the emulator's is the «Layout shots»
workflow, .github/layout/measure.py):

  §1 one grid: twelve columns of 114 and gutters of 28 between x 122 and 1798; the header, the classic cards, «كنبة»'s side column and strip,
     and the dock on its edges; the strip beside the column starts at the fourth column;
  §2 a row of cards ends 32 px above the dock (the strip lay over the tray);
  §5 the dock's focus 1.10, at least 12 px inside the tray; the focused name readable in light; every tile an edge; the shape never changes on focus;
  §6 the settings' list fades at an edge with more beyond it; the big clock is dark glass on the light veil.
"""
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += 0 if ok else 1


def read(p):
    return p.read_text(encoding="utf-8")


main, card, side, frost, probe = (read(HOME / f) for f in ("MainActivity.java", "HomeCard.java", "SideCards.java", "CardFrost.java", "LayoutProbe.java"))
settings, paint, couch = (read(APP / f) for f in ("SettingsActivity.java", "GlassPaint.java", "CouchStyle.java"))

# §1, §2, §5: the numbers, by running them
if not shutil.which("javac"):
    print("SKIP the grid's numbers: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp] + [str(HOME / f) for f in ("HomeGrid.java", "FavBar.java", "CardBox.java")]
                       + [str(ROOT / "tests/LayoutGridRun.java")], check=True)
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.LayoutGridRun"], check=True, capture_output=True).stdout.decode().split("\n")
    g = [int(x) for x in out[0].split()[1:]]
    check("§1 the edge is 122, the content 1676 wide, twelve columns of 114 and gutters of 28 fill it exactly", g[:3] == [122, 1676, 1676] and g[5] == 1798, g)
    check("§1 a card is three columns (398); the fourth column starts at 548", g[3] == 548 and g[4] == 398, g)
    for line in out[1:]:
        p = line.split()
        if p and p[0] == "strip":
            h, beside, l, r, bottom, dock = (int(x) for x in p[1:])
            k = h / 1080
            want = (round(548 * k), round(1798 * k)) if beside else (round(122 * k), round(1798 * k))
            check(f"§1 {h}p strip {'beside the side column' if beside else 'alone'}: x {l} to {r} on the grid", abs(l - want[0]) <= 1 and abs(r - want[1]) <= 1, (l, r, want))
            check(f"§2 {h}p strip ends at least 32 px (1080p) above the dock's top", dock - bottom >= round(32 * k) - 1, (bottom, dock))
        if p and p[0] == "focus":
            check(f"§5 {p[1]}p the focused tile stays at least 12 px (1080p) inside the tray, at the sides and the top", int(p[2]) >= 12 and int(p[3]) >= 12, p)

# §8: no placeholder ever: an app with no picture of its own is its monogram, everywhere an app's art is drawn
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "Monogram.java"), str(ROOT / "tests/MonogramRun.java")], check=True)
        got = dict(l.split("\t", 1) for l in subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.MonogramRun"], check=True, capture_output=True).stdout.decode("utf-8").splitlines())
    want = {"الجزيرة": "ج", "شاهد": "ش", "Netflix": "N", "youtube": "Y", "  9Now": "9", "": "•", "★ Fav": "F", "ال": "ا", "قناة الأخبار": "ق"}
    check("§8 the monogram's letter: the first letter (after «ال»), upper case in Latin, a digit kept, never «؟» or empty", all(got.get(k) == v for k, v in want.items()), got)
    check("§8 a wide tile carries the name under the letter, a square the letter alone", got.get("wide") == "true\tfalse", got.get("wide"))
check("§4 the frost costs nothing per frame (the perf review): no clipPath, the backdrop a BitmapShader under drawRoundRect, no poll while the home is behind an app, no bitmap of its own",
      "c.clipPath(" not in frost and "new android.graphics.BitmapShader(backdrop" in frost and "c.drawRoundRect(box, radius, radius, photo);" in frost
      and "if (frost != null) frost.pause();" in card and "if (frost != null) frost.resume();" in card and "if (frost != null) frost.pause();" in side
      and "Bitmap.createBitmap" not in frost)
art = read(HOME / "AppArt.java")
check("§8 the system's robot is never drawn: a bare app (no icon, no banner) or one whose icon is the default is its monogram in the dock, the glass bar, «كل التطبيقات» and every list of apps",
      "if (banner == null && (AppArt.bare(ri) || AppArt.isDefault(pm, ri.loadIcon(pm)))) return monogramApp(a);" in main
      and "AppArt.monogram(this, a.label, size, size, lightNow)" in main and "AppArt.monogram(this, it.label, size, size, light)" in read(HOME / "AllAppsActivity.java")
      and all("AppArt.icon(" in read(HOME / f) and "getApplicationIcon(pkg)" not in read(HOME / f) for f in ("DockActivity.java", "ParentalActivity.java", "PhoneApps.java", "IconEditorActivity.java"))
      and "AppArt.icon(" in read(HOME / "SuggestedAppsActivity.java") and "pm.getDefaultActivityIcon()" in art and "ai.applicationInfo.icon == 0" in art)
check("§8 the layout check fails a run on a dock tile drawn from the default icon; the shots' stub apps carry their own icons and banners, and one has none on purpose",
      'LayoutProbe.tile(i, a.monogram ? "monogram"' in main and 'w == "default"' in read(ROOT / ".github/layout/measure.py")
      and 'android:banner="@drawable/banner"' in read(ROOT / ".github/layout/stubs.sh") and ':-"; do' in read(ROOT / ".github/layout/stubs.sh"))
check("§4 a card hugs its content, measured on every card (the same space above its first line and under its last, within 4) and a run fails otherwise",
      "function cardPads(){" in read(ROOT / "src/template.html") and "abs(top - bottom) <= 4" in read(ROOT / ".github/layout/measure.py") and (ROOT / ".github/layout/require").is_file())
check("§7 the big clock's contrast, measured as the screen shows it (PixelCopy, its glyph mask), fails a run under 3:1",
      "android.view.PixelCopy.request(" in probe and "Bitmap digitMask()" in read(HOME / "SceneClock.java") and "clock >= 3" in read(ROOT / ".github/layout/measure.py"))
check("§1 the header (greeting, buttons' panel) on the grid's edges, the panel's own edge (4 dp round its buttons) on it",
      "lp(-1, -2, Gravity.TOP, bar(HomeGrid.EDGE), dp(36), bar(HomeGrid.EDGE), 0)" in main and "barLp.setMarginEnd(dp(4));" in main)
check("§1 the classic cards on the grid's edge, not 48 dp", "Dir.rtl() ? bar(HomeGrid.EDGE) : 0, dp(84), Dir.rtl() ? 0 : bar(HomeGrid.EDGE)" in main)
check("§1 «كنبة»'s side column: the grid's first three columns, down to the dock's gap; the strip placed beside it from the grid's left",
      "X = HomeGrid.EDGE, W = HomeGrid.SIDE_COLS * HomeGrid.COL + (HomeGrid.SIDE_COLS - 1) * HomeGrid.GUTTER" in side and "HomeGrid.shelf(d, h)" in side
      and "sideCards != null && sideCards.on()" in main and "params.leftMargin = b[3];" in card)
check("§4 the cards are frosted: the page told (#frost=1 and its 1080p unit), the glass drawn behind the cards' page and the side column, in the cards' material, from the backdrop blurred once",
      '"&frost=1&u="' in card and "CardFrost.behind(web)" in card and "CardFrost.behind(web)" in side and "GlassStyle.material(GlassSource.lookName(c), GlassSource.light(c), GlassStyle.CARDS)" in frost
      and "GlassSource.backdropKnown()" in frost and "createBlur" not in frost and "RenderEffect" not in frost)
check("§5 the dock's focus is 1.10 (the ring's and the zoom's)", re.search(r"FOCUS_SCALE = 1\.10f", read(HOME / "FavBar.java")) and re.search(r"ZOOM_SCALE = 1\.10f", read(HOME / "FavBar.java")))
check("§5 the focused name under the tray: the light's ink with a white halo in light, white with a dark one in dark (4.4 «صور ليلية»: the soft ink at night)",
      "zoomName.setTextColor(light || nightOn ? palette().ink : Color.WHITE);" in main and "if (zoomName != null) zoomLabel(light);" in main)
check("§5 every dock tile has an edge, recoloured with the light", "card.setForeground(edge);" in main and "for (GradientDrawable e : tileEdges)" in main)
check("§5 the shape never changes on focus: a row's focused and resting fills have the one radius (GlassPaint.tile, CouchStyle.card)",
      "s.addState(new int[] {android.R.attr.state_focused}, focused(c, l, radiusDp));\n        s.addState(new int[] {}, panel(c, l, radiusDp));" in paint
      and "round(WHITE, radius)" in couch and "round(selected, radius)" in couch and "round(rest, radius)" in couch)
check("§6 the settings' list fades at an edge with more beyond it (every style: the one scroll view)", "scroll.setVerticalFadingEdgeEnabled(true);" in settings and "scroll.setFadingEdgeLength(dp(56));" in settings)
pages = {n: read(APP / f"{n}.java") for n in ("AppearanceActivity", "LeaguesActivity", "PhotoPacksActivity")}; ui = read(HOME / "tilawah/Ui.java")
check("R-1576 a long list goes out softly where there is more (the looks, leagues, photo packs, suggested apps, recitation's lists), and a weak TV keeps the plain edge",
      all("WideBox.fade(scroll);" in s for s in pages.values()) and "setVerticalFadingEdgeEnabled(!Prefs.lowRam(" in read(APP / "WideBox.java") and "scroll.setVerticalFadingEdgeEnabled(!Ram.low(this));" in read(HOME / "SuggestedAppsActivity.java")
      and all("Ui.fade(list);" in read(HOME / f"tilawah/{n}.java") for n in ("AdhanActivity", "MainActivity", "RowScreen")) and "setVerticalFadingEdgeEnabled(!sa.urtv.home.Ram.low(" in ui)
check("R-1576 the row the remote stands on is clear of the fade, and a first heading comes back with its first row",
      "soft = list.getVerticalFadingEdgeLength()" in ui and "(at < list.getCount() - 1 ? soft : 0)" in ui and "(at > 0 ? soft : 0)" in ui and "list.setSelectionFromTop(1, " in ui)
check("§7 the big clock's digits follow the picture behind them (a pale sky: solid ink; a night sky: an opaque near-white frost), opaque, in both lights",
      "dark ? ink() : frost(false)" in read(HOME / "SceneClock.java") and "fill.setAlpha(0xFF);" in read(HOME / "SceneClock.java")
      and "scenes.light(light)" in main and "photoClock.light(light)" in main)
bar = read(HOME / "PillBar.java")
check("R-1391: the buttons' panel ends on the grid's own edge, as the cards under it: the air after the last button (its margin, the shut ones') does not push it in, in both directions",
      "if (couch == null) setTranslationX(Dir.rtl() ? -air() : air());" in bar and "Dir.rtl() ? v.getLeft() : getWidth() - v.getRight()" in bar and "barLp.setMarginEnd(dp(4));" in main)
check("the layout check's lines are a debug build's only, positions only", "if (!BuildConfig.DEBUG" in probe and "if (BuildConfig.DEBUG) {   // docs/design/LAYOUT.md's check" in main
      and "if (BuildConfig.DEBUG) scroll.getViewTreeObserver().addOnGlobalFocusChangeListener(this::probeFocus);" in settings)
print("all passed" if not failed else f"{failed} failed")
sys.exit(1 if failed else 0)
