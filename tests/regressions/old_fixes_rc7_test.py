#!/usr/bin/env python3
"""Small fixes from the old-issues audit (docs/review/OLD-ISSUES-44.md), each with a check that fails when it is reverted:
- install.sh updates «إنقاذ تلفزيونك» when it is on the TV and older than the home (update_rescue), and never pushes it to a TV without it;
- «سلّموا الريموت إلى %s» (no stray «لـ» before a name), in the game, Words.java and the English table;
- review F111: sceneBlank is reset when the scene layer is made or removed;
- review F113: onResume asks «الأذان لكل صلاة» and the home's rows again (prayersAsked, homeAsked);
- the launcher's hijriMonth falls back to the tabular calendar (never 0 = «not Ramadan» by an exception);
- 4.4 F43: a count of 2 reads «يومين» (the page's dual noun).
Run: python3 tests/regressions/old_fixes_rc7_test.py"""
import re, sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
failed = 0


def check(name, ok, detail=""):
    global failed
    print(("PASS " if ok else "FAIL ") + name + ("" if ok else f"  -> {detail}"))
    failed += not ok


def text(p):
    return (ROOT / p).read_text(encoding="utf-8")


inst = text("optimize/install.sh")
fn = inst.split("update_rescue() {")[1].split("\n}\n")[0] if "update_rescue() {" in inst else ""
check("install.sh: the rescue app is pushed only when it is installed and older than the home, after the home's own install",
      'dumpsys package sa.urtv.rescue | grep -m1 versionCode' in fn and '[ "$r" -lt "$h" ]' in fn and "push_install urtv-rescue.apk sa.urtv.rescue" in fn
      and '[ -n "$r" ]' in fn and "  push_install urtv-home.apk sa.urtv.home\n  update_rescue" in inst)

check("review F157: a failed rescue update only warns (push_install runs in a subshell), the install of the rest goes on",
      "( push_install urtv-rescue.apk sa.urtv.rescue ) ||" in fn and "if [ -n \"$r\" ]" in fn)

game, words, tsv = text("android/app/src/main/java/sa/urtv/screensaver/GameActivity.java"), text("android/app/src/main/java/sa/urtv/screensaver/Words.java"), text("i18n/en/saver.tsv")
check("the hand-over line is «سلّموا الريموت إلى %s» in the game, Words.java and the English table, and the old «لـ» form is gone",
      'S.t("سلّموا الريموت إلى %s", handName)' in game and 'S.n("سلّموا الريموت إلى %s")' in words and "سلّموا الريموت إلى %s\tPass the remote to %s" in tsv
      and "سلّموا الريموت لـ" not in game + words + tsv)

main = text("android/launcher/src/main/java/sa/urtv/home/MainActivity.java")
check("F111: sceneBlank is reset when the scene layer is made and when it is removed",
      "sceneBlank = false;   // review F111: a new layer starts not blank\n            sceneHome = new SceneHome(" in main and "sceneHome = null;\n            sceneBlank = false;" in main)

st = text("android/app/src/main/java/sa/urtv/screensaver/SettingsActivity.java")
on_resume = st.split("protected void onResume() {")[1].split("render();")[0]
check("F113: onResume asks the prayers' and the home's rows again", "prayersAsked = false; homeAsked.clear();" in on_resume)

pt = text("android/launcher/src/main/java/sa/urtv/home/tilawah/PrayerTimes.java")
catch = pt.split("private static int hijriMonth(long millis, String tz) {")[1].split("static int tabularMonth")[0]
check("hijriMonth: an exception falls back to the tabular month, never to 0", "return tabularMonth(millis, tz);" in catch and "return 0;" not in catch)


import shutil, subprocess, tempfile
hj = text("android/launcher/src/main/java/sa/urtv/home/tilawah/HijriTabular.java")
check("the tabular month is the page's arithmetic (the constants) and PrayerTimes uses it", all(c in hj for c in ("10631", "5316", "17719", "5670", "15238", "709"))
      and "static int tabularMonth(long millis, String tz) { return HijriTabular.month(millis, ZoneFix.zone(tz)); }" in pt and "static int month(long millis, java.util.TimeZone zone)" in hj)
if shutil.which("javac"):
    with tempfile.TemporaryDirectory() as tmp:
        r = subprocess.run(["javac", "-encoding", "UTF-8", "-d", tmp, str(ROOT / "android/launcher/src/main/java/sa/urtv/home/tilawah/HijriTabular.java"), str(ROOT / "tests/HijriTabularRun.java")], capture_output=True, text=True)
        out = subprocess.run(["java", "-cp", tmp, "sa.urtv.home.tilawah.HijriTabularRun"], capture_output=True, text=True).stdout if r.returncode == 0 else r.stderr
    check("the tabular month on a plain JVM: Ramadan 1447 is 9 from 18 Feb to 19 Mar 2026 (a day early at most), Rajab in January, Jumada II on 1 Dec", out.strip() == "OK", out)
else:
    print("SKIP the tabular month's run: no javac")

tpl = text("src/template.html")
check("F43: the page's counted noun has a dual: 2 days read «يومين», 1 «يوم», 5 «أيام»",
      "day: {one:'يوم', two:'يومين', few:'أيام', many:'يوم', mid:'يومًا'}" in tpl and "if(n === 2) return u.two;" in tpl and "if(n === 1) return u.one;" in tpl)
sys.exit(1 if failed else 0)
