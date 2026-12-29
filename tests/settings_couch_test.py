#!/usr/bin/env python3
"""4.4 the owner: with «كنبة» the settings are couch-tv's (Seagey/couch-tv, MIT), since 22 December 2026 with the numbers of the approved picture (docs/design/LAYOUT.md §10).
The other looks keep the settings as they are. couch-tv's numbers (its rem: a 120th of the screen), its row kinds, its pages; our rows all there,
the same registry; Arabic mirrored.   python3 tests/settings_couch_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


st, cs, hub = ((APP / f).read_text(encoding="utf-8") for f in ("SettingsActivity.java", "CouchStyle.java", "SettingsHub.java"))
num = lambda name: float(re.search(rf"\b{name} = ([0-9.]+)f", cs).group(1))

# ---- 22 December 2026: the owner approved the picture settings.jpg (docs/design/LAYOUT.md §10): two columns, a plain list at the side
sec = st[st.index("    private void couchSection("):].split("\n    }\n")[0]
check("the side is a plain list: the name alone in one size (no icon, no bar mark, no line that opens under the focus), so it never moves",
      "ic.setVisibility(View.GONE);" in sec and "bar.setVisibility(View.GONE);" in sec and "card.setMinimumHeight(secHeight());" in sec and "return cs.px(adRoomOn ? CouchStyle.SEC_H_LINE : CouchStyle.SEC_H);" in st
      and "couchSectionFocus" not in st and "SEC2_" not in cs and "if (cs == null)\n            x.setAlpha(" in st)
short = dict(zip(re.findall(r"\w+", hub.split("static final String[] SHORT_KEYS = {")[1].split("};")[0]),
                 re.findall(r'"([^"]+)"', hub.split("static final String[] SHORT_LINES = {")[1].split("};")[0])))
check("v2: every section has its line (search aside), plain words: no «*», no «·», no marks",
      set(short) == {"SIMPLE", "PRAY", "PHOTOS", "LOOK", "SAVER", "APPS", "CONTENT", "FAMILY", "LANG", "UPDATE"}
      and not any(ch in v for v in short.values() for ch in "*·✦•★") and short["PHOTOS"] == "أضف صورك أو احذفها، والخلفيات", short)
check("the approved picture's numbers in rem (a 120th of the screen's width; 1 rem = 16 px at 1080p): the edges 98, the side 560, the gap 78, the first row at 186, a section 72 with 4 between (4.4: ten of them since «الوضع البسيط»; nine were 78 with 8, the tenth was under the edge), a row 86 with 10, radius 22",
      "rem = c.getResources().getDisplayMetrics().widthPixels / 120f;" in cs
      and [num(k) * 16 for k in ("SAFE_X", "SIDE", "GAP", "TOP", "SEC_H", "SEC_GAP", "ROW_H", "ROW_GAP", "ROW_RADIUS", "SEC_RADIUS")] == [98, 560, 78, 186, 72, 4, 86, 10, 22, 22]
      and [num(k) * 16 for k in ("TITLE", "HEAD", "SEC_TEXT", "ROW_TEXT", "ROW_VALUE", "SHEAD", "HINT", "BOX", "THUMB_W", "THUMB_H", "THUMB_RADIUS", "HINT_BOTTOM", "PAD")] == [46, 38, 30, 30, 26, 24, 24, 40, 104, 58, 12, 58, 24])
room = int(re.search(r"\bROOM = (\d+)", (APP / "ZadhmLine.java").read_text(encoding="utf-8")).group(1))
sections = len(short)
for line, high in ((0, "SEC_H"), (room, "SEC_H_LINE")):
    box = 1080 - line - 16 * (num("SAFE_Y") + num("HINT_BOTTOM") + 3.25)
    need = 16 * (num("TOP") - num("SAFE_Y") + sections * (num(high) + num("SEC_GAP")) + 1)
    check(f"R-706: the title and all {sections} sections fit the side {'under the line at the top' if line else 'without the line'}: nothing scrolls, so the title is never cut in half", need <= box, (need, box))
check("R-706: the lit row and the lit section grow inside their boxes: their round corners are never cut",
      "list.setClipToPadding(false);   // R-706" in st and "if (grow > 0) { side.setPadding(grow, 0, grow, side.getPaddingBottom()); side.setClipToPadding(false); }" in st and "if (grow > 0) column.setClipChildren(false);" in st
      and num("SIDE") * (num("SEC_SCALE") - 1) / 2 <= num("SIDE_GROW") and (107.75 - num("SIDE") - num("GAP")) * (num("ROW_SCALE") - 1) / 2 <= num("PAD"))
check("R-707: a row and a section are lit only while their own window has the keys: under a question the row it came from is plain",
      "static final int[] LIT = {android.R.attr.state_focused, android.R.attr.state_window_focused};" in cs and cs.count("android.R.attr.state_focused") == 1 and "s.addState(LIT, " in cs and "new int[][] {LIT, " in cs
      and "boolean focused = hasWindowFocus() && (" in cs)
check("R-711: the wide cards of the tvOS look (search, Zadhm's line) are lit by the same rule as their words, so a word is never white on white under a question",
      "bg.addState(CouchStyle.LIT, box(CouchStyle.WHITE));" in (APP / "TvosHub.java").read_text(encoding="utf-8") and "new int[] {android.R.attr.state_focused}" not in (APP / "TvosHub.java").read_text(encoding="utf-8"))
check("…its colours: the home's scene blurred under a veil that leaves a third of its light, rows 8.5 % white, the shown section 15 %, the value 70 %, the focus white with #16141c, the toggle's green #32c75f",
      "SHEET = 0xA8100E14" in cs and "ROW = 0x16FFFFFF" in cs and "SEC_ON = 0x26FFFFFF" in cs and "VALUE = 0xB3FFFFFF" in cs and "INK = 0xFF16141C" in cs and "GREEN = 0xFF32C75F" in cs)
check("…its focus: x1.02 and a shadow, in 200 ms on cubic-bezier(.2,.8,.2,1)",
      "SEC_SCALE = 1.02f, ROW_SCALE = 1.02f;" in cs and "static final long MS = Motion.MS;" in cs and "return Motion.ease();" in cs
      and "static final long MS = 200;" in (APP / "Motion.java").read_text(encoding="utf-8") and "new PathInterpolator(0.2f, 0.8f, 0.2f, 1f)" in (APP / "Motion.java").read_text(encoding="utf-8"))
gs = (APP / "GlassSource.java").read_text(encoding="utf-8")
check("the scene shows through on the refresh too: the veil is part of the page's one drawable (the refresh used to put the look's page back over it)",
      "look = GlassSource.page(this, root, couchVeil());" in st and gs.count("root.setBackground(drawn(a, bm") == 2 and "root.setBackground(GlassPaint.page" not in gs)
check("one line of help under the rows, over nothing (the rows' box ends above it)",
      '"اختيار للتغيير، رجوع للخروج"' in st and "panesLp.bottomMargin = cs.px(CouchStyle.HINT_BOTTOM + 3.25f);" in st and "hintAt.bottomMargin = cs.px(CouchStyle.HINT_BOTTOM);" in st)
check("a row this look decides itself says so and keeps the person's choice for the other looks", st.count("+ couchFixed(),") == 4 and '(tvosFixed().isEmpty() ? couchFixed() : "")' in st
      and st.count("+ tvosFixed(),") == 2 and '"، ثابت في شكل كنبة" : tvosFixed(); }' in st)   # «tvOS» (LAYOUT.md §11) fixes the same rows and its bar's two; the alignment of the apps is the person's there
check("CouchStyle is made whenever the 4.3.2 hub is not (4.4 beta 2: «شكل شاشة الإعدادات» = «كنبة», prefs.settingsStyle(); tests/settings_one_form_test.py)",
      "if (!classic) cs = new CouchStyle(this);" in st and 'classic = !"couch".equals(prefs.settingsStyle());' in st)
check("4.4 beta 2: «شكل شاشة الإعدادات» switches the settings at once: they open again in the other style, on its row (a look only when it is a full-design one: «كنبة»)",
      "prefs.setSettingsStyle(Prefs.SETTINGS_STYLES[i]);" in st and "finish();" in st[st.index('row("شكل شاشة الإعدادات"'):][:900]
      and "finish();" not in st[st.index("private void flipCouch()"):][:300])
check("a weak TV («الوضع الخفيف») gets a nearly solid veil instead of the see-through one",
      'boolean lite = "on".equals(prefs.lite()) || ("auto".equals(prefs.lite()) && Prefs.lowRam(this));' in st and "lite ? CouchStyle.SHEET_LITE : CouchStyle.SHEET" in st)
rowfn = st[st.index("    private View row(String label, String value, int icon, final Runnable onClick) {"):].split("\n    }\n")[0]
check("every registry row is drawn: the couch row is the same row (its key, its action, its section), added where ours was",
      rowfn.index("if (!on(cat)) return offscreen();") < rowfn.index("if (cs != null) {") and "if (onClick != null) actions.put(FocusKey.key(label), onClick);" in rowfn
      and "couchRow(label, value, onClick, FocusKey.key(label));" in rowfn and "list.addView(couch, clp);" in rowfn)
side_rows = sorted({r for r, c in re.findall(r'\{"([^"]+)", ([A-Z]+)\}', hub[hub.index("static final String[][] ROWS = {"):hub.index("static final String[][] HEADERS = {")])})
tree = (ROOT / "docs/SETTINGS-TREE.md").read_text(encoding="utf-8")
unesc = lambda r: re.sub(r"\\u([0-9a-fA-F]{4})", lambda m: chr(int(m.group(1), 16)), r).replace("\u2066", "").replace("\u2069", "")
plain_tree = tree.replace("\u2066", "").replace("\u2069", "")
missing = [r for r in side_rows if unesc(r) not in plain_tree]
check(f"…and every row of the side list's registry ({len(side_rows)}) is in docs/SETTINGS-TREE.md, so nothing is missing in the couch-tv settings", not missing, missing)
couchrow = st[st.index("    private LinearLayout couchRow("):].split("\n    }\n")[0]
check("couch-tv's kinds of row, in one line (the owner, build 413): on/off a ring (green with a tick when on) with its words before it, the value at the far end (a long one wraps there, a longer one under the name: R-836), a link a chevron",
      "state > 0 ? CouchStyle.Mark.RING_ON : CouchStyle.Mark.RING_OFF; val = CouchText.after(value, OnOff.wordEnd(value));" in couchrow
      and "else if (value != null && !value.isEmpty()) val = value;" in couchrow and "if (mark == 0 && !CouchText.short_(val) && onClick != null) mark = CouchStyle.Mark.CHEVRON;" in couchrow
      and "SettingsHub.scopeWords(key)" in couchrow and "new RowText(this, name, v, gap, Math.round((pageWidth - sideWidth) * 0.48f));" in st)
check("both styles' rows: one line in one text size, at most about 80-90 px at 1080p, so 5 or 6 show (they were 180 px and only 3 fit); only a value of more than two lines goes under the name (RowText, R-836)",
      "static final int ROW_SP = 18, ROW_PAD = 8;" in st and "name.setTextSize(TypedValue.COMPLEX_UNIT_SP, ROW_SP);" in rowfn and "val.setTextSize(TypedValue.COMPLEX_UNIT_SP, ROW_SP);" in rowfn
      and "new RowText(this, name, " in rowfn and "card.setPadding(dp(20), dp(ROW_PAD), dp(16), dp(ROW_PAD));" in rowfn
      and num("ROW_H") == 5.375 and num("ROW_TEXT") * 16 * 1.3 + 2 * num("ROW_PAD_Y") * 16 <= 96)
dlg = st[st.index("    private static final class Dlg extends WordsBuilder {"):st.index("    void dress(AlertDialog d) {")]
check("a plain picker (one choice, ticks with «حفظ», or a list) is a page in place with the section's breadcrumb (over «شاشتك», which covers the list, it is a dialog); any with a view, a message or buttons of its own stays a dialog",
      "if (owner.cs != null && (owner.rooms == null || !owner.rooms.showing()) && plain && !raw && items != null && (checks == null || save != null)) {" in dlg and "owner.showPage(p);" in dlg
      and "public AlertDialog.Builder setView(View v) { plain = false;" in dlg and "public AlertDialog.Builder setMessage(CharSequence t) { plain = false;" in dlg
      and "crumb.setText(page != null ? conv(SettingsHub.name(screen)) : \"\");" in st)
check("…Back leaves the page (ticks saved by Back, as the dialog saves them), the focus back on the row that opened it",
      "if (page != null) { closePage(true); return; }" in st and "if (back && p.save != null) p.save.run();" in st and "forceWant = p.back;" in st)
check("the search: a round button beside «الإعدادات» (couch-tv has none), couch-tv's typing box, the rows found as the words are typed",
      "find.setOnClickListener(v -> openSearch());" in st and "box.setBackground(cs.round(on ? CouchStyle.WHITE : CouchStyle.TYPE_BG, CouchStyle.ROW_RADIUS));" in st and "searchIn.setTextColor(on ? CouchStyle.INK : CouchStyle.TEXT);" in st and "setStroke" not in st.split("private void searchRows()")[1].split("private void searchList()")[0] and "searchH.postDelayed(searchNow, SEARCH_MS);" in st
      and "if (cs != null) { openSearch(); return; }" in st)
check("the scene packs' rows have their thumbnails (couch-tv's scene rows)", 'p.thumbs = new String[] {"scene-thumbs/saudi.jpg", "scene-thumbs/couch.jpg"};' in st
      and all((ROOT / f"android/app/src/main/assets/scene-thumbs/{k}.jpg").is_file() for k in ("saudi", "couch")))
check("mirrored for Arabic, right in English: the layout's direction, the chevron toward the page (left in Arabic), the row's way to its section's item",
      "new CouchStyle.Mark(this, mark, Dir.rtl())" in st and "if (rtl) { a.moveTo(x + d / 2, y - d); a.lineTo(x - d / 2, y);" in cs
      and "if (Dir.rtl()) couch.setNextFocusRightId(toSide.getId()); else couch.setNextFocusLeftId(toSide.getId());" in rowfn)
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as d:
        (Path(d) / "Run.java").write_text('''package sa.urtv.screensaver;
public class Run { public static void main(String[] a) {
  System.out.println(CouchText.after("مفعّل (أفق الليل من المغرب إلى الفجر)", 5) + "|" + CouchText.after("متوقف · تتبع مظهر الرئيسية", 5) + "|" + CouchText.after("متوقف", 5)
    + "|" + CouchText.short_("٢٠ ثانية") + "|" + CouchText.short_("ينزّل أحدث صفحة للشاشة فقط، لتحديث التطبيقين") + "|" + CouchText.short_(null));
} }''', encoding="utf-8")
        c = subprocess.run(["javac", "-encoding", "UTF-8", "-d", d, str(APP / "CouchText.java"), str(APP / "OnOff.java"), str(Path(d) / "Run.java")], capture_output=True)
        check("CouchText compiles as plain Java", c.returncode == 0, c.stderr.decode()[-500:])
        r = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-cp", d, "sa.urtv.screensaver.Run"], capture_output=True)
        out = r.stdout.decode("utf-8").strip()
        check("…an on/off value's words after «مفعّل» or «متوقف» without the brackets or the «·»; a short value at the far end, a long one not",
              out == "أفق الليل من المغرب إلى الفجر|تتبع مظهر الرئيسية||true|false|false", out)
else:
    print("NOTE javac not found: CouchText not run here (CI runs it)")
late = []   # R-698: a view that follows its parent's state must say so BEFORE it is put in (View.setDuplicateParentStateEnabled)
for p in sorted((ROOT / "android").glob("*/src/main/java/**/*.java")):
    t = p.read_text(encoding="utf-8")
    for m in re.finditer(r"\b(\w+)\.setDuplicateParentStateEnabled\(true\)", t):
        body = t[max(t.rfind("\n    }\n", 0, m.start()), 0):m.start()]
        if re.search(r"addView\(%s\b" % m.group(1), body) or not re.search(r"\b%s = " % m.group(1), body):
            late.append(f"{p.name}: {m.group(1)}")
check("R-698: every view that follows its row's focus is told so before it is put in the row", not late and "if (cs != null) n.setDuplicateParentStateEnabled(true);" in st, late)
check("R-699: a switch's words lose the English comma too; the rescue's page reads the language each time it opens",
      's.startsWith("،") || s.startsWith(",")' in (ROOT / "android/app/src/main/java/sa/urtv/screensaver/CouchText.java").read_text(encoding="utf-8")
      and (ROOT / "android/launcher/src/main/java/sa/urtv/home/setup/RescueActivity.java").read_text(encoding="utf-8").count("S.reread(") == 2)
sys.exit(1 if failed else 0)
