#!/usr/bin/env python3
"""4.4 «أشكال جاهزة» (the owner's names and page, 26 Dec 2026): seven looks that set the home and the screensaver at once, the person's own values kept
once and put back by «تلفزيونك», «مخصّص» once a row is changed after; the two open questions behind flags (on); the page of the looks (LooksPage).   python3 tests/presets_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


prefs, st, hub, recv, page, panel = ((APP / f).read_text(encoding="utf-8") for f in ("Prefs.java", "SettingsActivity.java", "SettingsHub.java", "SaverReceiver.java", "LooksPage.java", "LookPanelActivity.java"))
saver = (ROOT / "optimize/saver.sh").read_text(encoding="utf-8")
arr = lambda name: re.findall(r'"([^"]*)"', prefs[prefs.index(f"static final String[] {name} = {{"):].split("};")[0].split("{", 1)[1])
keys, names, fields = arr("PRESETS"), arr("PRESET_NAMES"), arr("PRESET_FIELDS")
check("the seven looks with the owner's names, in his order", keys == ["tv", "couch", "tvos", "sport", "family", "calm", "clean"]
      and names == ["تلفزيونك", "كنبة", "tvOS", "الملعب", "إسلامي", "ليل هادئ", "صورة وساعة"], (keys, names))
about = arr("PRESET_ABOUT")
check("each look has one short line, the owner's (two of them true to what the home shows: «والجاية منوّرة», and no large clock in «ليل هادئ», whose large clock is the screensaver's)",
      about == ["شكلك المعتاد: ساعتك وبطاقاتك والتطبيقات تحت", "ساعة كبيرة ورا الجبل، وثلاث بطاقات فوق التطبيقات", "بطاقة وحدة كبيرة تتبدل، وتطبيقات مربعة",
                "مباراة فريقك كبيرة في الوسط، والمباشر والترتيب جنبها", "كل الصلوات والجاية منوّرة، وآية اليوم وختمة البيت", "شاشة معتّمة والصلاة الجاية بس، للسهر والنوم",
                "صورتك والساعة والتطبيقات بس، بدون أي بطاقة"], about)
old = ("شكلك المعتاد\"", "صورة فقط", "مواقيت يومي", "مباريات اليوم +", "تركيبات", "أشكال بسيطة", "تصميم كامل")
said = {f: [w for w in old if w in "\n".join(l.split(" //")[0] for l in (ROOT / f).read_text(encoding="utf-8").split("\n") if not l.lstrip().startswith(("*", "/*", "//")))]
        for f in [str((APP / n).relative_to(ROOT)) for n in ("Prefs.java", "SettingsActivity.java", "SettingsHub.java", "Words.java", "TvosHub.java", "LookPanelActivity.java", "StartActivity.java", "Parts.java")]
        + ["optimize/saver.sh", "docs/SETTINGS.md", "docs/SETTINGS-TREE.md", "tester/RELEASE-SMOKE.md", "i18n/en/saver.tsv"]}
check("R-1080: no screen, command or page says a look's old name", not any(said.values()), {f: w for f, w in said.items() if w})
vals = prefs[prefs.index("static final String[][] PRESET_VALUES = {"):].split("};")[0]
rows = re.findall(r"\n        \{(.*?)\}", vals)
check("each look gives every field a value or null (the person's own)", len(rows) == 7 and all(len(re.split(r",\s(?![^()]*\))", r)) == len(fields) for r in rows),
      [len(re.split(r",\s(?![^()]*\))", r)) for r in rows])
check("«كنبة» is the Couch look with the apps as icons, «تلفزيونك» the coloured tiles (when nothing of the person's was kept)",
      rows[1].startswith('"couch", "scenes", "glass", "icons"') and rows[0].startswith('"classic", "photos", "plain", "tiles"'), rows[:2])
check("«الملعب» is the football layout with the new sports cards", '"football", null, "plain", null, "livenow,nextmatches,minitable"' in rows[keys.index("sport")]
      and all(f'{{"{c}", ' in prefs for c in ("livenow", "nextmatches", "minitable")), rows[keys.index("sport")])
row = {k: [v.strip() for v in re.split(r",\s(?![^()]*\))", v)] for k, v in zip(keys, [re.sub(r'"([a-z]+(?:,[a-z]+)+)"', lambda m: '"' + m.group(1).replace(",", "+") + '"', r) for r in rows])}
val = lambda k, f: row[k][fields.index(f)].strip('"')
check("each look's values are still its own after the new order, and give what its line says: «إسلامي» the prayers, the ayah and the khatma, «ليل هادئ» the photo 40 % darker with the next prayer alone, «صورة وساعة» no card and no greeting",
      val("family", "cards") == "ISLAM_CARDS" and 'ISLAM_CARDS = "prayerrow,verse,khatma"' in prefs and val("family", "saverPanel") == "prayers" and (val("calm", "wallDim"), val("calm", "cards"), val("calm", "nightDim"), val("calm", "clockSize")) == ("40", "nextprayer", "true", "large")
      and (val("clean", "cards"), val("clean", "greeting"), val("clean", "clock")) == ("none", "false", "glass") and val("sport", "saverPanel") == "matchday", row)
check("the two open questions are flags, both on: it replaces «شكل كنبة»; «صورة وساعة» hides the round buttons",
      "static final boolean PRESETS_REPLACE_COUCH = true;" in prefs and "static final boolean CLEAN_HIDES_BUTTONS = true;" in prefs
      and 'CLEAN_HIDES_BUTTONS ? "hidden" : null' in rows[keys.index("clean")] and 'if (!Prefs.PRESETS_REPLACE_COUCH) row("شكل كنبة"' in st)
hid = re.search(r'BUTTONS_HIDDEN = "([^"]*)";', prefs).group(1)
check("«صورة وساعة» (the owner): the sources, the tasks, the recitation, the markets, the games, the phone and the search hidden; «مركز التحكم» and «تحديث جديد» stay",
      sorted(hid.split("|")[0].split(",")) == ["inputs", "markets", "matches", "phone"] and hid.split("|")[1:] == ["false", "false", "false"]
      and '"inputs"' in prefs[prefs.index("QUICK_BUTTONS = {"):].split("}")[0], hid)
check("4.4 beta 2 «tvOS» (the owner approved the full look): after «كنبة», the tvOS layout, the photos, the plain clock, the tvOS bar; the rest the person's own (no forced dark); it sets the tvOS settings screen",
      rows[2] == '"tvos", "photos", "plain", "glass", null, null, null, null, null, null, null, null' and 'm.put("tvos", "tvos");' in prefs, rows[2])
sp = prefs[prefs.index("    void setPreset(String key) {"):prefs.index("    /** the rows changed since the look was chosen")]   # 4.5: setPreset and the writePreset it holds the lock for
check("the person's own values kept once (the first look chosen), put back before each look, and exactly by «تلفزيونك»",
      'if (before == null) { before = presetNow(); sp.edit().putString("presetBefore", before).apply(); }' in sp and "else presetPut(before);" in sp
      and 'if (before != null) presetPut(before);' in sp and '.remove("preset").remove("presetBefore").remove("presetApplied")' in sp)
check("a row changed after reads «مخصّص» (what the look set is kept, compared row by row); the city, the adhan, the teams and the locks are not fields",
      '.putString("presetApplied", presetNow())' in sp and "String.format(java.util.Locale.ROOT, \"مخصّص (%s، وتغيّر: %s)\"" in prefs
      and not any(f in fields for f in ("city", "adhan", "teams", "pin", "lock")))
check("a TV that had «شكل كنبة» on reads «كنبة», its four values kept as the person's own", 'if (!sp.contains("preset") && sp.getBoolean("couchOn", false))' in prefs
      and 'putString("preset", "couch").putString("presetBefore", before)' in prefs and 'if (PRESETS_REPLACE_COUCH) return "couch".equals(preset());' in prefs)
check("the row is in the first group of «الشكل» (one tree for every settings style, 4.4 beta 4), the picture picker opens from it; 4.4 beta 2 (the owner): only a full-design look («كنبة», 4.4 beta 2 «tvOS») changes the settings screen too, then they open again in it on this row; any other look is drawn again in place",
      'row("أشكال جاهزة", prefs.presetLabel()' in st and "private void pickPreset()" in st and '.putExtra("want", "أشكال جاهزة")' in st
      and "if (styleBefore.equals(prefs.settingsStyle())) { render(); return; }" in st
      and 'm.put("couch", "couch");' in prefs and 'm.put("tvos", "tvos");' in prefs and "FULL_DESIGN_STYLE = fullDesign();" in prefs
      and 'if (!sp.contains("settingsStyleBefore")) sp.edit().putString("settingsStyleBefore", settingsStyle()).apply();' in prefs
      and 'if (sb != null) sp.edit().putString("settingsStyle", sb).remove("settingsStyleBefore").apply();' in prefs
      and '"رجّع الشكل السابق", "أشكال جاهزة", "رجّع بطاقاتك", "رتّب الشاشة بنفسك", "التخطيط", "ترتيب الشاشة", "تخصيص", "شكل كنبة", "المظهر على الرئيسية",' in hub and 'H + "خيارات أخرى للشكل", "شكل شاشة الإعدادات",' in hub and all(f'{{"{r}", LOOK}}' in hub for r in ("أشكال جاهزة", "شكل شاشة الإعدادات", "تخصيص", "رجّع بطاقاتك", "شكل كنبة")) and '{LOOK, H + "أشكال جاهزة والتخطيط", "رجّع الشكل السابق", "أشكال جاهزة",' in hub)
put = st[st.index("    private void applyPreset(String key, boolean noCards) {"):].split("\n    }\n")[0]
check("R-774: OK on the look (or the mix) that is on throws nothing of the person's away (its cases: tests/saver_cards_test.py)",
      "prefs.chooseLook(key, noCards);" in put and "if (noCards || older || !key.equals(lookKey())) { setPreset(key, noCards); return; }" in prefs)
PRE = ROOT / "android/app/src/main/assets/presets"
have = sorted(p.name for p in PRE.iterdir())
def size(p):   # a JPEG's width and height, from its own header
    b = p.read_bytes(); i = 2
    while i < len(b):
        if b[i + 1] in (0xC0, 0xC1, 0xC2): return int.from_bytes(b[i + 7:i + 9], "big"), int.from_bytes(b[i + 5:i + 7], "big")
        i += 2 + int.from_bytes(b[i + 2:i + 4], "big")
check("R-1080: each look's picture is in the app as large as the page shows it (1120 x 630) and its photo beside it (640 x 360), and the piece of photo for a home with no cards (R-1392), nothing else is there, all together under 700 KB",
      have == sorted([k + ".jpg" for k in keys] + ["bg-" + k + ".jpg" for k in keys] + ["tv-none.jpg"]) and size(PRE / "tv-none.jpg") == (688, 120) and all(size(PRE / (k + ".jpg")) == (1120, 630) and size(PRE / ("bg-" + k + ".jpg")) == (640, 360) for k in keys)
      and sum(p.stat().st_size for p in PRE.iterdir()) < 700 * 1024, (have, sum(p.stat().st_size for p in PRE.iterdir())))
tool = (ROOT / ".github/tools/look_pictures.py").read_text(encoding="utf-8")
check("…and how they are made again is a tool", f"KEYS = {keys}".replace("'", '"') in tool and "(1120, 630), (640, 360), 700 * 1024" in tool)
check("saver.sh preset tv|couch|tvos|clean|family|sport|calm; show says «preset: family» or «family (custom)»; given before any one row",
      'preset)     set1 preset "${2:?usage: optimize/saver.sh preset tv|couch|tvos|clean|family|sport|calm|couch-prayers|clean-icons|sport-night|tv-glass}" ;;' in saver and '"\\npreset: " + p.presetShow()' in recv
      and recv.index("if (preset != null) p.setPreset(preset);") < recv.index("if (homeLayout != null) p.setHomeLayout(homeLayout);"))
check("docs/SETTINGS.md has the row and its command", "`optimize/saver.sh preset family`" in (ROOT / "docs/SETTINGS.md").read_text(encoding="utf-8"))

# ---- the four mixes of the betas: off the page (the owner, 26 Dec 2026), and a TV that has one on keeps it
combos = re.findall(r'\{"([a-z-]+)", "([^"]+)", "([^"]+)", "([a-z]+)"((?:, "[a-zA-Z]+=[^"]+")+)\}', prefs[prefs.index("static final String[][] COMBOS = {"):].split("};")[0])
check("four mixes, each one of the looks and a row or two, said with the looks' new names", [c[0] for c in combos] == ["couch-prayers", "clean-icons", "sport-night", "tv-glass"]
      and [c[1] for c in combos] == ["كنبة + الصلوات", "صورة وساعة + أيقونات", "الملعب + ليل هادئ", "تلفزيونك + الساعة الزجاجية"]
      and all(c[3] in keys for c in combos) and all(re.findall(r'"([a-zA-Z]+)=', c[4]) and set(re.findall(r'"([a-zA-Z]+)=', c[4])) <= set(fields) for c in combos), combos)
sc = prefs[prefs.index("    void setCombo(String key) {"):prefs.index("    /** the look chosen (\"tv\" when none)")]   # 4.5: setCombo and the comboNow it holds the lock for
check("a mix: its look first (the person's own kept the same way), then its rows, and it reads as itself until a row is changed after",
      "writePreset(c[3]);" in sc and '.putString("presetCombo", key).putString("presetApplied", presetNow())' in sc
      and 'String name = mix.isEmpty() ? presetName(key) : combo(mix)[1];' in prefs and 'sp.edit().remove("presetCombo").apply();' in prefs
      and 'if (combo(key) != null) { setCombo(key); return; }' in prefs)
stored = re.findall(r'\{"([a-z-]+)", "[^"]+", "[^"]+", ("[^}]+)\}', prefs[prefs.index("static final String[][] COMBOS = {"):].split("};")[0])
check("what a mix sets is what it set", stored == [("couch-prayers", '"couch", "cards=prayerrow"'), ("clean-icons", '"clean", "apps=icons"'), ("sport-night", '"sport", "nightDim=true", "wallDim=40"'), ("tv-glass", '"tv", "clock=glass"')], stored)
pick = st[st.index("\n    void pickLook(String key) {"):].split("\n    }\n")[0]
check("R-1081: a mix that is on marks its look «الحالي» with the mix's own line, on the page, in «tvOS»'s settings and in the panel over the home, and OK there keeps it",
      "String pickKey(String key) { return !presetCombo().isEmpty() && key.equals(preset()) ? presetCombo() : key; }" in prefs
      and "mix != null && mix[3].equals(key) ? mix[2]" in prefs and "String pick = prefs.pickKey(key);" in pick and "applyPreset(pick);" in pick and "() -> pickLook(key)));" in st
      and "conv(prefs.presetAbout(key))" in st and "prefs.presetAbout(Prefs.PRESETS[i])" in page
      and "String now = prefs.preset();" in panel and "prefs.chooseLook(prefs.pickKey(key), false);" in panel)
gone = ("MixPanel", "PresetMotion", "applyCombo", "looksHeight", "HEAD_FULL", "HEAD_SIMPLE", "combo-")
check("the panel of the mixes is gone whole: its class, its motion, its pictures", not any(g in t for g in gone for t in (st, page, prefs)) and not (APP / "PresetMotion.java").exists())

# ---- the page (R-1080; the owner's approved picture, 26 Dec 2026)
check("the row opens the page, and the page tells what was picked: it writes nothing itself", "LooksPage.open(this, prefs, look, pics," in st[st.index("    private void pickPreset() {"):].split("\n    }\n")[0]
      and "this::pickLook, this::backLook);" in st and not re.search(r"prefs\.(set|choose)", page) and "pick.on(it.key);" in page)
to = page[page.index("    private void to(final int i) {"):page.index("    /** a row at rest:")]   # and what it calls: place, move, pictures
check("nothing jumps: every row is laid out once with room for its line (the tallest look's), a press moves rows and shows, never lays out; the title, the picture and the hints take no part in it",
      "tall = Math.max(tall, full[i].getMeasuredHeight());" in page and "translationY(y).alpha(alpha).setDuration(Motion.MS).setInterpolator(Motion.ease())" in to
      and not re.search(r"setLayoutParams|requestLayout|addView|removeView|setText\(|setTextSize|setPadding|title|hints", to))
check("the block and the line answer in the press itself; the picture and the photo are read on the pictures' thread, and one that comes late is dropped",
      "lit[r].setAlpha(on ? 1f : 0f);" in to and to.index("lit[r].setAlpha") < to.index("io.execute(") and "if (asked != i) return;" in to and to.count("asked != i") == 2 and "inPreferredConfig = Bitmap.Config.RGB_565" in page)
check("«الوضع الخفيف»: the rows and the pictures change at once, nothing moves", "calm = Motion.lite(a);" in page and "if (first || calm) { v.setTranslationY(y); v.setAlpha(alpha); }" in to and "picture.put(big, !calm);" in to and "photo.put(behind, !calm);" in to)
check("the pictures are let go: the one before as soon as the new one stands, all of them when the page closes, and one that lands after that", "void release() { gone = true;" in page and "if (gone) { if (b != null) b.recycle(); return; }" in page
      and "photo.release(); picture.release();" in page)
check("the page opens on the look that is on (Android's own first focus was the first row), on its photo, never a plain colour",
      "rows[first].setFocusedByDefault(true);" in page and page.index("photo.put(read(a,") < page.index("dialog.show();"))
check("only the arrows, OK and Back: up and down walk the rows and stay at the ends, the sides do nothing, Back closes",
      "next >= 0 && next < n" in page and "code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT" in page and "KEYCODE_BACK" not in page)
check("focus is a solid block, no line: a look whose own block is close to its page gets its words' colour (a ring marked it)", "GlassStyle.contrast(look.focus | 0xFF000000, look.base) >= 3" in page
      and "setStroke" not in page and "GlassPaint.focused" not in page and "GlassPaint.fill(a, block, 0, 0)" in page)
check("a screen reader hears the look, «الحالي» and its line; the title is the window's; the pictures are silent", 'r.setContentDescription(Words.of(it.name) + (it.tag.isEmpty() ? "" : S.sep() + Words.of(it.tag)) + ". " + Words.of(it.line));' in page and "dialog.setTitle(asks);" in page and "NO_HIDE_DESCENDANTS" in page)
check("large letters: the words get smaller first; the list runs along so that the row in focus stands whole with its neighbours in sight, and what runs under the title or the foot is not drawn; the start and the end of the language", "over = Math.max(0, Math.min(Math.max(over, y0 + tall + below - room), y0 - above));" in to and "y + pitch > room + px(8) ? 0f" in to
      and "root.setLayoutDirection(Dir.layout());" in page and "Gravity.LEFT" not in page and "Gravity.RIGHT" not in page)
words = (APP / "Words.java").read_text(encoding="utf-8")
pats = words[words.index("static final String[] PATTERNS = {"):]
check("R-1082: with English the cards question says «tvOS without cards», whole: its pattern stands before «%s بطاقات»", 0 < pats.index('S.n("%s بدون بطاقات")') < pats.index('S.n("%s بطاقات")'))
check("saver.sh preset takes a mix's key too", "preset tv|couch|tvos|clean|family|sport|calm|couch-prayers|clean-icons|sport-night|tv-glass}" in saver)

# ---- 4.4 beta 2 (the owner approved docs/mockups/full-look 06): the cards question of a full-design look
ask = st[st.index("    private void askCards(final String key) {"):].split("\n    }\n")[0]
check("a full-design look with cards on the home asks once: keep them inside the design (each unfit one named with its replacement, CardFit) or the design without cards; Back cancels",
      "if (pick.equals(key) && Prefs.fullDesign(key) && !prefs.homePanels().isEmpty()) askCards(key);" in pick and '"خلّ بطاقاتي داخل التصميم"' in ask
      and '"%s بدون بطاقات"' in ask and "CardFit.fitted(mine," in ask and "applyPreset(key, i == 1)" in ask)
check("without cards hides them, never loses them: kept in homePanelHidden, the look as chosen (not «مخصّص»), «رجّع بطاقاتك» and «تلفزيونك» bring them back",
      'sp.edit().putString("homePanelHidden", join(mine, ","))' in prefs and 'sp.edit().putString("presetApplied", presetNow()).apply();' in prefs
      and "void restoreHiddenCards()" in prefs and '.remove("homePanelHidden").apply();' in prefs and "static boolean fullDesign(String key) { return FULL_DESIGN_STYLE.containsKey(key); }" in prefs)
# ---- 4.4 beta 2, the owner's test of build 525: a quiet backdrop behind the wide picker that is left (the cards'), and the window that paints itself
mf = (APP / "MixFocus.java").read_text(encoding="utf-8")
check("the cards' picker sits over the home's photo: the busy page behind does not show through, and nothing there is black (R-969)",
      st.count("MixFocus.calm(dialog.getWindow());") == 1 and "FLAG_DIM_BEHIND" in mf and "DIM = 0.3f" in mf
      and st.count("            onlyPhoto(true);") == 1 and st.count("onlyPhoto(false);") == 1 and "settingsColumn.setAlpha(on ? 0f : 1f);" in st and "hint.setAlpha(on ? 0f : 1f);" in st)
wide = (APP / "WideBox.java").read_text(encoding="utf-8")
dv = st[st.index("    private void dressView(View v, final boolean raw) {"):][:400]
check("R-700: a window with its own ink is not painted over", "if (v instanceof ViewGroup && v.getTag() == WideBox.OWN) return;" in dv and st.count(".setTag(WideBox.OWN);") == 2)
check("R-700: a window laid out by hand has the same buttons as every box", "for (int which : WideBox.BUTTONS) WideBox.button(d.getButton(which), look);" in st
      and "if (b == null || b.getTag() == OWN) return;" in wide and "b.setAllCaps(false);" in wide)
sys.exit(1 if failed else 0)
