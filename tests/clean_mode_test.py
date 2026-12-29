#!/usr/bin/env python3
"""4.4 «الوضع البسيط» (until 4.3 «UrTV النظيف»; the owner: one press): a clock and the apps. It is a MASK over the home: nothing of the person's is written, so the switch off is the home as
it was, for every ready look and every choice of extras. The rules run on a JVM (CleanKeep, and the home's own ConfigSnapshot.simple cut out of its file), the wiring is read from the source.
Run: python3 tests/clean_mode_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok

def src(n): return (HOME / n).read_text(encoding="utf-8")
def app(n): return (APP / n).read_text(encoding="utf-8")
def body(s, sig):
    i = s.index(sig); return s[i:s.index("\n    }\n", i) + 7]
act, mode, main, card, bar, couch, dock = src("CleanActivity.java"), src("CleanMode.java"), src("MainActivity.java"), src("HomeCard.java"), src("PillBar.java"), src("CouchHome.java"), src("DockReceiver.java")
man = (ROOT / "android/launcher/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
sman = (ROOT / "android/app/src/main/AndroidManifest.xml").read_text(encoding="utf-8")
saver, hub, tvos, parts, start, prefsj, mask = app("SettingsActivity.java"), app("SettingsHub.java"), app("TvosHub.java"), app("Parts.java"), app("StartActivity.java"), app("Prefs.java"), app("CleanMask.java")

# ---- one switch, and nothing of the person's behind it
check("only its page and the computer's command write the switch; the home and the settings only read it",
      sorted(f.name for f in HOME.glob("**/*.java") if re.search(r"CleanMode\.set(On|Keep|Apps|Prayer|Place|Ticks|Look)\(", f.read_text(encoding="utf-8"))) == ["CleanActivity.java", "DockReceiver.java"] and "CleanMode" not in saver + start)
check("it writes its own file only (clean_mode), never a setting of the person's: there is nothing to put back", 'PREFS = "clean_mode"' in mode and mode.count("getSharedPreferences(") == 1
      and "getSharedPreferences(" not in act and "sendBroadcast" not in act and mode.count(".edit()") == 1 and len(re.findall(r"static void set\w+\(Context c, [^{]+\{ edit\(c\)\.put", mode)) == 7)   # one door for the seven: the first write also notes which home the TV has
check("one mode: «نظيف» and «بسيط» of the first screen are this one (no look, no part turned off), the page opens; no other «النظيف» or «بسيط» start is left",
      '{"clean", "الوضع البسيط", "ساعة وتطبيقاتك، وبس", "", null}' in parts and '{"simple", "الوضع البسيط", "ساعة وتطبيقاتك، وبس", "", null}' in parts
      and "if (SIMPLE.equals(key) || simpleOn(key)) simplePage();" in start and '"sa.urtv.home.CleanActivity"' in start)
check("a start or a look chosen while it is on is kept, and the words say when it shows", 'if ("same".equals(key) || CleanMask.state(this) == CleanMask.OFF) return false;' in start and "انحفظ. يظهر على شاشتك لما تطفّي الوضع البسيط" in start
      and "simpleNote();" in body(saver, "private void applyPreset(String key, boolean noCards)"))

# ---- its page
check("the focus starts on the switch; one press turns it on, one more off; the family PIN first when one is set, a wrong or cancelled PIN changes nothing",
      "main.requestFocus();" in act and "pin(() -> { CleanMode.setOn(this, !CleanMode.on(this)); say(); })" in act and act.count("CleanMode.setOn(") == 1
      and "if (!Parental.state(this).pinSet) { go.run(); return; }" in act and "Parental.confirm(this, Parental.adhanFirst(this)," in act and "go, () -> { });" in act)
check("the page says it can be turned off any time, that the adhan stays when it is on, and where the other apps are",
      "أطفئه في أي وقت، وترجع شاشتك مثل ما كانت" in act and "if (sa.urtv.home.tilawah.NowPlaying.adhanOn(this))" in act and "الأذان يبقى شغّال مثل ما ضبطته" in act and "ثم اختر كل التطبيقات" in act)
check("each choice is seen in the picture at once, drawn off the UI thread; an older answer is dropped; a line with nothing to say now is said in words, never drawn with made-up ones",
      act.count("draw();") >= 3 and "io.execute(" in act and "if (g != asked || b == null || isDestroyed()) return;" in act and "سطر المباراة يظهر لما تقرب مباراة لفريق تتابعه" in act)
check("exported only behind a signature permission (same key), which the settings hold: no other app opens it",
      re.search(r'android:name="\.CleanActivity"\s+android:exported="true"\s+android:permission="sa\.urtv\.home\.OPEN_CLEAN"', man) is not None
      and re.search(r'<permission\s+android:name="sa\.urtv\.home\.OPEN_CLEAN"\s+android:protectionLevel="signature"', man) is not None
      and '<uses-permission android:name="sa.urtv.home.OPEN_CLEAN" />' in sman)

# ---- the ways to it: the first row of the settings in every style, the first screen, the computer
cats = re.findall(r"^        \{([A-Z]+), ", hub.split("CATEGORIES = {")[1].split("\n    };")[0], re.M)
check("the first row of the settings: of the buttons and of «كنبة»'s list (one tree), and of «tvOS»'s; one press opens the page", cats[0] == "SIMPLE" and tvos.split("ROWS = {")[1].lstrip().startswith("new Row(CLEAN, ")
      and "if (SettingsHub.SIMPLE.equals(cat)) { openClean(); return; }" in saver and '{SIMPLE, "الوضع البسيط", "", null, "الوضع البسيط"}' in hub, cats)
check("the old name still finds it", all(f'{{"{w}", "الوضع البسيط"}}' in hub for w in ("النظيف", "نظيف", "بسيط")))
tiles = re.search(r': new String\[\] \{("clean", [^}]+)\};', start)[1].replace('"', "").split(", ")
presses = abs(tiles.index("full") - tiles.index("clean")) + 1 + 1   # the arrow to its tile, OK (its page opens on the switch), OK
check("from a fresh TV (the first screen is open, the focus on «كامل») at most five presses: the arrow, OK, OK", presses == 3, presses)
cmd = dock.split('case "sa.urtv.home.SIMPLE": {')[1].split("\n            }\n")[0]
sh = (ROOT / "optimize/saver.sh").read_text(encoding="utf-8")
check("the computer: every word is checked before anything is written; behind DUMP; «saver.sh simple on|off|status, extras, apps», and «start clean» is the same",
      max(cmd.index('"error: ' + w) for w in ("add", "extras", "apps", "prayer", "place", "ticks", "look")) < min(cmd.index("CleanMode.set" + w) for w in ("Keep", "Apps", "Prayer", "Place", "Ticks", "Look", "On")) and '<action android:name="sa.urtv.home.SIMPLE" />' in man
      and "clean|simple)" in sh and 'on:2|off:2|status:2) simple "--es mode $2" ;;' in sh
      and 'simple "--es mode status --es ticks $3"' in sh and 'simple "--es mode status --es look $3"' in sh)

# ---- the home under it
clean = body(main, "private void applyClean()")
check("no «يُتلى الآن», notices, continue-watching or rows of kinds; the buttons, the greeting and the Wi-Fi mark only by their ticks (4.3's, back in 4.4), and then the settings button alone",
      "pillBar.lock(true);" in clean and "for (View v : new View[] {phonePill, nowCard, weatherLine, zoneLine, nudge, tvRowsBox}) if (v != null) v.setVisibility(View.GONE);" in clean and
      "pillBar.setVisibility(bar ? View.VISIBLE : View.GONE);" in clean and "centerPill.setVisibility(gear ? View.VISIBLE : View.GONE);" in clean and "netIcon.setVisibility(wifi ? View.VISIBLE : View.GONE);" in clean
      and "greeting.setVisibility(CleanMode.shownTicks(this).contains(CleanKeep.GREETING) ? View.VISIBLE : View.GONE);" in body(main, "private void footballHeader()") and "clearKindRows();" in clean
      and "void lock(boolean on)" in bar and "if (locked) return;" in bar)
check("no card and no page for one: the cards' WebView is let go, not hidden, and the side cards with it", "homeCard.hide(true);" in clean and "if (want == null || hidden)" in card and "refreshSideCards();" in clean
      and "if (tvRowsBox == null || cleanShown) return;" in main)
lines = body(main, "private void updateSimpleLines(final ConfigSnapshot cfg)")
check("only the lines that were asked for ask anybody anything, on a thread", "if (!prayer && !match)" in lines and "prayer ? sa.urtv.home.tilawah.NowPlaying.nextPrayer(app) : null, m = match ? SimpleLines.match(app) : null" in lines
      and "keep.contains(CleanKeep.WEATHER) ? greetingLine.now(cfg) : null" in lines and "new Thread(" in lines)
check("the favourites: the first 3, 5 or 7 show, the list itself is never shortened; the others are reached from a held OK, and no order is saved from the few",
      "if (simpleApps > 0) return new ArrayList<>(dockAll);" in main and "if (simpleApps > 0) o.allApps = this::openAllApps;" in main and main.count("if (kidsNoEdit() || simpleNoEdit()) return;") == 2)
check("home: no way into the markets, matches or games pages while it is on", "if (!cleanShown) launch(new Intent(MainActivity.this, MarketsActivity.class));" in main and "if (cleanShown) return;   // «الوضع البسيط»: no way into the games page" in main
      and "if (!cleanShown) guarded(ParentalPolicy.WIDGET_MATCHES" in main and "if (!cleanShown) launchGuarded(ParentalPolicy.WIDGET_MATCHES" in main)
tick = body(main, "private void updateClock(ConfigSnapshot cfg)")
check("on or off: the home is built again, once, as a start builds it, before anything of this one is touched, so off is the very home there was (not one put back piece by piece)",
      "private boolean otherHome(String layout) { return Guests.on(this) != (guests != null) || CleanMode.shown(this) != cleanShown || cleanShown && !LightStart.on() && layout != null && CleanKeep.masks(CleanMode.look(this), layout) != cleanOwn; }" in main and -1 < tick.find("if (otherHome(cfg == null ? null : cfg.homeLayout)) {") < tick.index("simple(cfg)") and "if (!cleanAsked) { cleanAsked = true; recreate(); }\n            return;" in tick
      and clean.split("{\n", 1)[1].lstrip().startswith("if (!cleanShown) return;") and main.count("cleanShown = ") == 1 and "cleanShown = CleanMode.shown(this);" in main and "static boolean shown(Context c) { return LightStart.on() || on(c); }" in mode and main.count("cleanOwn = ") == 1 and "cleanOwn = cleanShown && !k.simple;" in main)
check("▲ from the apps never lands on a button in a row the mask hid", "(pillBar == null || pillBar.getVisibility() == View.VISIBLE) && p.getVisibility() == View.VISIBLE" in body(main, "private boolean onTopRow(View p)"))

# ---- the screensaver, its page and the hub, through the provider
tmpl = (ROOT / "src/template.html").read_text(encoding="utf-8")
yhub, prov = app("YourTvHubActivity.java"), src("tilawah/NowPlayingProvider.java")
check("the provider tells the saver: on, factory, prayer (read only); the saver keeps the last answer", '"on", "factory", "prayer"' in prov and "SimpleNow.prayer(" in prov and "CleanMask" in prefsj and "clean_on" in mask
      and "getInt(\"clean_mask\"" in mask and "setOn" not in mask and "setKeep" not in mask)
check("saver page: the link carries #clean=1 (photo and clock) or #clean=2 (and the next-prayer line) only while it is on; the page hides the header, the card, the markets, the matches and the layers by CSS and reads the flag once",
      'return state == OFF ? "" : "&clean=" + state;' in mask and "dashboardUrl(c) + CleanMask.fragment(CleanMask.state(c))" in prefsj
      and "html.clean .top,html.clean .week,html.clean .p-mid,html.clean .p-match" in tmpl and "html.clean:not(.cl2) .p-prayer{display:none!important}" in tmpl
      and "classList.add('clean','cl'+_Q.get('clean'))" in tmpl)
check("the page is part of the build: dist/tv.html and tv-en.html carry the flag and stay under the budget",
      all("html.clean .top" in (ROOT / f"dist/{n}").read_text(encoding="utf-8") for n in ("tv.html", "tv-en.html")) and (ROOT / "dist/tv.html").stat().st_size < 500_000)   # 4.3.5: the budget of tests/check.py
check("hub: with it on «تلفزيونك» opens straight on our settings and finishes; off, the four windows as before",
      "if (CleanMask.state(this) != CleanMask.OFF) {" in yhub and "startActivity(new Intent(this, SettingsActivity.class));" in yhub.split("CleanMask.state(this)")[1][:300] and "finish();" in yhub.split("CleanMask.state(this)")[1][:300]
      and "static final String[][] WINDOWS = {" in yhub)
check("the adhan, the reminders, the parental lock and the updates are not masked", "#rm" not in tmpl.split("html.clean .top")[1].split("</style>")[0] and "adhanBar" not in clean and "UpdateNotice" not in clean)
check("back from it the focus returns to ITS row, also in the build that the home's later answer causes",
      "returnWant = back; returnUntil = System.currentTimeMillis() + 4000;" in saver and "returnWant != null && !entering ? returnWant" in saver and "returnWant = null;   // the person moves" in saver)
if not shutil.which("javac"):
    print("SKIP the rules: no javac"); sys.exit(1 if failed else 0)
cfg = src("ConfigSnapshot.java")
top = cfg[cfg.index("final class ConfigSnapshot {"):cfg.index("    private ConfigSnapshot(String fragment, ")]
top = "\n".join(l for l in top.split("\n") if "Uri.parse" not in l) + body(cfg, "    private ConfigSnapshot(String fragment, ") + body(cfg, "    ConfigSnapshot withLook(") + body(cfg, "    private static ConfigSnapshot oneLook(") + body(cfg, "    private ConfigSnapshot with(ConfigSnapshot c)") \
    + "    boolean simple, still; private boolean weatherLine; private ConfigSnapshot whole;\n" + body(cfg, "    ConfigSnapshot simple(boolean weather, boolean scenes)")
PRESETS = re.findall(r'"([a-z]+)"', prefsj.replace("OneLook.KEY", '"couch"').split("String[] PRESETS = {")[1].split("}")[0])
RUN = """package sa.urtv.home;
import java.lang.reflect.Field;
import java.util.*;
public final class SimpleRound {
    static Map<String, Object> all(ConfigSnapshot c) throws Exception { Map<String, Object> m = new TreeMap<>(); for (Field f : ConfigSnapshot.class.getDeclaredFields()) if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); m.put(f.getName(), f.get(c)); } return m; }
    static ConfigSnapshot person(int k) throws Exception {   // every value unlike its default, another one each time
        java.lang.reflect.Constructor<?> n = ConfigSnapshot.class.getDeclaredConstructors()[0]; n.setAccessible(true);
        ConfigSnapshot c = (ConfigSnapshot) n.newInstance("city=x&off=cards&k=" + k, k % 2 == 0, false, false, false, "light" + k, false, "sand" + k, false, 70L + k);
        for (Field f : ConfigSnapshot.class.getDeclaredFields()) { if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || java.lang.reflect.Modifier.isFinal(f.getModifiers())) continue; f.setAccessible(true);
            if (Arrays.asList("simple", "still", "weatherLine").contains(f.getName())) continue;
            if (f.getType() == String.class) f.set(c, f.getName() + k); else if (f.getType() == boolean.class) f.setBoolean(c, !f.getBoolean(c)); }
        return c; }
    public static void main(String[] a) throws Exception {
        int bad = 0, seen = 0; Set<String> changed = new TreeSet<>();
        for (int k = 0; k < a.length; k++) for (int bg = 0; bg < 2; bg++) for (int x = 0; x < 4; x++) {
            ConfigSnapshot own = person(k); own.homeLayout = a[k]; own.homeBg = bg == 0 ? "photos" : "scenes";
            Map<String, Object> before = all(own), copy = all(own.withLook(null, null, null, null, null));
            if (!copy.equals(before)) { bad++; System.out.println("not whole " + copy + " " + before); }
            ConfigSnapshot s = own.simple((x & 1) != 0, (x & 2) != 0); seen++;
            Map<String, Object> on = all(s);
            for (String f : on.keySet()) if (!Objects.equals(on.get(f), before.get(f))) changed.add(f);
            if (!all(own).equals(before)) { bad++; System.out.println("written over " + a[k]); }                                     // the switch off reads this one again
            if (!s.simple || !"couch".equals(s.homeLayout) || !s.homeBg.equals(own.homeBg) || s.still != ((x & 2) == 0) || s.partOff("weather") != ((x & 1) == 0) || !s.partOff("cards") || s.greetingOn != ((x & 1) != 0)) { bad++; System.out.println("not the mode " + on); }
        }
        System.out.println(seen + " " + bad + " " + changed);
    }
}"""
with tempfile.TemporaryDirectory() as tmp:
    (Path(tmp) / "ConfigSnapshot.java").write_text("package sa.urtv.home;\n" + top + "\n" + body(cfg, "    String values() {") + "}\n", encoding="utf-8")
    (Path(tmp) / "Look.java").write_text("package sa.urtv.home; final class Look { static String mode(String v) { return v; } } final class GlassStyle { static String look(String v) { return v; } }", encoding="utf-8")   # both only clean a word
    (Path(tmp) / "SimpleRound.java").write_text(RUN, encoding="utf-8")
    r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "CleanKeep.java"), str(HOME / "PrayerCardBox.java"), str(HOME / "CouchPlan.java"), str(HOME / "RoomPlan.java"), str(HOME / "Tr.java"), str(ROOT / "tests/i18n_home_stub/S.java"), str(HOME / "NightPics.java"), str(ROOT / "tests/CleanKeepRun.java"), tmp + "/ConfigSnapshot.java", tmp + "/Look.java", tmp + "/SimpleRound.java"], capture_output=True, text=True)
    check("the home's own lines compile here", r.returncode == 0, r.stderr[-900:])
    if r.returncode: sys.exit(1)
    out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.CleanKeepRun"], check=True, capture_output=True, text=True).stdout.split("\n")
    trip = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.SimpleRound", *PRESETS], capture_output=True, text=True).stdout.strip()
last = trip.split("\n")[-1].split(" ", 2) if trip else ["0", "1", ""]
check(f"on and off for every ready look ({len(PRESETS)}), photos and scenes, every weather and scenes choice: the person's own values are never written over, the copy has every one of them",
      len(PRESETS) >= 6 and last[0] == str(len(PRESETS) * 8) and last[1] == "0", trip[-900:])
check("and what the mode's home reads otherwise is only: the layout, the cards' place, the clock, the look's own choices (R-1561), the apps' way, the greeting, the scenes' turns, its own three, and that it is none of the person's kept looks", last[2] == "[appsStyle, cardsPlace, greetingOn, homeClock, homeLayout, lookId, room, sceneByTime, sceneByWeather, simple, still, weatherLine]", last[2])
check("the rules: never set = the next prayer's line and the scenes; set to nothing = nothing; unknown names go, the page's order, no repeats; 3, 5 or 7 apps; the computer's unknown word is refused",
      out[:4] == ["scenes", "", "weather,match", "weather,scenes"] and out[4 + 8:14] == ["3 5 7 5 5", "weather,match null "], out)
check("a TV that chose «بطاقة الصلاة» and its place in 4.3 keeps both: the same file, the same names, the same values; OK goes round, the arrows stop at the ends",
      out[4:12] == ["none", "line", "card", "line", "below", "opposite", "center", "line card none card | card none"] and 'PRAYER = "prayer", PLACE = "place"' in mode and 'NONE = "none", LINE = "line", CARD = "card"' in src("CleanKeep.java")
      and "choice(what, " in act and "choice(where, " in act and "CleanMode.place(this), Dir.rtl()" in main, out)
sys.exit(1 if failed else 0)
