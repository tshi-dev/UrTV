#!/usr/bin/env python3
"""«وقت المشاهدة» on the TV's side: one timer and one alarm, the PIN's places, the end that never lies about turning the TV off, and the ways out that stay open.
The rules themselves run in tests/watch_rule_test.py. Run: python3 tests/watch_time_test.py"""
import re, sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
EXTRAS = ROOT / "android/extras/src/main/java/sa/urtv/home"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:400]))
    failed += not ok
def src(n, base=HOME): return (base / n).read_text(encoding="utf-8")
def body(s, head):   # a method's text, by its first line
    i = s.index(head); d = 0
    for k in range(s.index("{", i), len(s)):
        d += (s[k] == "{") - (s[k] == "}")
        if d == 0: return s[i:k + 1]

timer, watch, sheet, over, notice = src("SleepTimer.java"), src("WatchTime.java"), src("WatchTimeActivity.java"), src("WatchOver.java"), src("WatchNotice.java")
center, main, parental, dock = src("ControlCenter.java"), src("MainActivity.java"), src("Parental.java"), src("Dock.java")

# one time
check("one timer: SleepTimer keeps none of its own and sets no alarm", "AlarmManager" not in timer and 'putLong("end"' not in timer and "WatchTime.start(c, minutes, false)" in timer and "WatchTime.stop(c)" in timer)
check("one alarm, on the time since the start", watch.count("PendingIntent.getBroadcast(") == 1 and "ELAPSED_REALTIME_WAKEUP" in watch and "RTC" not in watch.replace("ELAPSED_REALTIME_WAKEUP", ""))
check("the control centre's first button opens the one sheet, and nothing new is on the home", 'tile("sleep", S.tv(WatchWords.NAME)' in center and "guarded(ParentalPolicy.PILL_SLEEP, null, WatchWords.NAME" in main and "showSleep(" not in main)
check("a timer that ran in the version before goes on", 'getLong("end", 0)' in watch and "SleepWindow.running(end" in watch)

# the PIN
check("no PIN is asked for a grown-ups' time (but where the TV is the children's: the grown-ups' bedtime is not theirs to move), and always for the children's", "if (over || !WatchTime.kids(this) && !WatchTime.theirs(this)) go.run();" in sheet and "KidsDay.theirs(day, now(c))" in watch and "else Parental.confirm(this, adhan" in sheet)
check("after the end the PIN comes before the sheet", "if (over) Parental.confirm(this, adhan, WatchWords.NAME, this::draw, this::finish);" in sheet)
go = body(sheet, "private void start(int minutes)")
check("R-803: a new children's time asks the PIN where the TV is theirs, both ways of choosing it", "if (WatchTime.asks(this, minutes, at, kids)) Parental.confirm(this" in go and sheet.count("WatchTime.start(") == 1 and sheet.count("WatchTime.startUntil(") == 1
      and "start(0)" in body(sheet, "private void pick()") and "KidsDay.asks(day, s, n," in body(watch, "static synchronized boolean asks("))
check("R-803: and without it a start is nobody's word about the clock", watch.count("asked || !KidsDay.theirs(day, n)") == 2 and watch.count("minutes, kids, false)") == 1 and watch.count("at, kids, false)") == 1)
face = body(sheet, "private void who()")
check("R-804: who is watching now: the children first, the grown-ups by the PIN, Back and no answer are the children", face.index('S.t("الأطفال")') < face.index('S.t("الكبار")') and "WatchChip.focus(row[0]);" in face and "Parental.confirm(this" in face
      and "if (who) { answer(false); return; }" in body(sheet, "@Override public void onBackPressed()") and "ANSWER = 30_000L" in src("KidsDay.java"))
check("R-804: it comes over an app too (the add-on opens it), and kids mode is left for the grown-ups", "Extras.watchTime()" in body(watch, "private static void ask(Context app)") and "case ExtrasWords.WATCH_TIME:" in src("ExtrasCallProvider.java", EXTRAS)
      and "Parental.setKids(app, false)" in body(watch, "static void answer(Context c, boolean grown)") and '"watch-grown").start()' in watch)
check("R-801: the sheet says it when a children's time ended because the TV was off", "if (WatchTime.lost(this)) soft(" in body(sheet, "private void choose()"))
check("R-806: while a parent is at the sheet the TV is not turned off under the PIN", "n.sheet = Front.now() instanceof WatchTimeActivity;" in body(watch, "static WatchRule.Now now(Context c)"))
stop = body(sheet, "@Override protected void onStop()")
check("what the PIN opened there is gone when the TV is turned off", "over || !WatchTime.awake(this)" in stop and "finish()" in stop)
check("more and stop go through that question", sheet.count("parent(() -> ") == 2 and "WatchTime.more(this, m)" in sheet)
check("no family PIN yet: the switch makes one in the same sheet, and nothing else needs one", "Parental.choose(WatchTimeActivity.this, adhan" in sheet)
check("while it is over what plays asks the PIN, on top of the owner's own locks", "WatchTime.over(c)" in body(parental, "static boolean needsPin(Context c, String... targets)") and "WatchTime.locks(targets)" in parental)
locks = body(watch, "static List<String> locks(")
check("never the TV's settings, an install screen or ours by package, but the settings app, where the games are (R-800)", "PinWatch.exempt(t)" in locks and "TV_SETTINGS" not in locks and "WIFI" not in locks and "PARENTAL" not in locks
      and "!saver && t.equals(AppNames.SAVER)" in locks and "contains(ParentalPolicy.SAVER)" in locks)
guard = body(main, "private void guarded(int path, String pkg, String name, Runnable go)")
check("R-800: the screensaver still starts while it is over, and a long OK on it (its settings) asks", "path == ParentalPolicy.PILL_SAVER_SETTINGS && WatchTime.over(this)" in guard and guard.rstrip().endswith("Parental.guard(this, this::adhanTakes, name, t, go, () -> { });\n    }")
      and "t[t.length - 1] = ParentalPolicy.OWN_SETTINGS;" in guard.split("WatchTime.over(this)")[1])
games = body(main, "private void guestGames()")
check("R-800: the guests' games ask then too, and at no other time", "else if (WatchTime.over(this)) guarded(ParentalPolicy.GRID, SAVER_PKG" in games and games.rstrip().endswith("else launch(i);\n    }"))
city = body(src("RamadanActivity.java"), "private void noCity(int top)")
check("R-800: and the way to our settings from the month's page", "Parental.guard(this" in city and city.index("Parental.guard(this") < city.index("startActivity(go)"))
bridge = src("MatchesActivity.java").split("static final class Bridge {")[1].split("static String installedOf(")[0]
check("R-805: «المباريات» opens an app, the Player or our apps page through the same question", bridge.count("startActivity(") == 2 and bridge.count("guarded(a, ") == 3 and "Parental.guard(a, Parental.adhanFirst(a), name, targets, go, () -> { })" in bridge
      and "() -> MatchApp.open(a, setting, facts)" in bridge and bridge.count("new String[] {pkg}") == 2)
safe = src("SafeActivity.java")
apps_page = body(safe, "private void apps()")
check("R-808: the rescue's page lists no app then, only its two ways out, and reads it without writing", "over ? null : row(app, found(app))" in apps_page and "draw(OVER_TITLE, OWN_BODY, new java.util.ArrayList<>(), retry(), settings());" in apps_page and "WatchTime.overKept(app)" in apps_page
      and "keep(" not in body(watch, "static boolean overKept(Context c)") and "edit()" not in body(watch, "static boolean overKept(Context c)") and "MODE_MULTI_PROCESS" in body(watch, "static boolean overKept(Context c)")
      and "family.locked.contains(pkg)" in body(safe, "private static java.util.LinkedHashMap<String, Intent> found(Context c)"))
check("R-910: in kids mode the rescue's page hides the TV's settings when the time is over too, as before it; so does the owner's lock on them",
      "tv = over && !owner.kids && !owner.locked.contains(ParentalPolicy.TV_SETTINGS);" in apps_page and "family = !tv;" in apps_page)
back_exit = body(main, "private boolean backExitTakes(KeyEvent e)")
check("R-910: beside the moon's page Back is the moon's page, before the guard on leaving asks for three presses",
      0 < back_exit.find("watch != null && watchAside) return false;") < back_exit.find("BackExit.guards("))
check("R-910: one look on its way in the last minutes, however often it is asked", main.count("postDelayed(watchTick, 15_000)") == 1 and main.index("removeCallbacks(watchTick)") < main.index("postDelayed(watchTick"))
check("R-808: the TV's own home is never held back by it", "WatchTime" not in body(safe, "private void own()") + body(safe, "private void launch()") + body(safe, "private void openStock()"))
apps = body(watch, "static List<String> apps(Context c)")
check("the add-on's watch holds the apps then, and never a home or the settings", "WatchTime.apps(c)" in dock and "CATEGORY_HOME" in apps and "ACTION_SETTINGS" in apps and "PinWatch.exempt(p)" in apps)
check("when it starts or ends the add-on hears it at once", "if (was != is)" in watch and "Dock.tellExtras(app)" in watch and "Parental.SESSION.clear()" in watch)

# never a lie about the end
check("the words say the TV turns off only where it can", 'turnsOff ? S.t("ينطفي التلفزيون الساعة %s"' in src("WatchWords.java") and "Build.VERSION.SDK_INT >= 28 && Extras.enabled()" in watch)
check("the page's white button too", 'turnsOff ? S.t("أطفئ التلفزيون") : S.t("شاشة التوقف")' in over)
check("and the sheet offers the way to it", 'Extras.intent(this, "sleep")' in sheet and "SLEEP_ACCESSIBILITY" in sheet)

# the end
look = body(watch, "private static void look(final Context app, final Runnable end, boolean idle)")
check("a dark screen: nothing is said and nothing turned off", look.count("awake(app)") == 5 and "if (t.now != null && awake(app)) WatchNotice.turn(" in look)   # the fifth: the end of a turn («دور مين؟»)
check("the end is the same way as «أطفئ الآن»", "SleepTimer.fire(app, end)" in look and "String done = turnOff(c, end);" in timer)
page = body(watch, "private static void page(Context app)")
check("the film is asked to pause, never an adhan, and the volume is not touched", "KEYCODE_MEDIA_PAUSE" in page and "adhanLive()" in page and "setStreamVolume" not in watch)
check("the page is asked for once, never in a loop", "while" not in page and page.count("Extras.goHome()") == 1)

# the page on the home
check("the page is a view of the home, under the adhan's bar", "homeRoot.addView(watch.view, homeRoot.indexOfChild(guests != null ? guests.view : scroll) + 1" in main and "extends Activity" not in over)
check("a light start draws nothing of it", "boolean light = LightStart.on(), over = !light && WatchTime.over(this);" in main and "long ms = over || light ||" in main)
check("its way to the home is there, and Home brings the page back", "watchAside = true" in main and main.count("watchAside = false; watchLook(false);") == 2)
dk = body(main, "private boolean dispatchKey(KeyEvent e)")
check("an adhan's key and the voice key come before it", dk.index("adhanTakes(e)") < dk.index("VoiceKeys.is(") < dk.index("watchUp() && watch.key(e, above())"))
check("a held app brings the page, not a question for each press", "if (WatchTime.over(this)) return;" in body(main, "private void keyAppRequested(Intent i)"))

# the kind word
check("the kind word: ours in our pages, the add-on's bar over another app, else Android's line; no sound", "Front.now()" in notice and "Extras.notice(b)" in notice and "Toast.makeText" in notice and "MediaPlayer" not in notice and "SoundPool" not in notice)
check("the moon goes to the add-on as one word an older one does not know", 'MOON = "moon"' in src("ExtrasWords.java") and "ExtrasWords.MOON" in src("ExtrasNotice.java", EXTRAS) and "MoonArt.java" in (ROOT / "android/extras/build.gradle").read_text(encoding="utf-8"))

# a taught button
svc = src("ExtrasA11yService.java", EXTRAS)
check("a taught button opens the sheet over the app in front", '".WatchTimeActivity"' in svc and "case TaughtKeys.WATCH:" in svc and "case TaughtKeys.WATCH:" in main and "case TaughtKeys.WATCH:" in dock)

A = "{http://schemas.android.com/apk/res/android}"
app = ET.parse(ROOT / "android/launcher/src/main/AndroidManifest.xml").getroot().find("application")
act = next(x for x in app.findall("activity") if x.get(A + "name") == ".WatchTimeActivity")
check("the sheet: only our own apps open it, see-through, a task of its own, and no orientation asked (R-691)", act.get(A + "permission") == "sa.urtv.permission.EXTRAS" and "Translucent" in act.get(A + "theme")
      and act.get(A + "taskAffinity") == "sa.urtv.home.watch" and act.get(A + "screenOrientation") is None)
boot = next(x for x in app.findall("receiver") if x.get(A + "name") == ".SleepBootReceiver")
heard = {x.get(A + "name") for x in boot.find("intent-filter")}
check("a clock that is set is looked at at once, before it can be set back", {"android.intent.action.TIME_SET", "android.intent.action.TIMEZONE_CHANGED", "android.intent.action.BOOT_COMPLETED"} <= heard)
asks = {x.get(A + "name") for x in ET.parse(ROOT / "android/launcher/src/main/AndroidManifest.xml").getroot().findall("uses-permission")}
check("no permission over other apps, over what is used or over the volume was asked for", not [p for p in asks if re.search("ALERT_WINDOW|USAGE_STATS|ACCESSIBILITY|DEVICE_ADMIN|QUERY_ALL", p)], asks)
check("the home's return looks too: a force stop takes the alarm away", "WatchTime.resumed(this);" in main)

# every day by itself (KidsDay; its rules run in tests/kids_day_test.py)
page3, family = src("KidsTimeActivity.java"), src("ParentalActivity.java")
check("every day: a page of the parents' alone, never opened from outside", next(x for x in app.findall("activity") if x.get(A + "name") == ".KidsTimeActivity").get(A + "exported") == "false"
      and family.count("KidsTimeActivity.class") == 1 and [p.name for p in HOME.rglob("*.java") if "KidsTimeActivity.class" in p.read_text(encoding="utf-8")] == ["ParentalActivity.java"])
left = body(page3, "@Override protected void onStop()")
check("R-802: it is closed when it is left, by the TV's own button too, and «الرقابة الأبوية» under it asks again", "finish();" in left and "Parental.SESSION.clear();" in left and "isChangingConfigurations() || isFinishing()" in left
      and "!isFinishing() && !Front.is()) Parental.SESSION.clear();" in body(family, "protected void onStop()"))
flip = body(page3, "private void flip()")
check("it is not turned on without a family PIN: the page says why, and makes one", flip.index("Parental.pin(this).isSet()") < flip.index("new Ask(") and "Parental.choose(this, adhan, () -> keep(d -> d.on = true)" in flip)
check("off until the parents turn it on, and off again when the PIN goes", "boolean on;" in src("KidsDay.java") and "if (!n.pin) d.on = false;" in src("KidsDay.java"))
check("without the add-on the page says an open app cannot be stopped, with one press to turn it on", "ما نقدر نوقف تطبيق مفتوح" in page3 and 'Extras.intent(this, "pin")' in page3 and 'off ? S.t("ينام القمر، وبعد نص دقيقة ينطفي' in page3)
check("kids mode and the PIN reset are heard at once", body(parental, "static void setKids(").count("WatchTime.family(c)") == 1 and "WatchTime.family(c)" in body(parental, "static String turnOff(") and "WatchTime.wipe(c)" in body(parental, "static String adbReset("))
count = body(watch, "private static void plan(Context c, long after, boolean wake)")
check("the count never wakes a sleeping TV", "wake ? AlarmManager.ELAPSED_REALTIME_WAKEUP : AlarmManager.ELAPSED_REALTIME" in count and "plan(app, d.next, d.wake);" in watch)
check("the minute's look is on a thread of its own, and reads the clock under the lock", '"watch-look").start()' in watch and look.index("synchronized (WatchTime.class)") < look.index("now(app)") and "saver(app)" not in look and "look(app, end, counts() && saver(app));" in watch and "look(c.getApplicationContext(), null, false)" in watch)
check("our screensaver is not asked for while something else plays (it would be started for nothing)", "isMusicActive() && !NowPlaying.playing()) return false;" in watch)
check("the moon on its way shows at a return to the home, once for 15, 5 and 1", "watchLook(true);" in main and main.count("watchLook(true)") == 1 and "WatchRule.stage(left) < watchSeen" in main and "watchSeen = WatchRule.stage(" in main)
check("Back leaves the moon on its way, and does nothing at the end", "if (!over && e.getAction() == KeyEvent.ACTION_UP) host.first();" in over)
check("nothing of it is in a copy of the settings: it goes with the PIN", '"watch"' not in src("Backup.java") + src("BackupRule.java") + src("SaverSettingsCopy.java"))
for f in ("WatchTimeActivity.java", "WatchOver.java", "WatchNotice.java", "WatchWords.java", "KidsTimeActivity.java"):
    words = re.findall(r'S\.[tn]\("([^"]+)"', src(f))
    check(f"{f}: no quote marks and no hard words in what a person reads", not [w for w in words if re.search("[«»]|ممنوع|محظور|قفل|انتهى|يكمل|اكتمل", w)], words)
sys.exit(1 if failed else 0)
