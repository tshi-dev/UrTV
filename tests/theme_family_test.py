#!/usr/bin/env python3
"""The theme family (the owner, 1 Dec 2026; docs/design/THEME.md): every app and page is the same soft dark by default (slate, not black), light
only when the person switches it, and the install, setup, update, add-on and rescue screens share one box (size, corners, colours). This holds the token set (Theme.java and THEME.md)
to the home's own numbers (GlassStyle, Compact) and checks each default.   Run: python3 tests/theme_family_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
SAVER = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
RESCUE = ROOT / "android/rescue/src/main/java/sa/urtv/home/setup"
PHONE = ROOT / "android/launcher/src/main/assets/phone"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return Path(p).read_text(encoding="utf-8")


def ints(src):
    return [int(x, 16) & 0xFFFFFFFF for x in re.findall(r"0x([0-9A-Fa-f]{6,8})", src)]


def over(top, under):
    a = (top >> 24) / 255
    ch = lambda s: round(((top >> s) & 255) * a + ((under >> s) & 255) * (1 - a))
    return 0xFF000000 | (ch(16) << 16) | (ch(8) << 8) | ch(0)


theme, glass, compact = text(HOME / "Theme.java"), text(HOME / "GlassStyle.java"), text(HOME / "Compact.java")
doc = text(ROOT / "docs/design/THEME.md")

# ---- the default: the soft dark, everywhere; light only by the switch
prefs, look, cfg = text(SAVER / "Prefs.java"), text(HOME / "Look.java"), text(HOME / "ConfigSnapshot.java")
check("the token set says the soft dark is the default", "public static final boolean DEFAULT_LIGHT = false;" in theme)
check("the screensaver keeps «الإضاءة» dark unless the person chose another", 'sp.getString("appearance", "dark")' in prefs and ': "dark"; }' in prefs)
check("the home: a setting it does not know (an older screensaver says nothing) is dark", "return AUTO.equals(raw) || LIGHT.equals(raw) ? raw : DARK;" in look)
mt = text(HOME / "MatchesActivity.java")
check("the matches page follows the home's look: the soft dark unless the person switched to light (or «داكنة» always)",
      "final boolean dark = cfg.pagesDark || !GlassSource.light(this);" in mt and '(dark ? "&pagedark=1" : "")' in mt)
check("the markets and matches pages follow the home's look by default, dark always only with «صفحات الأسهم والمباريات داكنة»",
      'sp.getBoolean("pagesDark", false)' in prefs and "boolean pagesDark = false;" in cfg and '"1".equals(p.getString("pages_dark", "0"))' in cfg
      and 'if (pd >= 0) pagesDark = "1".equals(cur.getString(pd));' in cfg)
til, styles = text(HOME / "tilawah/Ui.java"), text(ROOT / "android/launcher/src/main/res/values/styles.xml")
app = styles[styles.index('<style name="App"'):styles.index("</style>", styles.index('<style name="App"'))]
check("«تلاوة وأذان»: dark when the look cannot be read, and its base theme is the soft dark glass",
      'catch (RuntimeException e) { look = "glass"; light = false; }' in til and '<item name="gBg">#1E2126</item>' in app and '<item name="gText">#EEF0F2</item>' in app)
dark = look_src = text(HOME / "GlassStyle.java")
check("the soft dark: a slate page and veil (#1E2126, not black), soft white words (#EEF0F2, no glare), the same in both apps",
      "Look DARK = new Look(false, 0xFF1E2126, 0x1E2126, 0.30f, 0xFFEEF0F2," in look_src and text(SAVER / "GlassStyle.java").count("Look DARK = new Look(false, 0xFF1E2126, 0x1E2126, 0.30f, 0xFFEEF0F2,") == 1)

# ---- the colours: Theme's are GlassStyle's light and dark glass, the box the dialog glass over the page
def look_ints(name):
    m = re.search(r"public static final Look " + name + r" = new Look\((.*?)\);", glass, re.S)
    return ints(m.group(1))  # base, scrim, text, sub, accent, warn, panel, line, dialog, focus, onFocus, onFocusSub, hint


def theme_ints(name):
    m = re.search(r"public static final Colors " + name + r" = new Colors\((.*?)\);", theme, re.S)
    return ints(m.group(1))  # page, box, line, text, sub, accent, warn, button, focus, onFocus


for side in ("LIGHT", "DARK"):
    g, t = look_ints(side), theme_ints(side)
    base, _scrim, txt, sub, acc, warn, panel, line, dialog, focus, on_focus = g[:11]
    want = [base, over(dialog, base), line, txt, sub, acc, warn, panel, focus, on_focus]
    check(f"Theme.{side} is GlassStyle.{side} (page, box = dialog over page, line, text, sub, accent, warn, button = panel, focus, its ink)",
          t == want, [hex(x) for x in t] + ["!="] + [hex(x) for x in want])
    for v in want:
        if f"#{v & 0xFFFFFF:06X}" not in doc.upper():
            check(f"THEME.md lists {side} #{v & 0xFFFFFF:06X}", False, "missing")
            break
    else:
        check(f"THEME.md lists every {side} colour", True)

# ---- the box: one size, one set of corners
box_w = int(re.search(r"BOX_W_DP = (\d+);", compact).group(1))
check("one box: 864 dp wide (Compact), and THEME.md says the same", box_w == 864 and "864 dp" in doc and "560 × 600" not in doc, box_w)
outer, inner = (int(x) for x in re.search(r"RADIUS_OUTER = (\d+), RADIUS_INNER = (\d+);", glass).groups())
check("the corners: the home's surface and tile (GlassStyle) are Theme's, the box 22 dp and a button 14 dp",
      f"RADIUS_SURFACE_PX = {outer}, RADIUS_TILE_PX = {inner};" in theme and "RADIUS_BOX_DP = 22, RADIUS_BUTTON_DP = 14;" in theme
      and "22 dp" in doc and "14 dp" in doc and f"{outer} px" in doc and f"{inner} px" in doc)
screens = {"SetupActivity": HOME / "setup/SetupActivity.java", "UpdateActivity": HOME / "UpdateActivity.java", "FactoryActivity": HOME / "setup/FactoryActivity.java",
           "InstallSaverActivity": HOME / "InstallSaverActivity.java", "ExtrasActivity": HOME / "ExtrasActivity.java",
           "RescueActivity": RESCUE / "RescueActivity.java", "FallbackHomeActivity": RESCUE / "FallbackHomeActivity.java"}
src = {k: text(v) for k, v in screens.items()}
check("every install, setup, update, add-on and rescue screen is in the one box (Box.make)", all("Box.make(" in s for s in src.values()),
      [k for k, s in src.items() if "Box.make(" not in s])
dark_literals = ("0xFF1A1C20", "0xF0101216", "0xF0151619", "0xFF151619", "0xFF7FB2FF")
left = {k: [d for d in dark_literals if d in s] for k, s in src.items()}
left["InstallPlayerActivity"] = [d for d in dark_literals if d in text(HOME / "InstallPlayerActivity.java")]
check("no screen of the box keeps the old fixed dark colours (they take the look of now, or Theme in the rescue app)", not any(left.values()),
      {k: v for k, v in left.items() if v})
check("the launcher's install and add-on screens take the look of now (light unless switched), the box as the setup's",
      all("GlassSource.look(this)" in text(HOME / f) for f in ("InstallSaverActivity.java", "ExtrasActivity.java", "InstallPlayerActivity.java"))
      and all("GlassPaint.fill(this, GlassStyle.over(look.dialog, look.base), Theme.RADIUS_BOX_DP, look.line)" in src[k] for k in ("InstallSaverActivity", "ExtrasActivity")))
check("the rescue app: Theme light (it has no switch), copied in with Box and Compact",
      "sa.urtv.home.Theme.of(sa.urtv.home.Theme.DEFAULT_LIGHT)" in src["RescueActivity"] and "'Theme.java'" in text(ROOT / "android/rescue/build.gradle"))

# ---- the web pages: light whatever the phone is set to, dark only by the person's switch
check("the phone page starts in the soft dark (#1e2126, #eef0f2) and keeps the person's switch (urtvTheme)",
      all('data-theme="light">' not in text(PHONE / f) and "theme(localStorage.getItem('urtvTheme'))" in text(PHONE / f) and "--bg:#1e2126" in text(PHONE / f) for f in ("index.html", "index.en.html")))
subs = [f for f in PHONE.glob("*.html") if not f.name.startswith("index")]
check("the phone sub-pages: the soft dark at the root, light only with data-theme=\"light\"",
      all(":root:not([data-theme=\"dark\"])" not in text(f) and "--bg:#1e2126" in text(f) and ':root[data-theme="light"]' in text(f) for f in subs), [f.name for f in subs])
check("the party games' page and the share page: the games have their own dark ground whatever the phone is set to (docs/GAMES-LOOK.md); the share page is dark unless light is asked for",
      all("data-theme" not in text(ROOT / f"assets/quiz/{n}.html") for n in ("game", "play")) and "body.nx{color:#fff;background:#101A3A}" in text(ROOT / "assets/quiz/game.html") and "body{background:#101A3A;" in text(ROOT / "assets/quiz/play.html")
      and ':root:not([data-theme="light"]) { --bg: #1e2126;' in text(ROOT / "docs/share/index.html"))
os_follow = [str(p.relative_to(ROOT)) for p in list(PHONE.glob("*.html")) + [ROOT / "assets/quiz/game.html", ROOT / "assets/quiz/play.html", ROOT / "docs/share/index.html"]
             if "prefers-color-scheme" in text(p)]
check("no page of ours follows the phone's own dark mode (the phone pages, the party games, the share page)", not os_follow, os_follow)

# ---- the design review (docs/design/REVIEW-44.md on work/design-review): B2 and B3
tpl = text(ROOT / "src/template.html")
check("B2: a league table row's focus has a 6 px bar in the focus green at its start edge (the fill alone was 1.22:1 in light), still no outline or border",
      ".mpt li.f::before{content:'';position:absolute;top:0;bottom:0;right:0;width:calc(var(--u)*6);background:var(--fring)}" in tpl
      and "html[dir=ltr] .mpt li.f::before{right:auto;left:0}" in tpl)
start, allapps, icons = text(SAVER / "StartActivity.java"), text(HOME / "AllAppsActivity.java"), text(HOME / "IconEditorActivity.java")
settings = text(SAVER / "SettingsActivity.java")
check("B3: «ابدأ بـ», «كل التطبيقات», the icon editor and «تركيبات مقترحة» take the look's panel and focus, not white on a light page",
      "0x14FFFFFF" not in start and "0x26FFFFFF" not in start and "bg.setColor(look.panel);" in start
      and "0xE6FFFFFF" not in allapps and allapps.count("on.setColor(look.focus);") == 2 and allapps.count("setTextColor(ink(") == 2
      and not re.search(r"0x(24|26|40|4D|E6)FFFFFF", icons) and "0xF2161210" not in settings)

# ---- rc7 (the tester's rc5 round): a page in the soft dark is the slate, not the photo's tint; the games follow «الإضاءة» until the person chose
gsl, gsa = text(HOME / "GlassSource.java"), text(SAVER / "GlassSource.java")
cs, ts = text(SAVER / "CouchStyle.java"), text(SAVER / "TvosStyle.java")
check("a page in the soft dark takes at least three quarters of the slate over the photo (14,17,18 was the photo; page_ground_test measures the rest), in both apps",
      "l.base == 0xFF1E2126 ? Math.max(s, SeenVeil.least(l, b[0], b[1])) : s" in gsl and gsl.count("paint(a, root, l, pageScrim(a, l), false);") == 2
      and "l.base == SLATE ? Math.max(s, bounded ? SeenVeil.least(l, hi, lo) : SeenVeil.MOST) : s" in gsa
      and all("LEAST = 0.75f, MOST = 0.92f;" in text(d / "SeenVeil.java") for d in (HOME, SAVER)))
check("the settings' couch and tvOS veils are the slate (#1E2126), not black",
      "VEIL = 0xE61E2126, VEIL_LITE = 0xFF1E2126" in cs and "VEIL" not in ts and "if (cs == null && ts == null || root == null) return 0;" in text(SAVER / "SettingsActivity.java"))   # LAYOUT.md §11: «tvOS» has «كنبة»'s veil, not one of its own
check("settings in light (the owner, 1 Dec): the couch style swaps to THEME.md's light tokens (page #ECEDEF, words #14161A, rows white 62 %, focus an ink fill with white words) and the tvOS style takes the glass look's light side",
      "static void apply(boolean light)" in cs and "VEIL = 0xE6ECEDEF; VEIL_LITE = 0xFFECEDEF;" in cs and "WHITE = 0xFF14161A; INK = 0xFFFFFFFF; TEXT = 0xEB14161A;" in cs
      and "ROW = 0x9EFFFFFF;" in cs and "CouchStyle.apply(look.light);" in text(SAVER / "SettingsActivity.java")
      and "if (base.light) return base;" in ts)
gl, gp = text(SAVER / "GameLook.java"), text(SAVER / "GamePrefs.java")
check("the games follow «الإضاءة» (rc8): light = THEME.md's light page (#ECEDEF, ink #14161A), dark = the slate (#1E2126, box #25292F); the night palettes are the person's choice in the dark, and the first one is the slate too",
      "static final GameLook SLATE = new GameLook(true, 0xFF1E2126, 0xFFEEF0F2, 0xFF25292F," in gl and "if (GlassSource.light(c)) return PAPER;" in gl
      and "static final GameLook PAPER = new GameLook(false, 0xFFECEDEF, 0xFF14161A, 0xFFFCFCFD," in gl and "new GameLook(true, 0xFF1E2126, 0xFFEEF0F2, 0xFF25292F" in gl.split("NIGHTS = {")[1]
      and "static boolean chose(Context c)" in gp and "GlassSource.light(c) ? NIGHT_OFF : NIGHT_ON" in gp)

pf = text(SAVER / "Prefs.java")
check("a change of «الإضاءة» is told to the home at once, whatever «تبديل الشكل بلا وميض» says (rc8: the screens stayed dark until a force-stop)",
      "if (ctx == null || (!uiSmooth() && !appearanceMoved())) return;" in pf and 'sp.getString("appearanceTold", "dark")' in pf and "private boolean appearanceMoved()" in pf)
sys.exit(1 if failed else 0)
