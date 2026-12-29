#!/usr/bin/env python3
"""4.4, the last look at the pages (R-982 to R-989): the report's code, the letters of «تلاوة», the markets' words and dashed line, «صوتياتي»'s sizes,
the leagues' ticks, the pages with no thin lines, the factory step's title and buttons, the gear of «الوضع البسيط» in the light, no greeting in «صورة فقط»."""
import re, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = []


def check(name, ok, detail=""):
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    if not ok: failed.append(name)


def text(p): return p.read_text(encoding="utf-8")
def part(s, a, b): return s.split(a, 1)[1].split(b, 1)[0]


rep, til = text(HOME / "ReportActivity.java"), text(HOME / "tilawah/MainActivity.java")
check("R-982: the report's code is as large as the room between the title and its words allows, measured in the language and letters of now",
      "Report.side(code.size, roomForCode(page))" in rep and "high -= v.getMeasuredHeight();" in part(rep, "private int roomForCode(", "\n    }") and "HEAD = 336, MOST = 304" in rep)
letter = part(til, "private static final class Letter extends TextView {", "\n    }\n")
check("R-983: a letter of the reciters' column is drawn by its own ink in the middle of its share, smaller when the share is lower, never cut",
      "new Letter(this)" in til and "InkText.draw(c, s, getWidth() / 2f, getHeight() / 2f, p)" in letter and "p.setTextSize(p.getTextSize() * room / ink.height())" in letter and "super.onDraw" not in letter)
chart, mk = text(HOME / "MarketChart.java"), text(HOME / "MarketsActivity.java")
check("R-984: yesterday's close is a dashed path (Android 8 draws drawLine without its dashes)", "c.drawPath(close, p);" in chart and "c.drawLine(" not in part(chart, "DashPathEffect(", "setPathEffect(null)"))
ses = part(mk, "private String session(String code) {", "\n    }\n")
check("R-984: nothing on the page says «مباشر» while a line beside it says the prices are late: there is no switch in front any more (4.4), and the one line under the stock's name says late once, by the same clock",
      'S.t("مباشر")' not in mk and "MarketRules.late(open" in ses and "liveNow() && data.liveAt.containsKey(sym) ? liveOkAt : data.updated" in ses and ses.count("الأسعار متأخرة") == 1
      and "MarketRules.alive(liveNow(), sym, data.liveAt.containsKey(sym), now)" in mk)
au, st = text(HOME / "tilawah/AudioActivity.java"), text(HOME / "tilawah/AudioStore.java")
check("R-985: «صوتياتي» with no file says no size at all, and a size has its unit in the page's language",
      'items.isEmpty() ? S.t("الملفات") : S.t("الملفات: %1$s من %2$s"' in au and "return AudioStore.unit(digits(bytes));" in au and 'S.t("%s م.ب"' in st and 'S.t("%s ك.ب"' in st and st.count("unit(AudioRules.size(") == 2)
lg = text(APP / "LeaguesActivity.java")
check("R-985: a league's tick is a drawing in its box at any letter size, and the box is filled, never an outline",
      "tick.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 22);" in lg and "setStroke" not in part(lg, "private void drawTick(", "\n    }\n"))
up, box, side, wide = text(HOME / "UpdateActivity.java"), text(HOME / "Box.java"), text(HOME / "setup/SideCol.java"), text(HOME / "Wide.java")
steps = part(up, "private final class Stepper extends View", "// ----")
check("R-986: the update's steps are four lights with no line between them and no ring", "drawLine" not in steps and "Style.STROKE" not in steps and steps.count("drawCircle(") == 1)
check("R-986: no page of a box shows a thin scroll line: the words fade where they go on, and an arrow says so (beside the words too)",
      not re.search(r"setVerticalScrollBarEnabled\((?!false)", box + side + wide) and "scroll.setVerticalFadingEdgeEnabled(true);" in box and side.count('"⌄"') == 1 and "s.canScrollVertically(1)" in side)
fac = text(HOME / "setup/FactoryActivity.java")
check("R-987: the factory step has the other pages' title font, and its buttons' words stand in the middle",
      "Wide.big(box);" in fac and "t.setGravity(Gravity.CENTER);" in part(fac, "private TextView button(", "\n    }\n"))
main, mini = text(HOME / "MainActivity.java"), text(HOME / "HomeMini.java")
check("R-988: «الوضع البسيط» in the light: the gear stands on a light tile, on the home and in its preview", "CouchPlan.tile(couch.barLight(), simpleApps > 0)" in main and "boolean barLight() {" in text(HOME / "CouchHome.java") and "CouchPlan.tile(pale, bare)" in mini)
head = part(main, "private void footballHeader() {", "\n    }\n")
check("R-989: «صورة فقط» has no greeting: the big glass clock with «التحية والطقس» off; the plain clock keeps its short one",
      '!lastCfg.greetingOn && "glass".equals(lastCfg.homeClock)' in head and "if (alone) greeting.setVisibility(View.GONE);" in head)
RUN = """package sa.urtv.home;
public final class LastPagesRun { public static void main(String[] a) {
  System.out.println("sides " + Report.side(85, 381) + " " + Report.side(85, 608) + " " + Report.side(177, 100));
  System.out.println("tiles " + (CouchPlan.tile(true, true) >>> 24 > 0xC0) + " " + (CouchPlan.tile(true, false) == CouchPlan.tile(true)) + " " + (CouchPlan.tile(false, true) == CouchPlan.tile(false)));
  System.out.println("sizes " + sa.urtv.home.tilawah.LastSizes.all());
} }"""
SIZES = """package sa.urtv.home.tilawah;
public final class LastSizes { public static String all() { return AudioRules.size(0) + "," + AudioRules.size(1) + "," + AudioRules.size(3 * AudioRules.MB); } }"""
with tempfile.TemporaryDirectory() as tmp:
    t = Path(tmp)
    (t / "LastPagesRun.java").write_text(RUN, encoding="utf-8"); (t / "LastSizes.java").write_text(SIZES, encoding="utf-8")
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), *(str(HOME / f) for f in ("Tr.java", "Report.java", "CouchPlan.java", "NightPics.java", "CouchDepth.java", "ScenePlan.java", "tilawah/AudioRules.java")),
                    str(t / "LastPagesRun.java"), str(t / "LastSizes.java")], check=True)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.LastPagesRun"], check=True, capture_output=True, encoding="utf-8").stdout.split("\n")
check("R-982: each square of the code is a whole number of pixels, the code fills its place", "sides 372 558 100" in out, out)
check("R-988: only the light tile with no tray under it is another one", "tiles true true true" in out, out)
check("R-985: nothing is 0, the smallest file 1 KB", "sizes 0 KB,1 KB,3.0 MB" in out, out)
print("\n" + (f"FAILED {len(failed)}" if failed else "ALL PASS"))
sys.exit(1 if failed else 0)
