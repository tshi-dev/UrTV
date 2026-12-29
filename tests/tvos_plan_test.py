#!/usr/bin/env python3
"""4.4 the look «tvOS» on the home (docs/design/LAYOUT.md §11): its numbers are the three approved pictures' own; the words over the photo are readable on
all 16 scenes and on any even sky, with no more dark than they need; and whose turn it is among the cards.

    python3 tests/tvos_plan_test.py      (TvosPlan runs on a JVM: needs javac)"""
import subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


# tests/hero_scenes.jpg: the 16 scenes at 240 x 135 (what the TV measures on), one under the other, in this order
SCENES = "alula dawn dunes edge farasan fog golden hegra hisma najran night redsea sands tamya water riyadh".split()
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(HOME / f) for f in ("TvosPlan.java", "CouchPlan.java", "NightPics.java", "ScenePlan.java")), str(ROOT / "tests/TvosPlanRun.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.TvosPlanRun", str(ROOT / "tests/hero_scenes.jpg"), ",".join(SCENES)], check=True, capture_output=True, encoding="utf-8").stdout
rows = [l.split("\t") for l in out.splitlines()]
get = lambda k: [r[1:] for r in rows if r[0] == k]

side, tw, th, gap, tiles, tx, top, high, foot, row2, card, cardh, dots, turn, focused = map(int, get("numbers")[0])
# R-1494, the owner on 29 Dec 2026: square, not rectangular (until then: six tiles of 240 x 144)
check("the tray: nine squares of 148 from edge to edge (122 at each side), 200 high, its foot 128 over the screen's", (side, tw, th, gap, tiles, top, high, foot) == (122, 148, 148, 36, 9, 752, 200, 128)
      and 2 * side + 2 * tx + tiles * tw + (tiles - 1) * gap == 1920)
check("a tile in focus (1.14) stays inside the tray and does not touch the next one", focused <= tw + gap and (focused - tw) / 2 <= tx, focused)
check("the card ends before the dots, the dots before the tray; the other apps begin a step under it", card + cardh <= dots and dots + 9 < top and row2 == 988 > top + high)
check("the card changes by itself every 12 seconds", turn == 12000)

shade = {(r[0], r[1], r[2]): tuple(map(float, r[3:])) for r in get("shade")}
photo = {k: v for k, v in shade.items() if not k[0].startswith("grey")}
listed = {l.split("\t")[1] for l in (ROOT / "android/launcher/src/main/assets/scenes/couch-clock.tsv").read_text(encoding="utf-8").splitlines() if l and not l.startswith("#")}
check("every scene is measured", set(SCENES) == listed and len(photo) == 64, set(SCENES) ^ listed)
check(f"every line on the photo has 4.5 to 1 at least (the marks 3), on all 16 scenes, short cards and the widest, Arabic and English (the least: {min((v[1], k[0]) for k, v in photo.items())}; with the two gradients alone: {min((v[0], k[0]) for k, v in photo.items())})",
      all(v[1] >= 4.5 for v in photo.values()), {k: v for k, v in photo.items() if v[1] < 4.5})
grey = {k: v for k, v in shade.items() if k[0].startswith("grey")}
check("the person's own photos too: any even grey, up to white", len(grey) == 28 and all(v[1] >= 4.5 for v in grey.values()), grey)
check("no more dark than it takes: where the approved gradients are enough nothing is added", all((v[2] == 0) == (v[0] >= 5.2) for v in shade.values()) and photo["night", "1", "0"][2] == 0, shade)
check("snow or foam finer than the small copy still counts: the words are measured on the brightest of every four points, not on their average", get("bright") == [["ffffff", "102030"]]
      and "bright = TvosPlan.shaded(TvosPlan.brightest(px, w * 2, h * 2), w, h, rtl)" in (ROOT / "android/launcher/src/main/java/sa/urtv/home/TvosHome.java").read_text(encoding="utf-8"), get("bright"))
check("one even fade, never a spot: from the start side it only gets lighter along every line, and down every column it is darkest at the top and the foot", all(v[4] == 0 for v in shade.values()), {k: v for k, v in shade.items() if v[4]})
check("no edge to see: no step of more than 3 of 255 from one point to the next (8 px), either way", all(v[3] <= 3 for v in shade.values()), {k: v for k, v in shade.items() if v[3] > 3})
check("the temperature on its glass: 4.5 to 1 over any grey, and nothing under it where it reads", all(float(r[2]) >= 4.5 for r in get("pill")) and float(get("pill")[0][1]) == 0, get("pill"))
check("R-1024: the large card with the focus: its white words read on the glass under them, in the light look too (they were white on white)", len(get("held")) == 14 and all(float(r[2]) >= 4 for r in get("held")), get("held"))

ok = True
for n, at, rtl, *d in get("dots"):
    n, at, rtl = int(n), int(at), rtl == "1"
    d = [tuple(map(int, x.split(","))) for x in d]
    order = sorted(d, reverse=rtl)
    left, right = min(x for x, w in d), max(x + w for x, w in d)
    ok = ok and d == order and abs(left + right - 1920) <= 1 and [w for x, w in d] == [26 if i == at else 9 for i in range(n)]
check("the dots: in the middle, the first at the start side (the right in Arabic), the card that shows is the long one", ok and len(get("dots")) == 12, get("dots"))
few = {int(n): [tuple(map(int, x.split(","))) for x in d] for n, *d in get("few")}
check("R-1134 more than seven cards are seven dots, each for its share, the page's own rule; up to seven one each",
      all(d == ([(min(n, 7), at if n <= 7 else at * 7 // n) for at in range(n)] or [(0, 0)]) for n, d in few.items()) and len(few) == 13 and few[12][-1] == (7, 6)
      and "Math.floor((at % n + n) % n * k / n)" in open("src/template.html", encoding="utf-8").read(), few)
home = open("android/launcher/src/main/java/sa/urtv/home/TvosHome.java", encoding="utf-8").read()
check("R-1134 the dots of tvOS slide with the card, and on a weak TV they are there at once",
      "from = n == this.n && n > 1 && Motion.move(a) > 0 ? TvosPlan.dots(n, this.at, Dir.rtl()) : null;" in home and "TvosPlan.few(cards, card)" in home, "")
check("the card changes by itself only with more than one card, the home in front, Android's animations on, no focus on it, and no key for a whole turn (32 cases)",
      [r[0] for r in get("turns") if r[1] == "true"] == ["23"], get("turns"))

# ---- the wiring, in the source
r = lambda n: (HOME / n).read_text(encoding="utf-8")
cards, home, main, card, glass, page = r("TvosCards.java"), r("TvosHome.java"), r("MainActivity.java"), r("HomeCard.java"), r("CouchGlass.java"), (ROOT / "src/template.html").read_text(encoding="utf-8")
cut = lambda s, a, b: s[s.index(a):s.index(b, s.index(a))]
check("no timer while a key was just pressed, the card has the focus, the home is behind, or animations are off", "ui.removeCallbacks(turning);" in cut(cards, "private void later()", "}")
      and "if (!gone && front && animations && n > 1 && !target.hasFocus()) ui.postDelayed(turning, TvosPlan.TURN_MS);" in cards and "homeCard.keyed()" in main)
hide = cut(cards, "private void hide()", "    }\n")
check("a card that goes takes no focus with it, and its arrows lead nowhere (Android 8.0 goes round for ever)", hide.index("target.hasFocus()") < hide.index("HomeCard.pointNowhere(target);") < hide.index("View.GONE") < hide.index("home.lost()"))
check("R-1025: no line under the one that counts (the prayer that is next, the game after): it is bigger and brighter than its neighbors",
      "html.hero li.hf .hx.pick .on b{font-weight:500;font-size:calc(34*var(--u))" in page and "border-bottom" not in "".join(l for l in page.splitlines() if ".hx.pick" in l or ".hx .on" in l))
gone = cut(cards, "void remove()", "    }\n")
check("the same when the page goes or the look changes", gone.index("target.hasFocus()") < gone.index("HomeCard.pointNowhere(target);") < gone.index("parent.removeView(target)") < gone.index("home.lost()"))
check("an answer of the page after it is gone, or an older one, does nothing", "if (!gone && g == asked) said(v);" in cards)
check("the page has no timer of its own for the turn", "setInterval" not in cut(page, "function heroTurn(", "\n}"))
check("the shade is measured off the main thread and only drawn on it; a measure that is late is dropped", "stage.off(() -> {" in cut(home, "private void measure(", "static CouchGlass.Baked bake") and "if (g == gen) shade.patches(out, ms);" in home)
stop, start = cut(home, "    void stop() {", "    }\n"), cut(home, "    void start() {", "    }\n")
check("behind an app no shade is measured and none fades: a measure on its way is dropped, and the way back measures again", stop.index("stopped = true;") < stop.index("gen++;") < stop.index("asked = null;") < stop.index("still();")
      and start.index("stopped = false;") < start.index("measure(0);") and "if (dead || stopped || b.seen == null) return;" in home and main.count("ownStart();") == 2 and "stage().start()" not in main)
pause, destroy = cut(card, "    void pause() {", "    }\n"), cut(card, "    void destroy() {", "    }\n")
check("a young page's later questions stop with the home and with the page, and go on at the way back", all("idle.removeCallbacks(younger);" in x for x in (pause, destroy)) and "if (resumed && hero != null && young < YOUNG_MS.length) idle.postDelayed(younger, YOUNG_MS[young]);" in card
      and "hero.ask(0); askYoung();" in card and "HomeCard.this::minute" not in card and "if (gone || !front) return;" in cards and "if (!on) asked++;" in cards)
check("bitmaps are made with OutOfMemory caught", home.count("catch (RuntimeException | OutOfMemoryError e)") == 2 and home.count("Bitmap.create") == 3, home.count("Bitmap.create"))
check("the photo is blurred once, when it comes, never in a draw", home.count("GlassStyle.blur(") == 1 and "blur(" not in cut(home, "private final class Dots", "        void show("))
check("the picture stays until the next is whole: this look draws its backdrop with «كنبة»'s stage (tests/couch_show_test.py)", "stage = new CouchStage(" in home and "setImageBitmap" not in home)
print("all passed" if not failed else f"{failed} failed")
sys.exit(bool(failed))
