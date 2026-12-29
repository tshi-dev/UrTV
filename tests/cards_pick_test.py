#!/usr/bin/env python3
"""4.4 «بطاقاتك»: a card chosen by picture for a place, and a card moved on the home itself. What a press makes of the list, that every card of the settings app is there with
an honest example, and how the home and its page keep in step while one is in the hand.

    python3 tests/cards_pick_test.py      (CardsPlan runs on a JVM: needs javac)"""
import re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(HOME / f) for f in ("CardsPlan.java", "HomeCardChoice.java")), str(ROOT / "tests/CardsPickRun.java")], check=True)
    out = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.CardsPickRun"], check=True, capture_output=True, encoding="utf-8").stdout
rows = [l.split("\t") for l in out.splitlines()]
get = lambda k: [r[1:] for r in rows if r[0] == k]
split = lambda s: s.split(",") if s else []

bad = []
for l, place, k, got in get("put"):
    l, place, got = split(l), int(place), split(got)
    if place < len(l) and l[place] == k: ok = got == [x for x in l if x != k]   # there already: out
    elif k in l: ok = sorted(got) == sorted(l) and got[min(place, len(l) - 1)] == k   # elsewhere: they change places, nothing is lost
    elif place < len(l): ok = got == l[:place] + [k] + l[place + 1:]
    else: ok = got == l + [k]
    if not ok or len(got) > 3 or len(set(got)) != len(got): bad.append((l, place, k, got))
check(f"a press puts the card in its place, never twice, never more than three, no holes ({len(get('put'))} presses)", len(get("put")) == 48 and not bad, bad[:3])
said = dict(get("said"))
check("a card whose part is off waits in the list while there is room, and is never brought back by its absence", said == {"a,b|a,hid,b|a,b": "a,b,hid", "a,b,c|a,hid,b|a,b": "a,b,c", "|a,hid|a": "hid", "|a|a": "none", "b,a|a,b|a,b": "b,a"}, said)
check("two cards change places, whatever is between them; an unknown one changes nothing", get("swap") == [["[c, b, a][a, b]"]], get("swap"))

r = lambda p: p.read_text(encoding="utf-8")
prefs = r(APP / "Prefs.java")
block = prefs[prefs.index("String[][] PANELS = {"):]
panels = [k for k in re.findall(r'\{"(\w+)", "', block[:block.index("};")]) if k != "none"]
tabs = {int(t): split(k) for t, k in get("tab")}
check(f"every card of the settings app is under «الكل» once ({len(panels)}), and under one tab of its own", sorted(tabs[0]) == sorted(panels) and sorted(sum((tabs[t] for t in range(1, 6)), [])) == sorted(panels), set(panels) ^ set(tabs[0]))
examples = r(HOME / "CardExamples.java")
have = {m[1]: m[0].count("S.n(") for m in re.finditer(r'\{"(\w+)", S\.n\([^\n]*\},', examples)}
check("each has an example: a label, a strong line, two short lines at most", set(have) == set(panels) and all(2 <= n <= 4 for n in have.values()), set(panels) ^ set(have))
off = {int(t): split(k) for t, k in get("off")}
check("a part that is off keeps its cards out of the page; a look that has one card for the day's prayers shows one", off[4] == [] and "stocks" not in off[0] and "minitable" not in off[0] and "prayerrow" not in off[0] and "prayers" in off[0], off[0])
check("an older settings app: only the cards it knows", get("old") == [["stocks,prayers"]], get("old"))

page, card, main, tv, act, src = r(HOME / "CardsActivity.java"), r(HOME / "HomeCard.java"), r(HOME / "MainActivity.java"), r(HOME / "TvosCards.java"), r(HOME / "CardWords.java"), r(ROOT / "src/template.html")
manifest = r(ROOT / "android/launcher/src/main/AndroidManifest.xml")
cut = lambda s, a, b: s[s.index(a):s.index(b, s.index(a))]
check("an example is never shown without the word «مثال»", 'S.tv(e[0]) + S.sep() + S.t("مثال")' in page and page.count("CardExamples.example(") == 1)
check("the page is behind the settings app's key", "sa.urtv.home.OPEN_CLEAN" in manifest[manifest.index('".CardsActivity"'):][:300])
check("the words are the cards' own: one page with every card, nobody sees it, let go after the last answer", "&gallery=1" in page and "setVisibility(View.INVISIBLE)" in page and "if (last) letGo();" in page and "_Q.get('gallery') === '1' ? CARD_KINDS.length : 3" in src)
check("its page asks nothing by another way than the home's own (the same gate, the same count of requests)", "HomeCard.served(CardsActivity.this, r, url)" in page and "NetLog.count(" in page)
check("a card that says it has nothing loses what it said before", "none(c)) return {k: c.kind, none: 1}" in src and 'if (w.has("none")) all.remove(' in act)
key = cut(main, "private boolean cardKey(", "/** put down where it stands")
check("the press that takes a card never also puts it down or opens it: its release goes to its own view", "if (!down || e.getRepeatCount() > 0) return back;" in key and "s.view.setOnLongClickListener(v -> { live.hold(v); return true; });" in card)
check("nor does the press that puts it down open it", "if (cardUp && (ok || back)) { if (!down) cardUp = false; return true; }" in key and key.index("cardUp = true;") < key.index("putCardDown();"))
check("a card in the hand is asked for before every other use of the arrows", main.index("if (cardKey(e)) return true;") < main.index("if (tv != null) homeCard.keyed();"))
check("left and right in a row, up and down in a column, as the words run", "column != side" in key and "(k == KeyEvent.KEYCODE_DPAD_LEFT) == Dir.rtl() ? 1 : -1" in key)
check("no card's turn ends under the hand", "if (held != null) return false;" in cut(card, "private boolean held(int turn)", "private void turn("))
check("an app in front: the card stays where it stands, and that is written", "if (homeCard.holding()) putCardDown();" in main and main.index("if (homeCard.holding()) putCardDown();") < main.index("        homeCard.pause();\n"))
check("the page is not loaded again for an order it already has; one that was not written is put back", "url = now;" in cut(card, "void moved()", "// ---- «كنبة»: more cards") and 'url = ""; if (resumed) refresh();' in cut(card, "void undo()", "void moved()") and "if (resumed) toast(" in cut(main, "private void putCardDown()", "private void toast(") and "card.moved(); else" in main and "card.undo();" in main)
check("the family lock and kids mode hold here as on an app's long OK", main.count("if (cleanShown || guests != null || Parental.state(this).kids) return;") == 2 and cut(main, "private void openCards(", "private java.util").count("ParentalPolicy.MENU") == 1 and "guarded(ParentalPolicy.MENU, null" in cut(main, "private void holdCard(", "/** the keys while"))
check("a focus target that goes points nowhere (Android 8.0 follows it for ever)", "pointNowhere(s.view); parent.removeView(s.view);" in card)
check("«tvOS»: OK held on the large card is its place, by the person's own card and not by what it shows", "home.hold(card)" in tv and 'j.optString("c", kind)' in tv and "c: HERO_AT.kind" in src)
check("the ring round the card in focus is drawn on «كنبة» (seen: a stronger rule of the older rows hid it)", "html.couch.widget .mid .week.week.lf{box-shadow:inset" in src)
face, words = r(HOME / "CardFace.java"), act
fig = cut(src, "function couchFig(g){", "const couchSides")
check("a card's small picture is drawn by the same numbers on the home and in the pictures of it: the arc, the line, the colours",
      "-144.9 + 109.8 *" in fig and "109.8 * f.gone" in face and "110 * s" in face and "A110 110" in fig and "(2 + i * 156 /" in fig and "(2 + i * 156f /" in face
      and all(c in src and c.upper().replace("#", "0xFF") in face for c in ("#ffd08a", "#6fe39a", "#ff9a8f", "#b86a00", "#137a3a", "#b3261e")))
check("a picture that did not come whole is left out and the words are drawn; the same rule for its room as the page (28 of 34 px)", "if (!(a >= 0 && a <= 1)) return null;" in words and "* .82f <= room" in face and "if(step(34, 28)) return true;" in src)
draw = cut(page, "protected void onDraw(Canvas g)", "protected void onFocusChanged(")
check("R-1380 the place a card would go to is a brighter and bigger block, never a line round it", "STROKE" not in page and "setStroke" not in page and "if (here() && !has)" in draw and "GlassStyle.chosen(look)" in draw
      and "hasFocus() || here() ? GROW : 1f" in draw and page.count("animate().scaleX") == 1 and page.count("pose();") == 3)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
