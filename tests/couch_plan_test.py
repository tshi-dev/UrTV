#!/usr/bin/env python3
"""4.4 the look «كنبة» (docs/design/LAYOUT.md §10): its numbers are the four approved pictures' own, and what the home draws keeps to them.

    python3 tests/couch_plan_test.py      (CouchPlan and CouchDepth run on a JVM: needs javac)"""
import subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "android/launcher/src/main"
HOME = MAIN / "java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(HOME / f) for f in ("CouchPlan.java", "NightPics.java", "CouchDepth.java", "ScenePlan.java")), str(ROOT / "tests/CouchPlanRun.java")], check=True)
    out = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.CouchPlanRun", str(MAIN / "assets/scenes/couch-clock.tsv"), str(ROOT / "tests/couch_ink_bands.png"), str(ROOT / "tests/couch_ink_bands.tsv"), str(ROOT / "tests/couch_digits_zone.png")], check=True, capture_output=True, encoding="utf-8").stdout
rows = [l.split("\t") for l in out.splitlines()]
get = lambda k: [r[1:] for r in rows if r[0] == k]

SIDE, WIDTH, ICON, PAD = 186, 1548, 112, 28
for icons, cards, left, width, gap in (map(int, r) for r in get("tray")):
    own = icons * ICON + (icons - 1) * gap + 2 * PAD
    ok = left >= SIDE and left * 2 + width == 1920 and width <= WIDTH and gap >= 26 and (own <= width or gap == 26 and width == WIDTH)
    if cards >= 2: ok = ok and (left, width) == (SIDE, WIDTH)
    elif own <= WIDTH: ok = ok and own == width
    if not ok: check(f"the tray of {icons} icons over {cards} cards", False, (left, width, gap))
check("the tray: the row's two edges with two or three cards, round its icons with one or none, more than eleven icons scroll", not failed)
full = next(r for r in get("tray") if r[0] == "11" and r[1] == "3")
check("eleven icons are the approved tray exactly (186, 1548 wide, 26 between)", full[2:] == ["186", "1548", "26"], full)

cards = [tuple(map(int, r)) for r in get("card")]
for n in (1, 2, 3):
    for rtl in (0, 1):
        row = sorted((x, w) for k, d, i, x, w in cards if k == n and d == rtl)
        gaps = [b[0] - a[0] - a[1] for a, b in zip(row, row[1:])]
        edges = (row[0][0], row[-1][0] + row[-1][1])
        check(f"{n} card(s), {'Arabic' if rtl else 'English'}: 28 between, {'the edges of the tray' if n > 1 else 'one card of the three in the middle'}",
              all(27 <= g <= 29 for g in gaps) and (abs(edges[0] - SIDE) <= 1 and edges[1] == SIDE + WIDTH if n > 1 else abs(edges[0] + edges[1] - 1920) <= 1 and row[0][1] == 497), (row, edges))
first = [x for k, d, i, x, w in cards if k == 3 and i == 0]
check("the first card stands at the start side: the right in Arabic, the left in English", first[0] < 300 and first[1] > 1200, first)
check("three cards at most, the notice in the last place", [r[1:] for r in get("page")] == [["0", "0"], ["1", "1"], ["2", "2"], ["3", "2"], ["3", "2"], ["3", "2"]], get("page"))

tops = {int(r[0]): int(r[1]) for r in get("top")}
check("the digits' top: 137, higher for a mountain, never under 112; a scenery that covers more than a fifth even there: the clock in front (-1)",
      tops == {1080: 137, 440: 137, 365: 134, 349: 118, 330: -1, 180: -1}, tops)
f = {(r[0], r[1]): r[2:] for r in get("fill")}
check("the glass: the approved tints (cards .5, tray .46), light glass in the light mode, a weak TV's flat tint stronger", f[("0", "0")][0] == "8014101e" and f[("1", "0")][0] == "7514101e"
      and f[("0", "1")][0].endswith("ffffff") and all(int(v[1][:2], 16) > int(v[0][:2], 16) for v in f.values()), f)
check("the shade over the photo: the top .38 and the bottom .78 of the scene's own dark, nothing in the middle", get("shade")[0] == ["6114101e", "14101e", "14101e", "c714101e"], get("shade"))
d = get("depth")
check("the clock's table is read; another photo under the same name: the clock in front, no cut-out", d[0][2:] == ["118", "night-cut.webp", str(0x120e1c)] and d[1][2:] == ["137", "null", "-1"], d)
check("a broken line of the table is left out, never a crash", get("bad")[0] == ["0", "0"], get("bad"))

# ---- more cards than places: the home's rule is the page's (their two lines read from the page), so the focus is only ever on a card that shows
page_js = (ROOT / "src/template.html").read_text(encoding="utf-8")
check("the page's rule is the one compared here", "return Math.max(1, Math.min(n, 3, n > 1 ? Math.round((width + COUCH_GAP) / (COUCH_CARD + COUCH_GAP)) : 1));" in page_js
      and "over && i !== k - 1 + COUCH_TURN % (CARDS.length - k + 1) && i >= k - 1" in page_js and "const COUCH_CARD = 497.33, COUCH_GAP = 28;" in page_js)
wrong = []
for n, w, t, k, on in ((int(r[0]), int(r[1]), int(r[2]), int(r[3]), r[4]) for r in get("turn")):
    kk = max(1, min(n, 3, int((w + 28) / (497.33 + 28) + .5) if n > 1 else 1))
    off = [n > kk and i != kk - 1 + t % (n - kk + 1) and i >= kk - 1 for i in range(n)]
    if kk != k or on != "".join(str(i) for i in range(n) if not off[i]) or len(on) != k: wrong.append((n, w, t, k, on))
check(f"the home and the page agree on the cards that show, {len(get('turn'))} cases", len(get("turn")) == 1015 and not wrong, wrong[:3])
check("the turn is the home's to say: the page has no timer of its own for it", "COUCH_TIMER" not in page_js and "function couchTurn(n)" in page_js)
wrong = []
for there, main_, only, at in get("stays"):
    th, mn = [[x == "true" for x in __import__("re").findall("true|false", v)] for v in (there, main_)]
    only, at = int(only), int(at)
    want = only if only >= 0 and th[only] else next((i for i in range(3) if th[i] and mn[i]), next((i for i in range(3) if th[i]), -1))
    if at != want: wrong.append((th, mn, only, at))
check("the closed row always keeps a button that is there, its own one first", len(get("stays")) == 256 and not wrong, wrong[:3])
strips = [[float(x) for x in r] for r in get("row")]
check("R-1515 the row with the adhan's strip over the top edge: never into the strip, never into the digits it stands over, 48 px high at the least; with no strip, or not over them, its own size",
      len(strips) == 30 and all((s0 == 0 or y >= s0) and (b <= 0 or y + h <= top) and 48 <= h <= 72 and (h == 72 or s0 and b > 0) for s0, top, b, h, y in strips), [r for r in strips if r[0] and r[2] > 0])
check("the open row over the digits: at least 12 px between, untouched when they are not under it", all(float(r[1]) == 0 and 122 - float(r[2]) + 12 <= float(r[0]) for r in get("lift")) and float(get("lift")[3][2]) == 0, get("lift"))
ink = {(r[0], r[1]): (int(r[2]), float(r[3]), float(r[4])) for r in get("ink")}
check(f"the date and the greeting read in every scene, Arabic and English: 4.5 to 1 at least ({min((v[2], k[0]) for k, v in ink.items())})", len(ink) >= 20 and all(v[2] >= 4.5 for v in ink.values()), {k: v for k, v in ink.items() if v[2] < 4.5})
dig = {(r[0], r[1]): tuple(map(float, r[2:])) for r in get("digits")}
scenes = {l.split("\t")[1] for l in (MAIN / "assets/scenes/couch-clock.tsv").read_text(encoding="utf-8").splitlines() if l and not l.startswith("#")}
check(f"every part of every digit, at every minute, has 3 to 1 at least with what is behind it (3.4 in these small sums, which see a tenth too kindly), in all {len(scenes)} scenes, Arabic and English (the least: {min((v[1], k[0]) for k, v in dig.items())}; before: {min((v[2], k[0]) for k, v in dig.items())})",
      len(scenes) == 16 and {k[0] for k in dig} == scenes and len(dig) == 32 and all(v[1] >= 3.4 for v in dig.values()), {k: v for k, v in dig.items() if v[1] < 3.4})
check("no more dark than the scene needs: a scene that has it as it is stays as it was", all((v[0] == 0) == (v[2] >= 3.4) for v in dig.values()) and dig["fog", "1"][0] == 0, dig)
check("the person's own photos too: an even sky of any grey, up to white", len(get("grey")) == 8 and all(float(r[2]) >= 3.4 for r in get("grey")) and float(get("grey")[0][1]) == 0, get("grey"))
check("the words at the top are white like the digits, on the approved shade in Riyadh, night and golden hour; dark like the digits in the fog", all(ink[s, r][:2] == (0, 0.38) for s in ("riyadh", "night", "golden") for r in "01") and all((v[0] == 1) == (k[0] == "fog") for k, v in ink.items()), ink)

# ---- the wiring, in the source
r = lambda n: (HOME / n).read_text(encoding="utf-8")
un = get("under")
check("a card's focus target is over its own card in every place (a column's three were all over the lowest)", all(x[2] == x[3] for x in un)
      and len({x[2] for x in un if x[:2] == ["side", "3"]}) == 3 and "targetParams.bottomMargin = CouchPlan.under(params.bottomMargin, params.height, top, targetParams.height);" in r("HomeCard.java"), un)
hc = r("HomeCard.java")
check("the strip moved (a notice came): every card's target is asked for again once the page has laid out", "idle.postDelayed(seat, 300);" in hc[hc.index("    void fit() {"):].split("\n    }\n")[0]
      and "run() { placeTarget(); placeMarket(); placeSpots(); }" in hc)
rd = hc[hc.index("    private final class Read {"):].split("\n    }\n")[0]
fields = __import__("re").findall(r"(\w+) = r\.\1;", hc[hc.index("    private void take(Read r) {"):].split("\n    }\n")[0])
check("the settings are read whole off the UI thread and taken on it, only while still asked for; the old page goes first, with its own cards", len(fields) == 14
      and all(__import__("re").search(r"\b%s\b[^;]*;" % f, rd.split("String url()")[0]) for f in fields)
      and "if (want == null || !want.equals(url)) destroy();" in hc and hc.index("destroy();   // the old page goes") < hc.index("                            take(now);") < hc.index("applyUrl(want);")
      and hc.count("take(now);") == 1 and "gen != refreshGen) return;" in hc and "if (held == null) take(r);" in hc, fields)
stage, clock, glass, main, page = r("CouchStage.java"), r("CouchClock.java"), r("CouchGlass.java"), r("MainActivity.java"), r("CouchHome.java")
make = stage[stage.index("public CouchShow.Shot make("):stage.index("private static Picture miss(")]
check("the mountain is cut out of the clock's own bitmap (DST_OUT), no view of its own; no cut-out read: no scene", "PorterDuff.Mode.DST_OUT" in clock and 'return miss(s, "cut-out")' in make and "ImageView mask" not in stage)
check("the weak TV has the mountain too: the tier decides the photo's size alone", make.count("tier") - 2 == 2 * make.count("decodeWidth(tier, w), tier != ScenePlan.NORMAL") == 4   # and it is handed on once (4.4: the small picture of «الوضع البسيط» makes a scene the same way)
      , make.count("tier"))
draw = clock[clock.index("protected void onDraw"):]
check("the darker sky under the digits is drawn by the clock's own view, before them: the two come and go together", draw.index("c.drawRect(") < draw.index("c.drawBitmap(art.bm") and "CouchPlan.dimmed(px, w, h, tint, lift)" in glass and "shaded(px, w, h, tint, sky[0], sky[2])" in glass)
check("the finished bitmap is copied to the screen pixel for pixel: no scale, no text on the GPU", "c.drawBitmap(art.bm, art.left, art.top, copy)" in draw and "drawText" not in clock and "scale(" not in draw)
check("the digits are drawn off the UI thread only", main.count("CouchClock.draw(") == 0 and page.count("CouchClock.draw(") == 0 and stage.count("CouchClock.draw(") == 1 and "io.execute" in stage)
check("the blur is made once a scene (bake), never in a draw", glass.count("GlassStyle.blur(") == 1 and "blur(" not in glass[glass.index("final class Pane"):])
check("the focus on the tray does not dim the scene", "fadeGlow(1f);" in main[main.index("private void couchFocus("):main.index("private GradientDrawable couchRing(")])
# the review of 22 Dec: what broke, and the lines that keep it (each was seen broken on the real home before)
bar, card, down = r("PillBar.java"), r("HomeCard.java"), r("SceneDownload.java")
cut = lambda s, a, b: s[s.index(a):s.index(b, s.index(a))]
check("a button that leaves the row: the others are shaped at once, before the home looks for one that can take the focus", "settle();" in cut(bar, "void onViewRemoved(", "/** the home's material") and "settle();" in cut(bar, "void onMeasure(", "}"))
gives = cut(bar, "private void gives(", "/** «الملعب»") if bar.index("private void gives(") < bar.index("/** «الملعب»") else cut(bar, "private void gives(", "/** …and is gone")
check("R-1923: the date gives way to the open row as soon as it has its place, also when the look was chosen with the row open; one place sets it, and the one before is let go",
      "v.addOnLayoutChangeListener(dateLaid)" in gives and "date.removeOnLayoutChangeListener(dateLaid)" in gives and "aside();" in cut(bar, "OnLayoutChangeListener dateLaid", "/** …and is gone")
      and bar.count("date = v;") == 1 and "gives(date);" in cut(bar, "void couch(CouchGlass", "/** «الملعب»") and "this.date = date" not in bar and "gives(null)" in bar)
check("a card that is not on the screen has no focus target, and its arrows lead nowhere (Android 8.0 goes round for ever)", card.count("getVisibility() == View.VISIBLE) l.add(") == 3 and "if (want == View.GONE) pointNowhere(v);" in card)
none = cut(card, "private void noCards()", "private void applyUrl(")
check("R-1389: no page can be made (no WebView on this TV, or its renderer keeps dying): no card is counted, so no empty glass stands beside the home's message",
      "cards = 0;" in none and "tasks = stocks = false;" in none and "if (couch) sizer.box(0, false);" in none and "|| !create(want)) { noCards(); return; }" in card)
check("the card in focus is not the one that goes", "if (!held(turn + 1)) return;" in card)
side = cut(main, "private boolean moveFocusSideways(", "/** 16:9 container. */")
check("from the notice the arrows lead on to the cards beside it", "couch.holds(parent)" in side and side.index("couch.holds(parent)") < side.index("ViewGroup row = null;"))
check("the scenes turned off: the scene stays until the photo and its clock are whole", ".clear()" not in cut(stage, "    void set(boolean scenes", "    private void read()") and "if (covers()) leave();" in cut(stage, "    void wall(final Bitmap photo)", "    private void leave()"))
lv = cut(stage, "private void leave()", "private void wallGone()")
check("R-637: a scene that leaves in the middle of a fade takes the one under it along (its own end never comes)", "under = slots[1 - front]" in lv and lv.index("under.animate().cancel();") < lv.index("under.clear();") < lv.index("s.animate().cancel();"))
check("the photos go only once a scene is whole on the screen, and with them their clock", stage.count("home.photos(false)") == 1 and "home.photos(false);" in cut(stage, "private void wallGone()", "private void wallAgain()") and "wall = null;" in cut(stage, "private void wallGone()", "private void wallAgain()"))
check("a scene that left is not kept, nor its clock made any more", "show.forget();" in cut(stage, "private void leave()", "private void wallGone()"))
check("the packs on the disk are looked at, and the old ones deleted, off the home's thread", not any(x in cut(down, "static void fetchIfNeeded(", "new Thread(") for x in ("have(", "delete(", "getSharedPreferences")))
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
