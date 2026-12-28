#!/usr/bin/env python3
"""4.5 «صباح المدرسة»: the minutes before the house leaves on a school day. SchoolRule.java runs here in all its cases (SchoolRuleRun: when the page is up, which days have no school, the words,
the weather's one word, Ramadan). Then the promises where it meets the two apps: off until its row in the settings is pressed and offered nowhere (R-870), nothing of it at work while it is off, no
page on a wrong clock or a day of a break that was not read yet (R-871), the button says that the TV turns off only where it does (R-872), one rule for both screens, the prayer and the guests before
it, and the children's words in no report, log, backup or address (R-873). The screensaver's page: tests/school_page.test.mjs. Run: python3 tests/school_rule_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H, S = ROOT / "android/launcher/src/main/java/sa/urtv/home", ROOT / "android/app/src/main/java/sa/urtv/screensaver"
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)[:600]))
    failed += not ok


def read(p): return Path(p).read_text(encoding="utf-8")
def code(p): return re.sub(r"(?m)(?<![:\"'])//.*$", "", re.sub(r"/\*.*?\*/", "", read(p), flags=re.S))


def body(s, head):   # a method's text, by its first line
    i = s.find(head)
    if i < 0: return ""
    d = 0
    for k in range(s.index("{", i), len(s)):
        d += (s[k] == "{") - (s[k] == "}")
        if d == 0: return s[i:k + 1]
    return ""


rule, store, home, now, screen, page = (code(H / f"School{n}.java") for n in ("Rule", "", "Home", "Now", "Screen", "Activity"))
main, prov, mask, prefs, bridge, part = code(H / "MainActivity.java"), code(H / "tilawah/NowPlayingProvider.java"), code(S / "SchoolMask.java"), code(S / "Prefs.java"), code(S / "NowPlayingBridge.java"), read(ROOT / "src/school.js")
tpl, manifest = read(ROOT / "src/template.html"), read(ROOT / "android/launcher/src/main/AndroidManifest.xml")

check("no Android in the rule", "import android" not in rule)

# ---- R-870: a choice, off until chosen, never offered, gone with one press
java = {f: code(f) for d in (H, S) for f in d.rglob("*.java")}
opens = sorted(f.name for f, t in java.items() if re.search(r"SchoolActivity\.class|\"SchoolActivity\"", t))
check("R-870: off until it is turned on", 'getBoolean("on", false)' in store and store.count('getBoolean("on"') == 2 and 'getBoolean(KEPT, false)' in mask)
check("only the switch of its page turns it on", [f.name for f, t in java.items() if re.search(r"School\.set\(", t)] == ["SchoolActivity.java"] and "turn(!School.on(this))" in page and "set(c, false);" in body(store, "static void never("))
check("R-1338: Ramadan's question goes by the family's lock, like every way to a page of our settings", "Parental.guard(a, Parental.adhanFirst(a)" in body(home, "private void question(") and "ParentalPolicy.OUR_SETTINGS" in body(home, "private void question("))
check("R-1338: the days have a way out over the first and under the last, and the preview gives the focus back to its row", "days[0].setNextFocusUpId(main.getId());" in page and "days[6].setNextFocusDownId(see.getId());" in page and "see.requestFocus();" in body(page, "private void shut("))
check("a change made elsewhere is looked at with the clock of now", "c.setTimeInMillis(System.currentTimeMillis());" in body(home, "void again("))
check("nobody offers it: its page is opened by its row in the settings, and by Ramadan's question of a house that has it on", opens == ["SchoolHome.java", "SettingsActivity.java"] and "SchoolActivity.class" in body(home, "private void question(") and "p.on &&" in body(rule, "static boolean asks("), opens)
check("the control centre has nothing of it", not any("School" in t for f, t in java.items() if f.name.startswith(("ControlCentre", "Centre", "QuickPanel", "Control"))))
check("«ما نبيها» turns it off for good and says where it is; the children do not have it", "School.never(a);" in body(home, "@Override public void never()") and "}, !host.kids()," in home and "if (!KidsNow.on(c)) School.never(c);" in now)
check("Back and Home put it away for the day on both screens", "SchoolRule.ALL_DAY" in body(home, "void aside()") and 'if ("today".equals(what)) School.shut(c, day, SchoolRule.ALL_DAY);' in now)
tick = body(home, "void tick(")
check("while it is off nothing is read, asked or drawn: the switch is the first question", 0 < tick.find("!School.on(a)") < min(tick.find(x) for x in ("breaks(came)", "School.plan(a)", "Eid.house(", "question(p)")) and "if (!on(c) || Guests.on(c) || " in now
      and now.find("if (!on(c) || Guests.on(c) || (day") < now.find("School.load(c);") and "if (School.on(this)) load();" in page and "if (yes) load();" in page)
check("and the screensaver's page has no word of it, and asks nothing", 'return on(c) ? "&school=1" : "";' in mask and "SchoolMask.fragment(ctx)" in prefs and "if(!_Q.get('school')" in tpl[tpl.find("function morningTick("):][:120])
check("nothing runs between two minutes: no timer, no handler, no worker in any of it", not re.search(r"setInterval|setTimeout|requestAnimationFrame|postDelayed|Timer\(|AlarmManager|JobScheduler", part + home + screen + now + rule) and not re.search(r"transition|animation", part))

press = body(screen[screen.find("class Box extends"):], "@Override protected void onFocusChanged(")
check("R-870: the first focus is the button's, never «ما نبيها», and not while the boxes are made anew: OK in a hurry does not turn it off for good", screen.count("never.setFocusable(true)") == 1 and "if (has && never.getVisibility() == VISIBLE) never.setFocusable(true);" in press
      and 0 < screen.find("never.setFocusable(false);") < screen.find("view.addView(never") and 0 < screen.find("if (had) never.setFocusable(false);") < screen.find("foot.removeAllViews();"))
check("no thin line round a box, on either screen", "setStroke" not in screen and "GlassStyle.lit(color, line)" in screen and "border:" not in part)

# ---- R-871: never on a wrong day
check("R-871: a clock that is known to be wrong has no page, on both", "IftarPlan.clockOff(cfg.fragment)" in tick and "IftarPlan.CLOCK_FLOOR" in tick and "< IftarPlan.CLOCK_FLOOR) return o.put(" in now and "clockOff() ? {wait: 10}" in part)
check("settings left open past midnight speak of the new day", "day = now();" in body(page, "private void draw()") and "if (day != now()) { draw(); return; }" in page)
check("the UI thread never waits for the screensaver app: its telling has a lock of its own", "synchronized (TELL)" in body(store, "private static void tell(") and "School.class" not in store)
check("an answer older than a press does not undo it", "if (since > told) keep(c, on);" in mask and "SchoolMask.told(c," in code(S / "ConfigProvider.java") and "SchoolMask.heard(c," in code(S / "EidMask.java"))
check("the breaks are read before the first page of a day, on a thread", tick.find("if (read != day) { breaks(came); return; }") < tick.find("SchoolRule.now(") and "host.io().execute" in body(home, "private void breaks(") and "read = of;" in body(home, "private void breaks("))
check("the breaks are the countdown's own file, asked for only while this is on", 'PATH = "calendar/sa-school.json"' in store and "urtv-data/data/calendar/sa-school.json'" in tpl and "School.load(" in home and not any("School.load(" in t for f, t in java.items() if not f.name.startswith("School")))
check("the Hijri day is the house's own (its correction, its answer about the Eid), on both", tick.count("Eid.house(a, cfg.fragment, day)") == 1 and "hijriToday()" in part)

# ---- R-872: the button's words
off = body(code(H / "WatchTime.java"), "static boolean turnsOff()")
check("R-872: «وينطفي التلفزيون» only where the TV can be turned off, asked at that minute", "w.off = WatchTime.turnsOff();" in home and 'put("off", WatchTime.turnsOff())' in now and off != "" and 'w.off ? S.t("وينطفي التلفزيون") : w.saver ? S.t("وتشتغل شاشة التوقف")' in screen and "s.off ? 'وينطفي التلفزيون' : 'الله يحفظكم'" in part)
check("it goes the sleep timer's own way, and on the screensaver only where that turns the TV off", "SleepTimer.turnOff(a);" in body(home, "@Override public void gone()") and "if (WatchTime.turnsOff()) SleepTimer.turnOff(c);" in now)
check("a key that was meant for what was there before is not a press of it", "keyAt - shownAt < BLIND_MS" in home and "Date.now() - SCM_SINCE < 1000" in part)

# ---- one rule, the prayer first, over nothing else
check("one rule: the screensaver asks the home and works out nothing", "SchoolRule.now(" in home and "SchoolRule.now(" in now and not re.search(r"\b(45|390|11000)\b", re.sub(r"`.*?`", "", part, flags=re.S)))
check("the adhan and what is over it come first", "if (host.adhan()) { down(); return; }" in tick and "if (plays && schoolUp()) school.hush();" in body(main, "private void showDuaAfter(") and "!ADHAN_LIVE && !(IFTAR && IFTAR.up()) && SCM" in part and "MORNING && MORNING.up()" in read(ROOT / "src/eid.js"))
check("a view of the home, never a window over an app or a film", "WindowManager" not in home + screen and "TYPE_APPLICATION" not in home + screen and "startActivity" not in screen)
check("the guests never see it, in both copies of the rule", "Guests.on(a)" in tick and 'if (GuestsMask.on(app)) return "{\\"wait\\":10}";' in bridge
      and all('{"school", HIDDEN,' in read(p) and '{"page:SchoolActivity", HIDDEN,' in read(p) for p in (H / "GuestsRule.java", S / "GuestsRule.java")))
check("the light start has none", re.search(r"if \(!LightStart\.on\(\)\) \{[^}]*new SchoolHome\(", main, flags=re.S) is not None)

# ---- R-873: whose words they are
act = manifest[manifest.find('android:name=".SchoolActivity"'):][:300]
check("R-873: its page opens for our own apps only, and so does the question and the press", 'android:permission="sa.urtv.home.OPEN_CLEAN"' in act and 'READ_NOW_PLAYING' in body(prov, 'if ("school_press".equals(method)') + prov[prov.find('"school_press".equals(method)'):][:300] and "checkCallingPermission" in prov[prov.find('"school_press".equals(method)'):][:300])
others = [f.name for f, t in java.items() if re.search(r'getSharedPreferences\("school"|School\.PREFS|School\.plan\(', t) and not f.name.startswith("School")]
check("the times and the days' words are read by its own classes only: in no report, backup or phone page", not others and not re.search(r"\bLog\.|HomeLog|CrashLog", store + home + now + page + screen), others)
check("nothing of them is in the page's address: only that it is on", mask.count("&school=") == 1 and "word" not in mask)
backup = "".join(t for f, t in java.items() if "Backup" in f.name)
check("the backup has no word of it", backup != "" and "school" not in backup)
check("what the page may ask is numbers, and what it may press is one of three", 'matches("[a-z0-9=&.-]{1,120}")' in bridge and all(f'"{w}".equals(what)' in now for w in ("today", "never", "gone")) and "number(asked" in now)
check("a word from the phone goes only into the question that is open or the day that is chosen", "days[d].isFocused()" in body(page, "public boolean acceptText(") and "return false;" in body(page, "public boolean acceptText("))

# ---- the look
check("a photo of our own behind it, let go when it goes, read on a thread", (ROOT / "assets/school/dunes.jpg").stat().st_size < 300_000 and "photo.setImageDrawable(null)" in screen and "io.execute" in body(screen, "void load(Executor io)") and "dunes.jpg" in part
      and all("../../assets/school" in read(ROOT / f"android/{a}/build.gradle") for a in ("launcher",)) and "school/dunes.jpg" in read(ROOT / "docs/PHOTO-CREDITS.md"))
both = [re.search(r'android:pathData="[^"]+"', read(ROOT / f"android/{a}/src/main/res/drawable/ic_school.xml")).group(0) for a in ("app", "launcher")]
check("the row and the question have the same drawing", both[0] == both[1])
check("tests/run.sh runs both tests", all(t in read(ROOT / "tests/run.sh") for t in ("tests/school_rule_test.py", "tests/school_page.test.mjs")))

if not shutil.which("javac"):
    print("SKIP the rule itself: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, *(str(H / n) for n in ("SchoolRule.java", "EidRule.java", "IftarPlan.java")), str(ROOT / "tests/SchoolRuleRun.java")], capture_output=True, text=True)
        check("the rule compiles with no Android", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            out = subprocess.run(["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp, "sa.urtv.home.SchoolRuleRun"], capture_output=True, encoding="utf-8")
            print(out.stdout, end="")
            n = len(re.findall(r"(?m)^(PASS|FAIL) ", out.stdout))
            failed += len(re.findall(r"(?m)^FAIL ", out.stdout))
            check("every case ran", n >= 30 and f"{n} cases" in out.stdout and out.returncode in (0, 1), out.stderr)
sys.exit(1 if failed else 0)
