#!/usr/bin/env python3
"""4.4 review round 3 (the home): one section per finding that was right. The plain rules run on a JVM, the rest is read in the source.
    python3 tests/home_review3_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {str(detail)[:600]}"))
    failed += not ok
def src(p): return re.sub(r"(?<!:)//[^\n]*", "", Path(p).read_text(encoding="utf-8"))
def body(s, head): return s.split(head, 1)[1].split("\n    }\n")[0] if head in s else ""

# 1: every page (WebView) of the home runs its timers when it is made: pauseTimers() of the page before it is process-wide
cards = src(HOME / "CardsActivity.java")
made = body(cards, "private void ask(String u) {")
check("1: «بطاقاتك»'s page made after onResume runs at once (its timers too), before it loads; made behind another screen it waits for onResume",
      "if (inFront) { web.onResume(); web.resumeTimers(); }" in made and made.index("web.resumeTimers()") < made.index("web.loadUrl("))
check("1: …it knows whether it is in front", "inFront = true;" in body(cards, "protected void onResume() {") and "inFront = false;" in body(cards, "protected void onPause() {"))

# 2: the settings app's copy of «الوضع البسيط» follows the press, not the next open
mode, mask, prov = src(HOME / "CleanMode.java"), src(APP / "CleanMask.java"), src(APP / "ConfigProvider.java")
tell = body(mode, "private static void tell(Context c) {")
check("2: the switch and the prayer line tell the settings app, on a thread, what stands then", re.search(r"static void setOn\([^\n]*tell\(c\);", mode) and re.search(r"static void setPrayer\([^\n]*tell\(c\);", mode)
      and "new Thread(" in tell and "synchronized (CleanMode.class)" in tell and '"clean_mask"' in tell and tell.index("synchronized") < tell.index("on(app)") and "catch (RuntimeException" in tell)
got = prov.split('if ("clean_mask".equals(method)) {', 1)[-1].split("\n        }\n")[0]
check("2: …which takes it from the home only, keeps it, and tells its open screens when it is another", "READ_CONFIG" in got and "CleanMask.keep(c," in got and got.index("SecurityException") < got.index("CleanMask.keep")
      and "now == seen.getInt(" in body(mask, "static synchronized void keep(Context app, int now) {") and "sendBroadcast(" in body(mask, "static synchronized void keep(Context app, int now) {"))
hub = src(APP / "YourTvHubActivity.java")
check("2: «تلفزيونك» still opens with the kept copy, never a query on the screen's thread", "query(" not in hub and ".call(" not in hub and "return kept;" in body(mask, "static int state(Context c) {"))

# 3, 4, 10: the home
main = src(HOME / "MainActivity.java")
wire = body(main, "private void wireFocus() {")
gear = wire.split("if (settingsCard != null) {", 1)[-1].split("\n        }\n")[0]
check("3: «الإعدادات» at the row's end goes up where the favourites go, and down as the last of them; never sideways to it", "settingsCard.setNextFocusUpId(topId);" in gear and "settingsCard.getId() : end.getNextFocusDownId()" in gear)
res = body(main, "protected void onResume() {")
turn = "if (clockFirstDone && !cleanAsked && otherHome(chosenLayout)) { cleanAsked = true; recreate(); }"
check("4: back from «الوضع البسيط» the other home is built before any work for this one", turn in res and "if (cleanAsked) return;" in res and res.index(turn) < res.index("if (cleanAsked) return;") < min(res.index(x) for x in ("buildApps();", "updateClock();", "homeCard.refresh();", "refreshSideCards();", "applyClean();")))
check("4: …after the tick is registered (onPause takes it off)", turn in res and res.index("registerReceiver(tick, tf);") < res.index(turn))
first = body(main, "private void updateClock() {")
create = body(main, "protected void onCreate(Bundle b) {") or main.split("void onCreate(", 1)[1].split("\n    }\n")[0]
check("4: …never a second time: only a return asks (clockFirstDone is this screen's own, set by its first resume), and a screen is made with the switch as it stands", "clockFirstDone = true;" in first and -1 < res.find("clockFirstDone") < res.index("updateClock();")
      and "static boolean clockReading" not in main and "firstLook();" in create and "cleanShown = CleanMode.shown(this);" in body(main, "private void firstLook() {") and main.count("recreate(); }") <= 4)   # 4.5: the fourth is «وضع الضيوف» pressed while this home is in front (guestsChanged), behind the same cleanAsked
swipe = main.split("nowCard.setOnTouchListener(", 1)[1].split("});")[0]
check("10: a slow swipe on «يُتلى الآن» is not a long press", "ACTION_MOVE" in swipe and swipe.index("cancelLongPress()") < swipe.index("ACTION_UP"))

# 6: the countdown's old words are off the disk before the page is asked again
back = body(cards, "protected void onActivityResult(int req, int res, android.content.Intent data) {")
check("6: a changed countdown: its old words leave the disk too, off the screen's thread, before the page is asked", "CardWords.drop(app, COUNTDOWN);" in back and back.index("io.execute(") < back.index("CardWords.drop(") < back.index("ask();"))
check("6: …and only that card's", "all.remove(kind)" in body(src(HOME / "CardWords.java"), "static void drop(Context c, String kind) {"))

# 7: the picture of the strip uses the home's density
strip = body(src(HOME / "HomeMini.java"), "private void strip(Canvas g, String[] five, String place, boolean match) {")
check("7: the strip in the small picture is measured in the home's own dp (ScreenFit), not the app's", "float d = ScreenFit.fit(c).getResources().getDisplayMetrics().density" in strip and "dm.density" not in strip)

# 11: leaving «ترتيب المفضلة» with an app in the hand
check("11: left with an app in the hand: its new place is saved", "if (moving >= 0) drop();" in body(src(HOME / "DockActivity.java"), "protected void onPause() {"))

# 12: the page of «الوضع البسيط» reads the look as it is now
clean = src(HOME / "CleanActivity.java")
fresh = body(clean, "private void freshLayout() {")
check("12: the layout is read again off the screen's thread, whichever home it draws; «الشكل» comes or goes with it and never takes the focus away with it", "freshLayout();" in body(clean, "protected void onCreate(Bundle b) {")
      and "ConfigSnapshot.read(app)" in fresh and "layout = now.homeLayout;" in fresh and fresh.index("main.requestFocus()") < fresh.index("shape.setVisibility(") and "looks();" in fresh)
check("12: …and «أشياء ثانية» opens on its first row that shows", "r != shape || twoHomes()" in clean and "twoHomes() ? shape : ticks.get(0)" in clean)

tab = next(re.findall(r'"(\w+)"', l) for l in src(HOME / "CardsPlan.java").split("\n") if '{"nextmatch", "matches",' in l)   # «بطاقاتك»'s tab of the matches
RUN = r"""
package sa.urtv.home;
import java.util.*;
public class Review3Run {
    static void check(String n, boolean ok, String d) { System.out.println((ok ? "PASS " : "FAIL ") + n + (ok ? "" : "  -> " + d)); }
    static String word(String key, Object v) { Map<String, Object> m = new HashMap<>(); m.put("home_layout_hint", 1); if (key != null) m.put(key, v); return HomeDrawn.word(f -> f.equals("MainActivity") ? m : new HashMap<String, Object>()); }
    public static void main(String[] a) {
        check("5: «المباريات والأندية» off: the national team's card goes with the others", HomeCardChoice.withoutParts("national,verse", "off=matches").equals("verse") && HomeCardChoice.withoutParts("national", "off=matches").equals("none")
            && HomeCardChoice.withoutParts("national,verse", "off=weather").equals("national,verse"), HomeCardChoice.withoutParts("national,verse", "off=matches"));
        List<String> all = Arrays.asList(a), left = new ArrayList<>();
        for (String k : all) if (!HomeCardChoice.withoutParts(k, "off=matches").equals("none")) left.add(k);
        check("5: no card of the matches' tab stays", all.size() > 9 && left.isEmpty(), left.toString());
        check("8: at night a new photo is not a change of the settings", word(null, null).equals(word("wallNight", 7)) && word(null, null).equals(word("wallSmallNight", true)) && !word(null, null).equals(word("another", 1)), "");
    }
}
"""
if not shutil.which("javac"):
    print("SKIP the rules on a JVM: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        t = Path(tmp) / "Review3Run.java"
        t.write_text(RUN, encoding="utf-8")
        c = subprocess.run(["javac", "-encoding", "UTF-8", "-nowarn", "-d", tmp + "/o", "-sourcepath", str(ROOT / "android/launcher/src/main/java"), str(t), str(HOME / "HomeCardChoice.java"), str(HOME / "CardsPlan.java"), str(HOME / "HomeDrawn.java")], capture_output=True, text=True)
        check("the rules compile with no Android in them", c.returncode == 0, c.stderr)
        if c.returncode == 0:
            r = subprocess.run(["java", "-Dstdout.encoding=UTF-8", "-cp", tmp + "/o", "sa.urtv.home.Review3Run", *tab], capture_output=True, text=True, encoding="utf-8")
            print(r.stdout, end="")
            failed += r.stdout.count("FAIL ") + (r.returncode != 0)
times, parts = src(HOME / "tilawah/PrayerTimes.java"), src(HOME / "tilawah/DayParts.java")
check("last night's Isha is worked out once, with its correction, not at every question of the home", "before = PrayerTimes.ishaOf(c, yesterday, place);" in parts and "if (!k.equals(ishaKey))" in times and "if (saved != null) t.apply(saved);" in body(times, "static synchronized long ishaOf("))
home = src(HOME / "MainActivity.java")
check("«كل التطبيقات»: with nothing under the row, down stays on it", "allAppsCard.setNextFocusDownId(last.getNextFocusDownId() == last.getId() ? allAppsCard.getId() : last.getNextFocusDownId());" in home)
page = (ROOT / "src/template.html").read_text(encoding="utf-8"); part = page.split("const CARD_PART = {", 1)[1].split("};")[0]
rows = re.findall(r'\{"(\w+)", "(\w+)"\}', src(HOME / "HomeCardChoice.java").split("CARD_PARTS", 1)[1].split("};")[0])
odd = [k for k, v in rows if not re.search(r"\b%s: '%s'" % (k, v), part)]
check("the screensaver's page and the home hide the same cards when a part is off", len(rows) > 15 and not odd, odd)
check("«الإعدادات»: down goes on to «صفوف تحت المفضلة», and builds them, as from «كل التطبيقات»", "int end = first.get(Math.max(0, Math.min(d, first.size()) - 1)).getId();" in home and "if (settingsCard != null && !trayBelow(settingsCard)) settingsCard.setNextFocusDownId(end);" in home and "(from == settingsCard && settingsCard != null);" in home)
check("back with the simple mode's other look: judged by the person's own layout, not by the simple home's", "otherHome(chosenLayout)" in home and home.index("chosenLayout = cfg.homeLayout;") < home.index("cfg = nightTick(simple(cfg));"))
check("the countdown's old page says nothing after a new date", "if (asked != web || isDestroyed()) return;" in cards and cards.index("letGo(); words.remove(COUNTDOWN);") < cards.index("CardWords.drop(app, COUNTDOWN);"))
print("all passed" if not failed else f"{failed} failed")
sys.exit(1 if failed else 0)
