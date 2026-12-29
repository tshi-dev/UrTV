#!/usr/bin/env python3
"""4.4 beta 2 the full look «tvOS» on the home (the owner approved docs/mockups/tvos-preset/ and the joint full-look proposal): the preset «tvOS»
(after «كنبة»: the layout tvos, the photos, the plain clock, the tvOS bar, the tvOS settings screen; the rest the person's own); the layout tvos
only through it. 22 December 2026 (docs/design/LAYOUT.md §11, three approved pictures): the row of cards over the bar became one large card on the
photo, in turns; its numbers are tests/tvos_plan_test.py's, its words tests/hero_form.test.mjs's. The page keeps the old row for a home that is not
updated yet (tests/tvos_row.test.mjs).   python3 tests/tvos_home_test.py"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


read = lambda p: p.read_text(encoding="utf-8")
prefs, st, recv, prov = read(APP / "Prefs.java"), read(APP / "SettingsActivity.java"), read(APP / "SaverReceiver.java"), read(APP / "ConfigProvider.java")
main, card, box, bar = read(HOME / "MainActivity.java"), read(HOME / "HomeCard.java"), read(HOME / "CardBox.java"), read(HOME / "GlassBar.java")
page = read(ROOT / "src/template.html")

# ---- the look
check("the preset «tvOS» after «كنبة»: the layout tvos, the photos, the plain clock, the tvOS bar; the rest the person's own (no forced dark)",
      'PRESETS = {"tv", "couch", "tvos",' in prefs and '{"tvos", "photos", "plain", "glass", null, null, null, null, null, null, null, null},' in prefs)
check("a full design: it sets the tvOS settings screen, and «شكلك المعتاد» gives the person's back", 'm.put("tvos", "tvos");' in prefs and "FULL_DESIGN_STYLE.get(key)" in prefs)
check("the layout tvos only through the full look: «التخطيط» lists it only while it is the layout; saver.sh homelayout tvos is refused with the way",
      'if (Prefs.TVOS_LAYOUT.equals(Prefs.HOME_LAYOUTS[i]) && !Prefs.TVOS_LAYOUT.equals(prefs.homeLayout())) continue;' in st
      and 'if (Prefs.TVOS_LAYOUT.equals(homeLayout)) return "error: tvos comes with the full look: optimize/saver.sh preset tvos";' in recv)
check("its picture in the app, 1120 x 630 now and still small (all of them together: tests/presets_test.py)", 20_000 < (ROOT / "android/app/src/main/assets/presets/tvos.jpg").stat().st_size < 160_000)

# ---- the cards
check("each slot's CardFit decision for the look and the background is a provider column (card_fit), the only copy the home and the page read",
      '"card_fit", "apps_align", "lite_asked", "cards_place", "look_id"});' in prov and "CardFit.decide(cards.get(i), p.cardLook(), p.homeBg())" in prov and 'String cardLook() { return homeLayout(); }' in prefs
      and 'getColumnIndex("card_fit")' in (ROOT / "android/launcher/src/main/java/sa/urtv/home/ConfigSnapshot.java").read_text(encoding="utf-8") and "fit = cfg.cardFit();" in card and "CardFit" not in card.replace("CardFit:", "").replace("CardFit decision", ""))
check("the home: the layout tvos is the large card (#hero=1) in one fixed place, no row, no slots; and the old row's sums are gone",
      '"&hero=1&u="' in card and "tvosSlots" not in card + main + box and "tvosRow" not in card + main + box)
check("R-1494: one tray of squares, the icon bar's own pictures, never a wide banner; the rest of the apps are the same squares in the same columns", "return tvCell(i, n, TvosPlan.tile(), TvosPlan.tileGap());" in main and "cols = TvosPlan.tiles();" in main
      and "TILE_W" not in main + (ROOT / "android/launcher/src/main/java/sa/urtv/home/TvosPlan.java").read_text(encoding="utf-8") and "FavBar.SQUARES" in main)
fn = lambda name: main[main.index(name):].split("\n    }\n")[0] if name in main else ""
check("R-779: once the rows by kind stand over it, the full list has its title, one of theirs in place and halo; without them its first row looks in under the tray, with no title (the approved picture)",
      "tv != null && kindCards.isEmpty() ? View.GONE : View.VISIBLE" in fn("private void appsTitle()") and "int over = dp(tv != null ? 14 : 8), under = dp(tv != null ? 10 : 18);" in fn("private void appsTitle()")
      and all("appsTitle();" in fn(f) for f in ("private void showKindRows()", "private void clearKindRows()")) and "appsRest = rest.size();\n        appsTitle();" in main
      and "bar(TvosPlan.TILE_GAP) : 0));" in fn("private void showKindRows()"))
check("R-779: the list's first row under the rows by kind is a row like the others: the page goes to it (it went back to the tray, and the focus was under the screen)",
      "if (at == 0 && tvCards.isEmpty() && kindCards.isEmpty()) {" in main)
check("the page: html.tvos glass rectangles (flat on a weak TV), #fit= as each slot's class (two wide, four days), rowOverflow for a row with more cards than slots",
      "if(_Q.get('tvos') === '1') document.documentElement.classList.add('tvos');" in page and "html.tvos.lowram .week" in page
      and "if(FIT[c.i] === 'wide') c.el.classList.add('fwide');" in page and "html.tvos .mid .week.fwide{grid-column:span 2}" in page
      and "html.tvos .week.frow4 ul{display:grid;grid-template-columns:repeat(4,minmax(0,1fr))" in page and "function rowOverflow(slots){" in page
      and "setInterval(() => { if(document.hidden) return; k = (k + 1) % turn.length; show(); }, 20 * 1000);" in page)

# ---- a weak TV
check("a weak TV: the focused tvOS icon grows at once like every icon (the owner, 19 Nov: no ring, so the size is the focus), the bar is a flat fill with its edge and reads no picture",
      "float s = has ? (inDock ? (zoom ? FavBar.ZOOM_SCALE : FavBar.FOCUS_SCALE) : 1.1f) : 1f;" in main
      and "if (glassy && Ram.low(MainActivity.this)) { v.animate().cancel(); v.setScaleX(s); v.setScaleY(s); }" in main and "scaleTo(v, has ? FavBar.ZOOM_SCALE : 1f);" in main
      and "glassBar.flat(Ram.low(this));" in main and "if (!glassWay() || loader.isShutdown() || Ram.low(this)) return;" in main and "if (backdrop != null && !flat) {" in bar)
sys.exit(1 if failed else 0)
