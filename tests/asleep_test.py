#!/usr/bin/env python3
"""4.4 «البيت نايم» (R-884 to R-889): one press and nothing of ours sounds until its time; it ends by itself, also after a power cut; the adhan is as it always is unless the family chose
otherwise; every page a step darker with a small moon. AsleepRule runs for real (tests/AsleepRuleRun.java); the source checks say every sound of ours asks.
    python3 tests/asleep_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
HOME = ROOT / "android/launcher/src/main/java/sa/urtv/home"
APP = ROOT / "android/app/src/main/java/sa/urtv/screensaver"
read = lambda p: p.read_text(encoding="utf-8")
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok


if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(HOME / "AsleepRule.java"), str(ROOT / "tests/AsleepRuleRun.java")], capture_output=True, text=True)
        check("AsleepRule compiles on its own (plain Java)", r.returncode == 0, r.stderr)
        if r.returncode == 0:
            lines = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.AsleepRuleRun"], capture_output=True, text=True).stdout.splitlines()
            for line in lines:
                name, res = line.rsplit("\t", 1)
                check(name, res == "ok")
            check("every case ran", len(lines) == 18, len(lines))
else:
    print("SKIP the run: no javac")

T = HOME / "tilawah"
prefs, adhan, music, provider = read(T / "Prefs.java"), read(T / "AdhanReceiver.java"), read(T / "MusicService.java"), read(T / "NowPlayingProvider.java")
# R-884: one quiet, and every sound of ours asks it
check("R-884 one gate: the quiet hours or the house asleep", "boolean quietNow(Context c) { return sa.urtv.home.AsleepNow.on(c) || quietHoursNow(c); }" in prefs)
for f in ("DuaReceiver", "IqamaReceiver", "Whistle"):
    check(f"R-884 {f} asks the gate", "quietNow(" in read(T / f"{f}.java"))
check("R-884 the kick-off's whistle too", "Whistle.quietNow(app)" in read(HOME / "KickoffReceiver.java"))
check("R-884 the soft chimes, on the home and on the screensaver", "!Asleep.on(c)) chime();" in read(HOME / "ReminderCard.java") and "if (Asleep.sure(app)) return;" in read(APP / "NowPlayingBridge.java").split("void reminderChime()")[1][:80])
check("R-884 the games are told that something plays, so they are silent", "MusicService.carryOurPlaying() || sa.urtv.home.AsleepNow.on(getContext())" in provider and "Ads.playbackChanged(c)" in read(HOME / "Asleep.java"))
check("R-884 the verse of «من القارئ؟» waits", "if (!live && !asleep && (held" in read(APP / "ReciterVoice.java") and "voice.asleep()" in read(APP / "QuranReciterActivity.java"))
SOUNDS = {"ReminderCard.java", "DuaSound.java", "CannonSound.java", "Playback.java", "AudioActivity.java", "ReciterVoice.java", "GameSounds.java", "QuizSound.java", "NowPlayingBridge.java"}
found = {p.name for d in (HOME, APP) for p in d.rglob("*.java") if re.search(r"new MediaPlayer\(|new ToneGenerator\(|new android\.media\.ToneGenerator\(|new SoundPool|new AudioTrack\.", read(p))}
check("R-884 no new sound that nobody asked about (a new one: ask Asleep, then add it here)", found <= SOUNDS, found - SOUNDS)

# R-885: the adhan is the family's
check("R-885 the quiet hours' word about the adhan is theirs alone, the house asleep has its own question", "QuietHours.silencesAdhan(prefs.quietOn(), prefs.quietHoursNow(context), prefs.quietAdhan(), prayer)" in adhan and "AsleepNow.adhan(context, due, prayer == PrayerTimes.FAJR, prefs.screenOn(prayer))" in adhan and "prefs.quietNow(" not in adhan)
check("R-885 a card only where the adhan would have been heard, and never on a prayer with no screen", "asleep == sa.urtv.home.AsleepNow.CARD && heard) && prefs.screenOn(prayer)" in adhan)
check("R-885 no cannon while the house sleeps, unless the adhan is as always", "play && asleep == sa.urtv.home.AsleepNow.ASIS" in adhan)
page = read(HOME / "AsleepActivity.java")
q = page[page.index("private void question("):page.index("private void done(")]
check("R-885 seen is answered: kept as it is before the box is drawn, and the focus starts there", q.index("Asleep.asked(this, AsleepRule.ASIS)") < q.index("new Ask(") and "AsleepRule.CARD, AsleepRule.ASIS}" in q and "ask.safe()" in q)
check("R-885 asked once, never of guests, children or behind the PIN", "heard && !Asleep.asked(this) && mayAsk()" in page and "AsleepNow.family(this) && !Parental.needsPin(this, ParentalPolicy.LISTEN)" in page)
check("R-885 soft: the opening alone, never above their own level", "int length = soft ? AdhanVoices.TAKBIR" in music and "if (soft) want = sa.urtv.home.AsleepNow.softStep(want, savedVolume, max);" in music)
check("R-885 turning it on never stops an adhan", "case ACTION_HUSH: if (source == Prefs.SOURCE_ADHAN && adhanLive && duaNow == null) staysQuiet = true; else stopPlayback(); break;" in music and "MusicService.hush(c);" in read(T / "AsleepAdhan.java"))
check("R-884 R-1317 a station that waits for another sound to end, or to try the network again, does not come back into the quiet", "if (playing || buffering || waitingFocus || error != null && source != Prefs.SOURCE_NONE" in music
      and music.count("if (!wish.retry(gen, playing)") == 3 and "wish.stop" in music.split("void stopPlayback() {")[1].split("\n    }\n")[0], music.split("void stopPlayback() {")[1].split("\n    }\n")[0][:400])
check("R-885 the row is the family's: not for guests, not for children", "if (sa.urtv.home.AsleepNow.family(MainActivity.this)) rows.add(new Row(false, KIND_ASLEEP" in read(T / "MainActivity.java") and "return !Guests.on(c) && !Parental.state(c).kids;" in read(HOME / "AsleepNow.java"))
check("R-885 a TV with a fixed volume is promised short, not quiet", "isVolumeFixed()" in read(HOME / "AsleepWords.java") and 'fixed(c) ? S.t("قصير")' in read(HOME / "AsleepWords.java"))
check("R-885 the choice is a row of the adhan's settings", "KIND_ASLEEP" in read(T / "MainActivity.java") and "AsleepNow.nextAdhan(this)" in read(T / "MainActivity.java"))

# R-886: it ends by itself, and off leaves nothing
store = read(HOME / "Asleep.java")
check("R-886 no alarm, no service, no wake: nothing to be left behind", not re.search(r"AlarmManager|startService|WakeLock|JobScheduler", store + page + read(HOME / "AsleepVeil.java")))
check("R-886 off removes its line", "if (kept == null) e.remove(LINE);" in store)
check("R-886 nobody's settings are written", set(re.findall(r'getSharedPreferences\(([^,]+),', store + page)) == {"PREFS"})
check("R-886 over is over: its line goes with it", "if (l <= 0) { kept = null; prefs(c).edit().remove(LINE).apply(); }" in store)

# R-887: the veil
veil = read(HOME / "AsleepVeil.java")
check("R-887 the two apps have the same veil and the same moon", veil.replace("package sa.urtv.home;", "") == read(APP / "AsleepVeil.java").replace("package sa.urtv.screensaver;", "")
      and read(HOME / "MoonArt.java").replace("package sa.urtv.home;", "") == read(APP / "MoonArt.java").replace("package sa.urtv.screensaver;", ""))
check("R-887 it takes no focus, no press and is silent to a screen reader", "setFocusable(false)" in veil and "setClickable(false)" in veil and "IMPORTANT_FOR_ACCESSIBILITY_NO" in veil)
check("R-887 the soft morning: looked at again by the veil's own two lines", "v.setAlpha(share(left));" in veil and "MAIN.postDelayed(END, next(left));" in veil)
if shutil.which("javac"):
    lines = [l for l in veil.splitlines() if re.search(r"long FADE_MS|static float share\(|static long next\(", l)]
    main = """public class Dawn { %s
      public static void main(String[] a) { long left = 7200000; float was = share(left); int steps = 0; boolean ok = was == 1f && share(600001) == 1f;
        while (left > 0) { long n = next(left); ok &= n > 50 && (left <= 600000 ? n <= 60051 : true); left -= n; if (left <= 0) break; float s = share(left); ok &= s <= was && s >= 0.2f; was = s; steps++; }
        System.out.print(ok && left > -100 && steps == 10 && was < 0.3f ? "ok" : left + " " + steps + " " + was); } }""" % "\n".join(lines)
    with tempfile.TemporaryDirectory() as tmp:
        (Path(tmp) / "Dawn.java").write_text(main, encoding="utf-8")
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(Path(tmp) / "Dawn.java")], capture_output=True, text=True)
        out = r.stderr or subprocess.run(["java", "-cp", tmp, "Dawn"], capture_output=True, text=True).stdout
    check("R-887 ten steps in the last ten minutes, only ever lighter, and the last look is at the end", out == "ok", out)
check("R-887 a page that stopped is let go", "onActivityStopped(Activity a) { PAGES.remove(a);" in veil and "onActivityDestroyed(Activity a) { PAGES.remove(a); }" in veil)
dream = read(APP / "ScreenDream.java")
check("R-887 the screensaver has it from its first frame to its end", dream.count("AsleepVeil.window(") == 2 and "setContentView(v); AsleepVeil.changed();" in dream)
check("R-887 a darker picture is never kept for the next start", "if (Asleep.on(this)) return false;" in read(HOME / "MainActivity.java") and all("!Asleep.on(" + n + ".this) && SaverSnapshot" in read(APP / f"{n}.java") for n in ("ScreenDream", "MainActivity")))

# R-888: the page says only what is true
words = read(HOME / "AsleepWords.java")
check("R-888 «منا» is ours, and the page says that other apps keep their sound", "ما يطلع منا أي صوت" in words and "وصوت تطبيقاتك الثانية ما يتغيّر" in page and "نسكت التلفزيون" not in page + words)
check("R-888 until Fajr only with a city and the prayers", "cityChosen && !PartsHome.off(app, \"prayer\")" in page)
check("R-888 no thin line round a box", "small, 44, 28, FILL, 0)" in page)

# R-889: the screensaver's copy
mask = read(APP / "Asleep.java")
check("R-889 only the home may say it", "asleep_mask" in read(APP / "ConfigProvider.java") and 'READ_CONFIG' in read(APP / "ConfigProvider.java").split('"asleep_mask".equals(method)')[1][:300])
check("R-889 after a power cut the copy is not believed until the home says it", "prefs(c).getInt(BOOT, -1) == boot(c) && boot(c) != 0" in mask)
check("R-889 before the first sound the home is asked and waited for, on a thread", "Asleep.sure(app); h.post(" in read(APP / "ReciterVoice.java") and "asked = heard;" in mask)
check("R-889 a first word of the home after a start is compared with what is kept", re.search(r"heard = true;\s+read\(c\);\s+if \(to < 0", mask) is not None)
check("R-889 it is over by itself and never longer than a night", "l <= 0 || l > MOST + AGAIN ? 0 : l" in mask)
page = read(HOME / "AsleepActivity.java")
check("R-1341 a long name (English) stands over the moon of the photo, not on it", "title.getPaint().measureText(title.getText().toString()) > px(MOON) ? 110 : 300" in page and "MOON = 760" in page)
check("the control centre has it last, so no block moved", re.search(r'"apps", "asleep"\};', read(HOME / "ControlShape.java")) is not None and 'tile("asleep"' in read(HOME / "ControlCenter.java"))
sys.exit(1 if failed else 0)
