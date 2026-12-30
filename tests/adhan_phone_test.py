#!/usr/bin/env python3
"""«الجوال والأذان»: an accepted phone sets the prayers' minutes, the iqama, the volumes and an adhan from a file, only after a yes on the TV, and it can be taken back;
the iqama's own minutes everywhere they are used; «لوقت لاحق». The rules run on a plain JVM (tests/AdhanPhoneRun.java), the wiring is read.   python3 tests/adhan_phone_test.py"""
import re, shutil, subprocess, sys, tempfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
H = ROOT / "android/launcher/src/main/java/sa/urtv/home"
T = H / "tilawah"
failed = 0
def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else "  -> " + str(detail)))
    failed += not ok
def read(p): return p.read_text(encoding="utf-8")
def body(src, head): return src.split(head)[1].split("\n    }\n")[0] if head in src else ""

core, api, linked = read(T / "AdhanPhone.java"), read(H / "phone/PhoneApi.java"), read(H / "LinkedPhones.java")
order, piece, save = body(core, "public static Map<String, Object> order("), body(core, "private static Map<String, Object> piece("), body(core, "private static Map<String, Object> save(")
check("nothing at all before a yes on the TV", 0 < order.find('if (!"yes".equals(may)) return map("ok", true, "can"') < order.find("switch (op)"))
check("guests: the page sees nothing and changes nothing", 0 < order.find("GuestsNow.on(c)") < order.find('v.get("op")'))
check("a change is looked at whole before the first value is written", 0 < save.find('return fail("bad")') < save.find("snapshot(") < save.find("write(c, prefs"))
check("what was there is kept, and one press brings it back", 'putString("undo", kept.toString())' in save and 'kept.put(x[0], before.optString(x[0])).put("set_" + x[0], after.optString(x[0]))' in save and "AdhanPhoneRule.back(" in body(core, "static synchronized boolean back(Context c) {") and "case \"undo\"" in order)
check("the TV says that a phone changed something", "changed(c, who, front);" in save)
check("nobody's name, time or place goes to the log", "Log." not in core and "Reports." not in core)
check("a big file from outside is refused before its first byte is kept", 0 < piece.find("AdhanPhoneRule.size(size, linked") < piece.find("AudioStore.uploadStart("))
check("one file at a time, and a phone that starts over is not busy with itself", 'if (at > 0 && !who.equals(upWho)) return fail("busy");' in piece and "if (who.equals(upWho)) AudioStore.uploadDrop(c);" in piece)
check("the page's sound never goes over a prayer's adhan", 'if (MusicService.adhanLive()) return fail("busy")' in order)
check("on the home's network: behind the session, the PIN for a change", '"/api/adhan"' in body(api, "sessionPaths()") + api and 'endpoint.equals("adhan") && !java.util.Arrays.asList("get", "ask", "reciters")' in api)
check("a linked phone: checked, never with a PIN in it", 'Schema.check("adhan"' in linked and 'containsKey("pin") ? fail("bad")' in linked)
for f in ("launcher/src/main/java/sa/urtv/home", "app/src/main/java/sa/urtv/screensaver"):
    g = read(ROOT / "android" / f / "GuestsRule.java")
    check("hidden while there are guests (" + f.split("/")[0] + ")", "AdhanPhoneActivity" in g and "LaterActivity" in g)
prefs = read(T / "Prefs.java")
check("off as it comes: no sound while moving in the list", 'getBoolean("adhan_hear", false)' in prefs)
hear = body(read(T / "AdhanActivity.java"), "@Override protected void onPause() {")
check("leaving the list stops what was tried, never a prayer's adhan", "MusicService.stopPreview(this)" in hear and "stopAdhan" not in hear and "case ACTION_STOP_PREVIEW: if (source == Prefs.SOURCE_ADHAN && !adhanLive) finishAdhan(); break;" in read(T / "MusicService.java"))
player = order.split('case "player": {')[1].split("default: return")[0]
check("R-1319: a phone's pause, next and stop never touch the adhan of a prayer, also one that begins while they are on their way", player.index('if (MusicService.adhanLive()) return fail("busy")') < player.index("switch (") and player.count("MusicService.fromPhone(") == 4
      and 'if (intent.getBooleanExtra("phone", false) && source == Prefs.SOURCE_ADHAN && adhanLive) return START_NOT_STICKY;' in read(T / "MusicService.java"))
check("R-1321: the recordings of the family are not shown, named nor played while guests are there", "if (!sa.urtv.home.GuestsNow.on(PrayerSoundActivity.this)) for (AudioStore.Item" in read(T / "PrayerSoundActivity.java") and "f.length() == 0 || sa.urtv.home.GuestsNow.on(this)" in read(T / "MusicService.java")
      and "!sa.urtv.home.GuestsNow.on(MainActivity.this)) {" in read(T / "MainActivity.java") and "!sa.urtv.home.GuestsNow.on(c) ? AudioStore.nameOf" in read(T / "Adhan.java") and "GuestsNow.on(c) ?" in read(T / "MusicService.java").split("static String ownTitle(Context c)")[1][:160])
check("the iqama's minutes reach the alarm, the card and the screensaver", "iqamaMinutes()" in read(T / "AdhanReceiver.java") and "AdhanBarText.iqama" in read(H / "ControlText.java") and '"iqama"' in read(T / "NowPlayingProvider.java")
      and '"iqama"' in read(ROOT / "android/app/src/main/java/sa/urtv/screensaver/NowPlayingBridge.java") and "iqamaMinutes(" in read(ROOT / "src/template.html"))
check("another city or other minutes: the iqama that waits is of the new times", read(T / "AdhanSync.java").count("IqamaScheduler.again(") == 2 and "am.cancel(pending(c, 0, -1));" in read(T / "IqamaScheduler.java"))
rule = read(H / "BackupRule.java")
check("a backup keeps the minutes, never a file's number", "iqama_min" in rule and 'key.startsWith("pp_")' in rule)
man = read(ROOT / "android/launcher/src/main/AndroidManifest.xml")
check("both pages are ours alone", all(re.search(r'android:name="\.tilawah\.%s"[^>]*android:exported="false"' % n, man, re.S) for n in ("AdhanPhoneActivity", "LaterActivity")))
ask, acts, host = read(T / "AdhanPhoneActivity.java"), read(H / "phone/PhoneActions.java"), read(H / "phone/PhoneHost.java")
check("R-1684: a phone cannot answer the TV's question about itself, and is not told «busy» while it waits", "extends RowScreen implements sa.urtv.home.phone.PrivateScreen.Asks {" in ask
      and 'if (a instanceof PrivateScreen) return Result.fail("private_screen");' in acts and "a instanceof PrivateScreen && !(a instanceof PrivateScreen.Asks)" in host)
check("R-1685: no PIN given closes the page too, and «open» is only while it is there", "() -> { answer(who, true); }, this::later)" in ask and "private void later() { AdhanPhone.askLater(); finish(); }" in ask
      and "super.onStop(); open = false;" in ask and "if (who == null) { finish(); return; }" in ask)
rows = read(T / "RowScreen.java")
check("a page of choices opens on the one that is set now", "show(0); int at = chosen(); if (at > 0) show(at); }" in rows and 'detail.startsWith(sa.urtv.home.S.t("الحالي"))' in rows)
check("English: the question is answered by Yes, the name is asked for each time, and on has its mark", 'S.t("إيه")' not in read(T / "AdhanPhoneActivity.java") and "askName" not in read(T / "AdhanPhone.java").replace("askingName", "") and 'd.startsWith(w + ",")' in rows)
check("the row the remote stands on is never cut at the edge", "Ui.whole(list, view);" in read(T / "MainActivity.java") and "Ui.whole(list, v);" in rows and "scrollListBy(under)" in read(T / "Ui.java"))
page = read(ROOT / "android/launcher/src/main/assets/phone/adhan.html")
check("the page: one script with its nonce, nothing from outside, no quote marks", page.count("<script") == 1 and '<script nonce="__NONCE__">' in page and "https://" not in page.replace("http://www.w3.org", "") and "«" not in page)
errs = set(re.findall(r'fail\("([a-z_]+)"\)', core)) | {"too_big", "too_big_far", "room", "format", "copy", "full", "too_many", "empty"}
check("every refusal has its words in both languages", all(len(re.findall(r"\b%s: '" % e, page)) == 2 for e in errs), [e for e in errs if len(re.findall(r"\b%s: '" % e, page)) != 2])

if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        a, b = Path(tmp, "Prefs.java"), Path(tmp, "PrayerTimes.java")
        a.write_text("package sa.urtv.home.tilawah;\nfinal class Prefs { static final int OWN = 0; static final int OWN_FAJR = 100; static final int FILE = 1000; }\n")
        b.write_text("package sa.urtv.home.tilawah;\nfinal class PrayerTimes { static final int FAJR = 0, DHUHR = 2; static final int[] PRAYERS = {0, 2, 3, 4, 5}; }\n")
        src = [H / "IqamaMinutes.java", H / "AdhanBarText.java", H / "GreetingText.java", H / "ClockText.java", H / "DigitsText.java", ROOT / "tests/i18n_home_stub/S.java", H / "Tr.java"] + [T / (n + ".java") for n in
               ("IqamaPlan", "AdhanLevel", "PrayerSound", "AdhanVoices", "PrayerAdjust", "OwnAdhanText", "AudioRules", "LaterList", "AdhanPhoneRule")]
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp] + [str(x) for x in src] + [str(a), str(b), str(ROOT / "tests/AdhanPhoneRun.java")], capture_output=True, text=True)
        check("the rules compile on a plain JVM", r.returncode == 0, r.stderr[-1500:])
        if r.returncode == 0:
            out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.tilawah.AdhanPhoneRun"], capture_output=True, text=True, timeout=60).stdout
            for line in out.splitlines():
                name, res = line.rsplit("\t", 1)
                check(name, res == "ok")
            check("every case ran", len(out.splitlines()) == 26, len(out.splitlines()))
else:
    print("SKIP the run: no javac")
print("FAILED" if failed else "all passed")
sys.exit(1 if failed else 0)
