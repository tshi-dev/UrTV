#!/usr/bin/env python3
"""The glass look («د · زجاج», every UrTV screen): one small blurred backdrop of the home's photo made once per photo, flat fills over it, no
live blur, one bitmap per process; the two apps' copies of the shared files the same; the colours of the XML dialogs and of the phone page
the same as GlassStyle's; and, for real (tests/GlassRun.java), every text of both looks at 4.5:1 or more over every photo we ship, over
plain colours (an owner's photo), and on the solid page.   Run: python3 tests/glass_test.py   (the contrast part needs javac)"""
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
java = {p: read(p) for p in list((ROOT / "android").rglob("*.java"))}

# ---- one look, two apps
for name in ("GlassStyle.java", "GlassPaint.java", "LiquidGlass.java"):
    a, b = read(HOME / name), read(APP / name)
    check(f"{name} is the same in both apps (only the package line differs)",
          a.replace("package sa.urtv.home;", "", 1) == b.replace("package sa.urtv.screensaver;", "", 1))
style, paint, source, sourceApp = read(HOME / "GlassStyle.java"), read(HOME / "GlassPaint.java"), read(HOME / "GlassSource.java"), read(APP / "GlassSource.java")
check("GlassStyle has no Android in it (it runs on a plain JVM here)", "import android" not in style)

# ---- no live blur, one small bitmap
live = [str(p.relative_to(ROOT)) for p, s in java.items() if re.search(r"\bRenderEffect\b|setRenderEffect|ScriptIntrinsicBlur|RenderScript|BlurMaskFilter", s)
        and not (p.name == "LetterHiveActivity.java" and s.count("BlurMaskFilter(") == 1 and "Canvas c = new Canvas(b);" in s.split("private Bitmap glow() {")[1].split("new android.graphics.BlurMaskFilter(")[0])   # R-1179: the chain's light, once into its small picture
        and p.name != "CouchClock.java"]   # 4.4 «كنبة»: the digits' soft shadow, drawn into the minute's one finished picture (checked below), never on a view
clock = read(HOME / "CouchClock.java")
stage = read(HOME / "CouchStage.java")
check("«كنبة»: the shadow of the digits is drawn once a minute into a bitmap of its own, off the main thread, never on a view's canvas",
      clock.count("new BlurMaskFilter(") == 1 and clock.index("Canvas c = new Canvas(bm);") < clock.index("new BlurMaskFilter(") < clock.index("return new Art(bm,") and "c.drawBitmap(art.bm, art.left, art.top, copy);" in clock[clock.index("onDraw("):] and "Blur" not in clock[clock.index("onDraw("):] and "drawPath" not in clock[clock.index("onDraw("):] and clock.count("onDraw(") == 1
      and "ExecutorService io = Executors.newSingleThreadExecutor();" in stage)
check("no screen uses a live blur (RenderEffect, RenderScript, BlurMaskFilter)", not live, live)
pages = [ROOT / "android/launcher/src/main/assets/phone/index.html"]
css = [str(p.relative_to(ROOT)) for p in pages if re.search(r"backdrop-filter\s*:|filter\s*:\s*blur", read(p))]
check("the phone page has no live blur either (backdrop-filter, filter: blur)", not css, css)
blurs = [str(p.relative_to(ROOT)) for p, s in java.items() if "GlassStyle.blur(" in s and p.name not in ("GlassSource.java", "LiquidGlass.java", "CouchGlass.java", "CouchStage.java", "TvosHome.java", "SaverOpening.java", "ShowActivity.java")]   # R-1420: the cards' own glass once a photo, on its thread (tests/liquid_glass_test.py); «كنبة» and «tvOS» blur their picture once, when it is read (LAYOUT.md §10, §11; tests/tvos_plan_test.py); every other look and screen: GlassSource. ShowActivity: the photo itself, 96 x 54, once when it is shown
check("the backdrop is blurred in one place only: GlassSource.update, once per photo", not blurs and "GlassStyle.blur(" in source
      and 'if (key.equals(p.getString("glass_key", null)) && f.isFile() && photo(c).isFile()) return;' in source, blurs)
opening = next(s for p, s in java.items() if p.name == "SaverOpening.java")
check("the screensaver's opening (R-757) blurs its small copy once per photo, on a thread, never while it is drawn", opening.count("GlassStyle.blur(") == 1 and "static final int W = 192, H = 108" in opening
      and opening.index("if (!made.equals(was[2])") < opening.index("soft(c, photo, dark, veil);") and opening.count("soft(c, photo") == 1 and "Thread(() -> SaverOpening.keep(" in next(s for p, s in java.items() if p.name == "ScreenView.java"))
check("…from the photo scaled down by Android first, at 1/8 of the screen (240x135)", "Bitmap.createScaledBitmap(photo, GlassStyle.W * 2, GlassStyle.H * 2, true)" in source
      and "static final int W = 240, H = 135;" in style)
check("…on the photo's own thread, only for the photo still shown", "if (gen == wallGen) GlassSource.update(this, bm, key);" in read(HOME / "MainActivity.java"))
decodes = [str(p.relative_to(ROOT)) for p, s in java.items() if re.search(r"GlassSource\.file\(|backdrop\.png|GlassSource\.BACKDROP|\bBACKDROP\b", s)
           and p.name not in ("GlassSource.java", "GlassProvider.java")]
check("one bitmap per process: only GlassSource decodes the backdrop, and keeps it (one static field, read again when the file changes)",
      not decodes and "private static volatile Bitmap cached;" in source and "private static Bitmap cached;" in sourceApp and "if (stamp != cachedStamp)" in source, decodes)
check("a focused card's words and icons take the focus ink from its focus listener (not duplicateParentState: the TV test of 3.147)",
      "setDuplicateParentStateEnabled" not in paint and "card.setOnFocusChangeListener(new Follow(was) {" in paint
      and "words.get(i).setTextColor(colours.get(i)[has ? 1 : 0]);" in paint and "if (was != null) was.onFocusChange(v, has);" in paint)
late = [str(p.relative_to(ROOT)) for p, s in java.items() if re.search(r"(GlassPaint\.card\(|glassCard\()[^\n]*\n(?:[^\n]*\n){0,6}?[^\n]*setOnFocusChangeListener", s)]
check("no screen sets a focus listener after GlassPaint.card (it would replace the one that paints the words)", not late, late)
check("the screens draw that same bitmap, never a copy", "new BitmapDrawable(c.getResources(), backdrop);   // the same bitmap, not a copy" in paint
      and "createBitmap" not in paint and "copy(" not in paint)
users = sorted(p.name for p, s in java.items() if re.search(r"GlassSource\.(page|behindBox)\(", s))   # R-950: behindBox, the page of the one box
want = ["DockActivity.java", "FamilyDnsActivity.java", "InputNamesActivity.java", "ParentalActivity.java", "PhoneActivity.java", "SettingsActivity.java",
        "SetupActivity.java", "TasksActivity.java", "UpdateActivity.java", "WatchNextActivity.java"]
check("every screen of ours draws its page with GlassSource (page, or behindBox for the page of the one box)", all(w in users for w in want), sorted(set(want) - set(users)))
old = [str(p.relative_to(ROOT)) for p, s in java.items() if "0xFF0A2016, 0xFF04120C, 0xFF020806" in s]
check("no screen keeps the old dark green page", not old, old)
cc = read(HOME / "ControlCenter.java")
check("«مركز التحكم»: the glass look of now, its blocks glass over the home's photo (R-1078, ControlGlass; the look's own dialog colour on a TV with little memory), the solid focus block with the look's ink",
      "GlassStyle.Look l = GlassSource.look(act);" in cc and "BLOCK = l.dialog & 0x00FFFFFF | 0xC4000000;" in cc and "FOCUSED = GlassStyle.over(l.focus, GlassStyle.over(l.dialog, l.base));" in cc and "int target = f ? FOCUSED : rest;" in cc
      and "round && on ? LIT : 0;" in cc and "night ? NIGHT : BLOCK);" in cc and "int ink = f ? ON : TEXT;" in cc and "0xF0242428" not in cc)
check("«مركز التحكم»: the words that stand on the photo itself (the title, the clock, the bottom line) have as much veil behind them as they need to be read there",
      "head = need(c, l, 0.06f, 0.2f);" in cc and "foot = need(c, l, 0.8f, 0.98f);" in cc and ">= GlassStyle.MIN_CONTRAST) return a / 100f;" in cc)
icons = re.findall(r"R\.drawable\.(ic_\w+)", cc)
square = [i for i in icons if re.search(r'pathData="M0,0h24v24h-24z"|fillColor="#(FF)?000000"', read(ROOT / f"android/launcher/src/main/res/drawable/{i}.xml"))]
check("«مركز التحكم»: no tile icon has a filled square behind it (tinted, «إعدادات تلفزيونك»'s was a plain white square)", icons and not square, square)
TIL = HOME / "tilawah"
for name in ("MainActivity.java", "SurahActivity.java", "PlayerActivity.java", "AdhanActivity.java"):
    t = read(TIL / name)
    check(f"«تلاوة وأذان» {name}: the theme of «المظهر» before anything is drawn, and the glass page",
          re.search(r"protected void onCreate\(Bundle state\) \{\n        setTheme\(Ui\.theme\(this\)\);", t) is not None and "Ui.glassPage(this, R.id.bg);" in t)
ui = read(TIL / "Ui.java")
check("«تلاوة وأذان»: «الشكل» and «الإضاءة» from GlassSource (glass when anything fails), not the TV's own night mode; the old photo layer is let go",
      "look = sa.urtv.home.GlassSource.lookName(c); light = sa.urtv.home.GlassSource.light(c);" in ui and 'catch (RuntimeException e) { look = "glass"; light = false; }' in ui
      and "UI_MODE_NIGHT" not in ui and "setImageDrawable(null)" in ui and not (lres_ := ROOT / "android/launcher/src/main/res/values-night").exists())
lres = ROOT / "android/launcher/src/main/res"
greens = [p.name for p in (lres / "drawable").glob("*.xml") if re.search(r"#(2E3F7A5C|1A123A28|4D9C9A5E|33467A52|733F7A5C|661A4630|8C2F6B4C|8C0F2D1F|26DCB86F|40DCB86F|00040E09|E6040E09)", read(p), re.I)]
check("«تلاوة وأذان»: no drawable keeps the old green glass", not greens, greens)

# ---- the settings app reads it through a signature permission
lm, am = read(ROOT / "android/launcher/src/main/AndroidManifest.xml"), read(ROOT / "android/app/src/main/AndroidManifest.xml")
check("the home app declares READ_GLASS as a signature permission", re.search(r'android:name="sa\.urtv\.home\.READ_GLASS"\s*android:protectionLevel="signature"', lm) is not None)
check("GlassProvider is behind it", re.search(r'android:name="\.GlassProvider"\s*android:authorities="sa\.urtv\.home\.glass"\s*android:exported="true"\s*android:permission="sa\.urtv\.home\.READ_GLASS"', lm) is not None)
check("the settings app asks for it", '<uses-permission android:name="sa.urtv.home.READ_GLASS" />' in am)
decl = lambda m: re.findall(r'<permission\s+android:name="sa\.urtv\.home\.READ_GLASS"\s+android:protectionLevel="(\w+)"\s*/>', m)
check("…and declares it too, the same (it is installed first: a permission only an app installed later declares is never granted to it)",
      decl(am) == ["signature"] and decl(lm) == ["signature"], (decl(am), decl(lm)))
prov = read(HOME / "GlassProvider.java")
check("the provider only reads: opening for anything but \"r\" is refused, and insert, update and delete throw",
      '!"r".equals(mode)' in prov and "MODE_READ_ONLY" in prov and prov.count("throw new UnsupportedOperationException()") == 3)
check("a missing or refused provider (an older home app) is the solid look, not a crash", "catch (RuntimeException e) {   // no home app" in sourceApp)
check("the phone page gets the backdrop only with a session, and the veils in /api/state",
      'case "/api/backdrop": return backdrop();' in read(HOME / "phone/PhoneApi.java") and '"/api/backdrop"' in read(HOME / "phone/PhoneApi.java").split("static List<String> sessionPaths()")[1]
      and "GlassSource.phoneState(app)" in read(HOME / "phone/PhoneActions.java"))

# ---- the same colours everywhere
look = {}
for name in ("DARK", "LIGHT"):
    m = re.search(rf"static final Look {name} = new Look\((.*?)\);", style, re.S)
    v = [x.strip() for x in m.group(1).replace("\n", " ").split(",")]
    keys = ["light", "base", "scrim", "scrimMin", "text", "sub", "accent", "warn", "panel", "line", "dialog", "focus", "onFocus", "onFocusSub", "hint"]
    look[name] = dict(zip(keys, v))
def hexrgb(v): return "#" + v[-6:].upper()
def hexargb(v): return "#" + v[2:].upper()
res = ROOT / "android/app/src/main/res"
styles = read(res / "values/styles.xml")
dark_style = styles.split('name="UrDialog"')[1].split("</style>")[0]
light_style = styles.split('name="UrDialogLight"')[1].split("</style>")[0]
for nm, st, l in (("dark", dark_style, look["DARK"]), ("light", light_style, look["LIGHT"])):
    low = st.lower()
    check(f"the {nm} dialogs' words are GlassStyle's", f'textcolorprimary">{hexrgb(l["text"]).lower()}<' in low and f'textcolorsecondary">{hexrgb(l["sub"]).lower()}<' in low, st)
def over(top, under):
    t, u = int(top, 16), int(under, 16); a = (t >> 24 & 255) / 255
    return "#FF%02X%02X%02X" % tuple(int((t >> s & 255) * a + (u >> s & 255) * (1 - a) + 0.5) for s in (16, 8, 0))
check("the dialogs are opaque: GlassStyle's dialog glass over the look's solid colour (the TV test of 3.147: the rows behind showed through)",
      over(look["DARK"]["dialog"], look["DARK"]["base"]) in read(res / "drawable/glass_dialog.xml").upper()
      and over(look["LIGHT"]["dialog"], look["LIGHT"]["base"]) in read(res / "drawable/glass_dialog_light.xml").upper(),
      (over(look["DARK"]["dialog"], look["DARK"]["base"]), over(look["LIGHT"]["dialog"], look["LIGHT"]["base"])))
check("the dialogs' focused row is GlassStyle's focus fill and ink (dark and light)", f'#{look["DARK"]["focus"][2:].upper()}' in read(res / "drawable/glass_focus.xml").upper()
      and f'#{look["LIGHT"]["focus"][2:].upper()}' in read(res / "drawable/glass_focus_light.xml").upper()
      and hexrgb(look["DARK"]["onFocus"]) in read(res / "color/glass_item.xml").upper() and hexrgb(look["LIGHT"]["onFocus"]) in read(res / "color/glass_item_light.xml").upper())
check("the light dialogs keep nothing grey behind them (the frosted glass is checked over the page as it is)", 'backgroundDimAmount">0<' in light_style)
every = {}
for m in re.finditer(r"public static final Look (\w+) = new Look\((.*?)\);", style, re.S):
    v = [x.strip() for x in m.group(2).replace("\n", " ").split(",")]
    every[m.group(1)] = dict(zip(keys, v))
tstyles = read(lres / "values/styles.xml")
def lit(fill, line):
    """GlassStyle.lit in Python: half of the thin line's light in the fill (R-968)"""
    f, n = int(fill, 16), int(line, 16)
    top, a = (n >> 24 & 255) / 2 / 255, (f >> 24 & 255) / 255
    if a in (0, 1): return hexargb(fill)
    under = a * (1 - top); al = top + under
    return "#%02X%02X%02X%02X" % ((int(al * 255 + .5),) + tuple(int(((n >> s & 255) * top + (f >> s & 255) * under) / al + .5) for s in (16, 8, 0)))
def theme(name):
    return {m.group(1): m.group(2).upper() for m in re.finditer(r'<item name="(g\w+)">(#[0-9A-Fa-f]+)</item>', tstyles.split(f'<style name="{name}"')[1].split("</style>")[0])}
for tname, const in (("Glass.Dark", "DARK"), ("Glass.Light", "LIGHT"), ("Graphite.Dark", "GRAPHITE_DARK"), ("Graphite.Light", "GRAPHITE_LIGHT"),
                     ("Navy.Dark", "NAVY_DARK"), ("Navy.Light", "NAVY_LIGHT"), ("Clean.Dark", "GRAPHITE_DARK"), ("Clean.Light", "CLEAN_LIGHT"),
                     ("Sand.Dark", "SAND_DARK"), ("Sand.Light", "SAND_LIGHT")):
    l, c = every[const], theme("Tilawah." + tname)
    want_c = {"gBg": hexrgb(l["base"]), "gText": hexrgb(l["text"]), "gSub": hexrgb(l["sub"]), "gAccent": hexrgb(l["accent"]), "gWarn": hexrgb(l["warn"]),
              "gPanel": hexargb(l["panel"]), "gLine": hexargb(l["line"]), "gDialogSolid": over(l["dialog"], l["base"]).replace("#FF", "#"), "gFocus": hexargb(l["focus"]),
              "gOnFocus": hexrgb(l["onFocus"]), "gOnFocusSub": hexrgb(l["onFocusSub"]), "gTile": lit(l["panel"], l["line"]), "gChosen": "#3314161A" if l["light"] == "true" else "#3DFFFFFF"}
    check(f"«تلاوة وأذان» Tilawah.{tname}: its colours are GlassStyle's {const} (the dialog opaque)", all(c.get(k) == v for k, v in want_c.items()),
          {k: (c.get(k), v) for k, v in want_c.items() if c.get(k) != v})
check("«تلاوة وأذان»: every word is a state list, the focus ink on a focused or selected row (sand, dim, gold, red), from the theme",
      all('android:state_selected="true" android:color="?attr/gOnFocus' in read(lres / f"color/{n}.xml") for n in ("sand", "dim", "gold", "red")))
phone = read(ROOT / "android/launcher/src/main/assets/phone/index.html")
dark_t = re.search(r":root \{([^}]*)\}", phone).group(1)
light_t = re.search(r':root\[data-theme="light"\] \{([^}]*)\}', phone).group(1)
def tok(block, name): return re.search(rf"--{name}:([^;]+);", block).group(1).strip().upper()
for nm, block, l in (("dark", dark_t, look["DARK"]), ("light", light_t, look["LIGHT"])):
    check(f"the phone page's {nm} words are GlassStyle's (text, sub, warn, ink)", (tok(block, "text"), tok(block, "dim"), tok(block, "red"), tok(block, "ink"), tok(block, "bg"))
          == (hexrgb(l["text"]), hexrgb(l["sub"]), hexrgb(l["warn"]), hexrgb(l["onFocus"]), hexrgb(l["base"])), block)
for lk, d, lt in (("graphite", "GRAPHITE_DARK", "GRAPHITE_LIGHT"), ("navy", "NAVY_DARK", "NAVY_LIGHT"), ("clean", "GRAPHITE_DARK", "CLEAN_LIGHT")):
    for sel, const in ((f':root[data-look="{lk}"] {{', d), (f':root[data-look="{lk}"][data-theme="light"] {{', lt)):
        block = phone.split(sel)[1].split("}")[0] if sel in phone else ""
        l = every[const]
        check(f"the phone page in «{lk}» ({'light' if 'light' in sel else 'dark'}): GlassStyle's {const} words (text, sub, warn, ink, page)",
              block and (tok(block, "text"), tok(block, "dim"), tok(block, "red"), tok(block, "ink"), tok(block, "bg"))
              == (hexrgb(l["text"]), hexrgb(l["sub"]), hexrgb(l["warn"]), hexrgb(l["onFocus"]), hexrgb(l["base"])), block)
check("the phone page takes the TV's look from /api/state (glass_look), and only a known one",
      "/^(glass|graphite|navy|clean)$/.test(s.glass_look)" in phone and 'm.put("glass_look", look);' in read(HOME / "GlassSource.java"))
check("the phone page's veil follows the TV's per photo (--vd, --vl) and starts at the strongest", "--va:var(--vd,.95)" in dark_t and "--va:var(--vl,.95)" in light_t)

# ---- R-968 (the owner, 25 Dec 2026: the line round the boxes and the underline look made by a machine): no box, row, tile, tab or field has a line round it
check("the glass of both apps draws no line: its light goes into the fill (GlassStyle.lit), and the contrast below is measured on that fill",
      "d.setColor(GlassStyle.lit(color, line));" in paint and paint.count("setStroke(") == 2 and "l.ring" not in paint and "int tile = lit(l.panel, l.line);" in style)
xml = {p.name: read(p) for p in (ROOT / "android/launcher/src/main/res/drawable").glob("*.xml")}
check("…nor do the audio pages' drawings: rows, cards, pills, the sleep box and the tabs (the chosen one is a lighter block)",
      not [n for n in ("row_bg.xml", "card_bg.xml", "pill_bg.xml", "dialog_bg.xml", "tab_bg.xml", "row_selected.xml") if "<stroke" in xml[n]] and "?attr/gChosen" in xml["tab_bg.xml"])
PICTURES = {"GlassPaint.java", "Pill.java", "CouchStyle.java", "MixFocus.java", "SafePage.java"}   # the chosen kinds of focus, and the approved couch settings and safe pages
KEEP = {"MainActivity.java", "ControlCenter.java", "PhotoAddActivity.java", "LeaguesActivity.java", "SettingsActivity.java", "MarketsActivity.java", "AllAppsActivity.java", "PinUi.java"}   # the home's own approved ring and trays; a ring round a photo, a tick's box, a scrolled text; «رملي»'s green ring
ringed = sorted({p.name for p, s in java.items() if "/build/" not in str(p) and re.search(r"\.setStroke\(", s)} - PICTURES - KEEP)
ringed = [n for n in ringed if not n.startswith(("Game", "Quiz"))]   # the games keep their own approved design
check("no other screen draws a line round anything", not ringed, ringed)
phones = {p.name: read(p) for p in (ROOT / "android/launcher/src/main/assets/phone").glob("*.html")}
lined = [n for n, s in phones.items() if re.search(r"--line|\b1(\.5)?px solid|inset 0 0 0 1px|::before\{[^}]*width:4px", s)]
check("the phone's pages have no line round a box, between two rows or down the edge of one", len(phones) == 15 and not lined, lined)
fields = {p.name: s.count("new EditText(") for p, s in java.items() if "/build/" not in str(p) and "new EditText(" in s}
sets = next(s for p, s in java.items() if p.name == "SettingsActivity.java")
check("every line to type in wears the look's block (Android's own has a thin coloured line under it): the settings' four through field(), the code's boxes and the two searches by themselves",
      set(fields) <= {"SettingsActivity.java", "LeaguesActivity.java", "TasksActivity.java", "Ask.java", "AllAppsActivity.java", "SupportActivity.java", "NumbersActivity.java"} and fields.get("SettingsActivity.java") == 3 and "in.setBackground(ground(WHITE, " in next(s for p, s in java.items() if p.name == "SupportActivity.java") and sets.count("= field(") == 4 and "GlassPaint.card(in, look, 14);" in sets, fields)
hair = [p.name for p, s in java.items() if "/build/" not in str(p) and re.search(r"setBackgroundColor\((look\.line|LINE)\)", s) and p.name != "PhotoPacksActivity.java"]
check("no screen divides itself with a hairline", not hair, hair)

# ---- for real: contrast over every photo we ship, plain colours, the solid page
if not shutil.which("javac"):
    print("SKIP glass contrast: no javac here")
    sys.exit(1 if failed else 0)
with tempfile.TemporaryDirectory() as tmp:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "GlassStyle.java"), str(ROOT / "tests/GlassRun.java")], check=True)
    out = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", tmp, "sa.urtv.home.GlassRun", str(ROOT / "assets/backgrounds"), str(ROOT / "photos")],
                         check=True, capture_output=True).stdout.decode("utf-8")
lines = [l for l in out.split("\n") if l]
photos = [l for l in lines if l.startswith("photo ")]
shipped = len(list((ROOT / "assets/backgrounds").glob("*.jpg"))) + len([p for p in (ROOT / "photos").iterdir() if p.suffix.lower() in (".jpg", ".jpeg", ".png", ".webp")])
LOOKS = re.search(r'LOOKS = \{([^}]*)\}', style).group(1).replace('"', "").replace(" ", "").split(",")
check(f"every photo we ship was read, in every look ({', '.join(LOOKS)}), dark and light", len(photos) == 2 * len(LOOKS) * shipped and not any(l.startswith("skip") for l in lines), (len(photos), shipped))
def worst(l): return float(l.rsplit("worst=", 1)[1])
bad = [l for l in lines if "worst=" in l and worst(l) < 4.5]
check("every text of both looks reads at 4.5:1 or more over every pixel of every photo we ship (the veil it gets)", not [l for l in bad if l.startswith("photo")], bad[:8])
check("…and over plain white, black, grey, red, blue and yellow: an owner's own photo reads too", not [l for l in bad if l.startswith("plain")], bad[:8])
check("…and on the solid page, before there is a backdrop", not [l for l in bad if l.startswith("solid")] and len([l for l in lines if l.startswith("solid")]) == 2 * len(LOOKS), bad)
# 4.3.1 «نص أوضح»: every look, dark and light, again with the setting on: the secondary text IS the main text colour (so it reads at least as well), on the solid page and over plain colours
with tempfile.TemporaryDirectory() as tmp2:
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp2, str(HOME / "GlassStyle.java"), str(ROOT / "tests/GlassRun.java")], check=True)
    out2 = subprocess.run(["java", "-Djava.awt.headless=true", "-cp", tmp2, "sa.urtv.home.GlassRun", "--clear"], check=True, capture_output=True).stdout.decode("utf-8")
lines2 = [l for l in out2.split("\n") if l]
check("«نص أوضح»: in every look, dark and light, the secondary text is the main text colour and the focused tile's too", len([l for l in lines2 if l.startswith("clear ")]) == 2 * len(LOOKS) and all(l.endswith("same=1") for l in lines2 if l.startswith("clear ")), [l for l in lines2 if l.startswith("clear ") and not l.endswith("same=1")])
bad2 = [l for l in lines2 if "worst=" in l and worst(l) < 4.5]
check("«نص أوضح»: every text of every look still reads at 4.5:1 or more with it on (plain colours and the solid page)", not bad2 and any(l.startswith("plain ") for l in lines2) and any(l.startswith("solid ") for l in lines2), bad2[:6])
alphas = [float(re.search(r"alpha=([\d.]+)", l).group(1)) for l in photos]
check("the veil is never past 0.95 (some of the photo always shows)", max(alphas) <= 0.95, max(alphas))
for k in LOOKS:
    for light in ("dark", "light"):
        a = [x for l, x in zip(photos, alphas) if f" {k}-{light} " in l]
        print(f"veil per photo, {k} {light}: {min(a)} to {max(a)}")
sys.exit(1 if failed else 0)
