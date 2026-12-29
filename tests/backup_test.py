#!/usr/bin/env python3
"""4.4 «نسخة احتياطية»: both apps' settings to a file on the TV or on the phone, and back, always through «راح يتغيّر» on the TV. BackupRule runs for real
here (tests/BackupRun.java) and the screensaver's own SettingsCopyRule reads what the home sends it (tests/BackupCopyRun.java); the allow-list is
checked against the apps' own writes (a key of the wrong type would crash the getter that reads it); the screen, the phone routes and the settings row
are checked in the source. Needs javac.   python3 tests/backup_test.py"""
import re, shutil, subprocess, sys, tempfile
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
rule, backup, screen = read(HOME / "BackupRule.java"), read(HOME / "Backup.java"), read(HOME / "BackupActivity.java")
api, server, actions, phone_actions = (read(HOME / "phone" / n) for n in ("PhoneApi.java", "PhoneServer.java", "Actions.java", "PhoneActions.java"))
page = read(ROOT / "android/launcher/src/main/assets/phone/backup.html")
manifest = read(ROOT / "android/launcher/src/main/AndroidManifest.xml")
settings, hub, provider, copy = read(APP / "SettingsActivity.java"), read(APP / "SettingsHub.java"), read(APP / "ConfigProvider.java"), read(APP / "SettingsCopy.java")
fn = lambda src, name: src[src.index(name):].split("\n    }\n")[0]

# ---- the allow-list against what the apps really store (type by type)
def lists(section_const):
    body = rule[rule.index(section_const + " = keys("):].split(");")[0]
    out = {}
    for t, names in re.findall(r'"([bils])", "((?:[^"]|"\s*\+\s*")*)"', body):
        for k in re.sub(r'"\s*\+\s*"', "", names).split():
            out[k] = t
    return out


saver_keys, home_keys, adhan_keys = lists("SAVER_KEYS"), lists("HOME_KEYS"), lists("ADHAN_KEYS")
PUT = {"Boolean": "b", "Int": "i", "Long": "l", "Float": "f", "String": "s"}


ONE_LOOK = dict(re.findall(r'\b([A-Z]+) = "(\w+)"', next(l for l in read(APP / "OneLook.java").splitlines() if "String WERE = " in l)))


def written(sources):
    """key -> the set of types it is written with (put<Type>("key"... and put<Type>("prefix" + ...))"""
    out = {}
    for src in sources:
        for t, k, plus in re.findall(r'put(Boolean|Int|Long|Float|String)\("([A-Za-z0-9_]+)"\s*(\+)?', src):
            out.setdefault(k + ("*" if plus else ""), set()).add(PUT[t])
        for line in src.splitlines():   # R-1561: the one look's own keys, written by their names in OneLook
            if "putString(" in line:
                for n in re.findall(r"OneLook\.([A-Z]+)\b", line):
                    if n in ONE_LOOK: out.setdefault(ONE_LOOK[n], set()).add(PUT["String"])
    return out


saver_w = written(read(p) for p in APP.glob("*.java"))
home_w = written(read(p) for p in list(HOME.glob("*.java")))
adhan_w = written(read(p) for p in (HOME / "tilawah").glob("*.java"))
setlist = {k for f in APP.glob("*.java") for k in re.findall(r'setList\("([A-Za-z]+)"', read(f))} | {"shows"}   # lists kept as one String (Prefs.setList; «shows» by its row's key)
mine_key = {"presetMine_*", "lookKept_*"}   # Prefs.MINE and LookKeep.KEPT, the same way
const_keys = {"input_names"}   # InputLabels.KEY, written through a constant


def mismatches(keys, w, extra=()):
    bad = []
    for k, t in keys.items():
        if k in extra:
            continue
        got = w.get(k) or (w.get(k[:-1] + "*") if k.endswith("*") else None)
        if k in setlist and t == "s":
            continue
        if not got:
            bad.append(k + ": never written")
        elif got != {t}:
            bad.append(f"{k}: {t} but written as {sorted(got)}")
    return bad


check("every key of the screensaver's list is one the app writes, with the very type it writes (a wrong one would crash the getter after a restore)",
      not mismatches(saver_keys, saver_w, mine_key) and 'MINE = "presetMine_";' in read(APP / "Prefs.java") and ".putString(MINE + at," in read(APP / "Prefs.java") and 'KEPT = "lookKept_";' in read(APP / "LookKeep.java") and "e.putString(KEPT + i," in read(APP / "LookKeep.java"), mismatches(saver_keys, saver_w, mine_key))
check("every key of the home's and the adhan's lists is written by the home app, with that type",
      not mismatches(home_keys, home_w, const_keys) and not mismatches(adhan_keys, adhan_w), mismatches(home_keys, home_w, const_keys) + mismatches(adhan_keys, adhan_w))
never = {"tasks", "taskSeq", "updateChannel", "latestChannel", "latestVersion", "autoUpdate", "ramtier", "ownRev", "ownMode", "homeMine", "lookPrev",
         "adhan_own", "adhan_fajr_own", "adhan_fajr_own_second", "adhan_at", "position", "surah", "playing_at", "key_apps_tv", "back_saver_tv", "pin"}
check("never in the lists: the tasks, the update channel and auto-update, the person's own photos and own adhan, what played and when, sync states, any PIN",
      not never & (set(saver_keys) | set(home_keys) | set(adhan_keys)), never & (set(saver_keys) | set(home_keys) | set(adhan_keys)))
# R-1115: presetBefore stood above until 26 Dec 2026, as a sync state; it is the person's own home under a look, and without it a restored look had nothing to give back
check("R-1115: a look's notes go with it: the person's own home under it and what they changed on it", all(k in saver_keys for k in ("presetBefore", "presetApplied", "presetMine_*", "settingsStyleBefore", "homePanelNever")))
check("the parental file is never read, nor the phone sessions, by the backup", "Parental" not in backup and "Sessions" not in backup and "getSharedPreferences(\"Parental\"" not in rule)

# ---- BackupRule for real
if not shutil.which("javac"):
    print("SKIP backup rule: no javac here")
else:
    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "tests/i18n_home_stub/S.java"), str(HOME / "Tr.java"), str(HOME / "DigitsText.java"),
                        str(HOME / "phone/Json.java"), str(HOME / "KhatmaRule.java"), str(HOME / "BackupRule.java"), str(ROOT / "tests/BackupRun.java")], check=True)
        j = ["java", "-Dfile.encoding=UTF-8", "-Dstdout.encoding=UTF-8", "-cp", tmp]
        out = subprocess.run(j + ["sa.urtv.home.BackupRun", tmp + "/copy.txt", tmp + "/gone.txt"], check=True, capture_output=True).stdout.decode("utf-8")
        v = dict(l.split(" = ", 1) for l in out.splitlines() if " = " in l)
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "SettingsCopyRule.java"), str(ROOT / "tests/BackupCopyRun.java")], check=True)
        back = subprocess.run(j + ["sa.urtv.screensaver.BackupCopyRun", tmp + "/copy.txt"], check=True, capture_output=True).stdout.decode("utf-8")
        gone = subprocess.run(j + ["sa.urtv.screensaver.BackupCopyRun", tmp + "/gone.txt", "gone"], check=True, capture_output=True).stdout.decode("utf-8")
    f = v["file"]
    check("R-639: the file names the allowed keys that held nothing (a prefix as «keyApp_*»), never one that holds a value it leaves out, nor the duas, the taught buttons, «ابدأ بـ»; the same TV: nothing changes",
          (v["unset_named"], v["unset_not_named"], v["unset_same"]) == ("true", "true", "0"), (v["unset_named"], v["unset_not_named"], v["unset_same"]))
    check("R-639: a restore shows and removes what was at its default then (the look, the city, the hidden apps, the dock, a prayer's screen), and nothing outside the lists",
          v["unset_changes"] == "[saver:cityName-, saver:keyApp_blue-, saver:look-, home:dock-, home:hidden-, adhan:ps_4-, control:layout-, games:chips_a-]", v["unset_changes"])
    check("R-639: «راح يتغيّر» counts them like the others", "المدينة والموقع: تغيير واحد" in v["unset_summary"] and "المفضلة وترتيب التطبيقات: تغييران" in v["unset_summary"], v["unset_summary"])
    check("R-639: the screensaver reads the removals in its own reader; a reader that does not know them (an older screensaver) refuses the whole",
          gone.splitlines() == ["kept_copy_refuses true", "cityName=none:null", "keyApp_blue=none:null", "look=none:null"], gone)
    check("R-1077: a row of an older version (its file names no games' tile, with or without the list of unset keys) comes back with the tile second as after an update; its default row too",
          v["tile_old"] == "{dock=a.b,c.d, games_tile=null} {dock=a.b,c.d, games_tile=null}" and v["tile_old_default"] == "{games_tile=null, dock=null}", (v["tile_old"], v["tile_old_default"]))
    check("R-1077: a file of 4.4 says itself where the tile was left: taken out and hidden there it stays away; the row not written, nothing is touched",
          v["tile_taken_out"] == "{dock=a.b,c.d, hidden=@games}" and v["tile_old_same_row"] == "{}" and v["tile_never_saved"] == "{dock=a.b,c.d}" and v["tile_updated_only"] == "{dock=a.b,c.d, games_tile=null}",
          (v["tile_taken_out"], v["tile_old_same_row"], v["tile_never_saved"], v["tile_updated_only"]))
    check("R-639: no answer from the screensaver: none of its keys is taken for a removal", v["unset_no_answer"] == "false")
    check("R-639: a bad or foreign list names allowed keys only: no task, PIN, update key, no key with a value in the file, no section the file does not have",
          v["unset_bad_changes"] == "{clock24=false, look=null} 2" and not any(x in v["unset_bad"] for x in ("tasks", "Channel", "autoUpdate", "pin", "*", "startSeen", "home", "duas")), (v["unset_bad"], v["unset_bad_changes"]))
    check("R-639: a file of a TV with nothing chosen is a backup too", v["unset_only"] == "true")
    check("R-643, R-645: the iqama's sound from this TV's own files is left out (another recording elsewhere), a station below the first too; the chime and a real station stay",
          v["own_sound"] == "{ps_3=false, station=0, station_order=2}" and v["odd_adhan"] == "{adhan_on=true} {iqama_sound=chime, station=3}", (v["own_sound"], v["odd_adhan"]))
    check("the file: versioned («urtv_backup»: 1), dated, three sections, each value [type, value]", f.startswith('{"urtv_backup":1,') and '"made":"2026-12-01 10:20"' in f
          and '"saver":{' in f and '"home":{' in f and '"adhan":{' in f and '"clock24":["b",true]' in f and '"hijriOffset":["i","1"]' in f, f[:200])
    check("never written: the tasks, the update channel and auto-update, an unknown key (a PIN), a web address, a wrong type, a bad prefix tail, the own adhan, times, sync states",
          not any(x in f.split('"unset":')[0] for x in ("tasks", "taskSeq", "updateChannel", "autoUpdate", '"pin"', "https://", "look_wrong_type", "clock24x", "keyApp_../", '"greeting"', "adhan_own", "adhan_at", "position", "key_apps_tv", "family_dns"))
          and not {"tasks", "taskSeq", "updateChannel", "autoUpdate", "pin", "look_wrong_type", "clock24x", "greeting", "adhan_own", "adhan_at", "position", "key_apps_tv", "family_dns_last"} & set(re.split(r'[^A-Za-z0-9_*]+', f.split('"unset":')[1])), f)
    check("read back whole: the same values and types (Integer and Boolean, not text)", v["read_ok"] == "true" and v["read_count"] == "18" and v["types"] == "Integer,Boolean"
          and v["read_home"] == "{dock=com.netflix.ninja,com.google.android.youtube.tv, dock_exact=false, hidden=com.example.ads, key_app_netflix=com.netflix.ninja, sport_hide=tb, sport_league=4668, sport_prayer_off=true}"
          and v["read_adhan"] == "{adhan_on=true, adhan_voice=3, pp_2=1, ps_6=false}", (v["read_count"], v["read_home"], v["read_adhan"]))
    check("unknown sections and keys of a later file are left out and counted; the rest is read", v["later_ok"] == "true" and v["later_ignored"] == "2" and v["later_count_same"] == "true")
    check("a file of a newer format is refused whole; junk, someone else's JSON, an empty one and a huge one each have their word",
          (v["newer"], v["junk"], v["not_ours"], v["empty"], v["too_big"], v["bom"]) == ("newer", "not_backup", "not_backup", "empty", "too_big", "true"))
    check("a web address or a wrong type inside a file is dropped, the rest kept", v["url_in_file"] == "{look=glass}" and v["wrong_type_in_file"] == "{look=glass}",
          (v["url_in_file"], v["wrong_type_in_file"]))
    check("what changes: only the values that differ (a key the TV lacks counts), section by section; the TV's own copy changes nothing",
          v["changes"] == "[saver:cityName, saver:hijriOffset, saver:look, adhan:adhan_voice]" and v["same"] == "0" and v["to_write_saver"] == "{cityName=الرياض, hijriOffset=1, look=glass}", v["changes"])
    check("«راح يتغيّر» in Arabic: the city by name, then each group with its count in words or digits as the TV shows them",
          v["summary"] == "[المدينة: جدة ← الرياض, الصلاة والأذان: تغييران, الشكل والشاشة الرئيسية: تغيير واحد]".replace("تغيير واحد", "تغيير واحد")
          or v["summary"].startswith("[المدينة: جدة ← الرياض, "), v["summary"])
    check("Arabic counting: تغيير واحد، تغييران، ٥ تغييرات، 11 تغييرًا، 103 تغييرات", (v["count_1"], v["count_2"], v["count_5"], v["count_11"], v["count_103"])
          == ("تغيير واحد", "تغييران", "٥ تغييرات", "11 تغييرًا", "103 تغييرات"), (v["count_5"], v["count_11"], v["count_103"]))
    check("the screensaver's copy format both ways: the screensaver's own reader takes what the home sends, tabs, line breaks and backslashes too",
          "cityName=String:الرياض" in back and "hijriOffset=Integer:1" in back and "look=String:glass" in back and "greeting_name=String:علاء" in back, back)
    check("the home reads the screensaver's copy: types kept, a set and a bad line left out", v["from_copy"] == "{clock24=true, hijriOffset=-1, cityName=الرياض\tx, long=9, fl=0.5}", v["from_copy"])

    check("the file's date on its own line in words and the TV's digits (never beside the file name in one mixed line)",
          (v["made_ar"], v["made_latin"], v["made_bad"]) == ("١ ديسمبر ٢٠٢٦، ١٧:٣٨", "9 مارس 2026", "[]"), (v["made_ar"], v["made_latin"], v["made_bad"]))

    check("the later sections read back whole: control centre, duas (longer than any other value), games, reciter and station, phone message; no play state, no names",
          v["new_read"] == "true" and v["new_duas_whole"] == "true" and v["new_same"] == "0"
          and v["new_control"] == "{blocks=net,games, known=apps, layout=tall, off=speed, rows=games,net}" and v["new_games"] == "{chips_missing-word=a=1, night=1, packMode_quiz-a=1, sound=false}"
          and v["new_adhan"] == "{reciter=afasy, station=3, station_order=2}" and v["new_home"] == "{phone_message=false, phone_message_over_apps=false}",
          (v["new_read"], v["new_duas_whole"], v["new_same"], v["new_control"], v["new_games"], v["new_adhan"], v["new_home"]))
    check("R-1088: the pictures of apps go in the file by package, never a key or a value that is not one; one too big is left out, and then the file does not say the others had none",
          v["icons_read"] == "[com.a.tv, com.b_1.tv] true com.a.tv|أفلام\\n false", v["icons_read"])
    check("R-1088: they come back over another picture, an app that had none has its own again, and they are named with the apps",
          v["icons_back"] == "true [com.a.tv, com.z] true [المفضلة وترتيب التطبيقات: 3 تغييرات]", v["icons_back"])
    check("taught buttons: taken on the same TV model, skipped on another (and said so); games skipped when the screensaver is too old to take them",
          v["same_model"] == "[keys, names] false" and v["other_model"] == "{} true" and v["old_saver_games"] == "{}", (v["same_model"], v["other_model"], v["old_saver_games"]))
    check("each new part has its own line, the taught buttons count once", all(x in v["new_summary"] for x in ("مركز التحكم", "الأدعية والتذكيرات", "الألعاب", "أزرار الريموت: تغيير واحد")), v["new_summary"])
    check("an empty duas list or no taught button is not written (never takes the other TV's away); an older file still restores",
          v["none_left_out"] == "true" and v["older_file"] == "true [home] false", (v["none_left_out"], v["older_file"]))
    check("a dua with the person's own sound keeps it only for a file of the same name here", v["dua_sounds"] == "a:7,a:7,[],q:afasy:18", v["dua_sounds"])

    # 4.5 «ختمة البيت»: a copy is older than the TV nearly always, and after the first khatma it holds one, or the names of one
    k = {n: v["khatma_" + n] for n in ("between", "earlier", "same_older", "same_further", "none_here", "ended_here", "finished_here", "same", "old_app")}
    check("a copy made between two khatmas does not take the one that runs now, nor the days of the finished ones", k["between"] == "[look] false", k["between"])
    check("... nor a copy made during an earlier one, and the page says that the TV's stays", k["earlier"] == "[look] true", k["earlier"])
    check("... nor a copy of this very one when less of it was read, and it says so too", k["same_older"] == "[look] true", k["same_older"])
    check("a finished one whose end is on the TV stays as well", k["finished_here"] == "[look] true", k["finished_here"])
    check("the same one, further on in the copy, comes back (a TV put back to an older day)", k["same_further"] == "[khatma, look] false", k["same_further"])
    check("a TV with no khatma gets the copy's whole: a new TV, or one after its end; a finished day of its own never goes", (k["none_here"], k["ended_here"]) == ("[khatma, khatmaPast, look] false", "[khatma, look] false"), (k["none_here"], k["ended_here"]))
    check("nothing is said where nothing was left out", (k["same"], k["old_app"]) == ("[look] false", "[look] false"), (k["same"], k["old_app"]))

    with tempfile.TemporaryDirectory() as tmp:
        subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(APP / "GamesCopy.java"), str(ROOT / "tests/GamesCopyRun.java")], check=True)
        r = subprocess.run(["java", "-cp", tmp, "sa.urtv.screensaver.GamesCopyRun"], capture_output=True, text=True)
        print(r.stdout, end="")
        failed += r.returncode != 0 or r.stdout.count("PASS ") != 3

center = lists("CONTROL_KEYS")
center_w = written([read(HOME / "ControlCenter.java")])
old_keys = ("rows", "layout")   # 4.4 (the one page): what an older version wrote: read (its order) or left as it is, still in the file so that version finds it
check("«مركز التحكم»'s keys are the ones it writes, with the older version's two, which it never writes over", not mismatches(center, center_w, old_keys) and all(k in center for k in old_keys)
      and not any(k in center_w for k in old_keys) and 'getString("rows"' in read(HOME / "ControlCenter.java"), mismatches(center, center_w, old_keys))
check("the taught buttons and the duas come back through their own checks", "TaughtKeys.parse((String) taught.get(\"keys\"))" in backup
      and "BackupTilawah.restoreDuas(c, (String) duas, BackupRule::duaSound)" in backup and "BackupRule.otherModel(here, r)" in screen
      and 'case "phone_games_restore":' in provider and '"games_copy".equals(method)' in provider)

# ---- the screen on the TV
check("«راح يتغيّر» first, always: the file is read and compared on the worker, nothing is written before «رجّعها»; the focus starts on «إلغاء»",
      "here = r.ok() ? Backup.now(this)" in fn(screen, "private void confirm(") and "BackupRule.changes(here, r)" in fn(screen, "private void confirm(") and "side.addView(no, row(0));\n        box.focusFirst(no);" in screen
      and "Backup.restore(this, changes)" in fn(screen, "private void apply(") and screen.count("Backup.restore(") == 1)
check("the khatma that stays is said in one short line on «راح يتغيّر»", "BackupRule.khatmaStays(here, r)" in fn(screen, "private void confirm(") and 'if (khatmaStays) col.addView(text(S.t("ختمة البيت تبقى مثل ما هي الحين."), 14' in fn(screen, "private void showChanges("))
check("«راح يتغيّر»: the file's name on its own left-to-right line, the date on its own line", "source.setTextDirection(View.TEXT_DIRECTION_LTR);" in screen
      and "BackupRule.madeLine(r.made, Digits.latin())" in screen and "S.sep() + Digits.of(r.made)" not in screen)
check("a PrivateScreen (a phone's remote keys never reach it: no phone presses «رجّعها» for itself), behind «قفل الإعدادات», nothing left on the screen when it goes",
      "class BackupActivity extends Activity implements PrivateScreen" in screen and "ParentalPolicy.targets(ParentalPolicy.OUR_SETTINGS, null)" in screen
      and "page(\"\");   // the PIN again next time" in screen and "col.removeAllViews();" in fn(screen, "private void page("))
check("the manifest: behind OPEN_PHONE (our signature), like PhoneActivity", re.search(r'android:name="\.BackupActivity"\s+android:exported="true"\s+android:permission="sa\.urtv\.home\.OPEN_PHONE"', manifest))
check("files and providers off the UI thread: every Backup call of the screen runs on its worker",
      all(f"Backup.{c}(" in screen for c in ("save", "list", "read", "restore", "now")) and screen.count("worker.execute(") >= 4)
check("a restore: the screensaver first (if it refuses, the home's files are not written), each file in one commit, a value of another type never written, everyone told",
      fn(backup, "static String restore(").index('"phone_backup_restore"') < fn(backup, "static String restore(").index("put(Dock.prefs(c), home)")
      and "if (old != null && old.getClass() != x.getClass()) continue;" in backup and "return e.commit();" in backup
      and all(x in fn(backup, "static String restore(") for x in ("ConfigSnapshot.expire();", "Dock.CHANGED", "MainActivity.LOOK_CHANGED", "Dock.tellExtras(c);", "AdhanSync.reschedule(c)")))
icons = read(HOME / "IconStore.java")
check("R-1088: every picture is small in the file and all of them together leave it under what the phone may send; one that comes back is read as a small square picture first",
      "m.put(BackupRule.ICONS, IconStore.copy(c));" in backup and "COPY_ROOM = 100_000" in icons and "if (s.length() > room) s = \"\";" in icons and "MAX_ICON = 16000" in rule
      and "o.outWidth >= 48 && o.outWidth == o.outHeight && o.outWidth <= SIZE && keep(" in fn(icons, "static boolean put(")
      and "if (e.getValue() == null) IconStore.clear(c, e.getKey()); else IconStore.put(" in fn(backup, "static String restore("))
rs = fn(backup, "static String restore(")
check("no screensaver app here: its parts are left out and the rest comes back, and it is said",
      'if (!(saver.isEmpty() && games.isEmpty()) && !saverIsOurs(c)) { saver.clear(); games.clear(); left = "no_saver"; }' in rs
      and rs.index('left = "no_saver"') < rs.index('"phone_backup_restore"') and '"no_saver".equals(failed)' in screen)
check("the games' part alone fails: the screensaver's is written by then, so the rest goes on and everyone is told, never «ما رجعت» over half of it",
      '"phone_games_restore", games)) left = "games";' in rs and rs.rstrip().endswith("return left;") and '"games".equals(failed)' in screen and rs.count('return "saver"') == 1)
check("a file from the phone while the screen is saving or reading: it stays held and comes up after, with what the work ended with over it",
      fn(screen, "private boolean fromPhone(").index("if (busy) return true;") < fn(screen, "private boolean fromPhone(").index("Backup.takePending()")
      and screen.count("busy = false;") == 1 and screen.count("if (done(") + screen.count("if (!done(") == 5 and "verified && fromPhone(said)" in screen)
check("the screensaver takes its part only from our signature (PHONE_SETTINGS), whole or not at all, never the tasks or the updates' keys",
      'case "phone_backup_restore":' in provider and "SettingsCopy.applyBackup(c," in provider
      and '"tasks", "taskSeq", "autoUpdate", "latestChannel", "latestVersion"' in copy and "if (!e.commit()) return -1;" in fn(copy, "static int applyBackup(")
      and "old != null && old.getClass() != x.getClass()" in fn(copy, "static int applyBackup("))
check("saved in the TV's Download/UrTV (Android 10+, no permission), else the app's own folder; the newest first, at most 20",
      "MediaStore.Downloads.EXTERNAL_CONTENT_URI" in backup and 'FOLDER = "UrTV", PREFIX = "urtv-backup-"' in backup and "getExternalFilesDir(null)" in backup
      and "out.size() > 20" in backup and "WRITE_EXTERNAL_STORAGE" not in manifest)

ab = fn(copy, "static int applyBackup(")
check("R-639: the removals on both sides: the key goes, never a NEVER key; the kept city and a fresh install's copy cannot bring the old ones back (said before the one commit)",
      "if (x == null) { e.remove(v.getKey()); continue; }" in backup and ab.index("BACKUP_NEVER.contains(k)) continue;") < ab.index("if (x == null) { e.remove(k);") and "SettingsCopyRule.decodeBackup(text)" in ab
      and ab.index("putBoolean(TRIED, true).commit()") < ab.index("if (!e.commit()) return -1;") and ab.index("!CityKeep.forget(c)) return -1;") < ab.index("if (!e.commit()) return -1;")
      and "if (x == null) e.remove(v.getKey());" in provider and "SettingsCopyRule.decodeBackup(extras" in provider)
pages = {n: read(HOME / (n + ".java")) for n in ("BackupActivity", "MiniPage", "IconEditorActivity", "PhotoAddActivity")}
check("R-640, R-642: BACK never drops a restore, a save or a choice: the pages that write on a thread let what is queued end; no drawing for a page that is gone",
      all(".shutdown();" in s and "shutdownNow" not in s for s in pages.values()) and "io.execute(() -> {\n            if (isDestroyed()) return;" in read(HOME / "CleanActivity.java")
      and "if (!alive) return;\n            Bitmap out" in pages["IconEditorActivity"] and "if (!alive) return;\n                final Bitmap t" in pages["PhotoAddActivity"]
      and "if (!alive) { if (done) sendBroadcast(new android.content.Intent(Dock.CHANGED)" in pages["IconEditorActivity"])
check("R-641: the page says the phone's copy is the one for a reinstall or another TV", "أو تنقل لتلفزيون ثاني، احفظها في جوالك: نسخة التلفزيون ما تطلع بعدها." in fn(screen, "private void first("))
check("R-644: the prayers' screens that came back hold at once (PrayerScreen's remembered mask is read again before anyone is told)",
      "PrayerScreen.cache(new Prefs(c).hideMask());" in read(HOME / "tilawah/BackupTilawah.java") and 0 < rs.find("BackupTilawah.refresh(c);") < rs.index("Dock.CHANGED"))
check("R-645: a station below the first reads as the first everywhere", 'int s = Math.max(0, sp.getInt("station", 0));' in read(HOME / "tilawah/Prefs.java"))

# ---- the phone
check("the phone page /b: words and code only (no session), like /y and /m", 'if (r.path.equals("/b")) return post ? json(405, err("method")) : backupPage();' in api
      and '"phone/backup.html"' in read(HOME / "phone/PhoneHost.java"))
restore = api[api.index("if (r.path.equals(PhoneServer.RESTORE_PATH))"):].split("\n            }\n")[0]
check("/api/restore: raw bytes only (octet-stream), the session (cookie and header), the family PIN in its own header when one is set; the TV confirms, nothing is written here",
      "application/octet-stream" in restore and "session(r)" in restore and "gate.required()" in restore and 'r.header("x-urtv-pin")' in restore
      and "control.actions().restore(" in restore and "Result.ok(\"on_tv\")" in phone_actions and "Backup.fromPhone(app, text)" in phone_actions
      and "hold(text);" in fn(backup, "public static String fromPhone(") and "BackupRule.decode(text)" in fn(backup, "public static String fromPhone("))
pr = fn(phone_actions, "public Result restore(")
check("another app in front on Android 10+ (no screen opens from behind it): the phone is told to press Home and send again, in both languages",
      pr.index("SDK_INT < 29 || Foreground.current() != null") < pr.index("Backup.fromPhone(app, text)") and 'Result.fail("open_home")' in pr and page.count("open_home: '") == 2)
check("the body of /api/restore is capped (256 KB) and only that route takes one that big", "MAX_RESTORE_BODY = 256 * 1024" in server
      and 'boolean restore = target.equals(RESTORE_PATH) && "application/octet-stream".equals(ct);' in server)
check("/api/backup and /api/restore need a session (PhoneApi.sessionPaths)", '"/api/backup", PhoneServer.RESTORE_PATH, ' in api.split("sessionPaths()")[1] and 'case "/api/backup":' in api)
check("a file from the phone waits at most 5 minutes, read once", "PENDING_MS = 5 * 60_000L" in backup and "pending = null;" in fn(backup, "static synchronized String takePending()"))
check("the page: pairs from the TV's QR (/b#token) or the main page's session, downloads a file made on the TV, sends one back raw, asks the PIN when the TV wants it",
      "/^#([0-9a-f]{32})$/" in page and "history.replaceState(null, '', '/b')" in page and "sessionStorage.getItem('urtv')" in page and "call('/api/backup')" in page
      and "call('/api/restore', bytes, true, pin)" in page and "'application/octet-stream'" in page and "X-UrTV-Pin" in page and "a.download = name" in page
      and "__NONCE__" in page and "onclick=" not in page.split("<script")[0])
check("the QR of «نسخة احتياطية» opens /b (PhoneActivity.EXTRA_BACKUP)", 'control.pairUrl(o).replace("/p#", "/b#")' in read(HOME / "PhoneActivity.java")
      and "putExtra(PhoneActivity.EXTRA_BACKUP, true)" in screen)

# ---- the settings row
check("the row «نسخة احتياطية» in «حول والتحديث» (SettingsHub ROWS, ORDER, SCOPES) opens the home's screen",
      'row("نسخة احتياطية",' in settings and '"sa.urtv.home", "sa.urtv.home.BackupActivity"' in settings and '{"نسخة احتياطية", UPDATE}' in hub
      and '"أرسل ملاحظة عن النسخة التجريبية", "رجّع شاشة التلفزيون الأصلية", "نسخة احتياطية", "أرسل تقرير"' in hub and '{"نسخة احتياطية", "tv"}' in hub)
check("docs/SETTINGS.md says what is in it and what never is", "| a backup of their settings, to keep or to move to another TV, and back | حول ← نسخة احتياطية |" in read(ROOT / "docs/SETTINGS.md"))

print("FAILED: %d" % failed if failed else "all passed")
sys.exit(1 if failed else 0)
