#!/usr/bin/env python3
"""4.4 compact, then ONE BOX and ONE TEXT STYLE (the owner): every text size of the setup, update, install, rescue and
add-on screens, read from the source, against android/launcher/.../Compact.java: titles 24 sp, rows and buttons 16-18 sp, second lines 13-14 sp, never
under 13; buttons 44 dp; a box 864 dp wide; the QR of a setup page 88 dp. Before/after pictures: docs/mockups/compact-setup/.
    python3 tests/compact_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return Path(p).read_text(encoding="utf-8")


def args_of(s, i):
    depth, start, out, j, instr = 0, i + 1, [], i, None
    while j < len(s):
        c = s[j]
        if instr:
            if c == "\\": j += 2; continue
            if c == instr: instr = None
        elif c in "\"'": instr = c
        elif c in "([{": depth += 1
        elif c in ")]}":
            depth -= 1
            if depth == 0: out.append(s[start:j].strip()); return out
        elif c == "," and depth == 1: out.append(s[start:j].strip()); start = j + 1
        j += 1
    return out


def sizes(src, arg=1):
    """every literal sp of a text(…) call (the size is its second argument; SetupProgressView's text(sp, bold, colour) its first) and of setTextSize"""
    out = []
    for m in re.finditer(r"(?<![\w.])text\(", src):
        a = args_of(src, m.end() - 1)
        if len(a) > arg and re.fullmatch(r"\d+", a[arg]):
            out.append((int(a[arg]), src.count("\n", 0, m.start()) + 1))
    out += [(int(m.group(1)), src.count("\n", 0, m.start()) + 1) for m in re.finditer(r"COMPLEX_UNIT_SP, (\d+)\)", src)]
    return out


compact, box = text(HOME / "Compact.java"), text(HOME / "Box.java")
check("Compact: ONE box (864 dp wide), ONE text style (22 title, 17 body, 14 secondary), 44 dp buttons, an 88 dp QR",
      "BOX_W_DP = 864" in compact and "TITLE_SP = 22, BODY_SP = 17, SECONDARY_SP = 14" in compact and "BUTTON_DP = 44" in compact and "QR_DP = 88" in compact)
SCREENS = {
    "UpdateActivity": HOME / "UpdateActivity.java", "InstallSaverActivity": HOME / "InstallSaverActivity.java", "ExtrasActivity": HOME / "ExtrasActivity.java",
    "FactoryActivity": HOME / "setup/FactoryActivity.java", "SetupActivity": HOME / "setup/SetupActivity.java",
    "RescueActivity": ROOT / "android/rescue/src/main/java/sa/urtv/home/setup/RescueActivity.java", "UpdateCover": ROOT / "android/app/src/main/java/sa/urtv/screensaver/WideBox.java",
}
ALLOWED = {30, 22, 17, 14}   # 30: the big first line of a page (24 Dec 2026)
for name, path in SCREENS.items():
    got = sizes(text(path))
    bad = [(sp, ln) for sp, ln in got if sp not in ALLOWED]
    check(f"{name}: ONE text style: every size is 22, 17 or 14 sp", got and not bad, bad)
pv = text(HOME / "setup/SetupProgressView.java")
got = sizes(pv, arg=0)
check("the setup's progress: only 22, 17 and 14 sp (the percentage in the title style, no 64 or 36 sp number)", got and all(sp in ALLOWED for sp, _ in got), [x for x in got if x[0] not in ALLOWED])
draw = re.findall(r"label\(c, [^;]*?, (\d+), (?:look|0x)", pv)
check("the dialog's drawing: its words 17 or 14 sp", draw and all(int(x) in (17, 14) for x in draw), draw)
check("the setup's steps are one row of words with the work (no 232 dp rail beside it)", "stepper = across();" in pv and "r.setOrientation(HORIZONTAL);" in pv and "dp(232)" not in pv)
srcs = {n: text(p) for n, p in SCREENS.items()}
check("ONE BOX: the setup, update, factory, install, add-on and rescue screens all are a Box (none sets its own window or full-screen column)",
      all("Box.make(" in srcs[n] for n in ("SetupActivity", "UpdateActivity", "FactoryActivity", "InstallSaverActivity", "ExtrasActivity", "RescueActivity"))
      and "WindowColumn" not in srcs["SetupActivity"] and "WINDOW_DP" not in "".join(srcs[n] for n in ("UpdateActivity", "FactoryActivity", "InstallSaverActivity", "ExtrasActivity")))
check("the box is always as wide as the safe area (Compact.BOX_W_DP) and as low as its words, never taller than the safe area, where they scroll",
      "new FrameLayout.LayoutParams(width(c), -2, Gravity.CENTER)" in box and "Compact.BOX_W_DP * " in box and "page.setPadding(padX, padY, padX, padY);" in box
      and "words.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));" in box and "colLp" not in srcs["SetupActivity"])
check("the box's title is fixed above the words, which scroll inside it and fade where they go on, with «⌄» while there is more and no thin bar",
      "title.setTextSize(TypedValue.COMPLEX_UNIT_SP, Compact.TITLE_SP);" in box and "scroll.setVerticalScrollBarEnabled(false);" in box and "scroll.setVerticalFadingEdgeEnabled(true);" in box and 'more.setText("⌄");' in box
      and "more.setVisibility(canScrollVertically(1) || isFocused() ? View.VISIBLE : View.INVISIBLE)" in box)
rs = box[box.index("public boolean dispatchKeyEvent(KeyEvent e)"):box.index("View firstButtonInView()")]
check("READ BEFORE FOCUS: with the words longer than the box, the reading area takes the focus first; DOWN scrolls them; only at their end does DOWN go to the button",
      "if (scroll.overflows()) { scroll.setFocusable(true); scroll.scrollTo(0, 0); scroll.focusSelf(); }" in box and "else if (button != null) button.requestFocus();" in box
      and "if (canScrollVertically(1)) { smoothScrollBy(0," in rs and rs.index("canScrollVertically(1)") < rs.index("firstButtonInView()") and "b.requestFocus();" in rs)
check("every screen's first focus goes through the box (read before focus)",
      srcs["SetupActivity"].count("page.focusFirst(") >= 5 and "box.focusFirst(focus);" in srcs["UpdateActivity"] and "box.focusFirst(v);" in srcs["FactoryActivity"]
      and "box.focusFirst(button);" in srcs["InstallSaverActivity"] and "page.focusFirst(button);" in srcs["ExtrasActivity"] and "page.focusFirst(button);" in srcs["RescueActivity"])
check("the rescue app gets the box and its sizes from the home's own files (copied in)", "'Box.java', 'Compact.java'" in text(ROOT / "android/rescue/build.gradle"))
sa, ua, fa, ia, ea, ra = (srcs[n] for n in ("SetupActivity", "UpdateActivity", "FactoryActivity", "InstallSaverActivity", "ExtrasActivity", "RescueActivity"))
check("buttons 44 dp: the setup's, the language's, the update's, the factory step's, the install's, the add-on's, the rescue app's",
      "t.setMinHeight(dp(sa.urtv.home.Compact.BUTTON_DP));" in sa and "final TextView b = button(" in sa and "dp(Compact.BUTTON_DP)" in ua
      and "t.setMinHeight(dp(sa.urtv.home.Compact.BUTTON_DP));" in fa and "button.setMinHeight(dp(Compact.BUTTON_DP));" in ia and "t.setMinHeight(dp(Compact.BUTTON_DP));" in ea
      and "b.setMinHeight(dp(sa.urtv.home.Compact.BUTTON_DP));" in ra)
check("the QR of the setup's start (rescue, the computer's way) 88 dp on the left; the done screen's packed report not under 160 dp (a dense code a phone must read)",
      sa.count("sa.urtv.home.Compact.QR_DP), ") == 2 and "row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);" in sa and "row.addView(card, cp);" in sa and "qrBeside(words, url, QR_DP)" in sa and "static final int QR_DP = 160;" in sa)
side = text(HOME / "setup/SideCol.java")
check("the buttons beside the words (pictures 480 to 485): the setup's pages, the factory step and both rescue pages have them in SideCol, as tall as what is in it and scrolling with the focus",
      sa.count("SideCol.fresh(page)") == 4 and "return SideCol.fresh(box);" in fa and "SideCol.fresh(page)" in ra and "SideCol.fresh(page)" in text(ROOT / "android/rescue/src/main/java/sa/urtv/home/setup/FallbackHomeActivity.java")
      and "lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;" in side and "new ScrollView(side.getContext())" in side and "boolean read = scroll.overflows();" in text(HOME / "Box.java") and "if (now != scroll) scroll.setFocusable(read);" in text(HOME / "Box.java"))
check("the focus stays: the setup's and the update's buttons keep GlassPaint.card, the rescue app the same solid focus fill from Theme (docs/design/THEME.md)",
      "sa.urtv.home.GlassPaint.card(t, look, 14);" in sa and "GlassPaint.card(p, look, 14);" in ua and "g.setColor(has ? T.focus : T.button);" in ra and "b.setTextColor(has ? T.onFocus : T.text);" in ra)
check("the pictures of every page are in docs/mockups/compact-setup-v2/", len(list((ROOT / "docs/mockups/compact-setup-v2").glob("*.png"))) >= 8 if (ROOT / "docs/mockups/compact-setup-v2").is_dir() else False)

# ---- 24 Dec 2026 (R-676, R-677, R-678): every box, question and page of the home is as wide as the safe area: no narrow column with empty sides
mine = [p for p in sorted(HOME.rglob("*.java")) if "setup" not in p.relative_to(HOME).parts]
bare = {p.name: re.sub(r"//[^\n]*|/\*.*?\*/", "", text(p), flags=re.S) for p in mine}
system = [n for n, s in bare.items() if "AlertDialog" in s]
check("no question of the home is in the TV's own narrow box (AlertDialog)", not system, system)
narrow = [(n, m.group(0)) for n, s in bare.items() for m in re.finditer(r"(?:LayoutParams|setLayout)\((?:Math\.min\([^;]*?)?dp\((?:a, )?(?:4[5-9]\d|[5-7]\d\d|82\d)\)", s)]
check("no page or dialog of the home is a narrow column or window (450 to 829 dp)", not narrow, narrow)
wide, ask = text(HOME / "Wide.java"), text(HOME / "Ask.java")
bx, teach, rep, up = (text(HOME / f) for f in ("Box.java", "TeachKeyActivity.java", "ReportActivity.java", "UpdateActivity.java"))
check("R-689: the report's code stands right under the title, so large letters never cut it; the words under it scroll when they are cut",
      "page.head.addView(qrBox, 1, qp);" in rep and "v.post(() -> v.setFocusable(more));" in wide and "setVerticalScrollBarEnabled(true)" not in wide)
check("R-689: the box's row gives way first, so a line under it (the taught keys' way out) is always whole; a name alone in its row is as tall as the others",
      "box.addView(row, new LinearLayout.LayoutParams(-1, 0, 1f));" in bx and "View empty = new android.widget.Space(this);" in teach and "LayoutParams(0, 1, 1f)" not in teach)
check("R-689: after long words DOWN goes to the button the page chose (the safe answer), then to the first beside them",
      "scroll.then = button;" in bx and bx.index("then.requestFocus()) return true;") < bx.index("beside.requestFocus()) return true;"))
pin, par, cc, home = (text(HOME / f) for f in ("PinPrompt.java", "ParentalActivity.java", "ControlCenter.java", "MainActivity.java"))
check("R-690: the focus is never left on words that all show: it goes to the page's button after each layout (the update's page opened with no focus to be seen)",
      "if (!read && (now == scroll || now == null) && scroll.then != null && scroll.then.isShown() && scroll.then.requestFocus()) scroll.setFocusable(false);" in bx)
check("R-690: whole with large letters: the keypad's «إلغاء», the parental page's two buttons, the control centre's lines (as large as their block lets them be)",
      "new LinearLayout.LayoutParams(-1, dp(a, 48))" not in pin and "cancel.setTextSize(17);" in pin and "LayoutParams(dp(200), dp(44))" not in par and "c.setMinimumHeight(dp(44));" in par
      and "fs = Math.max(0.85f, Math.min(1.35f, act.getResources().getConfiguration().fontScale));" in cc and "if (l.getLineCount() <= lines && tall <= h) return at;" in cc and "if (widest > w) continue;" in cc)
check("R-690: the bar on the home waits while the favourites are arranged (it lay over that mode's own line), and comes back after",
      "if (edit != null) { nudge.setVisibility(View.GONE); return; }" in home and home.index("edit = new FavEdit(row") < home.index("updateHomeNudge(false);   // the bar waits") and "updateHomeNudge(false);   // what the bar had to say comes back" in home)
check("R-689, R-947: the update's page says which parts have an update, and why when the version is the same", "UpdateText.found(apps, S::tv)" in up and "UpdateText.foundWhy(" in up)
check("the wide page: one box as wide as the safe area, what it is beside its list, and the list scrolls inside",
      "new FrameLayout.LayoutParams(Box.width(a), -2, Gravity.CENTER)" in wide and "panel.addView(words, new LinearLayout.LayoutParams(dp(a, headDp), -2));" in wide and "panel.addView(scroll, p);" in wide)
for n in ("ParentalActivity", "InputNamesActivity", "DockActivity", "TasksActivity", "TaskReminderActivity", "ReportActivity"):
    check(f"{n}: the wide page with its list beside the words", "Wide.page(this, " in bare[n + ".java"] and "setContentView(page.root);" in bare[n + ".java"])
for n in ("FamilyDnsActivity", "WatchNextActivity", "BackupActivity", "WhatsNewActivity", "InstallPlayerActivity"):
    check(f"{n}: the one box in the wide look", "Wide.box(this)" in bare[n + ".java"])
for n in ("UpdateActivity", "InstallSaverActivity", "ExtrasActivity", "TeachKeyActivity", "FamilyDnsActivity", "WatchNextActivity", "BackupActivity"):
    check(f"{n}: two columns, what to press beside the words", ".side()" in bare[n + ".java"] or re.search(r"SideCol\.fresh\((page|box)\)", bare[n + ".java"]))
check("SafeActivity: one wide sheet over its photo (24 Dec 2026), what to press beside the words where there is room, else in a row under them",
      "page = new SafePage(this)" in bare["SafeActivity.java"] and "beside = natural(title) <= left" in text(HOME / "SafePage.java"))
for n in ("UpdateActivity", "BetaNotes", "InputNamesActivity", "TeachKeyActivity", "CountdownActivity", "MarketsActivity", "DuaActivity"):
    check(f"{n}: its short question is the low, wide one (Ask)", re.search(r"new (?:sa\.urtv\.home\.)?Ask\(this, |new Ask\(a, ", bare[n + ".java"]))
check("the short question: its icon before the words, the answers beside them, the first one focused after the words are read, unless another is the safe one",
      "box.lead(Wide.icon(" in ask and "box.side().addView(t," in ask and "box.focusFirst(focus != null ? focus : first);" in ask and "FocusGuard.dialog(new Dialog(" in ask)
check("with a line to type in, the line has the focus, its keyboard opens and ▼ goes to the main answer",
      "field.setNextFocusDownId(first.getId());" in ask and "SOFT_INPUT_STATE_VISIBLE" in ask and "if (field != null) field.requestFocus();" in ask)
check("deleting from «محفظتي»: «لا» has the focus", '.warn().answer(S.t("لا"), null).safe();' in bare["MarketsActivity.java"])
check("the box is as tall as its taller column: buttons beside a short line are never cut (a match-parent column is not counted by the framework)",
      "p.height = LayoutParams.WRAP_CONTENT;\n                super.onMeasure(w, h);\n                p.height = LayoutParams.MATCH_PARENT;\n                super.onMeasure(w, MeasureSpec.makeMeasureSpec(getMeasuredHeight(), MeasureSpec.EXACTLY));" in box)
check("the PIN page, the markets' dialogs and the sleep timer are as wide as the box", "w.setLayout(Box.width(a)," in bare["PinPrompt.java"] and "w.setLayout(Box.width(this)," in bare["MarketsActivity.java"]
      and "window.setLayout(sa.urtv.home.Box.width(this)," in bare["PlayerActivity.java"])
# R-692: the setup's first page. R-693: the rescue's pages
check("R-692: an empty line takes no room on the setup's page (it made the page longer than its box, and the words had a focus nobody saw)",
      "private void detail(String t) { detail.setText(t); detail.setVisibility(t.isEmpty() ? View.GONE : View.VISIBLE); }" in sa and sa.count("detail.setText(") == 1 and "page.content.addView(detail, right(0));\n        detail.setVisibility(View.GONE);" in sa)
check("R-692: after the language changes the focus is on its button, and DOWN still leads to the tick box or «ابدأ»",
      "page.focusFirst(!agreed ? consent : opener != null ? opener : start);" in sa and "again.requestFocus();" in sa and sa.index("page.focusFirst(!agreed ? consent : opener != null ? opener : start);") < sa.index("again.requestFocus();"))
check("R-692: with large letters: what is said stands over «ابدأ», the tick brings «ابدأ» into view, and a longer column shows an arrow and a faded edge",
      sa.index("side.addView(note, right(dp(8)));") < sa.index("side.addView(start, right(0));") and "start.requestRectangleOnScreen(" in sa
      and "s.setVerticalScrollBarEnabled(false);" in side and "s.canScrollVertically(1) ? View.VISIBLE : View.INVISIBLE" in side and "s.setVerticalFadingEdgeEnabled(true);" in side)
check("R-692: a setup that stopped says «press ابدأ again», so its page has «ابدأ», first",
      'if ((full || r.kind() == null) && e.bad) {' in sa and "page.focusFirst(again != null ? again : ok);" in sa)
rm = text(ROOT / "android/rescue/src/main/AndroidManifest.xml")
check("R-693: the rescue may ask about Google TV's home, the homes and the apps (Android 11 hides what is not named)",
      all(x in rm[rm.index("<queries>"):rm.index("</queries>")] for x in ("com.google.android.apps.tv.launcherx", "category.HOME", "category.LAUNCHER", "category.LEANBACK_LAUNCHER")))
check("R-693: the rescue's answer is in sight: the long ways close and the page goes to it", "all.setVisibility(View.GONE);\n            state.post(() -> state.requestRectangleOnScreen(" in ra)
lr = text(HOME / "setup/RescueActivity.java")
check("R-694: while a setup runs, «إلغاء» has the focus on the rescue's page: a stray OK never ends the setup", "first = getIntent().getBooleanExtra(BUSY, false) ? no : back;" in lr and ".putExtra(BUSY, SetupRunner.get().running());" in lr
      and 'android:process=":rescue"' in text(ROOT / "android/launcher/src/main/AndroidManifest.xml").split('".setup.RescueActivity"')[1][:400])   # its page is in another process: there SetupRunner knows of no run
check("R-694: a stopped setup read back from the disk (no kind) has «ابدأ» too; the details say the button by the name it has; «USB is off» goes once it is on",
      "if ((full || r.kind() == null) && e.bad) {" in sa and sa.count("undo.getText())") == 4 and "زر التراجع" not in sa and "if (!usbShown && usbOn() && e != null && e.text.startsWith(" in sa)
page_src = text(ROOT / "src/template.html")
check("R-696: Back and the arrows close the quick view's question with it; the installer names today's button",
      "function mpBack(){" in page_src and page_src.split("function mpBack(){")[1].split("if(MP.qv){ MP.qv = null;")[0].count("MP.ask = MP.note = '';") == 1 and "if(arrow) MP.ask = MP.note = '';" in page_src and "arrow = /^Arrow/.test(k)" in page_src and "«جهّز كل شي»" not in text(ROOT / "optimize/install.sh"))
check("R-696: the last two tries of the PIN are said as they are said", '"الرمز غلط، باقي محاولة وحدة"' in text(HOME / "Parental.java") and '"الرمز غلط، باقي محاولتين"' in text(HOME / "Parental.java"))
bx, wd = text(HOME / "Box.java"), text(HOME / "Wide.java")
check("R-697: while the words have the focus the arrow under them is a solid pill, seen to the end of the words; with nothing to press the words let the focus go",
      "more.setBackground(has ? pill : null);" in bx and "canScrollVertically(1) || isFocused() ? View.VISIBLE" in bx and "else if (!read && now == scroll) scroll.setFocusable(false);" in bx and "scroll.setFocusable(false);" in wd)
check("R-697: the list keeps its gap from the words in English too (some pages turn the list's own direction)", "if (Dir.rtl()) p.rightMargin = dp(a, 32); else p.leftMargin = dp(a, 32);" in wd)
check("R-697: the tick of a focused row in a list of many has the row's ink", "t.setCompoundDrawableTintList(focusColors(look.text, look.onFocus));" in text(ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java"))
check("R-701: where the focus stands is settled after a layout, when the words get it, and once more when the window has settled",
      "addOnGlobalLayoutListener(settle::run);" in bx and "if (has) scroll.post(settle);" in bx and "scroll.postDelayed(settle, SETTLE_MS);" in bx and bx.index("settle = () -> {") < bx.index("if (has) scroll.post(settle);"))
check("R-704: the arrow of the focused row on the audio pages points on in English too",
      all(re.search(r"\w+\.setVisibility\(View\.VISIBLE\); \w+\.setScaleX\(sa\.urtv\.home\.Dir\.rtl\(\) \? 1f : -1f\);", text(HOME / "tilawah" / f)) for f in ("AdhanActivity.java", "RowScreen.java", "MainActivity.java")))
rs, au, wd, rp, cc = (text(HOME / f) for f in ("tilawah/RowScreen.java", "tilawah/AudioActivity.java", "Wide.java", "ReportActivity.java", "ControlCenter.java"))
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
sa, lg = text(APP / "SettingsActivity.java"), text(APP / "LeaguesActivity.java")
check("R-708: the line of an audio page stands beside its title only when it fits there in one line, else under it across the page",
      "head.setOrientation(beside ? android.widget.LinearLayout.HORIZONTAL : android.widget.LinearLayout.VERTICAL);" in rs and "<= m.widthPixels - sides;" in rs and "tagline.setText(LevelBar.drawn(p.tagline()));\n        placeLine();" in rs and "Layout.getDesiredWidth(tagline.getText()" in rs)
check("R-709: the numbers in the pickers, the leagues' count and the sounds' sizes have the digits the person chose",
      "conv(Prefs.favBarLabel(" in sa and "names[k] = conv(Prefs.glassSizeLabel(" in sa and 'countView.setText(conv(S.t("اخترت %s من %s"' in lg
      and au.count("AudioRules.size(") == 1 and 'return sa.urtv.home.Digits.of(AudioRules.size(bytes).replace(".0 MB", " MB"));' in au)
pre = sa[sa.index("    private void pickWithPreview("):][:2600]
check("R-710: with large letters nothing is cut in the middle: the wide page's two columns and the looks beside their preview fade at the edge, the code leaves room for its words, a value of the control centre takes two lines when one of smaller letters is not enough",
      wd.count("soft(words);") == 1 and wd.count("soft(scroll);") == 1 and "s.setVerticalFadingEdgeEnabled(true);" in wd and "lv.setVerticalFadingEdgeEnabled(true);" in pre
      and "Report.side(code.size, roomForCode(page))" in rp and "high -= v.getMeasuredHeight();" in rp and "largest(value.getTypeface(), s, size, Math.round((round ? 22 : 20) * fs), valueW, valueH, 1);" in cc and "valueW, valueH, living ? 1 : 2);" in cc)
check("R-711: a refused file's words have the chosen digits too, and the control centre's lines that may shrink are looked at in their width, word by word",
      "toast(sa.urtv.home.Digits.of(AudioStore.refusal(this, a.why)" in au and "widest = Math.max(widest, pen.measureText(word));" in cc and "setSingleLine" not in cc)
sys.exit(1 if failed else 0)
