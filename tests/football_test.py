"""The football home and «المباريات» (docs/PROPOSALS-NOV2.md §1): the setting «المظهر ← الواجهة» (off by default) from the screensaver to the
home, the pages HomeCardChoice opens, the cards' focus targets and the tray's place under them, the page of the games and what it may ask of the
app, the venue kept by league_fixtures.py, and the broadcast table's rules (assets/shared/broadcast.json, .github/tools/broadcast_check.py).
The pages themselves: tests/football_page.test.mjs. Run: python3 tests/football_test.py"""
import datetime, importlib.util, json, re, shutil, subprocess, sys, tempfile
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

prefs, recv, prov, st = read(APP / "Prefs.java"), read(APP / "SaverReceiver.java"), read(APP / "ConfigProvider.java"), read(APP / "SettingsActivity.java")
check("the setting «التخطيط» (4.4): classic (the default, the home as it always was), couch or football (4.4 beta 2: and tvos, the full look «tvOS»'s only), nothing else kept",
      'static final String[] HOME_LAYOUTS = {"classic", "couch", "football", "tvos"};' in prefs and 'sp.getString("homeLayout", HOME_LAYOUTS[0])' in prefs
      and "if (!java.util.Arrays.asList(HOME_LAYOUTS).contains(v)) return;" in prefs and 'sp.edit().putString("homeLayout", v).apply();' in prefs)
check("saver.sh homelayout: refused unless classic, couch or football (4.3.3's scenes is the couch preset), saved, and said by show",
      'return "error: homelayout is one of "' in recv and 'if (Prefs.TVOS_LAYOUT.equals(homeLayout)) return "error: tvos comes with the full look' in recv and "if (homeLayout != null) p.setHomeLayout(homeLayout);" in recv
      and '"\\nhomelayout: " + p.homeLayout()' in recv and 'homelayout) set1 homelayout "${2:?usage: optimize/saver.sh homelayout classic|couch|football}" ;;' in read(ROOT / "optimize/saver.sh"))
check("the home reads it as a column of its own after the others (an older screensaver has none: classic)",
      '"watch_next", "look", "home_layout", "fav_bar", "pages_dark", "pills_hidden", "look_tweaks", "match_app", "page_zone", "city_chosen", "lite", "scene_packs", "scene_stay", "scene_time", "scene_weather", "home_bg", "home_clock", "apps_style", "key_apps", "kickoff", "greeting_name", "ui_smooth", "glass_size", "glass_rows", "card_fit", "apps_align", "lite_asked", "cards_place", "look_id"});' in prov and "p.look(), p.homeLayout()," in prov and "p.favBar(), p.pagesDark()" in prov
      and 'layout = cfg.layoutSaid() != null ? cfg.layoutSaid() : "classic";' in read(HOME / "HomeCard.java"))
appr = read(ROOT / "android/app/src/main/java/sa/urtv/screensaver/AppearanceActivity.java")
check("on the TV: «المظهر» (its one page, since design/43) has the «الواجهة» choice, and «المباريات والأسواق» a row that opens the page of the games",
      'w("الواجهة")' in appr and "prefs.setHomeLayout(key)" in appr
      and 'row("مباريات اليوم", "الأيام والدوريات، وفرقك أولاً"' in st and 'setClassName("sa.urtv.home", "sa.urtv.home.MatchesActivity")' in st)
check("SETTINGS.md names the command", "`optimize/saver.sh homelayout football`" in read(ROOT / "docs/SETTINGS.md"))
check("«تابع» goes through the screensaver's provider, the launcher's own permission, the same list as «الفرق المتابعة»",
      'case "phone_follow": {' in prov and "ok = p.addTeam(kv[0], name);" in prov
      and prov.index('c.checkCallingPermission(PHONE_PERMISSION)') < prov.index('case "phone_follow"'))

card, main, ff, ma = read(HOME / "HomeCard.java"), read(HOME / "MainActivity.java"), read(HOME / "FootballFocus.java"), read(HOME / "MatchesActivity.java")
check("HomeCard: football only when the setting says so (and something is known), its page instead of the cards",
      'football = HomeCardChoice.football(layout, choice) && footballHost != null;' in card
      and "String home = HomeCardChoice.footballUrl(choice); return withGlass(sized(ownSport ? home : HomePage.fresh(activity, home)));" in card)
check("HomeCard: the widgets' box is the screen's width from its top, 832 high at 1080p, and the cards' own place comes back without them",
      "params.width = dm.widthPixels;" in card and "FootballFocus.HEIGHT_1080 * dm.heightPixels / 1080f" in card and "static final int HEIGHT_1080 = 832;" in ff
      and "params.gravity = gravity0; params.leftMargin = left0; params.topMargin = top0; params.rightMargin = right0;" in card)
top = read(HOME / "SportTop.java")
check("R-1090 a focus target over each card, placed where the page says, with the page's own words for the screen reader; a card the page leaves out has none",
      'js("typeof fsBox===\'function\'?fsBox("' in ff and "js(\"typeof fsFocus==='function'?fsFocus('\" + key + \"'):''\", this::place);" in ff
      and "t.setContentDescription(words);" in ff and "targets[i].setVisibility(want ? View.VISIBLE : View.GONE);" in ff and "if (!want && targets[i].hasFocus()) targets[beside(i, there)].requestFocus();" in ff
      and "if (moved) host.changed();" in ff and "@Override public void changed() { if (!isDestroyed()) wireFocus(); }" in main.split("new FootballFocus.Host() {")[1].split("\n        });")[0])
check("R-1097 a page that cannot draw the cards (no drawing of its build, or a page that knows no «الملعب») is changed for the launcher's own, once, until the next start; never a loop",
      """typeof FS==='undefined'||FS.miss?'" + NONE + "':''""" in ff and "if (NONE.equals(unquote(said)) && !removed) host.missing(); else place(said);" in ff and "void late() { if (!drawn && !removed) host.missing(); }" in ff
      and "@Override public void missing() { if (homeCard != null) homeCard.sportMissing(); }" in main and "if (ownSport || footballFocus == null || url == null || url.startsWith(HomeCardChoice.BASE) || url.startsWith(HomeCardChoice.BASE_EN)) return;" in card
      and "if (ms == 20_000) v.postDelayed(() -> { if (footballFocus != null && v == web && resumed) footballFocus.late(); }, 1000);" in card)
check("R-1097 the focus: on a card the page is asked every 3 seconds where its cards are; from one that has gone it goes to the other one of its side, else to the game; and after a team was chosen (a new page) it is on its card again, unless the person went on",
      "static final long WATCH_MS = 3000;" in ff and "if (has) web.postDelayed(watch, WATCH_MS);" in ff and "if (removed || focused() == null) return;" in ff and "return there[other] ? other : indexOf(MT);" in ff
      and "sportAgain = footballFocus == null ? null : footballFocus.focused();" in card and "new FootballFocus(activity, parent, web, params, sportAgain, footballHost);" in card
      and "if (before != null) targets[indexOf(MT)].requestFocus();" in ff and "else { again = null; v.post(" in ff and "if (there[i]) { again = null; targets[i].requestFocus(); }" in ff)
menu = main.split("private void sportMenu(")[1].split("private void sportLeagues(")[0]
check("R-1098 OK held on a card of «الملعب» is its own menu: behind the menu's lock, nothing in kids mode or «الوضع البسيط», and never «بطاقاتك» (its cards are the other looks')",
      "if (Parental.state(this).kids || cleanShown) return;\n        guarded(ParentalPolicy.MENU, null" in menu and "sportMenu(target, which, leagues);" in main and "openCards" not in menu and "t.setOnLongClickListener(v -> { hold(key); return true; });" in ff
      and 'acts.add(() -> sportOpen("pick"));' in menu)
check("R-1098 what is chosen is the home's own (no look writes it), goes to the page with its room, and nothing chosen leaves nothing behind", "host.hidden() + \"','\" + host.league()" in ff and "if (v.isEmpty()) e.remove(key);" in main and 'e.putString("sport_league", v)' in main and 'e.putString("sport_hide", v)' in main
      and "Dock.prefs(this).getBoolean(SportChoice.NO_PRAYER, false)) { sport.prayer(" in main and not any(k in read(ROOT / "android/app/src/main/java/sa/urtv/screensaver/Prefs.java") for k in ("sport_hide", "sport_league", "sport_prayer_off")))
check("R-1098 …and is in the backup", "sport_hide sport_league" in read(HOME / "BackupRule.java") and "sport_prayer_off" in read(HOME / "BackupRule.java"))
glass, shared = read(HOME / "SportGlass.java"), read(HOME / "ControlGlass.java")
check("R-1110 the cards' glass is one view behind the page, at the very places its targets stand; it comes and goes with them",
      "parent.addView(glass, parent.indexOfChild(web), new FrameLayout.LayoutParams(webParams));" in ff and "glass.cards(grounds.toArray(new int[0][]));" in ff and "if (!PK.equals(KEYS[i])) grounds.add(e);" in ff and "parent.removeView(glass); }" in ff
      and ff.index("glass.cards(grounds") < ff.index("boolean moved = false;") and "startsWith(CardFrost.SAID)" in ff and "glass.light(on);" in ff)
check("R-1110 …the control centre's glass, no second one: its one small blurred picture, made off the UI thread, with no veil (this home has none)",
      "s = ControlGlass.home(app, ControlTint.sport(want), screenW, screenH, scene, frame);" in glass.split("new Thread(() -> {")[1] and "l[i] = new ControlGlass(" in glass and "GlassSource.backdrop(c)" in shared.split("static Sheet home(")[1] and "ControlTint.glass(px, l, 0)" in shared
      and not re.search(r"BlurMaskFilter|RenderEffect|RenderScript|(?<!import android\.graphics\.)BitmapShader(?!\(strip, )(?!;)", glass))
check("R-1144 the shade over the photo is a picture the CPU made, no gradient of the graphics chip (with the blocks over it that one ended a whole fake TV), made again for another height or look",
      "SportShade.picture(h, lightWas ? 0xF4F3F1 : 0x0C0A0E)" in glass and not re.search(r"Gradient|DITHER|setDither", re.sub(r"//.*|/\*.*?\*/", "", glass, flags=re.S)) and "void onSizeChanged(int w, int h, int ow, int oh) { shade.setShader(null); }" in glass
      and "shade.setShader(null);" in glass.split("private void show(")[1].split("\n    }")[0])
check("R-1110 …another photo turns it over (the new glass fades in over the old one, never empty between)",
      "homeCard.photo()" in main.split("private void readGlassBackdrop() {")[1].split("if (!glassWay()")[0] and "void photo() { if (footballFocus != null) footballFocus.photo(); }" in card and "was = soft ? glasses(sheetWas, old) : new ControlGlass[0];" in glass
      and glass.index("for (ControlGlass g : was) g.draw(c);") < glass.index("for (ControlGlass g : now) g.draw(c);") and "glass.setAlpha((sheet == null ? plain >>> 24 : 255) * a / 255);" in shared)
check("R-1110 …a weak TV: a plain neutral block, no picture read, no motion", "if (weak) { if (want != lightWas) show(null, want); return; }" in glass and "if (weak) setAlpha(1f);" in glass and "boolean soft = !weak &&" in glass
      and "BLOCK = 0xE61E1D21, BLOCK_LIGHT = 0xEBF7F6F4;" in glass and "BLOCK = 0xE61E1D21, BLOCK_LIGHT = 0xEBF7F6F4;" in read(ROOT / "tests/SportGlassRun.java"))
scene = read(HOME / "SceneHome.java")
turned, keep, behind = scene.split("waiting = false;\n")[1][:120], scene.split("void keepForSettings() {")[1].split("\n    }")[0], main.split("SportGlass.Scene behind = new SportGlass.Scene() {")[1].split("};")[0]
check("R-1127 over «الآفاق» the glass is of the scene that shows: each new scene says so, the glass is made of it on the glass's thread, in the frame the screen shows it in; the home's small copy only for a wall photo",
      "backdrop.turned();" in turned and "@Override public void turned() { sceneGlass(); }" in main and "scenesOn && sceneHome != null ? sceneHome.picture() : null" in behind and "glass = new SportGlass(activity, host.light(), host.scene());" in ff
      and "GlassSource.blurred(scene)" in shared.split("static Sheet home(")[1].split("Bitmap b = GlassSource.backdrop(c)")[0] and "ScenePlan.under(scene.getWidth(), scene.getHeight(), frame, w, h)" in shared)
check("R-1127 …nothing of it on a weak TV, and nothing while another screen is in front: the scene that came then is taken at the return",
      glass.index("if (weak) { if (want != lightWas)") < glass.index("behind.picture()") and "sceneTurned = !resumed;" in main and "if (resumed && homeCard != null) homeCard.photo();" in main and "if (sceneTurned) sceneGlass();" in main.split("protected void onResume() {")[1].split("\n    }")[0])
check("R-1127 …the file for the other screens is written once, on the scenes' thread, as the home goes behind; never at each scene (they turn every 10 s at the least)",
      "io.execute(() -> GlassSource.update(app, b, key));" in keep and '"scene:" + drawn' in keep and "blankSaid" in keep and scene.count("GlassSource.update(") == 1 and "if (sceneHome != null) sceneHome.keepForSettings();" in main.split("protected void onPause() {")[1].split("\n    }")[0])
check("R-1110 …no line round it", "ring(" not in glass and "STROKE" not in glass)
grid, fav, sports = read(HOME / "HomeGrid.java"), read(HOME / "FavBar.java"), read(ROOT / "src/sports.js")
check("R-1112 one edge for the whole home: the top line, the cards and the apps' row all stand 122 of 1080 from the sides; the glass and the focus take the same rounded edges",
      "static final int SIDE = 122," in fav and "static final int EDGE = FavBar.SIDE;" in grid and "b.style[k] = 'calc(var(--u)*122)'" in sports and "wide ? 1676 : 1094" in sports and "lp(-1, -2, Gravity.TOP, bar(HomeGrid.EDGE), dp(36), bar(HomeGrid.EDGE), 0)" in main
      and "lp(-1, -2, Gravity.BOTTOM, bar(FavBar.SIDE), 0, bar(FavBar.SIDE)" in main and "int[] e = SportChoice.edges(" in ff and "grounds.add(e);" in ff)
tplg = read(ROOT / "src/template.html")
check("R-1111 the other cards' ground (home and screensaver) has no green for an app of 4.4 only: it says ng=1, and every rule keeps what 4.3 shows",
      '"&cardstyle=" + cardStyle() + "&ng=1"' in prefs and "if(_Q.get('ng') === '1') document.documentElement.classList.add('ng');" in tplg
      and all(x in tplg for x in ("var(--wk,rgba(4,14,9,.60))", "var(--wk1,rgba(8,14,10,.52))", "var(--wk3,rgba(7,22,15,.62))", "var(--wg3,rgba(70,130,100,.14))")) and tplg.count("--wk:") == 1 and "html.ng{--wk:rgba(11,11,13,.60)" in tplg)
sett = read(ROOT / "android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java")
check("R-1099 the settings' «بطاقاتك» while the home is «الملعب» opens that menu on it, not the page whose choice shows nothing there; and the page says so in its own words where it still opens",
      'if (pitch) openHome("sport"); else openHomePage("CardsActivity");' in sett and '"football".equals(prefs.homeLayout()) && !prefs.partOff(Parts.MATCHES) && !prefs.partOff(Parts.CARDS) && !prefs.homePanels().isEmpty()' in sett
      and "if (tries <= 0) { if (resumed && hasWindowFocus()) openCards(0); return; }" in main and 'case "sport":' in main
      and "footballFocus.hold(FootballFocus.MT);" in card and 'S.t("الملعب له بطاقاته هو، واللي تختاره هنا ما يظهر عليه")' in read(HOME / "CardsActivity.java"))
check("the tray stands 40 lower under the football home's taller cards, from the first picture, and no focus moves it",
      "sport != null ? FavBar.BOTTOM : FavBar.REST_BOTTOM);" in main and "lowerTray" not in main and "trayLowered" not in main and "couchTray();" in main.split("private void sportTop() {")[1].split("\n    }\n")[0]
      and "if (homeCard.layoutRead()) return homeCard.footballChosen();" in main)
check("the focus: ▼ from the team's game is «اختر فريقك» when it is there, else the tray; the live card over the table at the start side; ▲ from the tray and ▼ from the buttons lead to the game",
      "sportArrows(fMt, side, fMt, up, fPk != null ? fPk : dock);" in main and "sportArrows(fPk, low, fPk, fMt, dock);" in main and "sportArrows(fLv, fLv, fMt, up, fTb != null ? fTb : dock);" in main
      and "sportArrows(fTb, fTb, fMt, fLv != null ? fLv : up, dock);" in main and "card = fMt;" in main and "topId = homeCard.footballTarget(FootballFocus.PK).getId();" in main)
check("the football home hides the greeting's own line (its top line says it) and its glass follows the light", "private void footballHeader()" in main
      and "greeting.setVisibility(football ? View.GONE : View.VISIBLE);" in main and "homeCard.light(light);" in main)
check("R-1096 the top line: greeting and weather at the start, the next prayer beside it (off with its part, read off the UI thread), the clock at the end, the buttons beside the clock; the old column stays laid out and unseen, and comes back",
      'S.t("%s، %s في %s", hello, sky, w[2])' in top and "prayer.setTextColor(soft);" in top and "b.setMarginEnd(by + gap)" in top and "bar.beside(line);" in top
      and 'if (cfg.partOff("prayer") || ' in main and "NowPlaying.nextPrayer(app);" in main and '"sport-prayer").start();' in main
      and "clockBlock.setVisibility(want || stage() != null ? View.INVISIBLE : View.VISIBLE);" in main and "sport.remove(dp(4));" in main)
check("…its words give way whole before a large font or many buttons cut them: first the city, then the greeting, the prayer last", "while (at < ways.length - 1 && words.getPaint().measureText(ways[at]) + with > room) at++;" in top)
check("OK on a card opens «المباريات» there (the game, the league, the choice of a team, else the day), behind its lock", "guarded(ParentalPolicy.WIDGET_MATCHES, null, S.t(\"المباريات\"), () -> launch(games));" in main
      and "js(\"typeof fsOpen==='function'?fsOpen('\" + key + \"'):''\", what -> host.open(key, unquote(what)))" in ff and 'if (what.startsWith("event:")) games.putExtra(MatchesActivity.EXTRA_EVENT, what.substring(6));' in main
      and "else if (!what.isEmpty()) games.putExtra(MatchesActivity.EXTRA_VIEW, what);" in main)
check("«المباريات»: the page's own mode, Back closes a game's card first, its WebView pauses and resumes like HomeCard's",
      "HomeCardChoice.matchesUrl(frag, event) + look" in ma and "final String look = HomeCardChoice.openAt(view) + " in ma and "String frag = HomeFollows.fragment(syncApp, ConfigSnapshot.read(syncApp).fragment);" in ma and "mpBack()" in ma and 'if (!"closed".equals(FootballFocus.unquote(v))) finish();' in ma
      and 'android:name=".MatchesActivity"' in read(ROOT / "android/launcher/src/main/AndroidManifest.xml"))
check("what the page may ask: a task (the reminder's hook, MatchReminder), a followed club added or removed, the broadcaster's app (installed? open), and 4.3 «شاهد المباراة» (is a match app there? the game's checked facts to it), 4.4 the follow limits (followCheck, followWarned), nothing else",
      ma.count("@JavascriptInterface") == 14 and "public String followCheck(String kind)" in ma and "public boolean followWarned(String kind)" in ma and "public boolean followLeague(String id, String ar, String en, String token)" in ma and "public boolean unfollowLeague(String id, String en)" in ma and "public boolean openTeams()" in ma and "public boolean matchApp()" in ma and "public boolean findMatch(String json)" in ma and "public boolean remind(String text, double at)" in ma and "public boolean follow(String id, String name)" in ma and "public boolean unfollow(String id)" in ma
      and "public String appOf(String csv)" in ma and "public boolean open(String csv)" in ma
      and 'if (id == null || !id.matches("\\\\d{1,9}")) return false;' in ma and "static boolean add(Context c, String text, long at)" in ma
      and 'pkg.matches("[A-Za-z0-9_.]{3,120}")' in ma and "getLeanbackLaunchIntentForPackage" in ma)   # a package name only, never a link or an intent from the page
check("«ذكّرني قبلها»: a task with a reminder at kick-off, «قبلها بـ» 30, silent (ReminderPlan.forMatch, tests/ReminderHomeRun.java), the alarm set again",
      "long[] r = ReminderPlan.forMatch(at);" in ma and 'v.put("due", r[0]);' in ma and 'v.put("bf", (int) r[1]);' in ma and 'v.put("snd", (int) r[3]);' in ma
      and "if (ok) ReminderScheduler.schedule(c);" in ma
      and "static final int MATCH_BEFORE = 30;" in read(HOME / "ReminderPlan.java") and "return new long[] {kickoff, MATCH_BEFORE, 0, 0, 0};" in read(HOME / "ReminderPlan.java"))
check("the tray never moves by itself: it stands lower under the football home's cards, always", main.count("tray.animate()") == 0)

# league_fixtures.py keeps the venue for the game's card
spec = importlib.util.spec_from_file_location("lf", ROOT / ".github/tools/league_fixtures.py")
sys.path.insert(0, str(ROOT / ".github/tools"))
lf = importlib.util.module_from_spec(spec); spec.loader.exec_module(lf)
check("league_fixtures.py keeps strVenue (the game's card says where it is played)", "strVenue" in lf.KEEP)

# the broadcast table
spec = importlib.util.spec_from_file_location("bc", ROOT / ".github/tools/broadcast_check.py")
bc = importlib.util.module_from_spec(spec); spec.loader.exec_module(bc)
data = json.loads(read(ROOT / "assets/shared/broadcast.json"))
check("broadcast.json: a list of rows (none until a source has been opened and read: the proposal's rows could not be checked)",
      isinstance(data.get("rows"), list) and all(r.get("verified") for r in data["rows"]), data.get("rows"))
row = {"idLeague": "4668", "competition": "Saudi Pro League", "ar": "ثمانية", "en": "Thmanyah", "from": "2025-26", "until": "2030-31",
       "source": "https://example.org/a", "confidence": "high", "whole": True, "verified": "2026-11-02"}
day = datetime.date(2026, 11, 2)
check("broadcast_check: a good row passes", bc.problems([row], day) == ([], []), bc.problems([row], day))
for why, bad in (("no source", {**row, "source": ""}), ("no end season", {**row, "until": ""}), ("a source that is no link", {**row, "source": "sportbusiness"}),
                 ("an unreadable season", {**row, "until": "2030-32"}), ("not verified", {**row, "verified": "yes"}), ("whole not a yes or no", {**row, "whole": "all"})):
    check(f"broadcast_check: fails on {why}", bool(bc.problems([bad], day)[0]), bc.problems([bad], day))
check("broadcast_check: a row whose last season has ended fails (CI flags it)", bool(bc.problems([{**row, "until": "2025-26"}], day)[0]))
check("broadcast_check: one ending within a month is a warning, not a failure",
      bc.problems([{**row, "until": "2026-27"}], datetime.date(2027, 7, 15)) == ([], [bc.problems([{**row, "until": "2026-27"}], datetime.date(2027, 7, 15))[1][0]]))
check("broadcast_check: two rows for one league fail", bool(bc.problems([row, row], day)[0]))
check("broadcast_check: a season ends with July of its second year, a calendar season with December",
      bc.season_end("2027-28") == datetime.date(2028, 7, 31) and bc.season_end("2026") == datetime.date(2026, 12, 31))
tpl = read(ROOT / "src/template.html")
check("the page and the checker read a season's end the same way (31 July, 31 December)",
      "m[2] ? (end ? Date.UTC(y + 1, 6, 31, 23, 59)" in tpl and "(end ? Date.UTC(y, 11, 31, 23, 59)" in tpl)
check("the page shows a mark only for a high, whole, verified, sourced row in season, as text", "x.confidence === 'high'" in tpl and "x.whole === true" in tpl
      and "/^\\d{4}-\\d{2}-\\d{2}$/.test(x.verified || '')" in tpl and "/^https:\\/\\//.test(x.source || '')" in tpl and '<span class="fmk">${esc(m.mark)}</span>' in tpl)
check("tests/check.py runs the checker", ".github/tools/broadcast_check.py" in read(ROOT / "tests/check.py"))

if not shutil.which("javac"):
    print("SKIP the pages' links: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "SportChoice.java"), str(ROOT / "tests/SportChoiceRun.java")], check=True)
        for l in subprocess.run(["java", "-cp", tmp, "sa.urtv.home.SportChoiceRun"], check=True, capture_output=True, text=True).stdout.splitlines(): check(l[5:], l.startswith("PASS "))
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "SportShade.java"), str(ROOT / "tests/SportShadeRun.java")], check=True)
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.SportShadeRun"], check=True, capture_output=True, text=True).stdout.splitlines()
    check("R-1144 …the same shade as before to one step in 255, softly falling, with an even grain of 64 steps, at every height", out == ["grain=true"] + [f"{h}=true true true" for h in (1, 555, 832, 1664)], out)
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "ControlTint.java"), str(HOME / "GlassStyle.java"), str(HOME / "ScenePlan.java"), str(ROOT / "tests/SportGlassRun.java")], check=True)
        tone = dict(l.split("=", 1) for l in subprocess.run(["java", "-cp", tmp, "sa.urtv.home.SportGlassRun"], check=True, capture_output=True, text=True).stdout.splitlines())
    seen = {k: [float(x) for x in v.split()] for k, v in tone.items() if k not in ("grey", "tall") and not k.startswith("crop-")}
    check("R-1110 every word on the glass reads at 4.5 to 1 or more: over night, white, cloud, sky, sun, sand and a mixed photo, in both looks, where its light is strongest and on the lit row; the plain block too; a grey photo stays grey",
          len(seen) == 18 and all(min(v) >= 4.5 for v in seen.values()) and tone["grey"] == "true", {k: v for k, v in seen.items() if min(v) < 4.5} or tone)
    check("R-1127 a scene cropped to its frame, and a photo of another shape: the glass is under the same place of it, at 720p, 1080p and 4K", [tone.get(k) for k in ("crop-1280", "crop-1920", "crop-3840", "tall")] == ["true"] * 4, tone)
    check("R-1110 …with the page's own inks", "--fi:#FBF7EF;--fs:rgba(251,247,239,.78);" in sports and "--sm:rgba(251,247,239,.13)}" in sports and "--fi:#14161A;--fs:#3A3E46;" in sports and "--sm:rgba(20,22,26,.1)}" in sports)
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "HomeCardChoice.java"), str(ROOT / "tests/FootballRun.java")], check=True)
        out = dict(l.split(" ", 1) for l in subprocess.run(["java", "-cp", tmp, "sa.urtv.home.FootballRun"], check=True, capture_output=True, text=True).stdout.splitlines())
    B = "file:///android_asset/web/"
    check("the football home's page: the settings without the card choice, widget=1&football=1, and sport=1 for the home of 4.4 (R-1095: 4.3 asks without it)",
          out["home"] == B + "tv.html#city=Riyadh&teams=136013&widget=1&football=1&sport=1&glass=1", out["home"])
    check("…the English page in English", out["homeEn"] == B + "tv-en.html#city=Riyadh&lang=en&widget=1&football=1&sport=1&glass=1", out["homeEn"])
    check("…and none when nothing is known (the classic home then)", out["homeNone"] == "null", out["homeNone"])
    check("«المباريات»: matchpage=1 and the chosen game", out["page"] == B + "tv.html#city=Riyadh&teams=136013&matchpage=1&event=2573409", out["page"])
    check("…a game id that is not a number is dropped", out["pageBad"] == B + "tv.html#city=Riyadh&matchpage=1", out["pageBad"])
    check("…opened on a league or on the choice of a team (OK on the football home's table and «اختر فريقك»), and nothing else",
          out["openLeague"] == "&open=league:4668" and out["openPick"] == "&open=pick" and out["openBad"] == "[]", out)
    check("…with no settings at all, the page alone", out["pageNull"] == B + "tv.html#&matchpage=1", out["pageNull"])

# step 58: one OK on the match sheet's team button never follows or unfollows by itself: the first asks, the second confirms, any other key withdraws the question
check("match sheet: «أضف … لفرقي» / «شيل … من فرقي» asks first (the note says to press again), the second OK does it, any other key withdraws it",
      "if((b.k === 'follow' || b.k === 'unfollow') && MP.ask !== b.k){ MP.ask = b.k; MP.note = FB_W.sure; return mpDetailRender(); }" in tpl and "    MP.ask = '';   // any other key withdraws the question" in tpl and "sure:'اضغط مرة ثانية للتأكيد'" in tpl)

# step 59: with «توحيد المظهر» on the card is the same material as the quick buttons and the apps bar: no sheen and no bright rim of its style
check("cards: with the sync on (html.hsync) the card styles' sheen (::after), frame and diamonds are off, so the card is the one fill and line in every style",
      "html.hsync .week::after,html.hsync .week .frm,html.hsync .week .dia{display:none!important}" in tpl)

print()
print(f"{failed} failed" if failed else "all football tests passed")
sys.exit(1 if failed else 0)
