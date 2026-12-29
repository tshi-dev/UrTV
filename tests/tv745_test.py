#!/usr/bin/env python3
"""Seen on the owner's TV with build 745 (27 Dec 2026), the parts of it that are the home app's own: a card's sign of the focus after a page of ours (R-1160), the two
prayer cards' names in «بطاقاتك» (R-1162), the first picture of «الأسواق» (R-1163), the arrows of a stock that is picked up (R-1165), a small icon alone in a tile
(R-1166), the focus of someone who comes back (R-1168), and «أطفئ» with the watch for a frozen screen (R-1169). The page's own parts: tests/turning_height.test.mjs;
the games' sign: tests/game_people_test.py.   python3 tests/tv745_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok
def java(n): return (HOME / n).read_text(encoding="utf-8")
def body(s, head):   # a member's text, to its closing brace
    if head not in s: return ""
    s = s[s.index(head):]
    return s[:s.index("\n    }\n")] if "\n    }\n" in s else s

card, main, foot, control = java("HomeCard.java"), java("MainActivity.java"), java("FootballFocus.java"), java("ControlCenter.java")

# ---- R-1160
say = body(card, "    private void sayFocus() {")
check("R-1160 the page is told which of all the cards has the focus, or that none has", "for (View t : targets()) if (t.hasFocus()) k = kindOf(t);" in say and "focused(k != null, k == null ? \"tasks\" : k);" in say and "typeof setLiveFocus==='function'?setLiveFocus(\" + has + \",'\" + kind" in card, say)
fin = card[card.index("public void onPageFinished(WebView v, String u) {"):card.index("public WebResourceResponse shouldInterceptRequest")]
check("…as soon as its page is there, for every kind of card (the target took the focus before it was)", "sayFocus();" in fin and fin.index("sayFocus();") < fin.index("if (target == null && market == null) return;")
      and card.index(".requestFocus(); }\n        again = -1;") < card.index("web.loadUrl(ScreenFit.page(web, u));"))
ref = body(card, "    void refresh() {")
check("…and at every return to the home, whatever was in front", "sayFocus();" in ref and ref.index("resumeWeb();") < ref.index("sayFocus();"))
place = foot[foot.index("if (again != null) {"):][:700]
check("…the football home the same: a card that has the focus already is said, not asked for once more (that says nothing)", "if (there[i] && targets[i].hasFocus()) { again = null; js(" in place and "fsFocus('" in place and "else if (there[i]) { again = null; targets[i].requestFocus(); }" in place, place)

# ---- R-1162
examples = dict(re.findall(r'\{"(\w+)", S\.n\("([^"]+)"\)', java("CardExamples.java")))
names = [v for v in examples.values()]
check("R-1162 no two cards of «بطاقاتك» have one name", len(names) == len(set(names)) and len(names) > 20, sorted(n for n in set(names) if names.count(n) > 1))
page = java("CardsActivity.java")
check("…also with the card's own words, whose label is the same for both prayer cards: the row says its own name, the settings' one", '"prayerrow".equals(k) ? S.tv(CardExamples.name(k)) : own.label' in page
      and examples.get("prayerrow") == "الصلوات في صف" and '{"prayerrow", "الصلوات في صف"}' in (ROOT / "android/app/src/main/java/sa/urtv/screensaver/Prefs.java").read_text(encoding="utf-8"), examples.get("prayerrow"))
check("…in English too", "الصلوات في صف\tPrayers in a row" in (ROOT / "i18n/en/home.tsv").read_text(encoding="utf-8"))

# ---- R-1163
mf = java("MarketFile.java")
warm = body(mf, "    static void warm(Context c) {")
check("R-1163 the prices on the TV are read into memory while the home shows the stocks card, on a thread, once", 'new Thread(' in warm and "if (cached(app) == null) load(app, false);" in warm and "if (lastGood != null ||" in warm, warm)
check("…after the card's page has drawn (a start is not slower for it), in every look that has the card", fin.count("if (stocks) MarketFile.warm(activity);") == 2 and fin.index("MarketFile.warm") > fin.index("loading = false;"))
check("…and the page takes them in its first picture", "data = MarketFile.last();" in java("MarketsActivity.java") and java("MarketsActivity.java").index("data = MarketFile.last();") < java("MarketsActivity.java").index("want(start < 2 ? 0 : start);"))

# ---- R-1165
room = java("MarketRoom.java")
for what, head in (("picked up", "    void lift(String code) {"), ("put down", "    private void drop() {")):
    check(f"R-1165 a stock that is {what} is drawn again at once (its ground stays the same)", "for (Row r : rows) { r.mark(); r.invalidate(); }" in body(room, head), body(room, head))

# ---- R-1166
comp = body(main, "    private Drawable composeTile(Drawable icon, int w, int h, String name) {").split("int iw = icon.getIntrinsicWidth()")[0]
check("R-1166 a wide tile whose icon is a small logo: the logo large and the name beside it; every other tile, and the squares, as before",
      "smallLogo(fg)" in comp and "Monogram.withName(w, h)" in comp and "AppArt.named(this, c, w, h, fg, logo, name," in comp and comp.index("AppArt.named(") < comp.index("TileArt.box(TileArt.ADAPTIVE, w, h, 0, 0)")
      and "composeTile(sharpIcon(ri, pm), a.label)" in main and "composeTile(sharpIcon(ri, pm), side, side)" in main)
named = body(java("AppArt.java"), "    static void named(")
check("…the name is never cut: smaller, or on two lines", "fit(p, two, room" in named and "ellips" not in named.lower() and "Monogram.ink(lum > 0.5f)" in comp)
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "TileArt.java"), str(ROOT / "tests/IconSmallRun.java")], capture_output=True, text=True)
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.IconSmallRun"], capture_output=True, text=True).stdout if r.returncode == 0 else r.stderr
    got = dict(l.split("\t", 1) for l in out.splitlines() if "\t" in l)
    for name, want in {"a logo of 44 in 108": "32,32,76,76", "a logo of 60 in 108": "as it was", "a wide logo": "as it was", "art to the edges": "as it was", "nothing": "as it was", "height": "62\t55"}.items():
        check(f"R-1166 {name}: {want}", got.get(name) == want, got.get(name, out[-300:]))
else: print("SKIP the rule on shapes: no javac here")

# ---- R-1168
res = main[main.index("View last = lastFocusedId == View.NO_ID || !keyedSinceHome ? null : findViewById(lastFocusedId);"):][:1200]
check("R-1168 someone who comes back to the place they left keeps it: the bar at the top does not take the focus", -1 < res.find("final boolean kept = last != null;") < res.index("last = dockCards.get(0);") < res.find("updateHomeNudge(!kept);"), res[:300])

# ---- R-1169
needs = control[control.index("private static boolean offNeeds()"):][:400] if "private static boolean offNeeds()" in control else ""
check("R-1169 «أطفئ» says that it needs turning on only after a real «off» of the add-on, never because nothing is known yet", "Boolean.FALSE.equals(Extras.enabledKnown())" in needs and control.count('S.t("يحتاج تفعيل")') == 1 and "off.as(null, offBrief()," in control, needs)
ask = body(control, "    private void askOff(final int again) {")
check("…it is asked while the page is open, off the main thread, and what the block says follows the answer, then and each minute", "Extras.ask(() -> {" in ask and "new Thread(() -> { askNow(); new android.os.Handler(android.os.Looper.getMainLooper()).post(then); }" in java("Extras.java") and "if (pw != mine" in ask and "sayOff();" in ask
      and "askOff(0);" in body(control, "    void open(View anchor, String start) {") and 'it.key.equals("off")) sayOff();' in body(control, "    private void tick() {"), ask)
frozen = main[main.index("static final long FROZEN_MS = 2000;"):main.index("private void watchKey() {")]
chk = frozen[frozen.index("private final Runnable frozenCheck"):]

check("R-1169 the watch for a frozen screen: a cover that is up goes at once, as before", "homeLook.since() > 0 || this.snapOverlay != null) { recoverFrozen(\"no frame after a key\"); return; }" in chk, chk)
check("…with none, the home is asked to draw first (all that the recovery does then), and only a home that draws nothing even so is a frozen one", "redrawHome();" in chk and chk.index("redrawHome();") < chk.find("handler.postDelayed(frozenSure, FROZEN_ASK_MS);")
      and "if (lastDrawAt < keyAt && this.resumed) recoverFrozen(" in frozen and "getDecorView().invalidate();" in frozen and "static final long FROZEN_ASK_MS = 500;" in frozen, frozen)
check("…a new key begins the count anew", "handler.removeCallbacks(frozenSure);" in body(main, "    private void watchKey() {"))
sys.exit(1 if failed else 0)
