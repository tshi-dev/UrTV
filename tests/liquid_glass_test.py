#!/usr/bin/env python3
"""R-1420 «زجاج البطاقات»: the cards of every look of the home in one of three levels of glass, «داكن», «شفاف» or «سائل».
R-1422 over our own photos and plain ones (snow, the sky, a white wall, black, noise) every word on a card reads at 4.5:1 or more in all three levels, on a weak TV's plain block too (tests/LiquidGlassRun.java,
the very code of the home); R-1423 the glass and its bent bright edge are made once, on a thread, from a small copy, and only drawn after that; the setting: nothing changes before a choice (the matches alone
start clear), no update and no other look changes a choice, «رجّع الشكل السابق», the backup, the phone, the commands and the settings file carry it, and no second setting says the same.
R-1421 the page gives a crest that the glass would hide a soft light, and only that one. The places on the screen: tests/glass_align.test.mjs.   Run: python3 tests/liquid_glass_test.py   (the glass needs javac)"""
import re, shutil, subprocess, sys, tempfile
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
code = lambda s: re.sub(r"//.*|/\*.*?\*/", "", s, flags=re.S)
body = lambda s, head: s.split(head, 1)[1].split("\n    }", 1)[0]

LEVELS = ("dark", "clear", "liquid")
A, H = ROOT / "android/app/src/main/assets", ROOT / "android/launcher/src/main/assets"
PHOTOS = [A / f"presets/bg-{n}.jpg" for n in ("calm", "clean", "couch", "family", "sport", "tv")] + [ROOT / "tests/bright_forest.jpg"] + [A / "play/najran.jpg", A / "numbers/RlktmDy3Ec.jpg", H / "scenes/saudi/riyadh.jpg", H / "scenes/saudi/riyadh-glass.jpg"]

# ---- the words on the glass
if not shutil.which("javac"):
    print("SKIP the glass itself: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "LiquidGlass.java"), str(HOME / "GlassStyle.java"), str(ROOT / "tests/LiquidGlassRun.java")], check=True)
        run = lambda *a: subprocess.run(["java", "-cp", tmp, "sa.urtv.home.LiquidGlassRun", *map(str, a)], check=True, capture_output=True, text=True).stdout.splitlines()
        seen = {}
        for l in run(*PHOTOS):
            name, rest = l.split(" ", 1); level, v = rest.split("=")
            seen[name, level] = [float(x) for x in v.split()]
        for level in LEVELS:
            of = {n: v for (n, k), v in seen.items() if k == level}
            low = [min(v[i] for v in of.values()) for i in range(4)]
            print(f"     {level}: over {len(of)} grounds, the worst: white {low[0]}, warm white {low[1]}, quiet words {low[2]}, white on a lit row {low[3]}")
            check(f"R-1422 «{level}»: every word reads at 4.5:1 or more over {len(PHOTOS)} photos of ours, snow, sky, white, black, noise, stripes and a loud yellow, and on a weak TV's block over black and white",
                  len(of) == len(PHOTOS) + 9 and min(low) >= 4.5, {n: v for n, v in of.items() if min(v) < 4.5})
        check("the three levels are three: over a bright photo each lets more light through than the one before",
              all(seen["bg-tv.jpg", "dark"][0] > seen["bg-tv.jpg", k][0] for k in ("clear", "liquid")) and seen["black", "dark"][0] > seen["black", "clear"][0] > seen["black", "liquid"][0], seen)
        t = dict(x.split("=") for x in run("time", PHOTOS[4])[0].replace(" ms", "").split())
        print(f"     a photo's glass and the three cards of the matches, on this computer: first {t['first']} ms, then {t['best']} ms; held {int(t['held']) // 1024} KB")
        check("R-1423 what is held for the three cards of the matches is under a third of a MB (the screen itself is 8), however large the screen", int(t["held"]) < 350_000, t)

# ---- made once, then only drawn
liquid, cut, sport, frost, couch, style = (read(HOME / f"{n}.java") for n in ("LiquidGlass", "CardGlass", "SportGlass", "CardFrost", "CouchGlass", "GlassStyle"))
check("R-1423 the glass is plain Java with no Android in it, the same in both apps", "import android" not in liquid and "android." not in code(liquid) and liquid.replace("package sa.urtv.home;", "", 1) == read(APP / "LiquidGlass.java").replace("package sa.urtv.screensaver;", "", 1))
check("R-1423 no live blur, no gradient of the graphics chip, no line round a card (Android 5 on; R-1144)", not re.search(r"RenderEffect|RenderScript|BlurMaskFilter|Gradient|STROKE|setShadowLayer", code(cut + sport)))
check("R-1423 a card's picture is made on one shared thread and never while drawing: the drawing asks for it, and asks once for one place, photo and level",
      "MAKER.execute(() -> {" in cut and cut.count("make(look, box, level)") == 1 and "make(" not in body(cut, "void draw(Canvas c, int i, RectF box, float radius, int level) {") and "if (want.equals(k.wanted)) return;" in cut and "new ThreadPoolExecutor(1, 1," in cut)
check("R-1423 the screen's small copy is blurred once for all the cards of a page", "look.equals(sheetOf) ? sheet.get() : null" in cut and "new SoftReference<>(s)" in cut)
check("R-1423 a card on its way (the focus makes it grow) shows its last picture in the new box; a new one is made when it has stood", "host.postDelayed(go, STOOD_MS)" in cut and "m.setScale(box.width() / b.getWidth(), box.height() / b.getHeight());" in cut)
check("R-1423 a weak TV: the plain block in the level's colour, no picture made or kept", "weak = Ram.low(host.getContext());" in cut and "String key = weak ? null : ground.key();" in cut and "Card k = weak ||" in cut and "plain.setColor(GlassStyle.CARD_BLOCKS[level]);" in cut)
check("R-1423 short memory lets the pictures go, and no memory for one leaves the last or the block", "RuntimeException | OutOfMemoryError" in cut and "glass.trim()" in frost and "cards = new Card[0];" in body(cut, "void trim() {") and "picture.setShader(null);" in body(cut, "void trim() {"))
check("the glass, its bright edge and the card's box are one shape: one picture, drawn in the very box with its corners", "c.drawRoundRect(box, radius, radius, p);" in cut and cut.count("drawRoundRect(") == 2 and "radius * to" in cut)

# ---- every look, and nobody's home before they choose
check("R-1420 a look's cards wear the level only when one was chosen", "int level = GlassStyle.cardGlass();\n        if (level >= 0) {" in frost and "kind == CouchPlan.CARD || bar && kind == CouchPlan.TRAY ? GlassStyle.cardGlass() : -1" in couch and "private static volatile int previewGlass = -2;" in style)
check("R-1420 …the matches alone start with the clear one", "int l = GlassStyle.cardGlass(); return l < 0 ? LiquidGlass.CLEAR : l;" in sport)
check("R-1420 the home drawn in small wears it too", "GlassStyle.cardGlass() >= 0) { liquid(" in read(HOME / "HomeMini.java"))
prefs, recv, prov = read(APP / "Prefs.java"), read(APP / "SaverReceiver.java"), read(APP / "ConfigProvider.java")
check("R-1420 nothing is stored before a choice, and then no word of it goes to the home", 'sp.getString("cardGlass", "")' in prefs and 'if (!glass.isEmpty()) s.append(";glass=").append(glass);' in prefs and "&& glass.isEmpty()) return" in prefs)
# five places: read, written and taken out by the setter, the way back to the original look (R-1730: only takes out), the preview's list
check("R-1420 a choice is written only by the person's own doors", prefs.count('"cardGlass"') == 5 and prefs.count('if (back && sp.contains(OneLook.GLASS)) e.remove("cardGlass");') == 1 and sum(read(p).count(".setCardGlass(") for p in APP.glob("*.java")) == 4)
fields = prefs.split("PRESET_FIELDS")[1][:900]
check("R-1420 no part of a ready look (another look never changes it), but kept with the look for «رجّع الشكل السابق»", "cardGlass" not in fields.split("};")[0] and re.search(r'PREV_KEYS = \{[^}]*"cardGlass"', prefs) and "rememberLook();" in body(prefs, "void setCardGlass(String v) {"))
keep = APP / "LookKeep.java"
check("R-1420 the kept earlier looks (LookKeep, when it is there) carry it", not keep.exists() or '"cardGlass"' in read(keep), "add {\"cardGlass\", \"s\", \"\"} to LookKeep.MORE")
if not keep.exists(): print("     (LookKeep.java is not here yet: checked as soon as it is)")
check("R-1420 the backup carries it", re.search(r"\biconLook cardGlass\b", read(HOME / "BackupRule.java")))
check("R-1420 a command sets it, shows it and refuses another word", 'getStringExtra("cardglass")' in recv and "error: cardglass is one of dark clear liquid look" in recv and '"\\ncardglass: "' in recv and "cardglass) case" in read(ROOT / "optimize/saver.sh"))
schema, acts, page = read(HOME / "phone/Schema.java"), read(HOME / "phone/PhoneActions.java"), read(H / "phone/index.html")
check("R-1420 the phone sets it: only the three words, and no row for an older screensaver", 'case "card_glass": if (!"dark".equals(v) && !"clear".equals(v) && !"liquid".equals(v)) return no(' in schema and 'extras.putString("cardglass"' in acts and '"cardglass"})' in prov
      and "$('gl').classList.toggle('hidden', s.card_glass == null)" in page and all(f'<option value="{k}">' in page for k in LEVELS))

# ---- one setting, at its place, with its change behind it
hub, rooms, choices, sketch, panel, main = (read(APP / f"{n}.java") for n in ("SettingsHub", "ScreenRooms", "RoomChoices", "ScreenSketch", "LookPanelActivity", "SettingsActivity"))
check("R-1420 one row «زجاج البطاقات» in the settings' home part, each choice with one plain line", main.count('row("زجاج البطاقات"') == 1 and '"زجاج البطاقات", LOOK' in hub and 'new Row(HOME, "glass", "زجاج البطاقات"' in rooms and 'case "home/glass":' in choices
      and all(len(re.findall(r'"[^"]+"', re.search(n + r" = \{([^}]*)\}", prefs).group(1))) == 3 for n in ("CARD_GLASS_NAMES", "CARD_GLASS_LINES", "CARD_GLASS_WEAK")))
check("R-1420 its words are plain: no quote marks, no long dashes", not re.search(r"[«»—–]", "".join(re.search(n + r" = \{([^}]*)\}", prefs).group(1) for n in ("CARD_GLASS_NAMES", "CARD_GLASS_LINES", "CARD_GLASS_WEAK"))))
check("R-1420 the settings' picture of the home is drawn with the same glass", "LiquidGlass.sheet(px, LiquidGlass.W, LiquidGlass.H, level)" in sketch and "LiquidGlass.card(sheet," in sketch and "calm + glass + natural + fit + wide; }" in sketch and "Ram" not in code(sketch))
mainact = read(HOME / "MainActivity.java")
check("R-1420 on the home itself the level under the focus is shown at once, and leaving without OK brings the kept one back", '.putExtra("glass", p.length > 6 ? p[6] : null)' in panel and "GlassStyle.previewGlass(p[6]);" in mainact and mainact.count("GlassStyle.previewGlass(null);") == 2)
now = body(mainact, "private void lookChangedNow() {")
check("R-1386 a look that changes while a level is only tried (from the phone, or with Back) shows the kept level: the try ends before the look is read", 0 <= now.find("GlassStyle.previewGlass(null);") < now.find("ConfigSnapshot.read(app)")
      and "lookChangedNow();" in body(mainact, "private void previewEnd() {"))
check("R-1420 no second setting says the same: with a level chosen «الألوان والإضاءة» leaves the cards' own steps out", "if (s == GlassStyle.CARDS && GlassStyle.cardGlass() >= 0) continue;" in read(APP / "AppearanceActivity.java"))

# ---- the crest
tpl = read(ROOT / "src/template.html")
check("R-1421 the launcher says what glass each card's crests stand on, the page lights only the ones it would hide, with a soft light: no ring, no line", "glassGround(" in cut and "function glassGround(s)" in tpl and re.search(r"img\.cr\.lit\{filter:drop-shadow\(0 0 [^;}]*\)\}", tpl)
      and not re.search(r"\.cr\.lit\{[^}]*(border|outline|box-shadow)", tpl))
print(f"\n{failed} failed" if failed else "\nall passed")
sys.exit(1 if failed else 0)
